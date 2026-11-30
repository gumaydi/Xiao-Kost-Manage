package id.xiaosystems.kostmanage.domain.usecase

import androidx.room.withTransaction
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.AppClock
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentReversalEntity
import id.xiaosystems.kostmanage.domain.ConflictException
import id.xiaosystems.kostmanage.domain.IdempotencyConflictException
import id.xiaosystems.kostmanage.domain.NotFoundException
import id.xiaosystems.kostmanage.domain.ValidationException
import id.xiaosystems.kostmanage.domain.model.RecordPaymentBatchRequest
import id.xiaosystems.kostmanage.domain.model.RecordPaymentBatchResult
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class RecordPaymentBatchUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(request: RecordPaymentBatchRequest): RecordPaymentBatchResult {
        if (request.allocations.isEmpty()) {
            throw ValidationException("Pilih minimal satu tagihan untuk dibayar.")
        }
        val reqIds = request.allocations.map { it.requestId }
        if (reqIds.distinct().size != reqIds.size) {
            throw ValidationException("Duplicate request_id dalam satu batch.")
        }
        val reference = request.reference.trim()
        if (reference.length > 100) {
            throw ValidationException("Referensi pembayaran maksimal 100 karakter.")
        }
        val notes = request.notes.trim()
        if (notes.length > 500) {
            throw ValidationException("Catatan pembayaran maksimal 500 karakter.")
        }
        val proofImagePath = request.proofImagePath.trim()
        if (proofImagePath.length > 300) {
            throw ValidationException("Path gambar bukti pembayaran maksimal 300 karakter.")
        }
        request.allocations.forEach { alloc ->
            if (!RupiahMoney.isValidAmount(alloc.amount)) {
                throw ValidationException("Nominal pembayaran harus antara Rp1 dan Rp9.000.000.000.000.")
            }
        }

        return writeGate.withBusinessWrite {
            db.withTransaction {
                val meta = db.appMetaDao().getMeta()
                    ?: throw ValidationException("Pengaturan properti belum dibuat.")
                val today = clock.today(ZoneId.of(meta.timezone))
                val paymentDao = db.paymentDao()
                val invoiceDao = db.invoiceDao()

                val existingPayments = paymentDao.getPaymentsByRequestIds(reqIds)
                if (existingPayments.isNotEmpty()) {
                    if (existingPayments.size != request.allocations.size) {
                        throw IdempotencyConflictException("Sebagian ID permintaan pembayaran sudah tercatat sebelumnya.")
                    }
                    val existingByReq = existingPayments.associateBy { it.requestId }
                    val receivedIso = request.receivedDate.toString()
                    val allMatch = request.allocations.all { alloc ->
                        val p = existingByReq[alloc.requestId] ?: return@all false
                        p.invoiceId == alloc.invoiceId &&
                            p.amount == alloc.amount &&
                            p.receivedDate == receivedIso &&
                            p.method == request.method.code &&
                            p.reference == reference &&
                            p.notes == notes &&
                            p.replacesPaymentId == alloc.replacesPaymentId
                    }
                    if (!allMatch) {
                        throw IdempotencyConflictException("ID permintaan pembayaran sudah dipakai untuk nominal atau tagihan berbeda.")
                    }
                    return@withTransaction RecordPaymentBatchResult(
                        batchId = existingPayments.first().batchId,
                        payments = request.allocations.mapNotNull { existingByReq[it.requestId] },
                        fromIdempotentReplay = true
                    )
                }

                if (request.receivedDate.isAfter(today)) {
                    throw ValidationException("Tanggal diterima tidak boleh di masa depan.")
                }

                val nowIso = clock.now().toString()
                val receivedIso = request.receivedDate.toString()
                val created = mutableListOf<PaymentEntity>()

                for (alloc in request.allocations) {
                    val invoice = invoiceDao.getInvoiceBalanceById(alloc.invoiceId)
                        ?: throw NotFoundException("Tagihan tidak ditemukan.")
                    if (invoice.lifecycle != "ISSUED") {
                        throw ConflictException("Tagihan ${invoice.roomCodeSnapshot} (${invoice.periodStart}) sudah dibatalkan dan tidak dapat dibayar.")
                    }

                    if (alloc.replacesPaymentId != null) {
                        val oldPayment = paymentDao.getPaymentById(alloc.replacesPaymentId)
                            ?: throw NotFoundException("Pembayaran lama yang akan dikoreksi tidak ditemukan.")
                        if (oldPayment.invoiceId != alloc.invoiceId) {
                            throw ValidationException("Pembayaran pengganti harus berada pada tagihan yang sama.")
                        }
                        val reversal = paymentDao.getReversalByPaymentId(oldPayment.id)
                            ?: throw ConflictException("Pembayaran lama harus dibatalkan terlebih dahulu sebelum diganti.")
                    }

                    if (alloc.amount > invoice.outstanding) {
                        throw ConflictException(
                            "Nominal melebihi sisa tagihan ${invoice.roomCodeSnapshot} (${RupiahMoney.formatRupiah(invoice.outstanding)})."
                        )
                    }

                    val paymentId = UUID.randomUUID().toString()
                    val payment = PaymentEntity(
                        id = paymentId,
                        requestId = alloc.requestId,
                        batchId = request.batchId,
                        invoiceId = alloc.invoiceId,
                        amount = alloc.amount,
                        receivedDate = receivedIso,
                        recordedAt = nowIso,
                        method = request.method.code,
                        reference = reference,
                        notes = notes,
                        receiptNo = "KB-$paymentId",
                        replacesPaymentId = alloc.replacesPaymentId,
                        proofImagePath = proofImagePath
                    )
                    paymentDao.insertPayment(payment)
                    created += payment
                }

                val totalBatchAmount = created.fold(0L) { acc, p -> RupiahMoney.safeAdd(acc, p.amount) }
                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = if (created.size > 1) "PAYMENT_BATCH_CREATED" else "PAYMENT_CREATED",
                        entityId = if (created.size > 1) request.batchId else created.first().id,
                        occurredAt = nowIso,
                        summary = "Pencatatan ${created.size} pembayaran sejumlah ${RupiahMoney.formatRupiah(totalBatchAmount)} (${request.method.label})"
                    )
                )

                RecordPaymentBatchResult(
                    batchId = request.batchId,
                    payments = created,
                    fromIdempotentReplay = false
                )
            }
        }
    }
}

class ReversePaymentUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(paymentId: String, rawReason: String): PaymentReversalEntity {
        val reason = rawReason.trim()
        if (reason.isEmpty() || reason.length > 500) {
            throw ValidationException("Alasan pembatalan pembayaran wajib diisi (maksimal 500 karakter).")
        }

        return writeGate.withBusinessWrite {
            db.withTransaction {
                val meta = db.appMetaDao().getMeta()
                    ?: throw ValidationException("Pengaturan properti belum dibuat.")
                val today = clock.today(ZoneId.of(meta.timezone))
                val paymentDao = db.paymentDao()
                val payment = paymentDao.getPaymentById(paymentId)
                    ?: throw NotFoundException("Pembayaran tidak ditemukan.")
                if (paymentDao.getReversalByPaymentId(paymentId) != null) {
                    throw ConflictException("Pembayaran ini sudah dibatalkan sebelumnya.")
                }

                val receivedDate = LocalDate.parse(payment.receivedDate)
                if (today.isBefore(receivedDate)) {
                    throw ValidationException("Tanggal pembatalan ($today) tidak boleh lebih awal dari tanggal diterima (${payment.receivedDate}).")
                }

                val nowIso = clock.now().toString()
                val reversal = PaymentReversalEntity(
                    id = UUID.randomUUID().toString(),
                    paymentId = payment.id,
                    reversalDate = today.toString(),
                    recordedAt = nowIso,
                    reason = reason
                )
                paymentDao.insertReversal(reversal)
                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "PAYMENT_REVERSED",
                        entityId = reversal.id,
                        occurredAt = nowIso,
                        summary = "Pembatalan ${payment.receiptNo} (${RupiahMoney.formatRupiah(payment.amount)}): $reason"
                    )
                )
                reversal
            }
        }
    }
}
