package com.launchoptics.osvirtualizer.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * Thin facade over [VmDao] plus the on-disk layout for a VM's private files
 * (system disk, resolved firmware copy). Keeping filesystem-path decisions
 * here means the engine layer never has to guess where a VM's files live.
 */
class VmRepository(private val context: Context) {
    private val dao = VmDatabase.get(context).vmDao()

    fun observeAll(): Flow<List<VmConfig>> = dao.observeAll()

    suspend fun get(id: Long): VmConfig? = dao.get(id)

    suspend fun save(config: VmConfig): Long =
        if (config.id == 0L) dao.upsert(config) else { dao.update(config); config.id }

    suspend fun delete(config: VmConfig) = dao.delete(config)

    suspend fun touchLastBooted(id: Long) = dao.touchLastBooted(id, System.currentTimeMillis())

    /** Directory holding this VM's disk image, NVRAM vars, and VNC socket. */
    fun vmDirectory(vmId: Long): java.io.File =
        java.io.File(context.filesDir, "vms/$vmId").apply { mkdirs() }

    fun defaultDiskPath(vmId: Long): String =
        java.io.File(vmDirectory(vmId), "disk.qcow2").absolutePath
}
