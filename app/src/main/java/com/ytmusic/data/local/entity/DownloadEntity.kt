package com.ytmusic.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val url: String,
    val filePath: String?,
    val progress: Int = 0,
    val status: String = "pending", // pending, downloading, completed, failed
    val quality: String = "high",
    val startedAt: Long = System.currentTimeMillis(),
    val completedAt: Long = 0
)