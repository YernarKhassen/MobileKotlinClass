package kz.khasen.skyspotter.ui.profile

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
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.khasen.skyspotter.data.auth.AuthState
import kz.khasen.skyspotter.ui.AppViewModelProvider
import kz.khasen.skyspotter.ui.components.EmptyState
import kz.khasen.skyspotter.ui.components.ErrorState
import kz.khasen.skyspotter.ui.components.InfoRow
import kz.khasen.skyspotter.ui.components.LoadingState
import kz.khasen.skyspotter.ui.components.SectionTitle
import kz.khasen.skyspotter.ui.components.StatTile
import kz.khasen.skyspotter.ui.components.formatRelativeTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    authState: AuthState,
    onSignIn: () -> Unit,
    onSignUp: () -> Unit,
    onSignOut: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbarHostState.showSnackbar(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (authState is AuthState.SignedIn) "Profile" else "Account") },
                actions = { IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = "Settings") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        when (val s = state) {
            ProfileUiState.Loading -> LoadingState("Loading…", Modifier.padding(innerPadding))
            ProfileUiState.Guest -> EmptyState(
                title = "You're browsing as a guest",
                subtitle = "Guests see the live radar and aircraft details. An account adds a logbook, a watchlist with alerts, cloud backup and a profile.",
                modifier = Modifier.padding(innerPadding),
                action = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onSignIn) { Text("Sign in") }
                        OutlinedButton(onClick = onSignUp) { Text("Create account") }
                    }
                }
            )
            is ProfileUiState.Error -> Column(modifier = Modifier.padding(innerPadding)) {
                ErrorState(title = "Profile unavailable", message = s.message, onRetry = null, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { confirmSignOut = true }, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text("Sign out") }
            }
            is ProfileUiState.Loaded -> Column(modifier = Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                Text(s.profile.displayName.ifBlank { "Spotter" }, style = MaterialTheme.typography.headlineSmall)
                Text(s.profile.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("${s.localSightings}", "sightings", Modifier.weight(1f))
                    StatTile("${s.profile.sightingsSynced}", "in cloud", Modifier.weight(1f))
                    StatTile("${s.unsynced}", "pending", Modifier.weight(1f))
                }
                Spacer(Modifier.height(20.dp))
                SectionTitle("Account (from Firestore)")
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        InfoRow("Home city", s.profile.homeCity.ifBlank { "—" })
                        InfoRow("Member since", formatRelativeTime(s.profile.createdAt))
                        InfoRow("Last cloud sync", formatRelativeTime(s.profile.lastSyncAt ?: 0))
                        InfoRow("User ID", s.profile.uid.take(8) + "…")
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { editing = true }, enabled = !s.isSaving, modifier = Modifier.weight(1f)) { Text("Edit profile") }
                    OutlinedButton(onClick = viewModel::syncNow, modifier = Modifier.weight(1f)) { Text("Sync logbook") }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { confirmSignOut = true }, modifier = Modifier.fillMaxWidth()) { Text("Sign out", color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    val loaded = state as? ProfileUiState.Loaded
    if (editing && loaded != null) {
        var name by rememberSaveable { mutableStateOf(loaded.profile.displayName) }
        var city by rememberSaveable { mutableStateOf(loaded.profile.homeCity) }
        val nameError = if (name.trim().length < 2) "Name is too short" else null
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Edit profile") },
            text = {
                Column {
                    OutlinedTextField(value = name, onValueChange = { if (it.length <= 40) name = it }, label = { Text("Display name") }, singleLine = true, isError = nameError != null, supportingText = nameError?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = city, onValueChange = { if (it.length <= 40) city = it }, label = { Text("Home city") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.updateProfile(name, city); editing = false }, enabled = nameError == null) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } }
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("Your logbook stays on this device. Unsynced sightings are kept and will upload next time you sign in.") },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Sign out", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } }
        )
    }
}
