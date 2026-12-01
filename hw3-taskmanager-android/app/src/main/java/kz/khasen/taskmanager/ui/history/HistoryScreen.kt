package kz.khasen.taskmanager.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.khasen.taskmanager.data.local.ActivityType
import kz.khasen.taskmanager.model.ActivityEntry
import kz.khasen.taskmanager.model.Task
import kz.khasen.taskmanager.ui.AppViewModelProvider
import kz.khasen.taskmanager.ui.components.EmptyState
import kz.khasen.taskmanager.ui.components.PriorityBadge
import kz.khasen.taskmanager.ui.components.formatRelativeTime

private enum class HistoryTab(val label: String) { ACTIVITY("Activity"), TRASH("Trash") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onTaskClick: (Int) -> Unit,
    viewModel: HistoryViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableIntStateOf(HistoryTab.ACTIVITY.ordinal) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by rememberSaveable { mutableIntStateOf(-1) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("History") },
                actions = {
                    if (tab == HistoryTab.ACTIVITY.ordinal && state.history.isNotEmpty()) {
                        TextButton(onClick = { confirm = "history" }) { Text("Clear") }
                    }
                    if (tab == HistoryTab.TRASH.ordinal && state.trash.isNotEmpty()) {
                        TextButton(onClick = { confirm = "trash" }) { Text("Empty trash") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp)) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                HistoryTab.entries.forEachIndexed { index, t ->
                    SegmentedButton(
                        selected = tab == index,
                        onClick = { tab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = HistoryTab.entries.size),
                        label = { Text(if (t == HistoryTab.TRASH && state.trash.isNotEmpty()) "${t.label} (${state.trash.size})" else t.label) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            when (HistoryTab.entries[tab]) {
                HistoryTab.ACTIVITY -> ActivityList(
                    entries = state.history,
                    lastUndoable = state.lastUndoable,
                    onUndo = viewModel::undoLast,
                    onEntryClick = onTaskClick
                )
                HistoryTab.TRASH -> TrashList(
                    tasks = state.trash,
                    onRestore = viewModel::restore,
                    onDeleteForever = { pendingDelete = it.id }
                )
            }
        }
    }

    confirm?.let { which ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (which == "trash") "Empty trash?" else "Clear history?") },
            text = { Text(if (which == "trash") "All ${state.trash.size} task(s) in the trash will be deleted permanently." else "The activity log will be erased. Undo will no longer be available for past actions.") },
            confirmButton = {
                TextButton(onClick = {
                    if (which == "trash") viewModel.emptyTrash() else viewModel.clearHistory()
                    confirm = null
                }) { Text(if (which == "trash") "Empty" else "Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } }
        )
    }

    if (pendingDelete != -1) {
        val task = state.trash.firstOrNull { it.id == pendingDelete }
        AlertDialog(
            onDismissRequest = { pendingDelete = -1 },
            title = { Text("Delete permanently?") },
            text = { Text("\"${task?.title ?: "This task"}\" cannot be restored afterwards.") },
            confirmButton = {
                TextButton(onClick = {
                    task?.let(viewModel::deleteForever)
                    pendingDelete = -1
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = -1 }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ActivityList(
    entries: List<ActivityEntry>,
    lastUndoable: ActivityEntry?,
    onUndo: () -> Unit,
    onEntryClick: (Int) -> Unit
) {
    if (entries.isEmpty()) {
        EmptyState(title = "No activity yet", subtitle = "Create, edit or complete a task and it will show up here.")
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "undo") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Last action", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            text = lastUndoable?.let { "${it.summary} · ${it.taskTitle}" } ?: "Nothing to undo",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Button(onClick = onUndo, enabled = lastUndoable != null) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Undo")
                    }
                }
            }
        }
        items(entries, key = { it.id }) { entry ->
            ActivityRow(entry = entry, onClick = { onEntryClick(entry.taskId) })
        }
    }
}

@Composable
private fun ActivityRow(entry: ActivityEntry, onClick: () -> Unit) {
    val color = when (entry.type) {
        ActivityType.CREATED -> MaterialTheme.colorScheme.tertiary
        ActivityType.EDITED -> MaterialTheme.colorScheme.primary
        ActivityType.STATUS_CHANGED -> MaterialTheme.colorScheme.primary
        ActivityType.DELETED -> MaterialTheme.colorScheme.error
        ActivityType.RESTORED -> MaterialTheme.colorScheme.tertiary
        ActivityType.UNDONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.width(4.dp).height(36.dp),
                content = { androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { drawRect(color) } }
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    textDecoration = if (entry.undone) TextDecoration.LineThrough else null,
                    color = if (entry.undone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${entry.taskTitle} · ${formatRelativeTime(entry.occurredAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (entry.undone) {
                Text("undone", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TrashList(
    tasks: List<Task>,
    onRestore: (Task) -> Unit,
    onDeleteForever: (Task) -> Unit
) {
    if (tasks.isEmpty()) {
        EmptyState(title = "Trash is empty", subtitle = "Deleted tasks land here and can be restored.")
        return
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(tasks, key = { it.id }) { task ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PriorityBadge(task.priority)
                        Text(task.kind.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(task.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onRestore(task) }) { Text("Restore") }
                        OutlinedButton(onClick = { onDeleteForever(task) }) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Delete forever")
                        }
                    }
                }
            }
        }
    }
}
