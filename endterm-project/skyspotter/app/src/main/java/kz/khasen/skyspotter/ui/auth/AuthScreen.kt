package kz.khasen.skyspotter.ui.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.khasen.skyspotter.ui.AppViewModelProvider
import kz.khasen.skyspotter.ui.components.InlineBanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    startInSignUp: Boolean,
    onBack: () -> Unit,
    onAuthenticated: () -> Unit,
    viewModel: AuthViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.setMode(startInSignUp) }
    LaunchedEffect(state.success) { if (state.success) onAuthenticated() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isSignUp) "Create account" else "Sign in") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(selected = !state.isSignUp, onClick = { viewModel.setMode(false) }, shape = SegmentedButtonDefaults.itemShape(0, 2), label = { Text("Sign in") })
                SegmentedButton(selected = state.isSignUp, onClick = { viewModel.setMode(true) }, shape = SegmentedButtonDefaults.itemShape(1, 2), label = { Text("Sign up") })
            }
            Spacer(Modifier.height(16.dp))

            if (state.error != null) {
                InlineBanner(state.error!!, isError = true)
                Spacer(Modifier.height(12.dp))
            }

            if (state.isSignUp) {
                OutlinedTextField(
                    value = state.displayName, onValueChange = viewModel::onName, label = { Text("Display name") }, singleLine = true,
                    isError = state.nameError != null, supportingText = state.nameError?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = state.homeCity, onValueChange = viewModel::onCity, label = { Text("Home city") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }
            OutlinedTextField(
                value = state.email, onValueChange = viewModel::onEmail, label = { Text("Email") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                isError = state.emailError != null, supportingText = state.emailError?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.password, onValueChange = viewModel::onPassword, label = { Text("Password") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                isError = state.passwordError != null, supportingText = state.passwordError?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth()
            )
            if (state.isSignUp) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.confirmPassword, onValueChange = viewModel::onConfirm, label = { Text("Confirm password") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    isError = state.confirmError != null, supportingText = state.confirmError?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(24.dp))
            Button(onClick = viewModel::submit, enabled = state.canSubmit, modifier = Modifier.fillMaxWidth()) {
                if (state.isSubmitting) CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                else Text(if (state.isSignUp) "Create account" else "Sign in")
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Your session is kept on this device until you sign out.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
