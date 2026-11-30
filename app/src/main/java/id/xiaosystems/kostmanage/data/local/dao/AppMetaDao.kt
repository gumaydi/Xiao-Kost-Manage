package id.xiaosystems.kostmanage.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import id.xiaosystems.kostmanage.data.local.entity.AppMetaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppMetaDao {
    @Query("SELECT * FROM app_meta WHERE id = 1 LIMIT 1")
    fun observeMeta(): Flow<AppMetaEntity?>

    @Query("SELECT * FROM app_meta WHERE id = 1 LIMIT 1")
    suspend fun getMeta(): AppMetaEntity?

    @Query("SELECT * FROM app_meta ORDER BY id ASC")
    suspend fun getAllSnapshot(): List<AppMetaEntity>

    @Insert
    suspend fun insert(meta: AppMetaEntity)

    @Update
    suspend fun update(meta: AppMetaEntity)

    @Query("DELETE FROM app_meta")
    suspend fun deleteAll()
}
