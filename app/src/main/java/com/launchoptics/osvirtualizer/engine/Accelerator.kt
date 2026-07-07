package com.launchoptics.osvirtualizer.engine

import android.os.Build
import com.launchoptics.osvirtualizer.data.AccelMode
import com.launchoptics.osvirtualizer.data.GuestArch
import java.io.File

enum class AccelDecision(val qemuAccelArg: String, val isNearNative: Boolean) {
    /** Host executes guest instructions directly via the kernel's KVM/pKVM hypervisor. */
    KVM("kvm", isNearNative = true),

    /** Guest instructions are dynamically translated in software; functional but not native speed. */
    TCG_MULTI("tcg,thread=multi", isNearNative = false),
}

data class AccelResult(
    val decision: AccelDecision,
    val reason: String,
)

/**
 * Decides whether a VM can be hardware-accelerated with KVM.
 *
 * KVM acceleration is only possible when the guest architecture matches the
 * host CPU's own architecture (QEMU/KVM cannot use the host MMU/CPU to run a
 * *different* instruction set) *and* the kernel exposes `/dev/kvm` to this
 * app. On stock Android, `/dev/kvm` is normally only present on arm64
 * devices that ship pKVM (Android 13+ Virtualization Framework devices,
 * e.g. Pixel 6 and newer) or on the emulator/Chromebooks — most phones do
 * not expose it, in which case we transparently fall back to TCG.
 */
object Accelerator {

    val hostArch: GuestArch? by lazy {
        when {
            Build.SUPPORTED_ABIS.any { it == "arm64-v8a" } -> GuestArch.AARCH64
            Build.SUPPORTED_ABIS.any { it == "x86_64" } -> GuestArch.X86_64
            else -> null
        }
    }

    private val kvmDevice = File("/dev/kvm")

    fun isKvmDeviceAccessible(): Boolean =
        try {
            kvmDevice.exists() && kvmDevice.canRead() && kvmDevice.canWrite()
        } catch (_: SecurityException) {
            false
        }

    fun decide(guestArch: GuestArch, requested: AccelMode): AccelResult {
        if (requested == AccelMode.FORCE_TCG) {
            return AccelResult(AccelDecision.TCG_MULTI, "TCG forced by VM settings")
        }

        val sameArch = hostArch == guestArch
        val kvmAvailable = sameArch && isKvmDeviceAccessible()

        return when {
            requested == AccelMode.FORCE_KVM && !kvmAvailable ->
                AccelResult(
                    AccelDecision.TCG_MULTI,
                    "KVM was forced but is unavailable (" +
                        (if (!sameArch) "guest arch $guestArch != host arch $hostArch" else "/dev/kvm not accessible") +
                        "); falling back to TCG",
                )

            kvmAvailable ->
                AccelResult(AccelDecision.KVM, "Host is $hostArch, guest is $guestArch, /dev/kvm accessible")

            !sameArch ->
                AccelResult(
                    AccelDecision.TCG_MULTI,
                    "Guest arch $guestArch differs from host arch $hostArch — KVM is impossible, using software TCG",
                )

            else ->
                AccelResult(
                    AccelDecision.TCG_MULTI,
                    "/dev/kvm is not accessible on this device — using software TCG",
                )
        }
    }
}
