package com.launchoptics.osvirtualizer.engine

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Copies a boot/install ISO picked via Storage Access Framework into a VM's
 * private directory as `install.iso`. QEMU needs a real path (or fd) to open
 * with `-drive ...,media=cdrom`; a `content://` Uri can't be passed directly
 * to a child process, so we materialize it once up front instead.
 */
class IsoImporter(private val context: Context) {

    suspend fun import(uri: Uri, vmDir: File): File = withContext(Dispatchers.IO) {
        val dest = File(vmDir, "install.iso")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output, bufferSize = 1 shl 20) }
        } ?: throw IllegalArgumentException("Could not open ISO at $uri")
        dest
    }

    fun removeIso(vmDir: File) {
        File(vmDir, "install.iso").delete()
    }

    fun isoAttached(vmDir: File): Boolean = File(vmDir, "install.iso").exists()
}
