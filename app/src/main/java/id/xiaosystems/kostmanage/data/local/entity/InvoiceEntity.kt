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
    tableName = "invoices",
    foreignKeys = [
        ForeignKey(
            entity = LeaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["lease_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["lease_id", "period_start"], unique = true),
        Index(value = ["lifecycle", "due_date"], name = "invoices_due")
    ]
)
data class InvoiceEntity(
    @PrimaryKey
    val id: String,
    @SerialName("lease_id")
    @ColumnInfo(name = "lease_id")
    val leaseId: String,
    @SerialName("period_start")
    @ColumnInfo(name = "period_start")
    val periodStart: String,
    @SerialName("period_end")
    @ColumnInfo(name = "period_end")
    val periodEnd: String,
    @SerialName("due_date")
    @ColumnInfo(name = "due_date")
    val dueDate: String,
    @SerialName("total_amount")
    @ColumnInfo(name = "total_amount")
    val totalAmount: Long,
    val lifecycle: String,
    @SerialName("cancel_reason")
    @ColumnInfo(name = "cancel_reason")
    val cancelReason: String = "",
    @SerialName("room_code_snapshot")
    @ColumnInfo(name = "room_code_snapshot")
    val roomCodeSnapshot: String,
    @SerialName("tenant_name_snapshot")
    @ColumnInfo(name = "tenant_name_snapshot")
    val tenantNameSnapshot: String,
    @SerialName("period_months")
    @ColumnInfo(name = "period_months", defaultValue = "1")
    val periodMonths: Int = 1,
    @SerialName("base_amount")
    @ColumnInfo(name = "base_amount", defaultValue = "0")
    val baseAmount: Long = 0L,
    @SerialName("discount_amount")
    @ColumnInfo(name = "discount_amount", defaultValue = "0")
    val discountAmount: Long = 0L,
    @SerialName("discount_note")
    @ColumnInfo(name = "discount_note", defaultValue = "")
    val discountNote: String = ""
)
