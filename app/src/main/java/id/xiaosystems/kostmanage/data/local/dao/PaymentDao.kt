package id.xiaosystems.kostmanage.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentReversalEntity
import kotlinx.coroutines.flow.Flow

data class PaymentHistoryRow(
    val id: String,
    @ColumnInfo(name = "request_id") val requestId: String,
    @ColumnInfo(name = "batch_id") val batchId: String,
    @ColumnInfo(name = "invoice_id") val invoiceId: String,
    @ColumnInfo(name = "lease_id") val leaseId: String,
    val amount: Long,
    @ColumnInfo(name = "received_date") val receivedDate: String,
    @ColumnInfo(name = "recorded_at") val recordedAt: String,
    val method: String,
    val reference: String,
    val notes: String,
    @ColumnInfo(name = "receipt_no") val receiptNo: String,
    @ColumnInfo(name = "replaces_payment_id") val replacesPaymentId: String?,
    @ColumnInfo(name = "proof_image_path") val proofImagePath: String,
    @ColumnInfo(name = "room_code_snapshot") val roomCodeSnapshot: String,
    @ColumnInfo(name = "tenant_name_snapshot") val tenantNameSnapshot: String,
    @ColumnInfo(name = "period_start") val periodStart: String,
    @ColumnInfo(name = "period_end") val periodEnd: String,
    @ColumnInfo(name = "total_amount") val invoiceTotalAmount: Long,
    @ColumnInfo(name = "period_months") val periodMonths: Int,
    @ColumnInfo(name = "base_amount") val baseAmount: Long,
    @ColumnInfo(name = "discount_amount") val discountAmount: Long,
    @ColumnInfo(name = "discount_note") val discountNote: String,
    @ColumnInfo(name = "reversal_id") val reversalId: String?,
    @ColumnInfo(name = "reversal_date") val reversalDate: String?,
    @ColumnInfo(name = "reversal_reason") val reversalReason: String?
)

data class ReversalHistoryRow(
    val id: String,
    @ColumnInfo(name = "payment_id") val paymentId: String,
    @ColumnInfo(name = "reversal_date") val reversalDate: String,
    @ColumnInfo(name = "recorded_at") val recordedAt: String,
    val reason: String,
    val amount: Long,
    val method: String,
    @ColumnInfo(name = "receipt_no") val receiptNo: String,
    @ColumnInfo(name = "invoice_id") val invoiceId: String,
    @ColumnInfo(name = "room_code_snapshot") val roomCodeSnapshot: String,
    @ColumnInfo(name = "tenant_name_snapshot") val tenantNameSnapshot: String,
    @ColumnInfo(name = "period_start") val periodStart: String,
    @ColumnInfo(name = "period_end") val periodEnd: String
)

data class ReceiptEventRow(
    @ColumnInfo(name = "event_id") val eventId: String,
    @ColumnInfo(name = "event_type") val eventType: String,
    @ColumnInfo(name = "event_date") val eventDate: String,
    @ColumnInfo(name = "receipt_no") val receiptNo: String,
    @ColumnInfo(name = "room_code") val roomCode: String,
    @ColumnInfo(name = "tenant_name") val tenantName: String,
    val method: String,
    @ColumnInfo(name = "signed_amount") val signedAmount: Long
)

@Dao
interface PaymentDao {
    @Query(
        """
        SELECT p.*,
               i.lease_id,
               i.room_code_snapshot,
               i.tenant_name_snapshot,
               i.period_start,
               i.period_end,
               i.total_amount,
               i.period_months,
               i.base_amount,
               i.discount_amount,
               i.discount_note,
               r.id AS reversal_id,
               r.reversal_date,
               r.reason AS reversal_reason
        FROM payments p
        INNER JOIN invoices i ON i.id = p.invoice_id
        LEFT JOIN payment_reversals r ON r.payment_id = p.id
        WHERE p.invoice_id = :invoiceId
        ORDER BY p.received_date DESC, p.recorded_at DESC, p.id DESC
        """
    )
    fun observePaymentsForInvoice(invoiceId: String): Flow<List<PaymentHistoryRow>>

    @Query(
        """
        SELECT p.*,
               i.lease_id,
               i.room_code_snapshot,
               i.tenant_name_snapshot,
               i.period_start,
               i.period_end,
               i.total_amount,
               i.period_months,
               i.base_amount,
               i.discount_amount,
               i.discount_note,
               r.id AS reversal_id,
               r.reversal_date,
               r.reason AS reversal_reason
        FROM payments p
        INNER JOIN invoices i ON i.id = p.invoice_id
        LEFT JOIN payment_reversals r ON r.payment_id = p.id
        WHERE p.id = :paymentId
        LIMIT 1
        """
    )
    fun observePaymentDetailById(paymentId: String): Flow<PaymentHistoryRow?>

    @Query(
        """
        SELECT p.*,
               i.lease_id,
               i.room_code_snapshot,
               i.tenant_name_snapshot,
               i.period_start,
               i.period_end,
               i.total_amount,
               i.period_months,
               i.base_amount,
               i.discount_amount,
               i.discount_note,
               r.id AS reversal_id,
               r.reversal_date,
               r.reason AS reversal_reason
        FROM payments p
        INNER JOIN invoices i ON i.id = p.invoice_id
        LEFT JOIN payment_reversals r ON r.payment_id = p.id
        ORDER BY p.received_date DESC, p.recorded_at DESC, p.id DESC
        """
    )
    fun observeAllPaymentHistory(): Flow<List<PaymentHistoryRow>>

