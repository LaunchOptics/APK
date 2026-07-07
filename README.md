# OS Virtualizer

An Android app that boots a full 64-bit ARM guest OS (Windows on ARM, ARM
Linux distros, etc.) inside a real QEMU virtual machine, using KVM hardware
acceleration for genuinely near-native performance when the device exposes
it.

## Why only ARM64 guests?

The app deliberately ships **one** VM profile — a 64-bit ARM `virt` machine
— instead of also offering a generic x86_64 PC profile. KVM can only
accelerate a guest whose instruction set matches the host CPU's; since
essentially every Android device is arm64, an ARM64 guest is the only one
that can ever hit KVM's near-native speed. An x86_64 guest on that same
hardware has no choice but QEMU's TCG software translator, which tops out
around 10-20% of native speed for a whole emulated OS — not worth shipping
as a headline feature.

If you want to run x86 **applications** (Steam games, Windows programs),
the better-performing path is to run them *inside* this ARM64 guest via a
userspace translator — [FEX-Emu](https://github.com/FEX-Emu/FEX) or
[Box64](https://github.com/ptitSeb/box64) for Linux binaries, or Windows on
ARM's own built-in x86 translation (Prism) for Windows apps — since only the
application code gets translated while the guest kernel, drivers, and GPU
stack stay fully native. That's a good next feature; it isn't built yet.

## Architecture

```
app/
  src/main/java/.../data/     VmConfig (Room entity), VmProfile, VmRepository
  src/main/java/.../engine/   Accelerator (KVM detection), QemuArgsBuilder,
                              QemuBinaryResolver, QemuProcessManager,
                              DiskImageManager, FirmwareManager, IsoImporter
  src/main/java/.../service/  VmForegroundService — keeps QEMU alive in the background
  src/main/java/.../vnc/      RfbClient (hand-rolled RFB/VNC client) + VncView (Compose)
  src/main/java/.../ui/       VM list / editor / console / settings screens (Compose)
  src/main/jniLibs/           Where the real qemu-system-aarch64 + qemu-img binaries land
  src/main/assets/firmware/   Where the UEFI firmware pair lands
scripts/
  build-qemu.sh               Cross-compiles QEMU from source via the Android NDK
  fetch-firmware.sh           Fetches the AAVMF/edk2 UEFI firmware pair
.github/workflows/
  android-build.yml           CI: runs both scripts, then assembles the APK
```

QEMU runs as an ordinary child process (`ProcessBuilder`), not through a JNI
bridge — this is what lets the KVM acceleration path reach real native
instruction execution, since the app process itself is just the one issuing
`ioctl(KVM_RUN)`. Display and input travel over QEMU's built-in VNC server,
bound to a Unix-domain socket in the app's private storage (never a TCP
port), which a small hand-rolled RFB client in `vnc/RfbClient.kt` renders
into a Compose view and forwards touch input over.

## Acceleration: how "near-native" actually gets decided

`engine/Accelerator.kt` checks two things at VM start:

1. Does the host device's ABI match the guest's (arm64-v8a)?
2. Is `/dev/kvm` present and accessible to this app?

Both have to be true for KVM; otherwise the VM falls back to multi-threaded
TCG automatically (see the Settings screen for a live readout of both
checks on your device). In practice:

- **Pixel 6 and newer** (Android 13+, ships pKVM/AVF): KVM works out of the box.
- **Most other phones** (including e.g. a stock OnePlus 13): `/dev/kvm`
  isn't exposed by the OEM even though the SoC's silicon supports ARM
  virtualization extensions — this is a kernel-config/SELinux-policy
  decision, not a hardware limitation. Root + a custom kernel with
  `CONFIG_KVM` enabled is the way to unlock it.
- **Chromebooks / the Android emulator on an x86_64 host**: the guest arch
  (arm64) won't match the host, so it's TCG regardless of `/dev/kvm`.

## Building

QEMU binaries and UEFI firmware are **not** committed to this repository —
they're either large prebuilt binaries (would bloat the repo and complicate
GPL source-corresponding-source obligations) or third-party firmware blobs
better fetched fresh. Produce them once before your first build:

```bash
./scripts/fetch-firmware.sh                              # UEFI firmware
ANDROID_NDK_HOME=/path/to/ndk ./scripts/build-qemu.sh     # QEMU + qemu-img
./gradlew assembleDebug
```

Or just push to a branch / open a PR — `.github/workflows/android-build.yml`
does all three steps and uploads the resulting debug APK as a build
artifact.

Building QEMU against Android's Bionic libc instead of glibc is a
previously-solved problem (this is essentially the same recipe
[Termux](https://github.com/termux/termux-packages) uses to ship working
`qemu-system-*` builds on Android) but it is genuinely finicky — a new QEMU
release can trip over a Bionic-specific quirk `scripts/build-qemu.sh`
doesn't yet handle. If `configure` or `ninja` fails, Termux's `qemu`
package build recipe is the first place to look for the fix that release
needs.

## Known limitations

- Only one guest profile (ARM64) is offered, by design — see above.
- The RFB/VNC client implements Raw + CopyRect encodings and DES/none auth
  only; enough to drive an installer and a desktop session, not a
  feature-complete VNC client (no clipboard sync, no Tight/ZRLE compression).
- No GPU passthrough/virtio-gpu-Venus acceleration yet — the guest desktop
  renders through QEMU's software VNC framebuffer, so CPU execution can be
  near-native while 3D graphics inside the guest are not.
- x86 application support (FEX/Box64/Wine+Proton inside the ARM64 guest, or
  a separate direct-on-Android "gaming container" mode) is a roadmap item,
  not implemented.
