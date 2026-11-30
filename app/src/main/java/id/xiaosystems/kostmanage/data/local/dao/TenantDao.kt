package id.xiaosystems.kostmanage.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import id.xiaosystems.kostmanage.data.local.entity.TenantEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TenantDao {
    @Query("SELECT * FROM tenants ORDER BY archived ASC, name ASC, id ASC")
    fun observeAllTenants(): Flow<List<TenantEntity>>

    @Query("SELECT * FROM tenants WHERE id = :tenantId LIMIT 1")
    fun observeTenantById(tenantId: String): Flow<TenantEntity?>

    @Query("SELECT * FROM tenants WHERE id = :tenantId LIMIT 1")
    suspend fun getById(tenantId: String): TenantEntity?

    @Query("SELECT * FROM tenants ORDER BY name ASC, id ASC")
    suspend fun getAllSnapshot(): List<TenantEntity>

    @Insert
    suspend fun insert(tenant: TenantEntity)

    @Insert
    suspend fun insertAll(tenants: List<TenantEntity>)

    @Update
    suspend fun update(tenant: TenantEntity)

    @Query("DELETE FROM tenants")
    suspend fun deleteAll()
}
