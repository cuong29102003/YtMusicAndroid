package com.ytmusic.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "library")
data class LibraryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String?,
    val artUrl: String?,
    val duration: Long,
    val addedAt: Long = System.currentTimeMillis(),
    val type: String = "song" // song, album, playlist, artist
)