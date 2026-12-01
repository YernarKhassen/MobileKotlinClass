package kz.khasen.taskmanager.ui.importer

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.khasen.taskmanager.model.RemoteTaskItem
import kz.khasen.taskmanager.ui.AppViewModelProvider
import kz.khasen.taskmanager.ui.components.EmptyState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
    viewModel: ImportViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Import")
                        Text("jsonplaceholder.typicode.com", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::load, enabled = state !is ImportUiState.Loading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reload")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            (state as? ImportUiState.Success)?.let { s ->
                ImportBar(
                    selectedCount = s.selectedCount,
                    isImporting = s.isImporting,
                    onImport = viewModel::importSelected
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (val s = state) {
                ImportUiState.Loading -> LoadingState()
                is ImportUiState.Error -> ErrorState(message = s.message, retryable = s.retryable, onRetry = viewModel::load)
                is ImportUiState.Success -> RemoteTaskList(
                    state = s,
                    onFilterChange = viewModel::onFilterChange,
                    onToggle = viewModel::toggleSelected,
                    onSelectAll = viewModel::selectAllVisible
                )
            }
        }
    }
}

@Composable
private fun LoadingState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text("Loading tasks from the server…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ErrorState(message: String, retryable: Boolean, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text("Couldn't load tasks", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) { Text(if (retryable) "Retry" else "Try again") }
    }
}

@Composable
private fun RemoteTaskList(
    state: ImportUiState.Success,
    onFilterChange: (RemoteFilter) -> Unit,
    onToggle: (RemoteTaskItem) -> Unit,
    onSelectAll: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "filters") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RemoteFilter.entries.forEach { f ->
                    FilterChip(selected = state.filter == f, onClick = { onFilterChange(f) }, label = { Text(f.label) })
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onSelectAll, enabled = state.selectableVisible.isNotEmpty()) {
                    Text(if (state.selectableVisible.all { it.remoteId in state.selected }) "None" else "All")
                }
            }
        }
        item(key = "summary") {
            Text(
                "${state.visible.size} tasks · ${state.alreadyImported.size} already on your board",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (state.visible.isEmpty()) {
            item(key = "empty") { EmptyState(title = "Nothing to show", subtitle = "The server returned no tasks for this filter.") }
        }
        items(state.visible, key = { it.remoteId }) { item ->
            RemoteTaskCard(
                item = item,
                checked = item.remoteId in state.selected,
                imported = item.remoteId in state.alreadyImported,
                onToggle = { onToggle(item) }
            )
        }
    }
}

@Composable
private fun RemoteTaskCard(item: RemoteTaskItem, checked: Boolean, imported: Boolean, onToggle: () -> Unit) {
    Card(
        onClick = onToggle,
        enabled = !imported,
        colors = CardDefaults.cardColors(
            containerColor = if (imported) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(modifier = Modifier.padding(end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = checked || imported, onCheckedChange = { onToggle() }, enabled = !imported)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleSmall,
                    textDecoration = if (item.completed) TextDecoration.LineThrough else null,
                    color = if (imported) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "${item.assignee} · ${item.company}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    imported -> "imported"
                    item.completed -> "done"
                    else -> "open"
                },
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    imported -> MaterialTheme.colorScheme.onSurfaceVariant
                    item.completed -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }
            )
        }
    }
}

@Composable
private fun ImportBar(selectedCount: Int, isImporting: Boolean, onImport: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (isImporting) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Button(
            onClick = onImport,
            enabled = selectedCount > 0 && !isImporting,
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Text(
                when {
                    isImporting -> "Importing…"
                    selectedCount == 0 -> "Select tasks to import"
                    else -> "Import $selectedCount task(s)"
                }
            )
        }
    }
}
