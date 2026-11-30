package id.xiaosystems.kostmanage.data.backup

import id.xiaosystems.kostmanage.domain.BackupInvalidException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class DecodedBackupPackage(
    val manifest: BackupManifest,
    val data: BackupData,
    val dataJsonRaw: String
)

object BackupZipCodec {
    const val MAX_COMPRESSED_BYTES: Long = 50L * 1024L * 1024L
    const val MAX_DECOMPRESSED_BYTES: Long = 100L * 1024L * 1024L
    private const val BUFFER_SIZE = 16 * 1024

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun buildCounts(tables: BackupTables): BackupCounts = BackupCounts(
        appMeta = tables.appMeta.size,
        rooms = tables.rooms.size,
        tenants = tables.tenants.size,
        leases = tables.leases.size,
        leaseMembers = tables.leaseMembers.size,
        invoices = tables.invoices.size,
        payments = tables.payments.size,
        paymentReversals = tables.paymentReversals.size,
        cashOutflows = tables.cashOutflows.size,
        auditEvents = tables.auditEvents.size
    )

    fun writeBackupZipToTemp(
        tempZipFile: File,
        backupData: BackupData,
        exportedAtIso: String,
        appVersion: String
    ): BackupManifest {
        val meta = backupData.tables.appMeta.firstOrNull()
            ?: throw BackupInvalidException("Data properti tidak tersedia untuk diekspor.")
        val dataJsonBytes = json.encodeToString(backupData).toByteArray(StandardCharsets.UTF_8)
        val sha256 = sha256Hex(dataJsonBytes)
        val counts = buildCounts(backupData.tables)

        val manifest = BackupManifest(
            format = "kost-bahagia-backup",
            formatVersion = 1,
            schemaVersion = backupData.schemaVersion,
            exportedAt = exportedAtIso,
            appVersion = appVersion,
            databaseId = meta.databaseId,
            dataFile = "data.json",
            sha256 = sha256,
            counts = counts
        )
        val manifestBytes = json.encodeToString(manifest).toByteArray(StandardCharsets.UTF_8)

        tempZipFile.parentFile?.mkdirs()
        FileOutputStream(tempZipFile).use { fos ->
            ZipOutputStream(fos).use { zos ->
                zos.putNextEntry(ZipEntry("manifest.json"))
                zos.write(manifestBytes)
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("data.json"))
                zos.write(dataJsonBytes)
                zos.closeEntry()
                zos.finish()
                zos.flush()
                fos.flush()
                fos.fd.sync()
            }
        }

