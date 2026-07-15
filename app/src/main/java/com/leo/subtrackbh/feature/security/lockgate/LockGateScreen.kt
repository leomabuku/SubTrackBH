package com.leo.subtrackbh.feature.security.lockgate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.ui.components.LoadingState

@Composable
fun LockGateScreen(
    viewModel: LockGateViewModel,
    onUnlockSuccess: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.unlocked) {
        if (state.unlocked) {
            viewModel.consumeUnlocked()
            onUnlockSuccess()
        }
    }

    if (!state.loaded) {
        LoadingState("Checking security")
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("SubTrack BH", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = if (state.hasPin) "Enter admin PIN to unlock" else "Create an admin PIN to protect startup",
                    style = MaterialTheme.typography.bodyLarge
                )
                OutlinedTextField(
                    value = state.pin,
                    onValueChange = viewModel::onPinChange,
                    label = { Text(if (state.hasPin) "PIN" else "New PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
                if (!state.hasPin) {
                    OutlinedTextField(
                        value = state.confirmPin,
                        onValueChange = viewModel::onConfirmPinChange,
                        label = { Text("Confirm PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
                if (state.errorMessage != null) {
                    Text(state.errorMessage ?: "", color = MaterialTheme.colorScheme.error)
                }
                Button(onClick = viewModel::unlockOrCreatePin) {
                    Text(if (state.hasPin) "Unlock" else "Create PIN")
                }
            }
        }
    }
}
