package id.xiaosystems.kostmanage.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoice_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PaymentEntity::class,
            parentColumns = ["id"],
            childColumns = ["replaces_payment_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["request_id"], unique = true),
        Index(value = ["receipt_no"], unique = true),
        Index(value = ["invoice_id"], name = "payments_invoice"),
        Index(value = ["received_date", "id"], name = "payments_received"),
        Index(value = ["batch_id"], name = "payments_batch"),
        Index(value = ["replaces_payment_id"], name = "payments_replaces")
    ]
)
data class PaymentEntity(
    @PrimaryKey
    val id: String,
    @SerialName("request_id")
    @ColumnInfo(name = "request_id")
    val requestId: String,
    @SerialName("batch_id")
    @ColumnInfo(name = "batch_id")
    val batchId: String,
    @SerialName("invoice_id")
    @ColumnInfo(name = "invoice_id")
    val invoiceId: String,
    val amount: Long,
    @SerialName("received_date")
    @ColumnInfo(name = "received_date")
    val receivedDate: String,
    @SerialName("recorded_at")
    @ColumnInfo(name = "recorded_at")
    val recordedAt: String,
    val method: String,
    val reference: String = "",
    val notes: String = "",
    @SerialName("receipt_no")
    @ColumnInfo(name = "receipt_no")
    val receiptNo: String,
    @SerialName("replaces_payment_id")
    @ColumnInfo(name = "replaces_payment_id")
    val replacesPaymentId: String? = null,
    @SerialName("proof_image_path")
    @ColumnInfo(name = "proof_image_path", defaultValue = "")
    val proofImagePath: String = ""
)
