package kz.khasen.taskmanager.ui.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.khasen.taskmanager.data.ImportRepository
import kz.khasen.taskmanager.data.RemoteResult
import kz.khasen.taskmanager.data.TaskRepository
import kz.khasen.taskmanager.model.RemoteTaskItem

enum class RemoteFilter(val label: String) { ALL("All"), OPEN("Open"), COMPLETED("Completed") }

sealed interface ImportUiState {
    data object Loading : ImportUiState
    data class Error(val message: String, val retryable: Boolean) : ImportUiState
    data class Success(
        val items: List<RemoteTaskItem>,
        val filter: RemoteFilter,
        val selected: Set<Int>,
        val alreadyImported: Set<Int>,
        val isImporting: Boolean
    ) : ImportUiState {
        val visible: List<RemoteTaskItem>
            get() = items.filter {
                when (filter) {
                    RemoteFilter.ALL -> true
                    RemoteFilter.OPEN -> !it.completed
                    RemoteFilter.COMPLETED -> it.completed
                }
            }
        val selectableVisible: List<RemoteTaskItem> get() = visible.filter { it.remoteId !in alreadyImported }
        val selectedCount: Int get() = selected.size
    }
}

private sealed interface FetchState {
    data object Loading : FetchState
    data class Error(val message: String, val retryable: Boolean) : FetchState
    data class Loaded(val items: List<RemoteTaskItem>) : FetchState
}

class ImportViewModel(
    private val importRepository: ImportRepository,
    taskRepository: TaskRepository
) : ViewModel() {

    private val fetch = MutableStateFlow<FetchState>(FetchState.Loading)
    private val filter = MutableStateFlow(RemoteFilter.ALL)
    private val selected = MutableStateFlow<Set<Int>>(emptySet())
    private val importing = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages

    val uiState: StateFlow<ImportUiState> = combine(fetch, filter, selected, importing, taskRepository.tasks) { f, flt, sel, busy, localTasks ->
        when (f) {
            FetchState.Loading -> ImportUiState.Loading
            is FetchState.Error -> ImportUiState.Error(f.message, f.retryable)
            is FetchState.Loaded -> {
                val localTitles = localTasks.map { it.title.trim().lowercase() }.toSet()
                val imported = f.items.filter { it.title.trim().lowercase() in localTitles }.map { it.remoteId }.toSet()
                ImportUiState.Success(
                    items = f.items,
                    filter = flt,
                    selected = sel - imported,
                    alreadyImported = imported,
                    isImporting = busy
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ImportUiState.Loading)

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            fetch.value = FetchState.Loading
            fetch.value = when (val result = importRepository.fetchRemoteTasks()) {
                is RemoteResult.Success -> FetchState.Loaded(result.data)
                is RemoteResult.Error -> FetchState.Error(result.message, result.retryable)
            }
        }
    }

    fun onFilterChange(value: RemoteFilter) {
        filter.value = value
    }

    fun toggleSelected(item: RemoteTaskItem) {
        selected.update { if (item.remoteId in it) it - item.remoteId else it + item.remoteId }
    }

    fun selectAllVisible() {
        val state = uiState.value as? ImportUiState.Success ?: return
        val ids = state.selectableVisible.map { it.remoteId }.toSet()
        selected.update { if (it.containsAll(ids)) it - ids else it + ids }
    }

    fun importSelected() {
        val state = uiState.value as? ImportUiState.Success ?: return
        val toImport = state.items.filter { it.remoteId in state.selected }
        if (toImport.isEmpty() || state.isImporting) return
        viewModelScope.launch {
            importing.value = true
            val count = importRepository.importTasks(toImport)
            selected.value = emptySet()
            importing.value = false
            _messages.emit("Imported $count task(s) into your board")
        }
    }
}
