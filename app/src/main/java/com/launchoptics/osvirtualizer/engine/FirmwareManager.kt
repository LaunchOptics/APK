package com.launchoptics.osvirtualizer.engine

import android.content.Context
import com.launchoptics.osvirtualizer.data.VmProfile
import java.io.File

class FirmwareNotFoundException(message: String) : Exception(message)

data class FirmwarePaths(val codePath: String, val varsPath: String)

/**
 * Resolves the UEFI firmware pair (pflash CODE + VARS) a profile boots with.
 *
 * The CODE image is the firmware executable itself and is used read-only,
 * shared straight out of assets. The VARS image is where UEFI stores boot
 * variables (boot order, Secure Boot state, etc.), so QEMU writes to it —
 * each VM gets its own private copy, seeded from the pristine VARS template
 * on first boot. Neither file is committed to the repo as a binary blob;
 * both are fetched by `scripts/fetch-firmware.sh` (edk2 OVMF for x86_64,
 * edk2 QEMU_EFI for aarch64) into `app/src/main/assets/firmware/`.
 */
class FirmwareManager(private val context: Context) {

    fun ensureFirmware(profile: VmProfile, vmDir: File): FirmwarePaths {
        val varsDest = File(vmDir, "firmware_vars.fd")
        if (!varsDest.exists()) {
            copyAsset(profile.firmwareVarsAsset, varsDest)
        }

        // The CODE image is read-only and identical for every VM of this
        // profile, so it's cached once per app-install rather than per-VM.
        val codeDest = File(context.filesDir, "firmware/${profile.firmwareCodeAsset}")
        if (!codeDest.exists()) {
            copyAsset(profile.firmwareCodeAsset, codeDest)
        }

        return FirmwarePaths(codeDest.absolutePath, varsDest.absolutePath)
    }

    private fun copyAsset(assetName: String, dest: File) {
        val assetPath = "firmware/$assetName"
        dest.parentFile?.mkdirs()
        try {
            context.assets.open(assetPath).use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
        } catch (e: java.io.FileNotFoundException) {
            throw FirmwareNotFoundException(
                "UEFI firmware asset '$assetPath' is missing. Run scripts/fetch-firmware.sh " +
                    "(or the CI workflow) once to download edk2 firmware before creating this VM.",
            )
        }
    }

    fun firmwareAvailable(profile: VmProfile): Boolean =
        assetExists("firmware/${profile.firmwareCodeAsset}") && assetExists("firmware/${profile.firmwareVarsAsset}")

    private fun assetExists(path: String): Boolean =
        try {
            context.assets.open(path).close()
            true
        } catch (e: java.io.FileNotFoundException) {
            false
        }
}
