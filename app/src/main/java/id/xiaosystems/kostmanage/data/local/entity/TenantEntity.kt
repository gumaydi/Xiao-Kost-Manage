package id.xiaosystems.kostmanage.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "tenants")
data class TenantEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val phone: String = "",
    val address: String = "",
    @SerialName("emergency_name")
    @ColumnInfo(name = "emergency_name")
    val emergencyName: String = "",
    @SerialName("emergency_phone")
    @ColumnInfo(name = "emergency_phone")
    val emergencyPhone: String = "",
    val notes: String = "",
    val archived: Int = 0,
    @SerialName("photo_path")
    @ColumnInfo(name = "photo_path", defaultValue = "")
    val photoPath: String = ""
)
