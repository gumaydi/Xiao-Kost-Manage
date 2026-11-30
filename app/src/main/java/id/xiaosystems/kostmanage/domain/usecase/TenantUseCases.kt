package id.xiaosystems.kostmanage.domain.usecase

import androidx.room.withTransaction
import id.xiaosystems.kostmanage.core.time.AppClock
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.data.local.entity.TenantEntity
import id.xiaosystems.kostmanage.domain.ConflictException
import id.xiaosystems.kostmanage.domain.NotFoundException
import id.xiaosystems.kostmanage.domain.ValidationException
import java.util.UUID

class SaveTenantUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(
        tenantId: String?,
        rawName: String,
        rawPhone: String,
        rawAddress: String,
        rawEmergencyName: String,
        rawEmergencyPhone: String,
        rawNotes: String,
        rawPhotoPath: String? = null
    ): TenantEntity {
        val name = rawName.trim()
        if (name.isEmpty() || name.length > 100) {
            throw ValidationException("Nama penghuni wajib 1–100 karakter.")
        }
        val phone = rawPhone.trim()
        if (phone.length > 30) throw ValidationException("Nomor telepon maksimal 30 karakter.")
        val address = rawAddress.trim()
        if (address.length > 300) throw ValidationException("Alamat maksimal 300 karakter.")
        val emergencyName = rawEmergencyName.trim()
        if (emergencyName.length > 100) throw ValidationException("Nama kontak darurat maksimal 100 karakter.")
        val emergencyPhone = rawEmergencyPhone.trim()
        if (emergencyPhone.length > 30) throw ValidationException("Telepon darurat maksimal 30 karakter.")
        val notes = rawNotes.trim()
        if (notes.length > 1000) throw ValidationException("Catatan penghuni maksimal 1.000 karakter.")
        val photoPath = rawPhotoPath?.trim()
        if (photoPath != null && photoPath.length > 300) {
            throw ValidationException("Lokasi foto maksimal 300 karakter.")
        }

        return writeGate.withBusinessWrite {
            db.withTransaction {
                val tenantDao = db.tenantDao()
                if (tenantId == null) {
                    val created = TenantEntity(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        phone = phone,
                        address = address,
                        emergencyName = emergencyName,
                        emergencyPhone = emergencyPhone,
                        notes = notes,
                        archived = 0,
                        photoPath = photoPath ?: ""
                    )
                    tenantDao.insert(created)
                    db.auditDao().insert(
                        AuditEventEntity(
                            id = UUID.randomUUID().toString(),
                            eventType = "TENANT_CREATED",
                            entityId = created.id,
                            occurredAt = clock.now().toString(),
                            summary = "Penghuni ${created.name} ditambahkan"
                        )
                    )
                    created
                } else {
                    val existing = tenantDao.getById(tenantId)
                        ?: throw NotFoundException("Penghuni tidak ditemukan.")
                    val updated = existing.copy(
                        name = name,
                        phone = phone,
                        address = address,
                        emergencyName = emergencyName,
                        emergencyPhone = emergencyPhone,
                        notes = notes,
                        photoPath = photoPath ?: existing.photoPath
                    )
                    tenantDao.update(updated)
                    db.auditDao().insert(
                        AuditEventEntity(
                            id = UUID.randomUUID().toString(),
                            eventType = "TENANT_UPDATED",
                            entityId = updated.id,
                            occurredAt = clock.now().toString(),
                            summary = "Data penghuni ${updated.name} diperbarui"
                        )
                    )
                    updated
                }
            }
        }
    }
}

class ArchiveTenantUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(tenantId: String, archive: Boolean) {
        writeGate.withBusinessWrite {
            db.withTransaction {
                val tenant = db.tenantDao().getById(tenantId)
                    ?: throw NotFoundException("Penghuni tidak ditemukan.")
                if (archive) {
                    val activeLeaseId = db.leaseDao().getActiveLeaseIdForTenant(tenantId)
                    if (activeLeaseId != null) {
                        throw ConflictException("Penghuni ${tenant.name} sedang tergabung dalam sewa aktif dan tidak dapat diarsipkan.")
                    }
                }
                val updated = tenant.copy(archived = if (archive) 1 else 0)
                db.tenantDao().update(updated)
                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = if (archive) "TENANT_ARCHIVED" else "TENANT_UNARCHIVED",
                        entityId = tenant.id,
                        occurredAt = clock.now().toString(),
                        summary = if (archive) "Penghuni ${tenant.name} diarsipkan" else "Arsip penghuni ${tenant.name} dipulihkan"
                    )
                )
            }
        }
    }
}
