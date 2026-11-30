package id.xiaosystems.kostmanage.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "cash_outflows",
    indices = [
        Index(value = ["request_id"], unique = true),
        Index(value = ["outflow_date", "id"], name = "cash_outflows_date")
    ]
)
data class CashOutflowEntity(
    @PrimaryKey
    val id: String,
    @SerialName("request_id")
    @ColumnInfo(name = "request_id")
    val requestId: String,
    @SerialName("outflow_date")
    @ColumnInfo(name = "outflow_date")
    val outflowDate: String,
    @SerialName("recorded_at")
    @ColumnInfo(name = "recorded_at")
    val recordedAt: String,
    val amount: Long,
    val category: String = "OWNER_REMITTANCE",
    val recipient: String = "",
    val method: String = "BANK_TRANSFER",
    val reference: String = "",
    val notes: String = "",
    @SerialName("proof_image_path")
    @ColumnInfo(name = "proof_image_path", defaultValue = "")
    val proofImagePath: String = ""
)
