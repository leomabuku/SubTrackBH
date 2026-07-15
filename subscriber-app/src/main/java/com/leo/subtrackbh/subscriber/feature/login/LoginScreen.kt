package com.leo.subtrackbh.subscriber.feature.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.leo.subtrackbh.subscriber.auth.GoogleCredentialClient
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    onLoginSuccess: (Long) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val activity = LocalContext.current.findActivity()
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.unlockedSubscriberId) {
        state.unlockedSubscriberId?.let {
            onLoginSuccess(it)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(modifier = Modifier.widthIn(max = 420.dp)) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("SubTrack BH Subscriber", style = MaterialTheme.typography.headlineSmall)
                Text("Use the Google email linked to your subscriber profile.")
                Button(
                    onClick = {
                        if (activity != null) scope.launch {
                            runCatching { GoogleCredentialClient.requestIdToken(activity) }
                                .onSuccess(viewModel::signInWithGoogle)
                                .onFailure { viewModel.onGoogleSignInError(it.message ?: "Google sign-in cancelled") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isCloudBusy
                ) { Text(if (state.isCloudBusy) "Connecting…" else "Continue with Google") }

                Text("Offline fallback", style = MaterialTheme.typography.labelLarge)
                
                if (state.changeRequiredSubscriberId == null) {
                    OutlinedTextField(
                        value = state.phoneNumber,
                        onValueChange = viewModel::onPhoneChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Phone number") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = state.pin,
                        onValueChange = viewModel::onPinChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    Button(onClick = viewModel::login, modifier = Modifier.fillMaxWidth()) {
                        Text("Login")
                    }
                } else {
                    Text("Please set a new PIN for your account.")
                    OutlinedTextField(
                        value = state.newPin,
                        onValueChange = viewModel::onNewPinChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("New PIN") },
                        visualTransformation = PasswordVisualTransformation()
                    )
                    OutlinedTextField(
                        value = state.confirmPin,
                        onValueChange = viewModel::onConfirmPinChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation()
                    )
                    Button(onClick = viewModel::saveNewPin, modifier = Modifier.fillMaxWidth()) {
                        Text("Save PIN & Enter")
                    }
                }
                
                state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
