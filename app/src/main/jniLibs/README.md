# Native binaries go here

This directory tree (`arm64-v8a/`, `x86_64/`) is where the real, cross-compiled
QEMU binaries land before packaging:

- `libqemu-system-x86_64.so` — actually the `qemu-system-x86_64` ELF executable,
  renamed so Android's APK packager treats it as a native library and extracts
  it to a real, executable file under `applicationInfo.nativeLibraryDir`.
- `libqemu-system-aarch64.so` — same idea, for `qemu-system-aarch64`.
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
