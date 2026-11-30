package id.xiaosystems.kostmanage.domain.usecase

import android.content.Context
import androidx.room.withTransaction
import id.xiaosystems.kostmanage.core.files.LocalImageStore
import id.xiaosystems.kostmanage.core.time.AppClock
import id.xiaosystems.kostmanage.data.local.DatabaseGuards
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.PreferencesStore
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.data.local.entity.AppMetaEntity
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.domain.BackupInvalidException
import id.xiaosystems.kostmanage.domain.ConflictException
import id.xiaosystems.kostmanage.domain.ValidationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.util.UUID

class SetupPropertyUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(propertyName: String, timezone: String): AppMetaEntity {
        val trimmedName = propertyName.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 100) {
            throw ValidationException("Nama kost wajib diisi (maksimal 100 karakter).")
        }
        val trimmedZone = timezone.trim()
        val validZone = runCatching { ZoneId.of(trimmedZone) }.getOrNull()
            ?: throw ValidationException("Zona waktu tidak valid.")

        return writeGate.withBusinessWrite {
            db.withTransaction {
                val existing = db.appMetaDao().getMeta()
                if (existing != null) {
                    throw ConflictException("Properti sudah disiapkan sebelumnya.")
                }
                val meta = AppMetaEntity(
                    id = 1,
                    databaseId = UUID.randomUUID().toString(),
                    propertyName = trimmedName,
                    timezone = validZone.id,
                    logicalSchemaVersion = 1
                )
                db.appMetaDao().insert(meta)
                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "PROPERTY_SETUP",
                        entityId = meta.databaseId,
                        occurredAt = clock.now().toString(),
                        summary = "Pengaturan awal properti $trimmedName (${validZone.id})"
                    )
                )
                meta
            }
        }
    }
}

class UpdatePropertySettingsUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(
        propertyName: String,
        timezone: String,
        ownerName: String? = null,
        phone: String? = null,
        address: String? = null,
        bankName: String? = null,
        bankAccountNumber: String? = null,
        bankAccountHolder: String? = null,
        invoiceFooterNote: String? = null
    ): AppMetaEntity {
        val trimmedName = propertyName.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 100) {
            throw ValidationException("Nama kost wajib diisi (maksimal 100 karakter).")
        }
        val trimmedZone = timezone.trim()
        val validZone = runCatching { ZoneId.of(trimmedZone) }.getOrNull()
            ?: throw ValidationException("Zona waktu tidak valid.")

        val cleanOwner = ownerName?.trim()?.take(100)
        val cleanPhone = phone?.trim()?.take(30)
        val cleanAddress = address?.trim()?.take(300)
        val cleanBankName = bankName?.trim()?.take(80)
        val cleanBankNo = bankAccountNumber?.trim()?.take(60)
        val cleanBankHolder = bankAccountHolder?.trim()?.take(100)
        val cleanFooterNote = invoiceFooterNote?.trim()?.take(300)

        return writeGate.withBusinessWrite {
            db.withTransaction {
                val existing = db.appMetaDao().getMeta()
                    ?: throw ValidationException("Data properti belum disiapkan.")
                val updated = existing.copy(
                    propertyName = trimmedName,
                    timezone = validZone.id,
                    ownerName = cleanOwner ?: existing.ownerName,
                    phone = cleanPhone ?: existing.phone,
                    address = cleanAddress ?: existing.address,
                    bankName = cleanBankName ?: existing.bankName,
                    bankAccountNumber = cleanBankNo ?: existing.bankAccountNumber,
                    bankAccountHolder = cleanBankHolder ?: existing.bankAccountHolder,
                    invoiceFooterNote = cleanFooterNote ?: existing.invoiceFooterNote
                )
                db.appMetaDao().update(updated)
                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "PROPERTY_UPDATED",
                        entityId = updated.databaseId,
                        occurredAt = clock.now().toString(),
                        summary = "Pengaturan properti diperbarui: $trimmedName (${validZone.id})"
                    )
                )
                updated
            }
        }
    }
}

class ResetAllDataUseCase(
    private val context: Context,
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val preferencesStore: PreferencesStore
) {
    suspend operator fun invoke() = withContext(Dispatchers.IO) {
        writeGate.withRestoreLock {
            db.withTransaction {
                val sqliteDb = db.openHelper.writableDatabase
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

                DatabaseGuards.installAllTriggers(sqliteDb)
                if (DatabaseGuards.installedTriggerCount(sqliteDb) < DatabaseGuards.expectedTriggerCount) {
                    throw BackupInvalidException("Gagal memasang ulang pengaman database setelah reset.")
                }
            }
            preferencesStore.clearAll()
            LocalImageStore.clearAllManagedMedia(context)
        }
    }
}
