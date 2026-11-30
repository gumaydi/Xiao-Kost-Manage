package id.xiaosystems.kostmanage.data.backup

import id.xiaosystems.kostmanage.data.local.entity.AppMetaEntity
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.data.local.entity.CashOutflowEntity
import id.xiaosystems.kostmanage.data.local.entity.InvoiceEntity
import id.xiaosystems.kostmanage.data.local.entity.LeaseEntity
import id.xiaosystems.kostmanage.data.local.entity.LeaseMemberEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentReversalEntity
import id.xiaosystems.kostmanage.data.local.entity.RoomEntity
import id.xiaosystems.kostmanage.data.local.entity.TenantEntity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BackupCounts(
    @SerialName("app_meta") val appMeta: Int,
    val rooms: Int,
    val tenants: Int,
    val leases: Int,
    @SerialName("lease_members") val leaseMembers: Int,
    val invoices: Int,
    val payments: Int,
    @SerialName("payment_reversals") val paymentReversals: Int,
    @SerialName("cash_outflows") val cashOutflows: Int = 0,
    @SerialName("audit_events") val auditEvents: Int
)

@Serializable
data class BackupManifest(
    val format: String,
    @SerialName("format_version") val formatVersion: Int,
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("exported_at") val exportedAt: String,
    @SerialName("app_version") val appVersion: String,
    @SerialName("database_id") val databaseId: String,
    @SerialName("data_file") val dataFile: String,
    val sha256: String,
    val counts: BackupCounts
)

@Serializable
data class BackupTables(
    @SerialName("app_meta") val appMeta: List<AppMetaEntity>,
    val rooms: List<RoomEntity>,
    val tenants: List<TenantEntity>,
    val leases: List<LeaseEntity>,
    @SerialName("lease_members") val leaseMembers: List<LeaseMemberEntity>,
    val invoices: List<InvoiceEntity>,
    val payments: List<PaymentEntity>,
    @SerialName("payment_reversals") val paymentReversals: List<PaymentReversalEntity>,
    @SerialName("cash_outflows") val cashOutflows: List<CashOutflowEntity> = emptyList(),
    @SerialName("audit_events") val auditEvents: List<AuditEventEntity>
)

@Serializable
data class BackupData(
    @SerialName("schema_version") val schemaVersion: Int,
    val tables: BackupTables
)
