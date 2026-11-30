package id.xiaosystems.kostmanage.data.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.AppClock
import id.xiaosystems.kostmanage.data.local.DatabaseGuards
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.PreferencesStore
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.domain.BackupInvalidException
import id.xiaosystems.kostmanage.domain.model.RestorePreview
import id.xiaosystems.kostmanage.domain.model.SnapshotSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

class ExportBackupUseCase(
    private val context: Context,
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val preferencesStore: PreferencesStore,
    private val clock: AppClock,
    private val appVersion: String
) {
    suspend operator fun invoke(destinationUri: Uri): BackupManifest = withContext(Dispatchers.IO) {
        val snapshot = writeGate.withBusinessWrite {
            db.withTransaction {
                BackupData(
                    schemaVersion = 3,
                    tables = BackupTables(
                        appMeta = db.appMetaDao().getAllSnapshot(),
                        rooms = db.roomDao().getAllSnapshot(),
                        tenants = db.tenantDao().getAllSnapshot(),
                        leases = db.leaseDao().getAllSnapshot(),
                        leaseMembers = db.leaseDao().getAllMembersSnapshot(),
                        invoices = db.invoiceDao().getAllSnapshot(),
                        payments = db.paymentDao().getAllPaymentsSnapshot(),
                        paymentReversals = db.paymentDao().getAllReversalsSnapshot(),
                        cashOutflows = db.cashOutflowDao().getAllSnapshot(),
                        auditEvents = db.auditDao().getAllSnapshot()
                    )
                )
            }
        }

        // Light domain check before writing
        BackupDomainValidator.validate(snapshot.tables)

        val tempDir = File(context.cacheDir, "backup_tmp").apply { mkdirs() }
        val tempZip = File(tempDir, "export_${UUID.randomUUID()}.kbbak")
        try {
            val exportedAtIso = clock.now().toString()
            val manifest = BackupZipCodec.writeBackupZipToTemp(
                tempZipFile = tempZip,
                backupData = snapshot,
                exportedAtIso = exportedAtIso,
                appVersion = appVersion
            )

            val output = context.contentResolver.openOutputStream(destinationUri)
                ?: throw BackupInvalidException("Gagal membuka lokasi tujuan untuk menulis cadangan.")
            output.use { os ->
                BackupZipCodec.copyFileToOutput(tempZip, os)
            }

            val displayName = resolveDisplayName(context, destinationUri) ?: "kost-bahagia-backup.kbbak"
            preferencesStore.recordBackupSuccess(exportedAtIso, displayName)
            manifest
        } finally {
            runCatching { tempZip.delete() }
        }
    }
}

class PreviewRestoreUseCase(
    private val context: Context,
    private val db: KostBahagiaDatabase,
    private val clock: AppClock
) {
    suspend operator fun invoke(sourceUri: Uri): RestorePreview = withContext(Dispatchers.IO) {
        val inputStream = context.contentResolver.openInputStream(sourceUri)
            ?: throw BackupInvalidException("File cadangan tidak dapat dibuka.")
        val decoded = inputStream.use { BackupZipCodec.decodeAndVerifyStream(it) }

        // Validate domain invariants in full before showing preview
        BackupDomainValidator.validate(decoded.data.tables)

        val tempDir = File(context.cacheDir, "backup_tmp").apply { mkdirs() }
        val stagedFile = File(tempDir, "staged_${UUID.randomUUID()}.json")
        stagedFile.writeText(decoded.dataJsonRaw, Charsets.UTF_8)

        val currentTables = db.withTransaction {
            BackupTables(
                appMeta = db.appMetaDao().getAllSnapshot(),
                rooms = db.roomDao().getAllSnapshot(),
                tenants = db.tenantDao().getAllSnapshot(),
                leases = db.leaseDao().getAllSnapshot(),
                leaseMembers = db.leaseDao().getAllMembersSnapshot(),
                invoices = db.invoiceDao().getAllSnapshot(),
                payments = db.paymentDao().getAllPaymentsSnapshot(),
                paymentReversals = db.paymentDao().getAllReversalsSnapshot(),
                cashOutflows = db.cashOutflowDao().getAllSnapshot(),
                auditEvents = db.auditDao().getAllSnapshot()
            )
        }

        val currentHasTransactions = currentTables.rooms.isNotEmpty() ||
            currentTables.tenants.isNotEmpty() ||
            currentTables.leases.isNotEmpty() ||
            currentTables.invoices.isNotEmpty() ||
            currentTables.payments.isNotEmpty() ||
            currentTables.cashOutflows.isNotEmpty()

        val fileName = resolveDisplayName(context, sourceUri) ?: "cadangan.kbbak"

        RestorePreview(
            fileName = fileName,
            backupSummary = summarizeTables(decoded.data.tables, decoded.manifest.exportedAt, clock),
            currentSummary = summarizeTables(currentTables, null, clock),
            requiresPreBackup = currentHasTransactions,
            tempBackupDataJsonPath = stagedFile.absolutePath
        )
    }
}

class RestoreBackupUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(stagedDataJsonPath: String, sourceFileName: String): Unit =
        withContext(Dispatchers.IO) {
            val stagedFile = File(stagedDataJsonPath)
            try {
                if (!stagedFile.exists()) {
                    throw BackupInvalidException("Berkas pratinjau cadangan sudah kedaluwarsa. Pilih ulang file cadangan.")
                }
                val rawJson = stagedFile.readText(Charsets.UTF_8)
                val backupData = StrictJsonParser.parseBackupData(rawJson)
                val orderedPayments = BackupDomainValidator.validate(backupData.tables)
                val tables = backupData.tables

                writeGate.withRestoreLock {
                    db.withTransaction {
                        val sqliteDb = db.openHelper.writableDatabase
                        sqliteDb.query("PRAGMA foreign_keys").use { fkCursor ->
                            if (fkCursor.moveToFirst() && fkCursor.getInt(0) != 1) {
                                throw BackupInvalidException("Foreign key constraints tidak aktif saat pemulihan.")
                            }
                        }

                        // Drop triggers inside the SAME transaction so restore can clear immutable tables
                        // and load historical gross > total payments before net validation & trigger reinstall.
                        DatabaseGuards.dropAllTriggersForRestore(sqliteDb)

                        db.auditDao().deleteAll()
                        db.cashOutflowDao().deleteAll()
                        db.paymentDao().deleteAllReversals()
                        while (db.paymentDao().deleteLeafPaymentsBatch() > 0) {
                            // Delete replacement payments before parents (self-FK RESTRICT)
                        }
                        db.invoiceDao().deleteAll()
                        db.leaseDao().deleteAllMembers()
                        db.leaseDao().deleteAllLeases()
                        db.tenantDao().deleteAll()
                        db.roomDao().deleteAll()
                        db.appMetaDao().deleteAll()

                        tables.appMeta.forEach { db.appMetaDao().insert(it) }
                        if (tables.rooms.isNotEmpty()) db.roomDao().insertAll(tables.rooms)
                        if (tables.tenants.isNotEmpty()) db.tenantDao().insertAll(tables.tenants)
                        if (tables.leases.isNotEmpty()) db.leaseDao().insertLeases(tables.leases)
                        if (tables.leaseMembers.isNotEmpty()) db.leaseDao().insertMembers(tables.leaseMembers)
                        if (tables.invoices.isNotEmpty()) db.invoiceDao().insertAll(tables.invoices)
                        if (orderedPayments.isNotEmpty()) db.paymentDao().insertPayments(orderedPayments)
                        if (tables.paymentReversals.isNotEmpty()) db.paymentDao().insertReversals(tables.paymentReversals)
                        if (tables.cashOutflows.isNotEmpty()) db.cashOutflowDao().insertAll(tables.cashOutflows)
                        if (tables.auditEvents.isNotEmpty()) db.auditDao().insertAll(tables.auditEvents)

                        sqliteDb.query("PRAGMA foreign_key_check").use { cursor ->
                            if (cursor.moveToFirst()) {
                                throw BackupInvalidException("Pelanggaran integritas relasi data saat pemulihan.")
                            }
                        }

                        DatabaseGuards.installAllTriggers(sqliteDb)
                        if (DatabaseGuards.installedTriggerCount(sqliteDb) < DatabaseGuards.expectedTriggerCount) {
                            throw BackupInvalidException("Gagal memasang ulang pengaman database saat pemulihan.")
                        }

                        val meta = tables.appMeta.first()
                        db.auditDao().insert(
                            AuditEventEntity(
                                id = UUID.randomUUID().toString(),
                                eventType = "RESTORE",
                                entityId = meta.databaseId,
                                occurredAt = clock.now().toString(),
                                summary = "Data dipulihkan dari cadangan $sourceFileName (asal database ${meta.databaseId})"
                            )
                        )
                    }
                }
            } finally {
                runCatching { stagedFile.delete() }
            }
        }
}

internal fun summarizeTables(
    tables: BackupTables,
    exportedAt: String?,
    clock: AppClock
): SnapshotSummary {
    val meta = tables.appMeta.firstOrNull()
    val zoneId = runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }
        .getOrDefault(ZoneId.of("Asia/Jakarta"))
    val today = clock.today(zoneId)
    val monthPrefix = YearMonth.from(today).toString()

    val reversedIds = tables.paymentReversals.map { it.paymentId }.toSet()
    val paidByInvoice = HashMap<String, Long>()
    for (p in tables.payments) {
        if (p.id !in reversedIds) {
            val cur = paidByInvoice[p.invoiceId] ?: 0L
            paidByInvoice[p.invoiceId] = RupiahMoney.safeAdd(cur, p.amount)
        }
    }

    var outstandingTotal = 0L
    for (inv in tables.invoices) {
        if (inv.lifecycle == "ISSUED") {
            val paid = paidByInvoice[inv.id] ?: 0L
            val rem = RupiahMoney.safeSubtract(inv.totalAmount, paid)
            if (rem > 0L) {
                outstandingTotal = RupiahMoney.safeAdd(outstandingTotal, rem)
            }
        }
    }

    val paymentsById = tables.payments.associateBy { it.id }
    var netThisMonth = 0L
    for (p in tables.payments) {
        if (p.receivedDate.startsWith(monthPrefix)) {
            netThisMonth = RupiahMoney.safeAdd(netThisMonth, p.amount)
        }
    }
    for (r in tables.paymentReversals) {
        if (r.reversalDate.startsWith(monthPrefix)) {
            val pAmount = paymentsById[r.paymentId]?.amount ?: 0L
            netThisMonth = RupiahMoney.safeSubtract(netThisMonth, pAmount)
        }
    }

    return SnapshotSummary(
        propertyName = meta?.propertyName ?: "Belum disiapkan",
        databaseId = meta?.databaseId ?: "-",
        exportedAt = exportedAt,
        roomCount = tables.rooms.size,
        tenantCount = tables.tenants.size,
        activeLeaseCount = tables.leases.count { it.status == "ACTIVE" },
        totalLeaseCount = tables.leases.size,
        invoiceCount = tables.invoices.size,
        paymentCount = tables.payments.size,
        reversalCount = tables.paymentReversals.size,
        outstandingTotal = outstandingTotal,
        netReceiptsThisMonth = netThisMonth
    )
}

internal fun resolveDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()
}
