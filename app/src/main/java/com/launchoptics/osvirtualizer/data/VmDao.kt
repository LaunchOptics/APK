package com.launchoptics.osvirtualizer.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VmDao {
    @Query("SELECT * FROM vm_config ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VmConfig>>

    @Query("SELECT * FROM vm_config WHERE id = :id")
    suspend fun get(id: Long): VmConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: VmConfig): Long

    @Update
    suspend fun update(config: VmConfig)

    @Delete
    suspend fun delete(config: VmConfig)

    @Query("UPDATE vm_config SET lastBootedAt = :timestamp WHERE id = :id")
    suspend fun touchLastBooted(id: Long, timestamp: Long)
}
