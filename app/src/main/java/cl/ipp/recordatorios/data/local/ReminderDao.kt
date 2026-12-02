package cl.ipp.recordatorios.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders WHERE ownerUid = :uid AND isDeleted = 0 AND (:showCompleted OR status != 'DONE') ORDER BY createdAt DESC")
    fun observeVisible(uid: String, showCompleted: Boolean): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id AND ownerUid = :uid AND isDeleted = 0")
    fun observeById(uid: String, id: String): Flow<ReminderEntity?>

    @Query("SELECT * FROM reminders WHERE id = :id AND ownerUid = :uid")
    suspend fun getById(uid: String, id: String): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE ownerUid = :uid AND pendingAction != 'NONE' ORDER BY updatedAt")
    suspend fun getPending(uid: String): List<ReminderEntity>

    @Insert
    suspend fun insert(reminder: ReminderEntity)

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Upsert
    suspend fun upsert(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id AND ownerUid = :uid")
    suspend fun deleteById(uid: String, id: String)

    @Query("UPDATE reminders SET syncStatus = 'SYNCED', pendingAction = 'NONE', lastError = NULL WHERE id = :id AND ownerUid = :uid AND updatedAt = :updatedAt")
    suspend fun markSynced(uid: String, id: String, updatedAt: Long): Int

    @Query("UPDATE reminders SET syncStatus = 'FAILED', lastError = :error WHERE id = :id AND ownerUid = :uid")
    suspend fun markFailed(uid: String, id: String, error: String)

    @Query("DELETE FROM reminders WHERE ownerUid = :uid AND pendingAction = 'NONE' AND id NOT IN (:remoteIds)")
    suspend fun deleteSyncedNotIn(uid: String, remoteIds: List<String>)

    @Query("DELETE FROM reminders WHERE ownerUid = :uid AND pendingAction = 'NONE'")
    suspend fun deleteSynced(uid: String)
}
