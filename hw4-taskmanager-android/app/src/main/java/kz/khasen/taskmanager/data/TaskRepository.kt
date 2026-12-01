package kz.khasen.taskmanager.data

import androidx.room.withTransaction
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kz.khasen.taskmanager.data.local.ActivityEntity
import kz.khasen.taskmanager.data.local.ActivityType
import kz.khasen.taskmanager.data.local.AppDatabase
import kz.khasen.taskmanager.data.local.TaskEntity
import kz.khasen.taskmanager.data.local.restoredFrom
import kz.khasen.taskmanager.data.local.statusDetail
import kz.khasen.taskmanager.data.local.toDomain
import kz.khasen.taskmanager.data.local.toEntity
import kz.khasen.taskmanager.data.local.toSnapshot
import kz.khasen.taskmanager.data.local.withStatus
import kz.khasen.taskmanager.model.ActivityEntry
import kz.khasen.taskmanager.model.Priority
import kz.khasen.taskmanager.model.ProjectReport
import kz.khasen.taskmanager.model.Task
import kz.khasen.taskmanager.model.TaskDraft
import kz.khasen.taskmanager.model.TaskKind
import kz.khasen.taskmanager.model.TaskStatus

class TaskRepository(private val db: AppDatabase) {

    private val taskDao = db.taskDao()
    private val activityDao = db.activityDao()

    val tasks: Flow<List<Task>> = taskDao.observeActive().map { list -> list.map { it.toDomain() } }
    val trash: Flow<List<Task>> = taskDao.observeDeleted().map { list -> list.map { it.toDomain() } }
    val history: Flow<List<ActivityEntry>> = activityDao.observeRecent(200).map { list -> list.map { it.toDomain() } }
    val lastUndoable: Flow<ActivityEntry?> = activityDao.observeLastUndoable().map { it?.toDomain() }

    fun task(id: Int): Flow<Task?> = taskDao.observeById(id).map { it?.toDomain() }
    fun historyFor(id: Int): Flow<List<ActivityEntry>> = activityDao.observeForTask(id).map { list -> list.map { it.toDomain() } }

    suspend fun add(draft: TaskDraft, status: TaskStatus = TaskStatus.Todo, summary: String = "Created"): Int = db.withTransaction {
        val now = now()
        val id = taskDao.insert(draft.toEntity(now, status = status)).toInt()
        log(id, draft.title, ActivityType.CREATED, summary, now, before = null)
        id
    }

    suspend fun titlesLowercase(): Set<String> = taskDao.allTitles().map { it.trim().lowercase() }.toSet()

    suspend fun update(id: Int, draft: TaskDraft): Boolean = db.withTransaction {
        val existing = taskDao.getById(id) ?: return@withTransaction false
        val now = now()
        val updated = draft.toEntity(now, id = id, status = existingStatus(existing), createdAt = existing.createdAt)
        taskDao.update(updated)
        log(id, draft.title, ActivityType.EDITED, describeEdit(existing, updated), now, before = existing.toSnapshot())
        true
    }

    suspend fun setStatus(id: Int, status: TaskStatus): Boolean = db.withTransaction {
        val existing = taskDao.getById(id) ?: return@withTransaction false
        val now = now()
        taskDao.update(existing.withStatus(status, now))
        val from = existingStatus(existing).label()
        log(id, existing.title, ActivityType.STATUS_CHANGED, "$from → ${status.label()}", now, before = existing.toSnapshot())
        true
    }

    suspend fun moveToTrash(id: Int): Boolean = db.withTransaction {
        val existing = taskDao.getById(id) ?: return@withTransaction false
        if (existing.deletedAt != null) return@withTransaction false
        val now = now()
        taskDao.setDeletedAt(id, now)
        log(id, existing.title, ActivityType.DELETED, "Moved to trash", now, before = existing.toSnapshot())
        true
    }

    suspend fun restore(id: Int): Boolean = db.withTransaction {
        val existing = taskDao.getById(id) ?: return@withTransaction false
        if (existing.deletedAt == null) return@withTransaction false
        val now = now()
        taskDao.setDeletedAt(id, null)
        log(id, existing.title, ActivityType.RESTORED, "Restored from trash", now, before = null)
        true
    }

    suspend fun deleteForever(id: Int) = db.withTransaction {
        taskDao.deleteForever(id)
        activityDao.markAllUndoneForTasks(listOf(id))
    }

    suspend fun emptyTrash(): Int = db.withTransaction {
        val ids = taskDao.deletedIds()
        if (ids.isNotEmpty()) activityDao.markAllUndoneForTasks(ids)
        taskDao.emptyTrash()
    }

