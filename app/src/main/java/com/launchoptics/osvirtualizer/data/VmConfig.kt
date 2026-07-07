package com.launchoptics.osvirtualizer.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "vm_config")
data class VmConfig(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,
    val profile: VmProfile,

    @ColumnInfo(defaultValue = "2048")
    val memoryMb: Int = 2048,

    @ColumnInfo(defaultValue = "2")
    val cpuCores: Int = 2,

    /** Absolute path to the qcow2 system disk, under app-private storage. */
    val diskPath: String,

    val diskSizeGb: Int = 16,

    /** content:// URI (string form) of an install/boot ISO picked via SAF, or null. */
    val cdromUri: String? = null,

    /** Resolved absolute path to the UEFI firmware image for this profile. */
    val firmwarePath: String? = null,

    val macAddress: String = randomLocallyAdministeredMac(),

    val enableNetwork: Boolean = true,

    val accelMode: AccelMode = AccelMode.AUTO,

    val createdAt: Long = System.currentTimeMillis(),

    val lastBootedAt: Long? = null,
) {
    companion object {
        /** Generates a stable, locally-administered, unicast MAC for a guest NIC. */
        fun randomLocallyAdministeredMac(): String {
            val bytes = UUID.randomUUID().toString().replace("-", "").substring(0, 10)
                .chunked(2)
                .map { it.toInt(16) }
                .toMutableList()
            // Clear multicast bit, set locally-administered bit (x2:xx:xx:xx:xx:xx).
            bytes[0] = (bytes[0] and 0xFE) or 0x02
            return bytes.joinToString(":") { "%02x".format(it) }
        }
    }
}
