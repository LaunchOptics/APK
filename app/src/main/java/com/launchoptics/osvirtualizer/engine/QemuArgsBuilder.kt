package com.launchoptics.osvirtualizer.engine

import com.launchoptics.osvirtualizer.data.GuestArch
import com.launchoptics.osvirtualizer.data.VmConfig
import java.io.File

data class VmSockets(val vncSocketPath: String, val monitorSocketPath: String)

/**
 * Builds the qemu-system-* command line for a [VmConfig].
 *
 * Display and input never touch a TCP port: QEMU's VNC server and human
 * monitor are both bound to Unix-domain sockets living in this app's
 * private files dir, matched on the client side by [com.launchoptics.osvirtualizer.vnc.RfbClient]
 * over an `android.net.LocalSocket`. That keeps the VM's control surface
 * unreachable from anything outside this process, no `INTERNET`-guarded
 * network path required.
 */
object QemuArgsBuilder {

    fun build(
        config: VmConfig,
        binary: File,
        firmware: FirmwarePaths,
        accel: AccelResult,
        sockets: VmSockets,
        vmDir: File,
    ): List<String> {
        val args = mutableListOf(binary.absolutePath)

        args += listOf("-name", config.name)
        args += listOf("-M", "${config.profile.qemuMachineType},accel=${accel.decision.qemuAccelArg}")
        args += listOf("-cpu", cpuModelFor(config, accel))
        args += listOf("-smp", config.cpuCores.toString())
        args += listOf("-m", config.memoryMb.toString())

        // Split pflash UEFI firmware: CODE read-only, VARS is this VM's private copy.
        args += listOf(
            "-drive", "if=pflash,format=raw,unit=0,file=${firmware.codePath},readonly=on",
            "-drive", "if=pflash,format=raw,unit=1,file=${firmware.varsPath}",
        )

        args += listOf("-drive", "file=${config.diskPath},if=virtio,format=qcow2,cache=writeback,discard=unmap")

        val installIso = File(vmDir, "install.iso")
        val bootOrder = if (installIso.exists()) "d" else "c"
        if (installIso.exists()) {
            args += listOf("-drive", "file=${installIso.absolutePath},media=cdrom,if=none,id=cd0")
            args += listOf("-device", "virtio-scsi-pci,id=scsi0")
            args += listOf("-device", "scsi-cd,drive=cd0,bus=scsi0.0")
        }
        args += listOf("-boot", "order=$bootOrder,menu=on")

        if (config.enableNetwork) {
            args += listOf("-netdev", "user,id=net0")
            args += listOf("-device", "virtio-net-pci,netdev=net0,mac=${config.macAddress}")
        } else {
            args += listOf("-nic", "none")
        }

        args += listOf("-device", "virtio-gpu-pci")
        args += listOf("-device", "virtio-keyboard-pci")
        args += listOf("-device", "virtio-tablet-pci")
        args += listOf("-display", "none")
        args += listOf("-vnc", "unix:${sockets.vncSocketPath}")
        args += listOf("-monitor", "unix:${sockets.monitorSocketPath},server,nowait")
        args += listOf("-rtc", "base=localtime")
        args += listOf("-no-reboot")
        args += listOf("-serial", "file:${File(vmDir, "serial.log").absolutePath}")

        return args
    }

    private fun cpuModelFor(config: VmConfig, accel: AccelResult): String =
        when {
            accel.decision == AccelDecision.KVM -> "host"
            config.profile.guestArch == GuestArch.AARCH64 -> "max"
            config.profile.guestArch == GuestArch.X86_64 -> "max"
            else -> "max"
        }
}
