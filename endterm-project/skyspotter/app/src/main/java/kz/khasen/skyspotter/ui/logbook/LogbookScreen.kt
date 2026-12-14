package kz.khasen.skyspotter.ui.logbook

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.khasen.skyspotter.data.auth.AuthState
import kz.khasen.skyspotter.model.Sighting
import kz.khasen.skyspotter.ui.AppViewModelProvider
import kz.khasen.skyspotter.ui.components.CategoryBadge
import kz.khasen.skyspotter.ui.components.EmptyState
import kz.khasen.skyspotter.ui.components.GuestGate
import kz.khasen.skyspotter.ui.components.InlineBanner
import kz.khasen.skyspotter.ui.components.LoadingState
import kz.khasen.skyspotter.ui.components.StatTile
import kz.khasen.skyspotter.ui.components.SyncDot
import kz.khasen.skyspotter.ui.components.formatAltitude
import kz.khasen.skyspotter.ui.components.formatDateTime
import kz.khasen.skyspotter.ui.components.formatDistance

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogbookScreen(
    authState: AuthState,
    onSignIn: () -> Unit,
    onEdit: (Long) -> Unit,
    onAircraftClick: (String) -> Unit,
    viewModel: LogbookViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDelete by rememberSaveable { mutableLongStateOf(-1L) }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbarHostState.showSnackbar(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Logbook") },
                actions = {
                    if (authState is AuthState.SignedIn) {
                        IconButton(onClick = viewModel::syncNow, enabled = !state.isSyncing) { Icon(Icons.Default.Refresh, contentDescription = "Sync to cloud") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (authState) {
                AuthState.Loading -> LoadingState("Checking your session…")
                AuthState.Guest -> GuestGate(feature = "the logbook", onSignIn = onSignIn)
                is AuthState.SignedIn -> {
                    if (state.isSyncing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    if (state.isLoading) LoadingState("Loading your logbook…")
                    else LogbookContent(state = state, onEdit = onEdit, onAircraftClick = onAircraftClick, onDelete = { pendingDelete = it.id })
                }
            }
        }
    }

    if (pendingDelete != -1L) {
        val target = state.sightings.firstOrNull { it.id == pendingDelete }
        AlertDialog(
            onDismissRequest = { pendingDelete = -1L },
            title = { Text("Delete sighting?") },
            text = { Text("\"${target?.callsign ?: "This sighting"}\" will be removed from your logbook${if (target?.synced == true) " on this device (the cloud copy stays)" else ""}.") },
            confirmButton = { TextButton(onClick = { target?.let(viewModel::delete); pendingDelete = -1L }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { pendingDelete = -1L }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun LogbookContent(state: LogbookUiState, onEdit: (Long) -> Unit, onAircraftClick: (String) -> Unit, onDelete: (Sighting) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "stats") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("${state.stats.total}", "sightings", Modifier.weight(1f))
                StatTile("${state.stats.uniqueAircraft}", "aircraft", Modifier.weight(1f))
                StatTile("${state.stats.countries}", "countries", Modifier.weight(1f))
            }
        }
        if (state.unsynced > 0) {
            item(key = "unsynced") {
                InlineBanner("${state.unsynced} sighting(s) not yet synced to the cloud — they are safe offline and will upload when online.", isError = false)
            }
        }
        if (state.sightings.isEmpty()) {
            item(key = "empty") {
                EmptyState(title = "Your logbook is empty", subtitle = "Open an aircraft on the Radar and tap “Log sighting”. Works offline too.")
            }
        }
        items(state.sightings, key = { it.id }) { s ->
            Card(onClick = { onAircraftClick(s.icao24) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SyncDot(s.synced)
                            Text(s.callsign, style = MaterialTheme.typography.titleMedium)
                            CategoryBadge(s.category)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text("${s.originCountry} · ${formatAltitude(s.altitudeMeters)} · ${formatDistance(s.distanceKm)} away", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatDateTime(s.spottedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (s.note.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(s.note, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = { onEdit(s.id) }) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                    IconButton(onClick = { onDelete(s) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}
