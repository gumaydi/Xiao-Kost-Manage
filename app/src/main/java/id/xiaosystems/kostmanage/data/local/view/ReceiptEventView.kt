package id.xiaosystems.kostmanage.data.local.view

import androidx.room.ColumnInfo
import androidx.room.DatabaseView

@DatabaseView(
    viewName = "v_receipt_events",
    value = """
        SELECT p.id AS event_id,
               p.invoice_id,
               p.received_date AS event_date,
               p.amount AS signed_amount,
               'PAYMENT' AS event_type,
               p.method
        FROM payments p
        UNION ALL
        SELECT r.id AS event_id,
               p.invoice_id,
               r.reversal_date AS event_date,
               -p.amount AS signed_amount,
               'REVERSAL' AS event_type,
               p.method
        FROM payment_reversals r
        JOIN payments p ON p.id = r.payment_id
    """
)
data class ReceiptEventView(
    @ColumnInfo(name = "event_id")
    val eventId: String,
    @ColumnInfo(name = "invoice_id")
    val invoiceId: String,
    @ColumnInfo(name = "event_date")
    val eventDate: String,
    @ColumnInfo(name = "signed_amount")
    val signedAmount: Long,
    @ColumnInfo(name = "event_type")
    val eventType: String,
    val method: String
)
