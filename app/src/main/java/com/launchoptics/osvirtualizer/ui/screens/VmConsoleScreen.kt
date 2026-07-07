package com.launchoptics.osvirtualizer.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.launchoptics.osvirtualizer.engine.VmRuntimeState
import com.launchoptics.osvirtualizer.ui.VmViewModel
import com.launchoptics.osvirtualizer.ui.components.AccelBadge
import com.launchoptics.osvirtualizer.vnc.VncView

@Composable
fun VmConsoleScreen(viewModel: VmViewModel, vmId: Long, onBack: () -> Unit) {
    val states by viewModel.runtimeStates.collectAsStateWithLifecycle()
    val state = states[vmId] ?: VmRuntimeState.Stopped

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Console") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.stop(vmId) }) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop")
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                is VmRuntimeState.Running -> VncView(
                    socketPath = state.sockets.vncSocketPath,
                    modifier = Modifier.fillMaxSize(),
                )
                is VmRuntimeState.Starting -> CenteredStatus("Starting VM…")
                is VmRuntimeState.Stopping -> CenteredStatus("Stopping VM…")
                is VmRuntimeState.Error -> CenteredStatus("Error: ${state.message}")
                VmRuntimeState.Stopped -> CenteredStatus("VM is stopped")
            }
            if (state is VmRuntimeState.Running) {
                Box(modifier = Modifier.padding(12.dp)) {
                    AccelBadge(state)
                }
            }
        }
    }
}

@Composable
private fun CenteredStatus(text: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        CircularProgressIndicator()
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
