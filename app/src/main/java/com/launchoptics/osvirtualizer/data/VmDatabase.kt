package com.launchoptics.osvirtualizer.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [VmConfig::class], version = 1, exportSchema = true)
@TypeConverters(Converters::class)
abstract class VmDatabase : RoomDatabase() {
    abstract fun vmDao(): VmDao

    companion object {
        @Volatile
        private var instance: VmDatabase? = null

        fun get(context: Context): VmDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VmDatabase::class.java,
                    "vm-database",
                ).build().also { instance = it }
            }
    }
}
