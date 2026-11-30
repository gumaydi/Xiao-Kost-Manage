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
    tableName = "payment_reversals",
    foreignKeys = [
        ForeignKey(
            entity = PaymentEntity::class,
            parentColumns = ["id"],
            childColumns = ["payment_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["payment_id"], unique = true),
        Index(value = ["reversal_date", "id"], name = "reversals_date")
    ]
)
data class PaymentReversalEntity(
    @PrimaryKey
    val id: String,
    @SerialName("payment_id")
    @ColumnInfo(name = "payment_id")
    val paymentId: String,
    @SerialName("reversal_date")
    @ColumnInfo(name = "reversal_date")
    val reversalDate: String,
    @SerialName("recorded_at")
    @ColumnInfo(name = "recorded_at")
    val recordedAt: String,
    val reason: String
)
