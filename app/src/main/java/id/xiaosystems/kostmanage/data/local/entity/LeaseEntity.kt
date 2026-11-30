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
    tableName = "leases",
    foreignKeys = [
        ForeignKey(
            entity = RoomEntity::class,
            parentColumns = ["id"],
            childColumns = ["room_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["primary_tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["request_id"], unique = true),
        Index(value = ["room_id", "start_date", "end_date"], name = "leases_room_interval"),
        Index(value = ["primary_tenant_id"], name = "leases_primary")
    ]
)
data class LeaseEntity(
    @PrimaryKey
    val id: String,
    @SerialName("request_id")
    @ColumnInfo(name = "request_id")
    val requestId: String,
    @SerialName("room_id")
    @ColumnInfo(name = "room_id")
    val roomId: String,
    @SerialName("primary_tenant_id")
    @ColumnInfo(name = "primary_tenant_id")
    val primaryTenantId: String,
    @SerialName("start_date")
    @ColumnInfo(name = "start_date")
    val startDate: String,
    @SerialName("end_date")
    @ColumnInfo(name = "end_date")
    val endDate: String? = null,
    @SerialName("anchor_day")
    @ColumnInfo(name = "anchor_day")
    val anchorDay: Int,
    @SerialName("monthly_rate")
    @ColumnInfo(name = "monthly_rate")
    val monthlyRate: Long,
    val status: String,
    val notes: String = "",
    @SerialName("planned_months")
    @ColumnInfo(name = "planned_months", defaultValue = "0")
    val plannedMonths: Int = 0,
    @SerialName("planned_end_date")
    @ColumnInfo(name = "planned_end_date")
    val plannedEndDate: String? = null,
    @SerialName("booking_dp_amount")
    @ColumnInfo(name = "booking_dp_amount", defaultValue = "0")
    val bookingDpAmount: Long = 0L,
    @SerialName("booking_date")
    @ColumnInfo(name = "booking_date")
    val bookingDate: String? = null,
    @SerialName("checkout_type")
    @ColumnInfo(name = "checkout_type")
    val checkoutType: String? = null,
    @SerialName("checkout_reason")
    @ColumnInfo(name = "checkout_reason", defaultValue = "")
    val checkoutReason: String = ""
)