        // Re-verify the written local archive before copying out to SAF
        FileInputStream(tempZipFile).use { fis ->
            decodeAndVerifyStream(fis)
        }
        return manifest
    }

    fun copyFileToOutput(sourceFile: File, destination: OutputStream) {
        FileInputStream(sourceFile).use { input ->
            val buf = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                destination.write(buf, 0, read)
            }
            destination.flush()
        }
    }

    fun decodeAndVerifyStream(inputStream: InputStream): DecodedBackupPackage {
        val buffered = BufferedInputStream(inputStream, BUFFER_SIZE)
        buffered.mark(8)
        val header = ByteArray(4)
        val headerRead = readUpTo(buffered, header)
        if (headerRead < 4 ||
            header[0] != 0x50.toByte() ||
            header[1] != 0x4B.toByte() ||
            header[2] != 0x03.toByte() ||
            header[3] != 0x04.toByte()
        ) {
            throw BackupInvalidException("File cadangan bukan arsip ZIP .kbbak yang valid.")
        }
        buffered.reset()

        val cappedInput = CappedInputStream(buffered, MAX_COMPRESSED_BYTES)
        var totalDecompressed = 0L
        var entryCount = 0
        var manifestBytes: ByteArray? = null
        var dataBytes: ByteArray? = null
        val seenEntries = mutableSetOf<String>()

        try {
            ZipInputStream(cappedInput).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    if (entryCount > 2) {
                        throw BackupInvalidException("Arsip cadangan tidak valid (terlalu banyak entri).")
                    }
                    val name = entry.name
                    if (entry.isDirectory ||
                        name.contains("..") ||
                        name.contains('/') ||
                        name.contains('\\') ||
                        (name != "manifest.json" && name != "data.json")
                    ) {
                        throw BackupInvalidException("Isi arsip cadangan tidak sesuai kontrak: $name.")
                    }
                    if (!seenEntries.add(name)) {
                        throw BackupInvalidException("Terdapat entri duplikat di dalam arsip: $name.")
                    }

                    val baos = ByteArrayOutputStream()
                    val buf = ByteArray(BUFFER_SIZE)
                    while (true) {
                        val read = zis.read(buf)
                        if (read <= 0) break
                        totalDecompressed += read
                        if (totalDecompressed > MAX_DECOMPRESSED_BYTES) {
                            throw BackupInvalidException("Ukuran arsip cadangan melebihi batas aman (100 MiB).")
                        }
                        baos.write(buf, 0, read)
                    }
                    zis.closeEntry()

                    if (name == "manifest.json") {
                        manifestBytes = baos.toByteArray()
                    } else {
                        dataBytes = baos.toByteArray()
                    }
                }
            }
        } catch (e: BackupInvalidException) {
            throw e
        } catch (e: Exception) {
            throw BackupInvalidException("File cadangan tidak dapat dibaca atau terenkripsi/rusak.", cause = e)
        }

        val mBytes = manifestBytes
            ?: throw BackupInvalidException("File manifest.json tidak ditemukan dalam cadangan.")
        val dBytes = dataBytes
            ?: throw BackupInvalidException("File data.json tidak ditemukan dalam cadangan.")

        val manifestStr = try {
            mBytes.toString(StandardCharsets.UTF_8)
        } catch (e: Exception) {
            throw BackupInvalidException("Encoding manifest.json tidak valid.", cause = e)
        }
        val dataStr = try {
            dBytes.toString(StandardCharsets.UTF_8)
        } catch (e: Exception) {
            throw BackupInvalidException("Encoding data.json tidak valid.", cause = e)
        }

        val manifest = StrictJsonParser.parseManifest(manifestStr)
        val actualSha256 = sha256Hex(dBytes)
        if (actualSha256 != manifest.sha256) {
            throw BackupInvalidException("Checksum cadangan tidak cocok; file mungkin rusak atau terpotong.")
        }

        val backupData = StrictJsonParser.parseBackupData(dataStr)
        val actualCounts = buildCounts(backupData.tables)
        if (actualCounts != manifest.counts) {
            throw BackupInvalidException("Jumlah baris data tidak sesuai dengan manifest cadangan.")
        }
        val meta = backupData.tables.appMeta.firstOrNull()
            ?: throw BackupInvalidException("Data properti kosong di dalam cadangan.")
        if (meta.databaseId != manifest.databaseId) {
            throw BackupInvalidException("ID database pada manifest dan data.json tidak cocok.")
        }

        return DecodedBackupPackage(
            manifest = manifest,
            data = backupData,
            dataJsonRaw = dataStr
        )
    }

    private fun readUpTo(input: InputStream, dest: ByteArray): Int {
        var total = 0
        while (total < dest.size) {
            val r = input.read(dest, total, dest.size - total)
            if (r <= 0) break
            total += r
        }
        return total
    }

    private class CappedInputStream(
        private val delegate: InputStream,
        private val maxBytes: Long
    ) : InputStream() {
        private var bytesRead = 0L

        override fun read(): Int {
            val b = delegate.read()
            if (b != -1) {
                bytesRead++
                if (bytesRead > maxBytes) {
                    throw BackupInvalidException("Ukuran file terkompresi melebihi batas 50 MiB.")
                }
            }
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = delegate.read(b, off, len)
            if (count > 0) {
                bytesRead += count
                if (bytesRead > maxBytes) {
                    throw BackupInvalidException("Ukuran file terkompresi melebihi batas 50 MiB.")
                }
            }
            return count
        }
    }
}
