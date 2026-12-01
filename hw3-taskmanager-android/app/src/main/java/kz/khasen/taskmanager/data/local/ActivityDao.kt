package kz.khasen.taskmanager.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activity_log ORDER BY occurred_at DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activity_log WHERE task_id = :taskId ORDER BY occurred_at DESC, id DESC")
    fun observeForTask(taskId: Int): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activity_log WHERE undone = 0 AND type IN ('CREATED','EDITED','STATUS_CHANGED','DELETED') ORDER BY occurred_at DESC, id DESC LIMIT 1")
    fun observeLastUndoable(): Flow<ActivityEntity?>

    @Query("SELECT * FROM activity_log WHERE undone = 0 AND type IN ('CREATED','EDITED','STATUS_CHANGED','DELETED') ORDER BY occurred_at DESC, id DESC LIMIT 1")
    suspend fun getLastUndoable(): ActivityEntity?

    @Query("SELECT * FROM activity_log WHERE id = :id")
    suspend fun getById(id: Long): ActivityEntity?

    @Insert
    suspend fun insert(entry: ActivityEntity): Long

    @Query("UPDATE activity_log SET undone = 1 WHERE id = :id")
    suspend fun markUndone(id: Long)

    @Query("UPDATE activity_log SET undone = 1 WHERE task_id IN (:taskIds)")
    suspend fun markAllUndoneForTasks(taskIds: List<Int>)

    @Query("DELETE FROM activity_log")
    suspend fun clear()
}
