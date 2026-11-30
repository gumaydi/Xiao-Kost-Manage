package id.xiaosystems.kostmanage.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "rooms",
    indices = [Index(value = ["code"], unique = true)]
)
data class RoomEntity(
    @PrimaryKey
    val id: String,
    val code: String,
    val name: String = "",
    val floor: String = "",
    val capacity: Int,
    @SerialName("default_rate")
    @ColumnInfo(name = "default_rate")
    val defaultRate: Long,
    val condition: String,
    val archived: Int = 0,
    val notes: String = "",
    @ColumnInfo(name = "facilities", defaultValue = "")
    val facilities: String = "",
    @SerialName("gender_policy")
    @ColumnInfo(name = "gender_policy", defaultValue = "MIXED")
    val genderPolicy: String = "MIXED"
)
