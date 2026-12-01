package kz.khasen.taskmanager.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kz.khasen.taskmanager.data.remote.RemoteTodo
import kz.khasen.taskmanager.data.remote.RemoteUser
import kz.khasen.taskmanager.data.remote.TodoApi
import kz.khasen.taskmanager.model.Priority
import kz.khasen.taskmanager.model.RemoteTaskItem
import kz.khasen.taskmanager.model.TaskDraft
import kz.khasen.taskmanager.model.TaskKind
import kz.khasen.taskmanager.model.TaskStatus
import java.io.IOException
import retrofit2.HttpException

sealed interface RemoteResult<out T> {
    data class Success<T>(val data: T) : RemoteResult<T>
    data class Error(val message: String, val retryable: Boolean = true) : RemoteResult<Nothing>
}

class ImportRepository(
    private val api: TodoApi,
    private val taskRepository: TaskRepository
) {
    suspend fun fetchRemoteTasks(limit: Int = 40): RemoteResult<List<RemoteTaskItem>> = withContext(Dispatchers.IO) {
        try {
            val items = coroutineScope {
                val todos = async { api.getTodos(limit) }
                val users = async { api.getUsers() }
                merge(todos.await(), users.await())
            }
            RemoteResult.Success(items)
        } catch (e: HttpException) {
            RemoteResult.Error("Server returned ${e.code()} ${e.message()}", retryable = e.code() >= 500)
        } catch (e: IOException) {
            RemoteResult.Error("No connection: ${e.message ?: "network error"}")
        } catch (e: Exception) {
            RemoteResult.Error("Unexpected error: ${e.message ?: e::class.simpleName}", retryable = false)
        }
    }

    suspend fun importTasks(items: List<RemoteTaskItem>): Int {
        var imported = 0
        for (item in items) {
            val draft = TaskDraft(
                title = item.title,
                description = "Imported from ${item.company} (${item.source}). Owner: ${item.assignee} <${item.email}>",
                kind = TaskKind.CHORE,
                priority = if (item.completed) Priority.LOW else Priority.MEDIUM,
                tags = setOf("imported", item.assigneeTag)
            )
            val status = if (item.completed) TaskStatus.Done(1.0) else TaskStatus.InProgress(item.assignee)
            taskRepository.add(draft, status = status, summary = "Imported from ${item.source}")
            imported++
        }
        return imported
    }

    internal fun merge(todos: List<RemoteTodo>, users: List<RemoteUser>): List<RemoteTaskItem> {
        val usersById = users.associateBy { it.id }
        return todos.map { todo ->
            val user = usersById[todo.userId]
            RemoteTaskItem(
                remoteId = todo.id,
                title = todo.title.replaceFirstChar { it.uppercase() },
                completed = todo.completed,
                assignee = user?.name ?: "User #${todo.userId}",
                assigneeTag = user?.username?.lowercase() ?: "user${todo.userId}",
                email = user?.email ?: "",
                company = user?.company?.name ?: "Unknown company",
                source = "JSONPlaceholder"
            )
        }
    }
}
