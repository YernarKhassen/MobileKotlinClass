package kz.khasen.taskmanager.data.local

import kz.khasen.taskmanager.model.Bug
import kz.khasen.taskmanager.model.Chore
import kz.khasen.taskmanager.model.Feature
import kz.khasen.taskmanager.model.Priority
import kz.khasen.taskmanager.model.StatusKind
import kz.khasen.taskmanager.model.Task
import kz.khasen.taskmanager.model.TaskDraft
import kz.khasen.taskmanager.model.TaskKind
import kz.khasen.taskmanager.model.TaskStatus

private const val TAG_SEPARATOR = ","

fun TaskEntity.toDomain(): Task {
    val tagSet = tags.split(TAG_SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    val status = statusFrom(statusKind, statusDetail)
    val prio = Priority.valueOf(priority)
    return when (TaskKind.valueOf(kind)) {
        TaskKind.BUG -> Bug(id, title, description, prio, tagSet, severity = prio.weight, status = status)
        TaskKind.FEATURE -> Feature(id, title, description, prio, tagSet, storyPoints = prio.weight * 2, status = status)
        TaskKind.CHORE -> Chore(id, title, description, prio, tagSet, status = status)
    }
}

fun TaskDraft.toEntity(now: Long, id: Int = 0, status: TaskStatus = TaskStatus.Todo, createdAt: Long = now): TaskEntity =
    TaskEntity(
        id = id,
        title = title,
        description = description,
        kind = kind.name,
        priority = priority.name,
        tags = tags.joinToString(TAG_SEPARATOR),
        statusKind = status.kind.name,
        statusDetail = statusDetail(status),
        createdAt = createdAt,
        updatedAt = now
    )

fun TaskEntity.withStatus(status: TaskStatus, now: Long): TaskEntity =
    copy(statusKind = status.kind.name, statusDetail = statusDetail(status), updatedAt = now)

fun TaskEntity.toSnapshot(): TaskSnapshot =
    TaskSnapshot(title, description, kind, priority, tags, statusKind, statusDetail)

fun TaskEntity.restoredFrom(snapshot: TaskSnapshot, now: Long): TaskEntity =
    copy(
        title = snapshot.title,
        description = snapshot.description,
        kind = snapshot.kind,
        priority = snapshot.priority,
        tags = snapshot.tags,
        statusKind = snapshot.statusKind,
        statusDetail = snapshot.statusDetail,
        updatedAt = now
    )

fun statusDetail(status: TaskStatus): String = when (status) {
    TaskStatus.Todo -> ""
    is TaskStatus.InProgress -> status.assignee
    is TaskStatus.Blocked -> status.reason
    is TaskStatus.Done -> status.hoursSpent.toString()
}

fun statusFrom(kind: String, detail: String): TaskStatus = when (StatusKind.valueOf(kind)) {
    StatusKind.TODO -> TaskStatus.Todo
    StatusKind.IN_PROGRESS -> TaskStatus.InProgress(detail)
    StatusKind.BLOCKED -> TaskStatus.Blocked(detail)
    StatusKind.DONE -> TaskStatus.Done(detail.toDoubleOrNull() ?: 0.0)
}
