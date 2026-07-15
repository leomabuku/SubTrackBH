package com.leo.subtrackbh.feature.subscriberportal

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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun SubscriberLoginScreen(
    viewModel: SubscriberLoginViewModel,
    onBack: () -> Unit,
    onUnlocked: (Long) -> Unit
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.unlockedSubscriberId) {
        state.unlockedSubscriberId?.let {
            viewModel.consumeUnlocked()
            onUnlocked(it)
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
                Text("Subscriber Login", style = MaterialTheme.typography.headlineSmall)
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
                        Text("View My Account")
                    }
                } else {
                    Text("Create your own PIN before viewing your account.")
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
                        Text("Save PIN")
                    }
                }
                state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                    Text("Back")
                }
            }
        }
    }
}
