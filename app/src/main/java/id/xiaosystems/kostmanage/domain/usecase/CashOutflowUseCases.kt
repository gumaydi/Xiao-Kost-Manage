package id.xiaosystems.kostmanage.domain.usecase

import androidx.room.withTransaction
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.AppClock
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.data.local.entity.CashOutflowEntity
import id.xiaosystems.kostmanage.domain.ConflictException
import id.xiaosystems.kostmanage.domain.IdempotencyConflictException
import id.xiaosystems.kostmanage.domain.ValidationException
import id.xiaosystems.kostmanage.domain.model.OutflowCategory
import id.xiaosystems.kostmanage.domain.model.PaymentMethod
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class RecordCashOutflowUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(
        requestId: String,
        amount: Long,
        outflowDate: LocalDate,
        category: OutflowCategory,
        rawRecipient: String,
        method: PaymentMethod,
        rawReference: String = "",
        rawNotes: String = "",
        rawProofImagePath: String = ""
    ): CashOutflowEntity {
        if (!RupiahMoney.isValidAmount(amount)) {
            throw ValidationException("Nominal saldo keluar harus antara Rp1 dan Rp9.000.000.000.000.")
        }
        val recipient = rawRecipient.trim()
        if (recipient.length > 100) {
            throw ValidationException("Nama penerima maksimal 100 karakter.")
        }
        val reference = rawReference.trim()
        if (reference.length > 100) {
            throw ValidationException("Referensi transaksi maksimal 100 karakter.")
        }
        val notes = rawNotes.trim()
        if (notes.length > 500) {
            throw ValidationException("Catatan maksimal 500 karakter.")
        }
        val proofImagePath = rawProofImagePath.trim()
        if (proofImagePath.length > 300) {
            throw ValidationException("Path bukti foto maksimal 300 karakter.")
        }

        return writeGate.withBusinessWrite {
            db.withTransaction {
                val meta = db.appMetaDao().getMeta()
                    ?: throw ValidationException("Pengaturan properti belum dibuat.")
                val today = clock.today(ZoneId.of(meta.timezone))
                val outflowDao = db.cashOutflowDao()

                val existing = outflowDao.getByRequestId(requestId)
                if (existing != null) {
                    val dateIso = outflowDate.toString()
                    if (existing.amount != amount ||
                        existing.outflowDate != dateIso ||
                        existing.category != category.code ||
                        existing.recipient != recipient ||
                        existing.method != method.code
                    ) {
                        throw IdempotencyConflictException("ID permintaan saldo keluar sudah digunakan untuk transaksi lain.")
                    }
                    return@withTransaction existing
                }

                if (outflowDate.isAfter(today)) {
                    throw ValidationException("Tanggal saldo keluar tidak boleh di masa depan.")
                }

                val totalIn = db.paymentDao().getTotalNetReceipts()
                val totalOut = outflowDao.getTotalOutflows()
                val availableCash = RupiahMoney.safeSubtract(totalIn, totalOut)
                if (amount > availableCash) {
                    throw ConflictException(
                        "Saldo kas tersedia hanya ${RupiahMoney.formatRupiah(availableCash)}, tidak mencukupi untuk pengeluaran ${RupiahMoney.formatRupiah(amount)}."
                    )
                }

                val nowIso = clock.now().toString()
                val entity = CashOutflowEntity(
                    id = UUID.randomUUID().toString(),
                    requestId = requestId,
                    outflowDate = outflowDate.toString(),
                    recordedAt = nowIso,
                    amount = amount,
                    category = category.code,
                    recipient = recipient,
                    method = method.code,
                    reference = reference,
                    notes = notes,
                    proofImagePath = proofImagePath
                )
                outflowDao.insert(entity)
                val targetName = if (recipient.isNotBlank()) " ke $recipient" else ""
                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "CASH_OUTFLOW_RECORDED",
                        entityId = entity.id,
                        occurredAt = nowIso,
                        summary = "${category.label}$targetName sebesar ${RupiahMoney.formatRupiah(amount)} (${method.label})"
                    )
                )
                entity
            }
        }
    }
}
