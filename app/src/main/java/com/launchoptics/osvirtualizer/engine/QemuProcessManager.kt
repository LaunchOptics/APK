package com.launchoptics.osvirtualizer.engine

import android.content.Context
import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.util.Log
import com.launchoptics.osvirtualizer.data.VmConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

private const val TAG = "QemuProcessManager"

/**
 * Owns the lifecycle of running qemu-system-* processes: one per VM id,
 * launched via [ProcessBuilder] against the binary resolved by
 * [QemuBinaryResolver]. There is no JNI/native bridge — QEMU runs as an
 * ordinary child process of the app, exactly as it would on desktop Linux,
 * which is what lets the KVM acceleration path reach genuinely native
 * instruction execution: this process is just the one issuing `ioctl(KVM_RUN)`.
 */
class QemuProcessManager(private val context: Context) {

    private data class RunningVm(val process: Process, val monitorSocketPath: String)

    private val running = java.util.concurrent.ConcurrentHashMap<Long, RunningVm>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _states = MutableStateFlow<Map<Long, VmRuntimeState>>(emptyMap())
    val states: StateFlow<Map<Long, VmRuntimeState>> = _states.asStateFlow()

    private val binaryResolver = QemuBinaryResolver(context)
    private val firmwareManager = FirmwareManager(context)
    private val diskImageManager = DiskImageManager(context)

    fun runtimeState(vmId: Long): VmRuntimeState = _states.value[vmId] ?: VmRuntimeState.Stopped

    suspend fun start(config: VmConfig, vmDir: File): VmRuntimeState = withContext(Dispatchers.IO) {
        if (running.containsKey(config.id)) return@withContext _states.value[config.id] ?: VmRuntimeState.Stopped

        setState(config.id, VmRuntimeState.Starting)
        try {
            if (!diskImageManager.diskExists(config.diskPath)) {
                diskImageManager.createQcow2(config.diskPath, config.diskSizeGb)
            }

            val binary = binaryResolver.resolve(config.profile)
            val firmware = firmwareManager.ensureFirmware(config.profile, vmDir)
            val accel = Accelerator.decide(config.profile.guestArch, config.accelMode)

            val vncSocket = File(vmDir, "vnc.sock")
            val monitorSocket = File(vmDir, "monitor.sock")
            vncSocket.delete()
            monitorSocket.delete()
            val sockets = VmSockets(vncSocket.absolutePath, monitorSocket.absolutePath)

            val args = QemuArgsBuilder.build(config, binary, firmware, accel, sockets, vmDir)
            Log.i(TAG, "Launching VM ${config.id}: ${args.joinToString(" ")}")

            val process = ProcessBuilder(args)
                .redirectErrorStream(true)
                .directory(vmDir)
                .start()

            running[config.id] = RunningVm(process, sockets.monitorSocketPath)

            scope.launch {
                val logFile = File(vmDir, "qemu.log")
                process.inputStream.bufferedReader().useLines { lines ->
                    logFile.outputStream().bufferedWriter().use { writer ->
                        for (line in lines) writer.appendLine(line)
                    }
                }
            }

            scope.launch {
                val exitCode = process.waitFor()
                running.remove(config.id)
                Log.i(TAG, "VM ${config.id} exited with code $exitCode")
                setState(
                    config.id,
                    if (exitCode == 0) VmRuntimeState.Stopped else VmRuntimeState.Error("qemu exited with code $exitCode"),
                )
            }

            // Give QEMU a moment to bind its VNC socket before callers try to connect.
            val socketReady = withTimeoutOrNull(5_000) {
                while (!vncSocket.exists()) delay(50)
                true
            }
            if (socketReady == null) {
                Log.w(TAG, "VNC socket for VM ${config.id} did not appear within 5s")
            }

            val result = VmRuntimeState.Running(accel, sockets)
            setState(config.id, result)
            result
        } catch (e: Exception) {
            val result = VmRuntimeState.Error(e.message ?: e.toString())
            setState(config.id, result)
            result
        }
    }

    suspend fun stop(vmId: Long, graceMillis: Long = 5_000) = withContext(Dispatchers.IO) {
        val vm = running[vmId] ?: return@withContext
        setState(vmId, VmRuntimeState.Stopping)
        val sentQuit = sendMonitorCommand(vm.monitorSocketPath, "system_powerdown\n")
        if (sentQuit) {
            withTimeoutOrNull(graceMillis) {
                while (running.containsKey(vmId)) delay(100)
            }
        }
        running[vmId]?.process?.let {
            sendMonitorCommand(vm.monitorSocketPath, "quit\n")
            delay(500)
            if (it.isAlive) it.destroyForcibly()
        }
        running.remove(vmId)
        setState(vmId, VmRuntimeState.Stopped)
    }

    fun isRunning(vmId: Long): Boolean = running.containsKey(vmId)

    private fun sendMonitorCommand(socketPath: String, command: String): Boolean =
        try {
            LocalSocket().use { socket ->
                socket.connect(LocalSocketAddress(socketPath, LocalSocketAddress.Namespace.FILESYSTEM))
                socket.outputStream.write(command.toByteArray())
                socket.outputStream.flush()
            }
            true
        } catch (e: java.io.IOException) {
            Log.w(TAG, "Monitor command '$command' failed: ${e.message}")
            false
        }

    private fun setState(vmId: Long, state: VmRuntimeState) {
        _states.update { it + (vmId to state) }
    }
}
