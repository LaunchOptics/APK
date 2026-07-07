package com.launchoptics.osvirtualizer.engine

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class DiskImageManager(context: Context) {
    private val binaryResolver = QemuBinaryResolver(context)

    suspend fun createQcow2(path: String, sizeGb: Int) = withContext(Dispatchers.IO) {
        val dest = File(path)
        if (dest.exists()) return@withContext
        dest.parentFile?.mkdirs()

        val qemuImg = binaryResolver.resolveQemuImg()
        val process = ProcessBuilder(
            qemuImg.absolutePath, "create", "-f", "qcow2", path, "${sizeGb}G",
        ).redirectErrorStream(true).start()

        val output = process.inputStream.bufferedReader().readText()
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            dest.delete()
            throw IllegalStateException("qemu-img create failed (exit $exitCode): $output")
        }
    }

    suspend fun resizeQcow2(path: String, newSizeGb: Int) = withContext(Dispatchers.IO) {
        val qemuImg = binaryResolver.resolveQemuImg()
        val process = ProcessBuilder(
            qemuImg.absolutePath, "resize", path, "${newSizeGb}G",
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            throw IllegalStateException("qemu-img resize failed (exit $exitCode): $output")
        }
    }

    fun diskExists(path: String) = File(path).exists()

    fun diskSizeBytes(path: String) = File(path).let { if (it.exists()) it.length() else 0L }
}
