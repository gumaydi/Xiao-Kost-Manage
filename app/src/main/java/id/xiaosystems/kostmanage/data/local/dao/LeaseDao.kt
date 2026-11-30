package id.xiaosystems.kostmanage.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import id.xiaosystems.kostmanage.data.local.entity.LeaseEntity
import id.xiaosystems.kostmanage.data.local.entity.LeaseMemberEntity
import id.xiaosystems.kostmanage.data.local.entity.TenantEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LeaseDao {
    @Query("SELECT * FROM leases WHERE status = 'ACTIVE' ORDER BY start_date DESC, id ASC")
    fun observeActiveLeases(): Flow<List<LeaseEntity>>

    @Query("SELECT * FROM leases WHERE status IN ('ACTIVE', 'BOOKED') ORDER BY start_date DESC, id ASC")
    fun observeActiveOrBookedLeases(): Flow<List<LeaseEntity>>

    @Query("SELECT * FROM leases ORDER BY start_date DESC, id ASC")
    fun observeAllLeases(): Flow<List<LeaseEntity>>

    @Query("SELECT * FROM leases WHERE room_id = :roomId ORDER BY start_date DESC, id ASC")
    fun observeLeasesForRoom(roomId: String): Flow<List<LeaseEntity>>

    @Query("SELECT * FROM leases WHERE id = :leaseId LIMIT 1")
    fun observeLeaseById(leaseId: String): Flow<LeaseEntity?>

    @Query("SELECT * FROM lease_members")
    fun observeAllMembers(): Flow<List<LeaseMemberEntity>>

    @Query(
        """
        SELECT t.* FROM tenants t
        INNER JOIN lease_members lm ON lm.tenant_id = t.id
        WHERE lm.lease_id = :leaseId
        ORDER BY CASE WHEN t.id = (SELECT primary_tenant_id FROM leases WHERE id = :leaseId) THEN 0 ELSE 1 END, t.name ASC
        """
    )
    fun observeMembersForLease(leaseId: String): Flow<List<TenantEntity>>

    @Query(
        """
        SELECT l.* FROM leases l
        INNER JOIN lease_members lm ON lm.lease_id = l.id
        WHERE lm.tenant_id = :tenantId
        ORDER BY l.start_date DESC, l.id ASC
        """
    )
    fun observeLeasesForTenant(tenantId: String): Flow<List<LeaseEntity>>

    @Query("SELECT * FROM leases WHERE id = :leaseId LIMIT 1")
    suspend fun getById(leaseId: String): LeaseEntity?

    @Query("SELECT * FROM leases WHERE request_id = :requestId LIMIT 1")
    suspend fun getByRequestId(requestId: String): LeaseEntity?

    @Query("SELECT * FROM leases WHERE room_id = :roomId AND status = 'ACTIVE' LIMIT 1")
    suspend fun getActiveLeaseForRoom(roomId: String): LeaseEntity?

    @Query("SELECT * FROM leases WHERE room_id = :roomId AND status IN ('ACTIVE', 'BOOKED') LIMIT 1")
    suspend fun getActiveOrBookedLeaseForRoom(roomId: String): LeaseEntity?

    @Query("SELECT * FROM leases WHERE room_id = :roomId ORDER BY start_date ASC, id ASC")
    suspend fun getLeasesForRoom(roomId: String): List<LeaseEntity>

    @Query("SELECT * FROM leases WHERE status = 'ACTIVE' ORDER BY start_date ASC, id ASC")
    suspend fun getActiveLeases(): List<LeaseEntity>

    @Query("SELECT * FROM leases ORDER BY start_date ASC, id ASC")
    suspend fun getAllSnapshot(): List<LeaseEntity>

    @Query("SELECT tenant_id FROM lease_members WHERE lease_id = :leaseId ORDER BY tenant_id ASC")
    suspend fun getMemberIdsForLease(leaseId: String): List<String>

    @Query(
        """
        SELECT l.id FROM leases l
        INNER JOIN lease_members lm ON lm.lease_id = l.id
        WHERE lm.tenant_id = :tenantId AND l.status IN ('ACTIVE', 'BOOKED')
        LIMIT 1
        """
    )
    suspend fun getActiveLeaseIdForTenant(tenantId: String): String?

    @Query("SELECT * FROM lease_members ORDER BY lease_id ASC, tenant_id ASC")
    suspend fun getAllMembersSnapshot(): List<LeaseMemberEntity>

    @Insert
    suspend fun insertLease(lease: LeaseEntity)

    @Insert
    suspend fun insertLeases(leases: List<LeaseEntity>)

    @Update
    suspend fun updateLease(lease: LeaseEntity)

    @Insert
    suspend fun insertMembers(members: List<LeaseMemberEntity>)

    @Query("DELETE FROM lease_members")
    suspend fun deleteAllMembers()

    @Query("DELETE FROM leases")
    suspend fun deleteAllLeases()
}
