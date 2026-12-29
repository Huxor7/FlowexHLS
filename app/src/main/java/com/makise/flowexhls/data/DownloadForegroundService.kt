package com.makise.flowexhls.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.makise.flowexhls.App
import com.makise.flowexhls.MainActivity
import com.makise.flowexhls.R

/**
 * 下载前台服务：常驻通知显示实时进度 + 取消入口 + PARTIAL_WAKE_LOCK，
 * 防止应用退到后台或锁屏后系统暂停下载。
 */
class DownloadForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createChannel(this)
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FlowexHLS:DownloadWakeLock")
            .apply { acquire(2 * 60 * 60 * 1000L) }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(this, "流源析取", Progress(Progress.Stage.QUEUED, message = "准备下载")),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> (application as App).repository.cancelActive()
            ACTION_STOP -> stopSelf()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "flowexhls_download"
        private const val NOTIFICATION_ID = 2026
        private const val ACTION_CANCEL = "com.makise.flowexhls.action.CANCEL"
        private const val ACTION_STOP = "com.makise.flowexhls.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, DownloadForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DownloadForegroundService::class.java))
        }

        fun update(context: Context, title: String, progress: Progress) {
            runCatching {
                NotificationManagerCompat.from(context)
                    .notify(NOTIFICATION_ID, buildNotification(context, title, progress))
            }
        }

        private fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "下载进度",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "显示 m3u8 下载与合并进度"
                    setShowBadge(false)
                }
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
            }
        }

        private fun buildNotification(context: Context, title: String, progress: Progress): Notification {
            val openIntent = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val cancelIntent = PendingIntent.getService(
                context, 1,
                Intent(context, DownloadForegroundService::class.java).setAction(ACTION_CANCEL),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val text = when (progress.stage) {
                Progress.Stage.QUEUED -> progress.message.ifBlank { "排队中…" }
                Progress.Stage.PARSING -> progress.message.ifBlank { "解析播放列表…" }
                Progress.Stage.DOWNLOADING ->
                    "下载中 ${(progress.ratio * 100).toInt()}% · ${progress.completed}/${progress.total} 分片"
                Progress.Stage.MERGING -> "正在合并音视频为 MP4…"
                Progress.Stage.DONE -> progress.message.ifBlank { "下载完成" }
                Progress.Stage.FAILED -> "下载失败：${progress.message}"
                Progress.Stage.CANCELLED -> "已取消下载"
            }
            val indeterminate = progress.stage in listOf(
                Progress.Stage.QUEUED,
                Progress.Stage.PARSING,
                Progress.Stage.MERGING,
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle(title)
                .setContentText(text)
                .setProgress(100, (progress.ratio * 100).toInt().coerceIn(0, 100), indeterminate)
                .setOngoing(
                    progress.stage in listOf(
                        Progress.Stage.QUEUED,
                        Progress.Stage.PARSING,
                        Progress.Stage.DOWNLOADING,
                        Progress.Stage.MERGING,
                    ),
                )
                .setOnlyAlertOnce(true)
                .setContentIntent(openIntent)
                .addAction(R.drawable.ic_stat_download, "取消", cancelIntent)
                .build()
        }
    }
}
