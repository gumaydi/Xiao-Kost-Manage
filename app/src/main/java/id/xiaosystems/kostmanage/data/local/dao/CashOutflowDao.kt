package id.xiaosystems.kostmanage.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import id.xiaosystems.kostmanage.data.local.entity.CashOutflowEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CashOutflowDao {
    @Query("SELECT * FROM cash_outflows ORDER BY outflow_date DESC, recorded_at DESC, id DESC")
    fun observeAll(): Flow<List<CashOutflowEntity>>

    @Query("SELECT * FROM cash_outflows WHERE outflow_date BETWEEN :startDate AND :endDate ORDER BY outflow_date ASC, recorded_at ASC, id ASC")
    fun observeInRange(startDate: String, endDate: String): Flow<List<CashOutflowEntity>>

    @Query("SELECT * FROM cash_outflows WHERE outflow_date BETWEEN :startDate AND :endDate ORDER BY outflow_date ASC, recorded_at ASC, id ASC")
    suspend fun getInRange(startDate: String, endDate: String): List<CashOutflowEntity>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM cash_outflows")
    fun observeTotalOutflows(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM cash_outflows")
    suspend fun getTotalOutflows(): Long

    @Query("SELECT * FROM cash_outflows WHERE request_id = :requestId LIMIT 1")
    suspend fun getByRequestId(requestId: String): CashOutflowEntity?

    @Query("SELECT * FROM cash_outflows ORDER BY outflow_date ASC, recorded_at ASC, id ASC")
    suspend fun getAllSnapshot(): List<CashOutflowEntity>

    @Insert
    suspend fun insert(outflow: CashOutflowEntity)

    @Insert
    suspend fun insertAll(outflows: List<CashOutflowEntity>)

    @Query("DELETE FROM cash_outflows")
    suspend fun deleteAll()
}
