package com.launchoptics.osvirtualizer.engine

import android.content.Context
import com.launchoptics.osvirtualizer.data.VmProfile
import java.io.File

class QemuBinaryNotFoundException(message: String) : Exception(message)

/**
 * Locates the qemu-system-* executable for a profile.
 *
 * The real QEMU binaries are cross-compiled from upstream source by
 * `scripts/build-qemu.sh` (or the CI workflow) and packaged into
 * `app/src/main/jniLibs/<abi>/lib<name>.so`. Android's packager extracts
 * `lib*.so` entries to a real, executable file under
 * `applicationInfo.nativeLibraryDir` at install time (see the
 * `useLegacyPackaging` setting in the app module's `build.gradle.kts`), so
 * at runtime we just need to find that file and exec it directly — no JNI
 * bridge or dlopen() involved.
 */
class QemuBinaryResolver(private val context: Context) {

    fun resolve(profile: VmProfile): File {
        val libDir = File(context.applicationInfo.nativeLibraryDir)
        val binary = File(libDir, "lib${profile.qemuBinaryName}.so")
        if (!binary.exists()) {
            throw QemuBinaryNotFoundException(
                "${profile.qemuBinaryName} was not found at ${binary.absolutePath}. " +
                    "This app ships the real QEMU binaries via a separate native build " +
                    "step (scripts/build-qemu.sh / CI), not bundled at commit time — run " +
                    "that step (or download a build produced by it) before installing.",
            )
        }
        if (!binary.canExecute()) {
            binary.setExecutable(true, false)
        }
        return binary
    }

    fun resolveQemuImg(): File {
        val libDir = File(context.applicationInfo.nativeLibraryDir)
        val binary = File(libDir, "libqemu-img.so")
        if (!binary.exists()) {
            throw QemuBinaryNotFoundException(
                "qemu-img was not found at ${binary.absolutePath}. See scripts/build-qemu.sh.",
            )
        }
        if (!binary.canExecute()) {
            binary.setExecutable(true, false)
        }
        return binary
    }
}