    suspend fun undoLast(): UndoResult = db.withTransaction {
        val entry = activityDao.getLastUndoable() ?: return@withTransaction UndoResult.NothingToUndo
        val task = taskDao.getById(entry.taskId)
        if (task == null) {
            activityDao.markUndone(entry.id)
            return@withTransaction UndoResult.TaskMissing
        }
        val now = now()
        val message = when (ActivityType.valueOf(entry.type)) {
            ActivityType.CREATED -> {
                taskDao.deleteForever(task.id)
                "Removed \"${task.title}\""
            }
            ActivityType.EDITED, ActivityType.STATUS_CHANGED -> {
                val snapshot = entry.before ?: return@withTransaction UndoResult.TaskMissing
                taskDao.update(task.restoredFrom(snapshot, now))
                "Reverted \"${task.title}\""
            }
            ActivityType.DELETED -> {
                taskDao.setDeletedAt(task.id, null)
                "Restored \"${task.title}\""
            }
            else -> return@withTransaction UndoResult.NothingToUndo
        }
        activityDao.markUndone(entry.id)
        log(task.id, task.title, ActivityType.UNDONE, "Undid: ${entry.summary}", now, before = null)
        UndoResult.Done(message)
    }

    suspend fun clearHistory() = activityDao.clear()

    suspend fun seedIfEmpty() {
        if (taskDao.count() > 0) return
        val now = now()
        val seed = listOf(
            TaskDraft("Crash on login when offline", "App crashes with NPE when the device has no network during sign-in. Reproduces on Android 12+.", TaskKind.BUG, Priority.CRITICAL, setOf("auth", "mobile")) to TaskStatus.InProgress("Yeldar"),
            TaskDraft("Dark theme support", "Add a dark color scheme and follow the system setting.", TaskKind.FEATURE, Priority.MEDIUM, setOf("ui", "mobile")) to TaskStatus.Todo,
            TaskDraft("Update CI runner image", "Move the pipeline to the ubuntu-24.04 image.", TaskKind.CHORE, Priority.LOW, setOf("devops")) to TaskStatus.Done(0.5),
            TaskDraft("Wrong currency rounding", "KZT amounts are rounded half-down instead of half-even on the receipt screen.", TaskKind.BUG, Priority.HIGH, setOf("payments")) to TaskStatus.Blocked("waiting for API spec"),
            TaskDraft("Export tasks to CSV", "Allow exporting the task list with filters applied.", TaskKind.FEATURE, Priority.LOW, setOf("reports")) to TaskStatus.Todo,
            TaskDraft("Rotate API keys", "Quarterly rotation of the payment gateway keys.", TaskKind.CHORE, Priority.HIGH, setOf("devops", "security")) to TaskStatus.Todo,
            TaskDraft("Push notifications for blocked tasks", "Notify the assignee when a task they depend on becomes blocked.", TaskKind.FEATURE, Priority.HIGH, setOf("notifications", "mobile")) to TaskStatus.Todo
        )
        taskDao.insertAll(seed.mapIndexed { index, (draft, status) -> draft.toEntity(now - (seed.size - index) * 60_000L, status = status) })
    }

    fun report(list: List<Task>): ProjectReport {
        val (done, open) = list.partition { it.isDone() }
        return ProjectReport(
            total = list.size,
            done = done.size,
            openHours = open.map { it.estimateHours() }.fold(0.0) { a, b -> a + b },
            doneHours = done.map { (it.status as TaskStatus.Done).hoursSpent }.fold(0.0) { a, b -> a + b },
            byPriority = list.groupingBy { it.priority }.eachCount(),
            byKind = list.groupingBy { it.kind }.eachCount(),
            byStatus = list.groupingBy { it.status.kind }.eachCount(),
            byTag = list.flatMap { it.tags }.groupingBy { it }.eachCount()
                .entries.sortedByDescending { it.value }.associate { it.key to it.value }
        )
    }

    suspend fun sync(onProgress: (Int) -> Unit): Int {
        val total = taskDao.count().coerceAtLeast(1)
        for (i in 1..total) {
            delay(200)
            onProgress(i * 100 / total)
        }
        return total
    }

    private suspend fun log(taskId: Int, title: String, type: ActivityType, summary: String, at: Long, before: kz.khasen.taskmanager.data.local.TaskSnapshot?) {
        activityDao.insert(ActivityEntity(taskId = taskId, taskTitle = title, type = type.name, summary = summary, occurredAt = at, before = before))
    }

    private fun existingStatus(entity: TaskEntity): TaskStatus =
        kz.khasen.taskmanager.data.local.statusFrom(entity.statusKind, entity.statusDetail)

    private fun describeEdit(before: TaskEntity, after: TaskEntity): String {
        val changes = buildList {
            if (before.title != after.title) add("title")
            if (before.description != after.description) add("description")
            if (before.kind != after.kind) add("type ${before.kind.lowercase()} → ${after.kind.lowercase()}")
            if (before.priority != after.priority) add("priority ${before.priority.lowercase()} → ${after.priority.lowercase()}")
            if (before.tags != after.tags) add("tags")
        }
        return if (changes.isEmpty()) "Edited (no changes)" else "Edited " + changes.joinToString(", ")
    }

    private fun now() = System.currentTimeMillis()

    private fun ActivityEntity.toDomain() = ActivityEntry(
        id = id,
        taskId = taskId,
        taskTitle = taskTitle,
        type = ActivityType.valueOf(type),
        summary = summary,
        occurredAt = occurredAt,
        undone = undone
    )
}

sealed interface UndoResult {
    data class Done(val message: String) : UndoResult
    data object NothingToUndo : UndoResult
    data object TaskMissing : UndoResult
}