    @Query(
        """
        SELECT r.id,
               r.payment_id,
               r.reversal_date,
               r.recorded_at,
               r.reason,
               p.amount,
               p.method,
               p.receipt_no,
               p.invoice_id,
               i.room_code_snapshot,
               i.tenant_name_snapshot,
               i.period_start,
               i.period_end
        FROM payment_reversals r
        INNER JOIN payments p ON p.id = r.payment_id
        INNER JOIN invoices i ON i.id = p.invoice_id
        ORDER BY r.reversal_date DESC, r.recorded_at DESC, r.id DESC
        """
    )
    fun observeAllReversalHistory(): Flow<List<ReversalHistoryRow>>

    @Query(
        """
        SELECT v.event_id,
               v.event_type,
               v.event_date,
               p.receipt_no,
               i.room_code_snapshot AS room_code,
               i.tenant_name_snapshot AS tenant_name,
               v.method,
               v.signed_amount
        FROM v_receipt_events v
        INNER JOIN invoices i ON i.id = v.invoice_id
        LEFT JOIN payments p ON p.id = CASE
            WHEN v.event_type = 'PAYMENT' THEN v.event_id
            ELSE (SELECT payment_id FROM payment_reversals WHERE id = v.event_id)
        END
        WHERE v.event_date BETWEEN :startDate AND :endDate
        ORDER BY v.event_date ASC, v.event_id ASC
        """
    )
    fun observeReceiptEventsInRange(startDate: String, endDate: String): Flow<List<ReceiptEventRow>>

    @Query(
        """
        SELECT v.event_id,
               v.event_type,
               v.event_date,
               p.receipt_no,
               i.room_code_snapshot AS room_code,
               i.tenant_name_snapshot AS tenant_name,
               v.method,
               v.signed_amount
        FROM v_receipt_events v
        INNER JOIN invoices i ON i.id = v.invoice_id
        LEFT JOIN payments p ON p.id = CASE
            WHEN v.event_type = 'PAYMENT' THEN v.event_id
            ELSE (SELECT payment_id FROM payment_reversals WHERE id = v.event_id)
        END
        WHERE v.event_date BETWEEN :startDate AND :endDate
        ORDER BY v.event_date ASC, v.event_id ASC
        """
    )
    suspend fun getReceiptEventsInRange(startDate: String, endDate: String): List<ReceiptEventRow>

    @Query(
        """
        SELECT COALESCE(SUM(p.amount), 0)
        FROM payments p
        LEFT JOIN payment_reversals r ON r.payment_id = p.id
        WHERE r.id IS NULL
        """
    )
    fun observeTotalNetReceipts(): Flow<Long>

    @Query(
        """
        SELECT COALESCE(SUM(p.amount), 0)
        FROM payments p
        LEFT JOIN payment_reversals r ON r.payment_id = p.id
        WHERE r.id IS NULL
        """
    )
    suspend fun getTotalNetReceipts(): Long

    @Query("SELECT * FROM payments WHERE request_id IN (:requestIds)")
    suspend fun getPaymentsByRequestIds(requestIds: List<String>): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE id = :paymentId LIMIT 1")
    suspend fun getPaymentById(paymentId: String): PaymentEntity?

    @Query("SELECT * FROM payment_reversals WHERE payment_id = :paymentId LIMIT 1")
    suspend fun getReversalByPaymentId(paymentId: String): PaymentReversalEntity?

    @Query("SELECT * FROM payments WHERE batch_id = :batchId ORDER BY received_date ASC, id ASC")
    suspend fun getPaymentsByBatchId(batchId: String): List<PaymentEntity>

    @Query(
        """
        SELECT (SELECT COUNT(*) FROM rooms) +
               (SELECT COUNT(*) FROM tenants) +
               (SELECT COUNT(*) FROM leases) +
               (SELECT COUNT(*) FROM invoices) +
               (SELECT COUNT(*) FROM payments)
        """
    )
    suspend fun countBusinessRecords(): Int

    @Query("SELECT * FROM payments ORDER BY received_date ASC, id ASC")
    suspend fun getAllPaymentsSnapshot(): List<PaymentEntity>

    @Query("SELECT * FROM payment_reversals ORDER BY reversal_date ASC, id ASC")
    suspend fun getAllReversalsSnapshot(): List<PaymentReversalEntity>

    @Insert
    suspend fun insertPayment(payment: PaymentEntity)

    @Insert
    suspend fun insertPayments(payments: List<PaymentEntity>)

    @Insert
    suspend fun insertReversal(reversal: PaymentReversalEntity)

    @Insert
    suspend fun insertReversals(reversals: List<PaymentReversalEntity>)

    @Query("DELETE FROM payment_reversals")
    suspend fun deleteAllReversals()

    @Query("DELETE FROM payments WHERE id NOT IN (SELECT replaces_payment_id FROM payments WHERE replaces_payment_id IS NOT NULL)")
    suspend fun deleteLeafPaymentsBatch(): Int

    @Query("DELETE FROM payments")
    suspend fun deleteAllPayments()
}

@Dao
interface AuditDao {
    @Query("SELECT * FROM audit_events ORDER BY occurred_at DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<AuditEventEntity>>

    @Query("SELECT * FROM audit_events ORDER BY occurred_at ASC, id ASC")
    suspend fun getAllSnapshot(): List<AuditEventEntity>

    @Insert
    suspend fun insert(event: AuditEventEntity)

    @Insert
    suspend fun insertAll(events: List<AuditEventEntity>)

    @Query("DELETE FROM audit_events")
    suspend fun deleteAll()
}
