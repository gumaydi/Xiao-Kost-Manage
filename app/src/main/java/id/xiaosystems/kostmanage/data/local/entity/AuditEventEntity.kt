package id.xiaosystems.kostmanage.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "audit_events",
    indices = [
        Index(value = ["occurred_at", "id"], name = "audit_time")
    ]
)
data class AuditEventEntity(
    @PrimaryKey
    val id: String,
    @SerialName("event_type")
    @ColumnInfo(name = "event_type")
    val eventType: String,
    @SerialName("entity_id")
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    @SerialName("occurred_at")
    @ColumnInfo(name = "occurred_at")
    val occurredAt: String,
    val summary: String
)
