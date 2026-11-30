package id.xiaosystems.kostmanage.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import id.xiaosystems.kostmanage.data.local.entity.InvoiceEntity
import id.xiaosystems.kostmanage.data.local.view.InvoiceBalanceView
import kotlinx.coroutines.flow.Flow

@Dao
interface InvoiceDao {
    @Query("SELECT * FROM v_invoice_balances ORDER BY due_date ASC, room_code_snapshot ASC, id ASC")
    fun observeAllInvoiceBalances(): Flow<List<InvoiceBalanceView>>

    @Query("SELECT * FROM v_invoice_balances WHERE id = :invoiceId LIMIT 1")
    fun observeInvoiceBalanceById(invoiceId: String): Flow<InvoiceBalanceView?>

    @Query("SELECT * FROM v_invoice_balances WHERE lease_id = :leaseId ORDER BY period_start ASC, id ASC")
    fun observeInvoiceBalancesForLease(leaseId: String): Flow<List<InvoiceBalanceView>>

    @Query(
        """
        SELECT vb.* FROM v_invoice_balances vb
        INNER JOIN lease_members lm ON lm.lease_id = vb.lease_id
        WHERE lm.tenant_id = :tenantId
        ORDER BY vb.due_date DESC, vb.id ASC
        """
    )
    fun observeInvoiceBalancesForTenant(tenantId: String): Flow<List<InvoiceBalanceView>>

    @Query("SELECT * FROM v_invoice_balances WHERE id = :invoiceId LIMIT 1")
    suspend fun getInvoiceBalanceById(invoiceId: String): InvoiceBalanceView?

    @Query("SELECT * FROM invoices WHERE lease_id = :leaseId AND period_start = :periodStart LIMIT 1")
    suspend fun getByLeaseAndPeriodStart(leaseId: String, periodStart: String): InvoiceEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM invoices WHERE lease_id = :leaseId AND period_start <= :dateIso AND period_end > :dateIso)")
    suspend fun hasCoveringInvoice(leaseId: String, dateIso: String): Int

    @Query("SELECT EXISTS(SELECT 1 FROM invoices WHERE lease_id = :leaseId AND period_start < :endIso AND period_end > :startIso)")
    suspend fun hasOverlappingInvoice(leaseId: String, startIso: String, endIso: String): Int

    @Query("SELECT MAX(period_end) FROM invoices WHERE lease_id = :leaseId")
    suspend fun getLatestPeriodEnd(leaseId: String): String?

    @Query("SELECT * FROM v_invoice_balances WHERE lease_id = :leaseId ORDER BY period_start ASC, id ASC")
    suspend fun getInvoiceBalancesForLease(leaseId: String): List<InvoiceBalanceView>

    @Query(
        """
        SELECT * FROM v_invoice_balances
        WHERE lease_id = :leaseId AND lifecycle = 'ISSUED' AND period_start >= :fromPeriodStart
        ORDER BY period_start ASC, id ASC
        """
    )
    suspend fun getIssuedInvoicesFromDate(leaseId: String, fromPeriodStart: String): List<InvoiceBalanceView>

    @Query("SELECT * FROM invoices ORDER BY period_start ASC, id ASC")
    suspend fun getAllSnapshot(): List<InvoiceEntity>

    @Insert
    suspend fun insert(invoice: InvoiceEntity)

    @Insert
    suspend fun insertAll(invoices: List<InvoiceEntity>)

    @Query("UPDATE invoices SET lifecycle = 'CANCELLED', cancel_reason = :reason WHERE id = :invoiceId")
    suspend fun cancelInvoice(invoiceId: String, reason: String)

    @Query("DELETE FROM invoices")
    suspend fun deleteAll()
}
