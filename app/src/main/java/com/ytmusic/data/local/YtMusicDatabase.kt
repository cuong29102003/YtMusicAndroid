package com.ytmusic.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.ytmusic.data.local.dao.DownloadDao
import com.ytmusic.data.local.dao.LibraryDao
import com.ytmusic.data.local.dao.SettingsDao
import com.ytmusic.data.local.entity.DownloadEntity
import com.ytmusic.data.local.entity.LibraryEntity
import com.ytmusic.data.local.entity.SettingsEntity
import com.ytmusic.data.local.converters.Converters

@Database(
    entities = [LibraryEntity::class, DownloadEntity::class, SettingsEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class YtMusicDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun settingsDao(): SettingsDao
}