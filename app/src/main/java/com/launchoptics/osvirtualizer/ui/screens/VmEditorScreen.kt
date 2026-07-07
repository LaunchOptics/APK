package com.launchoptics.osvirtualizer.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.launchoptics.osvirtualizer.data.AccelMode
import com.launchoptics.osvirtualizer.data.VmConfig
import com.launchoptics.osvirtualizer.ui.VmViewModel
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack

@Composable
fun VmEditorScreen(viewModel: VmViewModel, vmId: Long?, onDone: () -> Unit) {
    var draft by remember { mutableStateOf<VmConfig?>(null) }
    var pickedIso by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(vmId) {
        draft = if (vmId != null) viewModel.get(vmId) else viewModel.createDraft()
    }

    val isoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pickedIso = uri
    }

    val current = draft ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (vmId == null) "New ARM64 VM" else "Edit VM") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            OutlinedTextField(
                value = current.name,
                onValueChange = { draft = current.copy(name = it) },
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer()

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(current.profile.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(current.profile.description, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Spacer()

            NumberField("Memory (MB)", current.memoryMb) { draft = current.copy(memoryMb = it) }
            Spacer()
            NumberField("CPU cores", current.cpuCores) { draft = current.copy(cpuCores = it) }
            Spacer()
            NumberField("Disk size (GB)", current.diskSizeGb) { draft = current.copy(diskSizeGb = it) }

            Spacer()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Enable network", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = current.enableNetwork,
                    onCheckedChange = { draft = current.copy(enableNetwork = it) },
                )
            }

            Spacer()

            Text("Acceleration", style = MaterialTheme.typography.titleMedium)
            AccelOption(current, AccelMode.AUTO, "Automatic (recommended)") { draft = current.copy(accelMode = it) }
            AccelOption(current, AccelMode.FORCE_KVM, "Force KVM") { draft = current.copy(accelMode = it) }
            AccelOption(current, AccelMode.FORCE_TCG, "Force TCG (software)") { draft = current.copy(accelMode = it) }

            Spacer()

            Text("Boot/install ISO", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                TextButton(onClick = { isoLauncher.launch(arrayOf("*/*")) }) {
                    Text(if (pickedIso != null || (vmId != null && viewModel.isoAttached(vmId))) "Change ISO…" else "Choose ISO…")
                }
                if (vmId != null && viewModel.isoAttached(vmId)) {
                    TextButton(onClick = { viewModel.clearIso(vmId) }) { Text("Remove ISO") }
                }
            }

            Spacer()

            TextButton(
                onClick = {
                    viewModel.save(current, pickedIso) { onDone() }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }
}

@Composable
private fun AccelOption(current: VmConfig, mode: AccelMode, label: String, onSelect: (AccelMode) -> Unit) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        RadioButton(selected = current.accelMode == mode, onClick = { onSelect(mode) })
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun NumberField(label: String, value: Int, onChange: (Int) -> Unit) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { text -> text.toIntOrNull()?.let(onChange) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Spacer() = androidx.compose.foundation.layout.Spacer(
    modifier = Modifier.height(12.dp),
)
