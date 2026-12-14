package kz.khasen.skyspotter.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import kz.khasen.skyspotter.model.compassLabel
import kz.khasen.skyspotter.ui.AppViewModelProvider
import kz.khasen.skyspotter.ui.components.CategoryBadge
import kz.khasen.skyspotter.ui.components.EmptyState
import kz.khasen.skyspotter.ui.components.InfoRow
import kz.khasen.skyspotter.ui.components.InlineBanner
import kz.khasen.skyspotter.ui.components.LoadingState
import kz.khasen.skyspotter.ui.components.SectionTitle
import kz.khasen.skyspotter.ui.components.formatAltitude
import kz.khasen.skyspotter.ui.components.formatDateTime
import kz.khasen.skyspotter.ui.components.formatDistance
import kz.khasen.skyspotter.ui.components.formatRelativeTime
import kz.khasen.skyspotter.ui.components.formatSpeed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AircraftDetailScreen(
    authState: AuthState,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    viewModel: AircraftDetailViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showLogDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbarHostState.showSnackbar(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text((state as? AircraftDetailUiState.Loaded)?.aircraft?.displayName ?: viewModel.icao24.uppercase()) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        when (val s = state) {
            AircraftDetailUiState.Loading -> LoadingState("Loading…", Modifier.padding(innerPadding))
            AircraftDetailUiState.Gone -> EmptyState(
                title = "Aircraft left the radar",
                subtitle = "It is no longer in the cached scan. Refresh the radar to see current traffic.",
                modifier = Modifier.padding(innerPadding),
                action = { Button(onClick = onBack) { Text("Back to radar") } }
            )
            is AircraftDetailUiState.Loaded -> {
                val a = s.aircraft
                Column(modifier = Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategoryBadge(a.category)
                        Text(a.originCountry, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(a.displayName, style = MaterialTheme.typography.headlineSmall)
                    Text("ICAO24 ${a.icao24.uppercase()} · seen ${formatRelativeTime(a.lastContact * 1000)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    if (a.isEmergency) {
                        Spacer(Modifier.height(12.dp))
                        InlineBanner("Transmitting emergency squawk ${a.squawk}", isError = true)
                    }
                    if (s.watchedBy != null) {
                        Spacer(Modifier.height(12.dp))
                        InlineBanner("On your watchlist: ${s.watchedBy.label.ifBlank { s.watchedBy.pattern }}", isError = false)
                    }

                    Spacer(Modifier.height(20.dp))
                    SectionTitle("Flight data")
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            InfoRow("Distance from you", formatDistance(s.distanceKm))
                            InfoRow("Altitude", if (a.onGround) "On ground" else formatAltitude(a.altitudeMeters))
                            InfoRow("Ground speed", formatSpeed(a.velocity))
                            InfoRow("Heading", a.trueTrack?.let { "${it.toInt()}° ${compassLabel(it)}" } ?: "—")
                            InfoRow("Vertical rate", a.verticalRate?.let { "${if (it >= 0) "+" else ""}${it.toInt()} m/s" } ?: "—")
                            InfoRow("Squawk", a.squawk ?: "—")
                            InfoRow("Position", if (a.hasPosition) "%.4f, %.4f".format(a.latitude, a.longitude) else "—")
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    SectionTitle("Spotter actions")
                    if (!s.isSignedIn) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Keep a logbook and get alerts", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("Sign in to log this sighting and to be notified when this aircraft comes back.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = onSignIn) { Text("Sign in") }
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { showLogDialog = true }, modifier = Modifier.weight(1f)) { Text("Log sighting") }
                            OutlinedButton(onClick = viewModel::addToWatchlist, enabled = s.watchedBy == null, modifier = Modifier.weight(1f)) {
                                Text(if (s.watchedBy == null) "Watch" else "Watching")
                            }
                        }
                        if (s.mySightings.isNotEmpty()) {
                            Spacer(Modifier.height(20.dp))
                            SectionTitle("Your sightings of this aircraft")
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    s.mySightings.forEach { InfoRow(formatDateTime(it.spottedAt), it.note.ifBlank { "no note" }) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }

    if (showLogDialog) {
        var note by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            title = { Text("Log sighting") },
            text = {
                Column {
                    Text("Add an optional note (weather, livery, where you saw it).", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 200) note = it },
                        label = { Text("Note") },
                        supportingText = { Text("${note.length}/200") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.logSighting(note); showLogDialog = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showLogDialog = false }) { Text("Cancel") } }
        )
    }
}
