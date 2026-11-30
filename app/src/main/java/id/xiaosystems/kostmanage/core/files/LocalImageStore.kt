package id.xiaosystems.kostmanage.core.files

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object LocalImageStore {
    private const val MEDIA_DIR = "media"
    private const val CAMERA_DIR = "camera"
    private const val MAX_DIMENSION = 1440

    fun createTempCameraFile(context: Context): File {
        val dir = File(context.cacheDir, CAMERA_DIR).apply { mkdirs() }
        return File(dir, "cam_${UUID.randomUUID()}.jpg")
    }

    fun getUriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun persistFromUri(context: Context, sourceUri: Uri, category: String): String? {
        val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: return null
        return persistJpegBytes(context, bytes, category)
    }

    fun persistFromFile(context: Context, tempFile: File, category: String): String? {
        if (!tempFile.exists()) return null
        val bytes = tempFile.readBytes()
        tempFile.delete()
        return persistJpegBytes(context, bytes, category)
    }

    private fun persistJpegBytes(context: Context, rawBytes: ByteArray, category: String): String? {
        if (rawBytes.isEmpty()) return null
        val safeCategory = category.lowercase().replace(Regex("[^a-z0-9_-]"), "_")
        val targetDir = File(context.filesDir, "$MEDIA_DIR/$safeCategory").apply { mkdirs() }
        val fileName = "${safeCategory}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
        val outFile = File(targetDir, fileName)

        val decoded = decodeDownsampled(rawBytes, MAX_DIMENSION) ?: return null
        val compressed = ByteArrayOutputStream().use { baos ->
            decoded.compress(Bitmap.CompressFormat.JPEG, 85, baos)
            decoded.recycle()
            baos.toByteArray()
        }
        FileOutputStream(outFile).use { fos ->
            fos.write(compressed)
            fos.flush()
        }
        return "$MEDIA_DIR/$safeCategory/$fileName"
    }

    fun resolveFile(context: Context, storedPath: String): File? {
        val trimmed = storedPath.trim()
        if (trimmed.isEmpty()) return null
        val file = if (trimmed.startsWith("/")) File(trimmed) else File(context.filesDir, trimmed)
        return file.takeIf { it.exists() && it.isFile }
    }

    fun deleteIfManaged(context: Context, storedPath: String) {
        val trimmed = storedPath.trim()
        if (!trimmed.startsWith("$MEDIA_DIR/")) return
        val file = File(context.filesDir, trimmed)
        if (file.exists()) {
            file.delete()
        }
    }

    fun clearAllManagedMedia(context: Context) {
        runCatching { File(context.filesDir, MEDIA_DIR).deleteRecursively() }
        runCatching { File(context.cacheDir, CAMERA_DIR).deleteRecursively() }
    }

    fun loadBitmap(context: Context, storedPath: String, maxDimension: Int = 1080): Bitmap? {
        val file = resolveFile(context, storedPath) ?: return null
        return decodeFileDownsampled(file, maxDimension)
    }

    private fun decodeDownsampled(bytes: ByteArray, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun decodeFileDownsampled(file: File, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        while (width / inSampleSize > maxDimension || height / inSampleSize > maxDimension) {
            inSampleSize *= 2
        }
        return inSampleSize
    }
}
