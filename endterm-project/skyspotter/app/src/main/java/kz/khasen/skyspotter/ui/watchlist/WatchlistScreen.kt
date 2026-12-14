package kz.khasen.skyspotter.ui.watchlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.khasen.skyspotter.data.auth.AuthState
import kz.khasen.skyspotter.model.WatchField
import kz.khasen.skyspotter.model.WatchItem
import kz.khasen.skyspotter.ui.AppViewModelProvider
import kz.khasen.skyspotter.ui.components.EmptyState
import kz.khasen.skyspotter.ui.components.GuestGate
import kz.khasen.skyspotter.ui.components.LoadingState
import kz.khasen.skyspotter.ui.components.formatRelativeTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchlistScreen(
    authState: AuthState,
    onSignIn: () -> Unit,
    viewModel: WatchlistViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editing by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableLongStateOf(-1L) }
    var pendingDelete by rememberSaveable { mutableLongStateOf(-1L) }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbarHostState.showSnackbar(it) } }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Watchlist") }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)) },
        floatingActionButton = {
            if (authState is AuthState.SignedIn) {
                FloatingActionButton(onClick = { editingId = -1L; editing = true }) { Icon(Icons.Default.Add, contentDescription = "Add watch item") }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (authState) {
                AuthState.Loading -> LoadingState("Checking your session…")
                AuthState.Guest -> GuestGate(feature = "the watchlist", onSignIn = onSignIn)
                is AuthState.SignedIn -> if (state.isLoading) LoadingState("Loading…") else LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "hint") {
                        Text(
                            "You get a notification when a matching aircraft enters your radar area (checked every 15 min in the background).",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.rows.isEmpty()) {
                        item(key = "empty") { EmptyState("No watch items yet", "Add a callsign prefix (e.g. KZR for Air Astana), an ICAO24 hex, or a country.") }
                    }
                    items(state.rows, key = { it.item.id }) { row ->
                        WatchCard(row, onToggle = { viewModel.toggleNotify(row.item) }, onEdit = { editingId = row.item.id; editing = true }, onDelete = { pendingDelete = row.item.id })
                    }
                }
            }
        }
    }

    if (editing) {
        val existing = state.rows.firstOrNull { it.item.id == editingId }?.item
        WatchFormDialog(
            initial = existing?.let { WatchFormState(it.id, it.pattern, it.label, it.matchField, it.notify) } ?: WatchFormState(),
            onDismiss = { editing = false },
            onSave = { viewModel.save(it); editing = false }
        )
    }

    if (pendingDelete != -1L) {
        val target = state.rows.firstOrNull { it.item.id == pendingDelete }?.item
        AlertDialog(
            onDismissRequest = { pendingDelete = -1L },
            title = { Text("Remove from watchlist?") },
            text = { Text("You will no longer be notified about \"${target?.label?.ifBlank { target.pattern } ?: "this item"}\".") },
            confirmButton = { TextButton(onClick = { target?.let(viewModel::delete); pendingDelete = -1L }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { pendingDelete = -1L }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun WatchCard(row: WatchRow, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val item = row.item
    Card(colors = CardDefaults.cardColors(containerColor = if (row.liveMatches.isNotEmpty()) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface)) {
        Row(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.label.ifBlank { item.pattern }, style = MaterialTheme.typography.titleMedium)
                Text("${item.matchField.label}: ${item.pattern}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (row.liveMatches.isNotEmpty()) "Live now: ${row.liveMatches.joinToString { it.displayName }}" else "Last match: ${formatRelativeTime(item.lastMatchedAt ?: 0)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (row.liveMatches.isNotEmpty()) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = item.notify, onCheckedChange = { onToggle() })
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun WatchFormDialog(initial: WatchFormState, onDismiss: () -> Unit, onSave: (WatchFormState) -> Unit) {
    var form by rememberSaveable(initial, stateSaver = WatchFormSaver) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == null) "New watch item" else "Edit watch item") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WatchField.entries.forEach { f ->
                        FilterChip(selected = form.field == f, onClick = { form = form.copy(field = f) }, label = { Text(f.label.substringBefore(' ')) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.pattern,
                    onValueChange = { form = form.copy(pattern = it.uppercase()) },
                    label = { Text(form.field.label) },
                    singleLine = true,
                    isError = form.pattern.isNotEmpty() && form.patternError != null,
                    supportingText = { Text(if (form.pattern.isNotEmpty()) form.patternError ?: "" else when (form.field) { WatchField.CALLSIGN -> "e.g. KZR, THY, AFL"; WatchField.ICAO24 -> "e.g. 3C6444"; WatchField.COUNTRY -> "e.g. Germany" }) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = form.label,
                    onValueChange = { if (it.length <= 40) form = form.copy(label = it) },
                    label = { Text("Label (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = form.notify, onCheckedChange = { form = form.copy(notify = it) })
                    Spacer(Modifier.padding(4.dp))
                    Text("Notify me on match", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(form) }, enabled = form.canSave) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private val WatchFormSaver = androidx.compose.runtime.saveable.listSaver<WatchFormState, Any?>(
    save = { listOf(it.id, it.pattern, it.label, it.field.name, it.notify) },
    restore = { WatchFormState(it[0] as Long?, it[1] as String, it[2] as String, WatchField.valueOf(it[3] as String), it[4] as Boolean) }
)
