package com.launchoptics.osvirtualizer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.launchoptics.osvirtualizer.ui.VmViewModel

@Composable
fun SettingsScreen(viewModel: VmViewModel, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Host CPU architecture", style = MaterialTheme.typography.titleMedium)
                    Text(viewModel.hostArch?.name ?: "unknown", style = MaterialTheme.typography.bodyLarge)
                }
            }

            androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 16.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("/dev/kvm accessible", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (viewModel.kvmAccessible) "Yes — ARM64 VMs get near-native KVM acceleration" else "No",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (!viewModel.kvmAccessible) {
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 8.dp))
                        Text(
                            "Most phones don't expose /dev/kvm out of the box; this normally " +
                                "requires a custom kernel build with KVM enabled (and root) on " +
                                "non-Pixel devices. VMs will still run, via software (TCG) " +
                                "emulation, just not at near-native speed.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}
