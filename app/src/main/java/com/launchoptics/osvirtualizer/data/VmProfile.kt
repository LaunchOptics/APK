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
     * A generic 64-bit PC: BIOS/UEFI boot, i440fx/q35 chipset. Runs any x86_64
     * ISO (mainstream Linux distros, legacy Windows, BSDs, ReactOS, etc).
     *
     * Host devices in the field are essentially all arm64, so this profile
     * can never use KVM (the guest and host instruction sets differ) and
     * always falls back to QEMU's TCG dynamic binary translator. It works
     * everywhere but is CPU-emulation-bound, not "near native."
     */
    X86_64_PC(
        displayName = "x86_64 PC (BIOS/UEFI)",
        qemuBinaryName = "qemu-system-x86_64",
        qemuMachineType = "q35",
        guestArch = GuestArch.X86_64,
        firmwareCodeAsset = "OVMF_CODE.fd",
        firmwareVarsAsset = "OVMF_VARS.fd",
        description = "Standard 64-bit PC. Runs x86_64 Linux/Windows/BSD ISOs via " +
            "software CPU emulation (TCG) — broadly compatible, but not " +
            "hardware-accelerated on ARM Android hardware.",
    ),

    /**
     * A 64-bit ARM "virt" board (Windows on ARM, ARM64 Linux distros, etc).
     * When the host device is itself arm64 and exposes /dev/kvm, QEMU can run
     * this profile with `-accel kvm`, executing guest instructions directly
     * on the host CPU via the kernel's KVM/pKVM hypervisor — this is the
     * genuinely near-native-performance path.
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

enum class GuestArch { X86_64, AARCH64 }

/** How a VM should be accelerated; AUTO lets [com.launchoptics.osvirtualizer.engine.Accelerator] decide. */
enum class AccelMode { AUTO, FORCE_KVM, FORCE_TCG }
