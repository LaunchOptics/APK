# Native binaries go here

This directory tree (`arm64-v8a/`, `x86_64/`) is where the real, cross-compiled
QEMU binaries land before packaging. Each subdirectory holds binaries built
*for that host ABI* (the app only ships one guest profile — see
`VmProfile.ARM64_VIRT` — but it still needs to run on both arm64 phones,
where it can use KVM, and x86_64 hosts like Chromebooks/the emulator, where
the same aarch64 guest falls back to TCG):

- `libqemu-system-aarch64.so` — actually the `qemu-system-aarch64` ELF
  executable, renamed so Android's APK packager treats it as a native
  library and extracts it to a real, executable file under
  `applicationInfo.nativeLibraryDir`.
- `libqemu-img.so` — the `qemu-img` disk-image tool.

They are **not** committed to this repository (they'd be tens to hundreds of
MB of prebuilt binary per ABI, and GPL source-corresponding-obligations are
better satisfied by building from source than by vendoring blobs). Produce
them with:

```
scripts/build-qemu.sh
```

or let the `android-build` CI workflow produce them automatically. See the
root `README.md` for details.
