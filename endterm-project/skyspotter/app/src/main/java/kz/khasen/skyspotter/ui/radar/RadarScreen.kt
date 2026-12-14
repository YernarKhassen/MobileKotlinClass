package kz.khasen.skyspotter.ui.radar

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.khasen.skyspotter.notifications.NotificationHelper
import kz.khasen.skyspotter.ui.AppViewModelProvider
import kz.khasen.skyspotter.ui.components.CategoryBadge
import kz.khasen.skyspotter.ui.components.EmptyState
import kz.khasen.skyspotter.ui.components.ErrorState
import kz.khasen.skyspotter.ui.components.InlineBanner
import kz.khasen.skyspotter.ui.components.LoadingState
import kz.khasen.skyspotter.ui.components.formatAltitude
import kz.khasen.skyspotter.ui.components.formatDistance
import kz.khasen.skyspotter.ui.components.formatRelativeTime
import kz.khasen.skyspotter.ui.components.formatSpeed
import kz.khasen.skyspotter.model.compassLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarScreen(
    onAircraftClick: (String) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: RadarViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasPermission(context)) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Radar · ${state.settings.cityName}")
                        Text(
                            "${state.settings.radiusKm.toInt()} km radius · updated ${formatRelativeTime(state.meta?.lastFetchAt ?: 0)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = "Settings") }
                    IconButton(onClick = { viewModel.refresh() }, enabled = !state.isRefreshing) { Icon(Icons.Default.Refresh, contentDescription = "Refresh") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (state.isRefreshing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            when {
                state.initialLoading -> LoadingState("Scanning the sky over ${state.settings.cityName}…")
                !state.hasCache && state.lastError != null -> ErrorState(
                    title = "Couldn't reach OpenSky",
                    message = state.lastError!!,
                    onRetry = if (state.errorRetryable) ({ viewModel.refresh() }) else null
                )
                else -> RadarContent(state = state, onAircraftClick = onAircraftClick, viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RadarContent(state: RadarUiState, onAircraftClick: (String) -> Unit, viewModel: RadarViewModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.lastError != null) {
            item(key = "banner") {
                InlineBanner(
                    text = state.lastError,
                    isError = true,
                    actionLabel = if (state.errorRetryable) "Retry" else "Dismiss",
                    onAction = { if (state.errorRetryable) viewModel.refresh() else viewModel.dismissError() }
                )
            }
        } else if (state.isOffline) {
            item(key = "offline") {
                InlineBanner(text = "Offline — showing cached radar from ${formatRelativeTime(state.meta?.lastFetchAt ?: 0)}", isError = false)
            }
        }
        item(key = "search") {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Callsign, country or ICAO24") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) IconButton(onClick = { viewModel.onQueryChange("") }) { Icon(Icons.Default.Clear, contentDescription = "Clear") }
                }
            )
        }
        item(key = "filters") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RadarFilter.entries.forEach { f ->
                    FilterChip(selected = state.filter == f, onClick = { viewModel.onFilterChange(f) }, label = { Text(f.label) })
                }
            }
        }
        item(key = "sort") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                RadarSort.entries.forEachIndexed { index, s ->
                    SegmentedButton(
                        selected = state.sort == s,
                        onClick = { viewModel.onSortChange(s) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = RadarSort.entries.size),
                        label = { Text(s.label) }
                    )
                }
            }
        }
        item(key = "count") {
            Text(
                "${state.rows.size} of ${state.totalCount} aircraft",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (state.rows.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    title = if (state.totalCount == 0) "Clear skies" else "No aircraft match",
                    subtitle = if (state.totalCount == 0) "No aircraft reported within ${state.settings.radiusKm.toInt()} km right now. Try a bigger radius in settings or refresh in a minute." else "Try another filter or search."
                )
            }
        }
        items(state.rows, key = { it.aircraft.icao24 }) { row ->
            AircraftCard(row = row, onClick = { onAircraftClick(row.aircraft.icao24) })
        }
    }
}

@Composable
private fun AircraftCard(row: RadarRow, onClick: () -> Unit) {
    val a = row.aircraft
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = if (a.isEmergency) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface)
    ) {
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(a.displayName, style = MaterialTheme.typography.titleMedium)
                    CategoryBadge(a.category)
                    if (a.isEmergency) Text("SQUAWK ${a.squawk}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "${a.originCountry} · ${a.icao24.uppercase()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (a.onGround) "On ground" else "${formatAltitude(a.altitudeMeters)} · ${formatSpeed(a.velocity)} · heading ${compassLabel(a.trueTrack)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(formatDistance(row.distanceKm), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text("away", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
