package com.launchoptics.osvirtualizer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.launchoptics.osvirtualizer.R
import com.launchoptics.osvirtualizer.data.VmConfig
import com.launchoptics.osvirtualizer.engine.VmRuntimeState
import com.launchoptics.osvirtualizer.ui.VmViewModel
import com.launchoptics.osvirtualizer.ui.components.AccelBadge

@Composable
fun VmListScreen(
    viewModel: VmViewModel,
    onOpenVm: (Long) -> Unit,
    onEditVm: (Long) -> Unit,
    onNewVm: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val vms by viewModel.vms.collectAsStateWithLifecycle()
    val runtimeStates by viewModel.runtimeStates.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.vm_list_title)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNewVm) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.vm_new))
            }
        },
    ) { padding ->
        if (vms.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.vm_list_empty), style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = padding.calculateTopPadding() + 16.dp,
                    end = 16.dp,
                    bottom = 16.dp,
                ),
            ) {
                items(vms, key = { it.id }) { vm ->
                    VmRow(
                        vm = vm,
                        state = runtimeStates[vm.id] ?: VmRuntimeState.Stopped,
                        onOpen = { onOpenVm(vm.id) },
                        onEdit = { onEditVm(vm.id) },
                        onDelete = { viewModel.delete(vm) },
                        onStart = { viewModel.start(vm.id) },
                        onStop = { viewModel.stop(vm.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun VmRow(
    vm: VmConfig,
    state: VmRuntimeState,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(vm.name, style = MaterialTheme.typography.titleMedium)
                    Text(vm.profile.displayName, style = MaterialTheme.typography.bodyMedium)
                }
                Row {
                    when (state) {
                        is VmRuntimeState.Running -> IconButton(onClick = onStop) {
                            Icon(Icons.Filled.Stop, contentDescription = "Stop")
                        }
                        is VmRuntimeState.Starting, is VmRuntimeState.Stopping -> { }
                        else -> IconButton(onClick = onStart) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Start")
                        }
                    }
                    IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit") }
                    IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                }
            }
            AccelBadge(state)
            if (state is VmRuntimeState.Running || state is VmRuntimeState.Starting) {
                Row(modifier = Modifier.padding(top = 8.dp)) {
                    TextButton(onClick = onOpen) { Text("Open console") }
                }
            }
        }
    }
}
