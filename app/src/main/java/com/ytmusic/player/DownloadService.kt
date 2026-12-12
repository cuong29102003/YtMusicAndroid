package com.ytmusic.player

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import okhttp3.OkHttpClient
import okhttp3.Request

class DownloadService : Service() {

    private var notificationId = 2001
    private val client = OkHttpClient()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val url = intent?.getStringExtra("url") ?: return START_NOT_STICKY
        val title = intent?.getStringExtra("title") ?: "Download"
        val artist = intent?.getStringExtra("artist") ?: ""

        startForeground(notificationId, createNotification(title, 0))
        downloadFile(url, title, artist)
        return START_NOT_STICKY
    }

    private fun downloadFile(url: String, title: String, artist: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val request = Request.Builder().url(url).build()
                val response = client.newCall(request).execute()
                val totalBytes = response.body?.contentLength() ?: 0L
                var downloaded = 0L

                val dir = getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC)
                val file = File(dir, "$title - $artist.mp3")
                val output = FileOutputStream(file)

                response.body?.byteStream()?.use { input ->
                    val buffer = ByteArray(8192)
                    var len: Int
                    while (input.read(buffer).also { len = it } != -1) {
                        output.write(buffer, 0, len)
                        downloaded += len
                        val progress = if (totalBytes > 0) (downloaded * 100 / totalBytes).toInt() else 0
                        updateNotification(title, progress)
                    }
                }

                updateNotification(title, 100)
                stopForeground(true)
                stopSelf()
            } catch (e: Exception) {
                e.printStackTrace()
                stopForeground(true)
                stopSelf()
            }
        }
    }

    private fun createNotification(title: String, progress: Int): Notification {
        return NotificationCompat.Builder(this, "YtMusicDownload")
            .setContentTitle("Downloading: $title")
            .setProgress(100, progress, progress == 0)
            .setSmallIcon(R.drawable.ic_download)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(title: String, progress: Int) {
        val notification = createNotification(title, progress)
        NotificationManagerCompat.from(this).notify(notificationId, notification)
    }
}

class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val url = inputData.getString("url") ?: return@withContext Result.failure()
        val title = inputData.getString("title") ?: return@withContext Result.failure()
        val artist = inputData.getString("artist") ?: ""

        try {
            val request = Request.Builder().url(url).build()
            val response = client.newCall(request).execute()
            val totalBytes = response.body?.contentLength() ?: 0L
            var downloaded = 0L

            val dir = applicationContext.getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC)
            val file = File(dir, "$title - $artist.mp3")
            val output = FileOutputStream(file)

            response.body?.byteStream()?.use { input ->
                val buffer = ByteArray(8192)
                var len: Int
                while (input.read(buffer).also { len = it } != -1) {
                    output.write(buffer, 0, len)
                    downloaded += len
                }
            }
            Result.success()
        } catch (e: Exception) {
            Result.failure()
        }
    }

    companion object {
        private val client = OkHttpClient()
    }
}