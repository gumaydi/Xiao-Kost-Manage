package id.xiaosystems.kostmanage.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "app_meta",
    indices = [Index(value = ["database_id"], unique = true)]
)
data class AppMetaEntity(
    @PrimaryKey
    val id: Int = 1,
    @SerialName("database_id")
    @ColumnInfo(name = "database_id")
    val databaseId: String,
    @SerialName("property_name")
    @ColumnInfo(name = "property_name")
    val propertyName: String,
    val timezone: String,
    @SerialName("logical_schema_version")
    @ColumnInfo(name = "logical_schema_version")
    val logicalSchemaVersion: Int = 1,
    @SerialName("owner_name")
    @ColumnInfo(name = "owner_name", defaultValue = "")
    val ownerName: String = "",
    @ColumnInfo(defaultValue = "")
    val phone: String = "",
    @ColumnInfo(defaultValue = "")
    val address: String = "",
    @SerialName("bank_name")
    @ColumnInfo(name = "bank_name", defaultValue = "")
    val bankName: String = "",
    @SerialName("bank_account_number")
    @ColumnInfo(name = "bank_account_number", defaultValue = "")
    val bankAccountNumber: String = "",
    @SerialName("bank_account_holder")
    @ColumnInfo(name = "bank_account_holder", defaultValue = "")
    val bankAccountHolder: String = "",
    @SerialName("invoice_footer_note")
    @ColumnInfo(name = "invoice_footer_note", defaultValue = "")
    val invoiceFooterNote: String = ""
)
