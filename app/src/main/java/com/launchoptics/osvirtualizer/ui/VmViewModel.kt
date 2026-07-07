package com.launchoptics.osvirtualizer.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.launchoptics.osvirtualizer.OsVirtualizerApp
import com.launchoptics.osvirtualizer.data.AccelMode
import com.launchoptics.osvirtualizer.data.VmConfig
import com.launchoptics.osvirtualizer.data.VmProfile
import com.launchoptics.osvirtualizer.engine.Accelerator
import com.launchoptics.osvirtualizer.engine.IsoImporter
import com.launchoptics.osvirtualizer.engine.VmRuntimeState
import com.launchoptics.osvirtualizer.service.VmForegroundService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VmViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<OsVirtualizerApp>()
    private val isoImporter = IsoImporter(application)

    val vms: StateFlow<List<VmConfig>> = app.vmRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val runtimeStates: StateFlow<Map<Long, VmRuntimeState>> = app.qemuProcessManager.states

    val hostArch get() = Accelerator.hostArch
    val kvmAccessible get() = Accelerator.isKvmDeviceAccessible()

    fun createDraft(): VmConfig {
        val tempId = 0L
        return VmConfig(
            id = tempId,
            name = "New VM",
            profile = VmProfile.ARM64_VIRT,
            diskPath = "", // resolved to a real per-VM path on first save
        )
    }

    fun save(config: VmConfig, isoUri: Uri?, onSaved: (Long) -> Unit) {
        viewModelScope.launch {
            val id = app.vmRepository.save(config)
            val vmDir = app.vmRepository.vmDirectory(id)
            val resolved = if (config.diskPath.isBlank()) {
                config.copy(id = id, diskPath = app.vmRepository.defaultDiskPath(id))
            } else {
                config.copy(id = id)
            }
            if (resolved != config || config.id == 0L) {
                app.vmRepository.save(resolved)
            }
            isoUri?.let { isoImporter.import(it, vmDir) }
            onSaved(id)
        }
    }

    fun delete(config: VmConfig) {
        viewModelScope.launch {
            if (isRunning(config.id)) app.qemuProcessManager.stop(config.id)
            app.vmRepository.delete(config)
            app.vmRepository.vmDirectory(config.id).deleteRecursively()
        }
    }

    fun start(vmId: Long) = VmForegroundService.start(app, vmId)

    fun stop(vmId: Long) = VmForegroundService.stop(app, vmId)

    fun isRunning(vmId: Long): Boolean = app.qemuProcessManager.isRunning(vmId)

    fun vncSocketPathFor(vmId: Long): String? =
        (runtimeStates.value[vmId] as? VmRuntimeState.Running)?.sockets?.vncSocketPath

    suspend fun get(vmId: Long): VmConfig? = app.vmRepository.get(vmId)

    fun isoAttached(vmId: Long) = isoImporter.isoAttached(app.vmRepository.vmDirectory(vmId))

    fun clearIso(vmId: Long) = isoImporter.removeIso(app.vmRepository.vmDirectory(vmId))
}
