package kz.khasen.taskmanager.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.khasen.taskmanager.data.TaskRepository
import kz.khasen.taskmanager.data.UndoResult
import kz.khasen.taskmanager.model.ActivityEntry
import kz.khasen.taskmanager.model.Task

data class HistoryUiState(
    val history: List<ActivityEntry> = emptyList(),
    val trash: List<Task> = emptyList(),
    val lastUndoable: ActivityEntry? = null,
    val isLoading: Boolean = true
)

class HistoryViewModel(private val repository: TaskRepository) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages

    val uiState: StateFlow<HistoryUiState> = combine(repository.history, repository.trash, repository.lastUndoable) { history, trash, undoable ->
        HistoryUiState(history = history, trash = trash, lastUndoable = undoable, isLoading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun undoLast() {
        viewModelScope.launch {
            val message = when (val result = repository.undoLast()) {
                is UndoResult.Done -> result.message
                UndoResult.NothingToUndo -> "Nothing to undo"
                UndoResult.TaskMissing -> "That task no longer exists"
            }
            _messages.emit(message)
        }
    }

    fun restore(task: Task) {
        viewModelScope.launch {
            if (repository.restore(task.id)) _messages.emit("Restored \"${task.title}\"")
        }
    }

    fun deleteForever(task: Task) {
        viewModelScope.launch {
            repository.deleteForever(task.id)
            _messages.emit("Deleted \"${task.title}\" permanently")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val count = repository.emptyTrash()
            _messages.emit(if (count == 0) "Trash is already empty" else "Deleted $count task(s) permanently")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _messages.emit("History cleared")
        }
    }
}
