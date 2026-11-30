package id.xiaosystems.kostmanage.domain.usecase

import androidx.room.withTransaction
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.AppClock
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.data.local.entity.RoomEntity
import id.xiaosystems.kostmanage.domain.ConflictException
import id.xiaosystems.kostmanage.domain.NotFoundException
import id.xiaosystems.kostmanage.domain.ValidationException
import id.xiaosystems.kostmanage.domain.model.RoomCondition
import id.xiaosystems.kostmanage.domain.model.RoomGenderPolicy
import java.util.UUID

class SaveRoomUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(
        roomId: String?,
        rawCode: String,
        rawName: String,
        rawFloor: String,
        capacity: Int,
        defaultRate: Long,
        condition: RoomCondition,
        rawNotes: String,
        rawFacilities: String = "",
        genderPolicy: RoomGenderPolicy = RoomGenderPolicy.MIXED
    ): RoomEntity {
        val code = rawCode.trim().uppercase()
        if (code.isEmpty() || code.length > 20) {
            throw ValidationException("Kode kamar wajib 1–20 karakter.")
        }
        val name = rawName.trim()
        if (name.length > 80) throw ValidationException("Nama kamar maksimal 80 karakter.")
        val floor = rawFloor.trim()
        if (floor.length > 40) throw ValidationException("Lantai maksimal 40 karakter.")
        if (capacity !in 1..10) throw ValidationException("Kapasitas kamar harus 1–10 orang.")
        if (!RupiahMoney.isValidAmount(defaultRate)) {
            throw ValidationException("Tarif bulanan harus antara Rp1 dan Rp9.000.000.000.000.")
        }
        val notes = rawNotes.trim()
        if (notes.length > 500) throw ValidationException("Catatan kamar maksimal 500 karakter.")
        val facilities = rawFacilities.trim()
        if (facilities.length > 300) throw ValidationException("Daftar fasilitas maksimal 300 karakter.")

        return writeGate.withBusinessWrite {
            db.withTransaction {
                val roomDao = db.roomDao()
                val leaseDao = db.leaseDao()
                val codeOwner = roomDao.getByCode(code)
                if (codeOwner != null && codeOwner.id != roomId) {
                    throw ConflictException("Kode kamar $code sudah digunakan (termasuk kamar arsip).")
                }

                if (roomId == null) {
                    val created = RoomEntity(
                        id = UUID.randomUUID().toString(),
                        code = code,
                        name = name,
                        floor = floor,
                        capacity = capacity,
                        defaultRate = defaultRate,
                        condition = condition.code,
                        archived = 0,
                        notes = notes,
                        facilities = facilities,
                        genderPolicy = genderPolicy.code
                    )
                    roomDao.insert(created)
                    db.auditDao().insert(
                        AuditEventEntity(
                            id = UUID.randomUUID().toString(),
                            eventType = "ROOM_CREATED",
                            entityId = created.id,
                            occurredAt = clock.now().toString(),
                            summary = "Kamar ${created.code} ditambahkan"
                        )
                    )
                    created
                } else {
                    val existing = roomDao.getById(roomId)
                        ?: throw NotFoundException("Kamar tidak ditemukan.")
                    val activeLease = leaseDao.getActiveOrBookedLeaseForRoom(roomId)
                    if (activeLease != null && condition == RoomCondition.MAINTENANCE) {
                        throw ConflictException("Kamar sedang disewa aktif atau dibooking, tidak dapat diubah ke Perawatan.")
                    }
                    if (activeLease != null) {
                        val currentMemberCount = leaseDao.getMemberIdsForLease(activeLease.id).size
                        if (capacity < currentMemberCount) {
                            throw ConflictException("Kapasitas tidak boleh lebih kecil dari jumlah penghuni sewa/booking ($currentMemberCount).")
                        }
                    }
                    val updated = existing.copy(
                        code = code,
                        name = name,
                        floor = floor,
                        capacity = capacity,
                        defaultRate = defaultRate,
                        condition = condition.code,
                        notes = notes,
                        facilities = facilities,
                        genderPolicy = genderPolicy.code
                    )
                    roomDao.update(updated)
                    db.auditDao().insert(
                        AuditEventEntity(
                            id = UUID.randomUUID().toString(),
                            eventType = "ROOM_UPDATED",
                            entityId = updated.id,
                            occurredAt = clock.now().toString(),
                            summary = "Kamar ${updated.code} diperbarui"
                        )
                    )
                    updated
                }
            }
        }
    }
}

class ArchiveRoomUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(roomId: String, archive: Boolean) {
        writeGate.withBusinessWrite {
            db.withTransaction {
                val room = db.roomDao().getById(roomId)
                    ?: throw NotFoundException("Kamar tidak ditemukan.")
                if (archive) {
                    val activeLease = db.leaseDao().getActiveOrBookedLeaseForRoom(roomId)
                    if (activeLease != null) {
                        throw ConflictException("Kamar ${room.code} memiliki sewa aktif atau booking DP dan tidak dapat diarsipkan.")
                    }
                }
                val updated = room.copy(archived = if (archive) 1 else 0)
                db.roomDao().update(updated)
                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = if (archive) "ROOM_ARCHIVED" else "ROOM_UNARCHIVED",
                        entityId = room.id,
                        occurredAt = clock.now().toString(),
                        summary = if (archive) "Kamar ${room.code} diarsipkan" else "Arsip kamar ${room.code} dipulihkan"
                    )
                )
            }
        }
    }
}
