package com.launchoptics.osvirtualizer.data

/**
 * The guest architecture/machine a [VmConfig] targets. This drives which
 * qemu-system-* binary is launched, which QEMU machine type and firmware are
 * used, and whether hardware acceleration is even possible.
 */
enum class VmProfile(
    val displayName: String,
    val qemuBinaryName: String,
    val qemuMachineType: String,
    val guestArch: GuestArch,
    val firmwareCodeAsset: String,
    val firmwareVarsAsset: String,
    val description: String,
) {
    /**
     * A 64-bit ARM "virt" board (Windows on ARM, ARM64 Linux distros, etc).
     * When the host device is itself arm64 and exposes /dev/kvm, QEMU can run
     * this profile with `-accel kvm`, executing guest instructions directly
     * on the host CPU via the kernel's KVM/pKVM hypervisor — this is the
     * genuinely near-native-performance path.
     *
     * This is deliberately the *only* profile the app offers. A guest whose
     * architecture doesn't match the host's (e.g. x86_64 on an arm64 phone)
     * can never use KVM and falls back to QEMU's TCG software translator,
     * which tops out around 10-20% of native speed for a whole emulated OS —
     * far short of "near native," so that path isn't worth shipping as a
     * real feature here. x86 *applications* are a separate, better-solved
     * problem: run them inside this ARM64 guest via a userspace translator
     * (FEX-Emu/Box64) or, for Windows, via Windows-on-ARM's own built-in
     * x86 translation (Prism) — both translate only app code while the
     * guest kernel and drivers stay fully native.
     */
    ARM64_VIRT(
        displayName = "ARM64 (Windows on ARM / ARM Linux)",
        qemuBinaryName = "qemu-system-aarch64",
        qemuMachineType = "virt",
        guestArch = GuestArch.AARCH64,
        firmwareCodeAsset = "QEMU_EFI_CODE.fd",
        firmwareVarsAsset = "QEMU_EFI_VARS.fd",
        description = "64-bit ARM \"virt\" machine. On an arm64 device with " +
            "/dev/kvm exposed, this boots with KVM hardware acceleration for " +
            "near-native performance; otherwise it falls back to multi-threaded TCG.",
    ),
}

/**
 * [AARCH64] is the only guest architecture the app ships a profile for (see
 * [VmProfile]); [X86_64] remains here purely so [com.launchoptics.osvirtualizer.engine.Accelerator]
 * can identify an x86_64 *host* (e.g. a Chromebook or the emulator) to explain
 * why KVM isn't available there either.
 */
enum class GuestArch { X86_64, AARCH64 }

/** How a VM should be accelerated; AUTO lets [com.launchoptics.osvirtualizer.engine.Accelerator] decide. */
enum class AccelMode { AUTO, FORCE_KVM, FORCE_TCG }
