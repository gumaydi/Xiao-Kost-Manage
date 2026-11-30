package id.xiaosystems.kostmanage.data.local.view

import androidx.room.ColumnInfo
import androidx.room.DatabaseView

@DatabaseView(
    viewName = "v_invoice_balances",
    value = """
        SELECT i.id,
               i.lease_id,
               i.period_start,
               i.period_end,
               i.due_date,
               i.total_amount,
               i.lifecycle,
               i.cancel_reason,
               i.room_code_snapshot,
               i.tenant_name_snapshot,
               i.period_months,
               i.base_amount,
               i.discount_amount,
               i.discount_note,
               COALESCE(p.paid_amount, 0) AS paid_amount,
               i.total_amount - COALESCE(p.paid_amount, 0) AS outstanding
        FROM invoices i
        LEFT JOIN (
            SELECT p.invoice_id, SUM(p.amount) AS paid_amount
            FROM payments p
            LEFT JOIN payment_reversals r ON r.payment_id = p.id
            WHERE r.id IS NULL
            GROUP BY p.invoice_id
        ) p ON p.invoice_id = i.id
    """
)
data class InvoiceBalanceView(
    val id: String,
    @ColumnInfo(name = "lease_id")
    val leaseId: String,
    @ColumnInfo(name = "period_start")
    val periodStart: String,
    @ColumnInfo(name = "period_end")
    val periodEnd: String,
    @ColumnInfo(name = "due_date")
    val dueDate: String,
    @ColumnInfo(name = "total_amount")
    val totalAmount: Long,
    val lifecycle: String,
    @ColumnInfo(name = "cancel_reason")
    val cancelReason: String,
    @ColumnInfo(name = "room_code_snapshot")
    val roomCodeSnapshot: String,
    @ColumnInfo(name = "tenant_name_snapshot")
    val tenantNameSnapshot: String,
    @ColumnInfo(name = "period_months")
    val periodMonths: Int,
    @ColumnInfo(name = "base_amount")
    val baseAmount: Long,
    @ColumnInfo(name = "discount_amount")
    val discountAmount: Long,
    @ColumnInfo(name = "discount_note")
    val discountNote: String,
    @ColumnInfo(name = "paid_amount")
    val paidAmount: Long,
    val outstanding: Long
)
