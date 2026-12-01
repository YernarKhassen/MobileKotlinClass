package kz.khasen.taskmanager.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE deleted_at IS NULL ORDER BY id")
    fun observeActive(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE deleted_at IS NOT NULL ORDER BY deleted_at DESC")
    fun observeDeleted(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id AND deleted_at IS NULL")
    fun observeById(id: Int): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getById(id: Int): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun count(): Int

    @Query("SELECT title FROM tasks WHERE deleted_at IS NULL")
    suspend fun allTitles(): List<String>

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Insert
    suspend fun insertAll(tasks: List<TaskEntity>)

    @Update
    suspend fun update(task: TaskEntity)

    @Query("UPDATE tasks SET deleted_at = :deletedAt WHERE id = :id")
    suspend fun setDeletedAt(id: Int, deletedAt: Long?)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteForever(id: Int)

    @Query("SELECT id FROM tasks WHERE deleted_at IS NOT NULL")
    suspend fun deletedIds(): List<Int>

    @Query("DELETE FROM tasks WHERE deleted_at IS NOT NULL")
    suspend fun emptyTrash(): Int
}
