package com.launchoptics.osvirtualizer.data

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun toProfile(value: String): VmProfile = VmProfile.valueOf(value)

    @TypeConverter
    fun fromProfile(value: VmProfile): String = value.name

    @TypeConverter
    fun toAccelMode(value: String): AccelMode = AccelMode.valueOf(value)

    @TypeConverter
    fun fromAccelMode(value: AccelMode): String = value.name
}
