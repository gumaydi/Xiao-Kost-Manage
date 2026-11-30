package id.xiaosystems.kostmanage.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import id.xiaosystems.kostmanage.data.local.entity.RoomEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoomDao {
    @Query("SELECT * FROM rooms ORDER BY archived ASC, code ASC")
    fun observeAllRooms(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE id = :roomId LIMIT 1")
    fun observeRoomById(roomId: String): Flow<RoomEntity?>

    @Query("SELECT * FROM rooms WHERE id = :roomId LIMIT 1")
    suspend fun getById(roomId: String): RoomEntity?

    @Query("SELECT * FROM rooms WHERE code = :normalizedCode LIMIT 1")
    suspend fun getByCode(normalizedCode: String): RoomEntity?

    @Query("SELECT * FROM rooms ORDER BY code ASC")
    suspend fun getAllSnapshot(): List<RoomEntity>

    @Insert
    suspend fun insert(room: RoomEntity)

    @Insert
    suspend fun insertAll(rooms: List<RoomEntity>)

    @Update
    suspend fun update(room: RoomEntity)

    @Query("DELETE FROM rooms")
    suspend fun deleteAll()
}
