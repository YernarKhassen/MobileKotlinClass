package kz.khasen.taskmanager.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ActivityType { CREATED, EDITED, STATUS_CHANGED, DELETED, RESTORED, UNDONE }

data class TaskSnapshot(
    val title: String,
    val description: String,
    val kind: String,
    val priority: String,
    val tags: String,
    @ColumnInfo(name = "status_kind") val statusKind: String,
    @ColumnInfo(name = "status_detail") val statusDetail: String
)

@Entity(tableName = "activity_log")
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "task_id") val taskId: Int,
    @ColumnInfo(name = "task_title") val taskTitle: String,
    val type: String,
    val summary: String,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "undone") val undone: Boolean = false,
    @Embedded(prefix = "before_") val before: TaskSnapshot? = null
)
