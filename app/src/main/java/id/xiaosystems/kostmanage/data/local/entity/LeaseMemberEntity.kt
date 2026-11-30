package id.xiaosystems.kostmanage.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "lease_members",
    primaryKeys = ["lease_id", "tenant_id"],
    foreignKeys = [
        ForeignKey(
            entity = LeaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["lease_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id"], name = "members_tenant")
    ]
)
data class LeaseMemberEntity(
    @SerialName("lease_id")
    @ColumnInfo(name = "lease_id")
    val leaseId: String,
    @SerialName("tenant_id")
    @ColumnInfo(name = "tenant_id")
    val tenantId: String
)
