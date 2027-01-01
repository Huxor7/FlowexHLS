package com.makise.xixia.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.makise.xixia.MainActivity
import com.makise.xixia.R

/**
 * 预览播放器退到后台时的音频保活前台服务（mediaPlayback）。
 * 只负责常驻通知与暂停入口；播放器实例由 PreviewActivity 持有，回到前台即停止本服务。
 */
class PreviewPlaybackService : Service() {

    private val pauseReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            sendBroadcast(Intent(ACTION_PAUSE_PLAYER).setPackage(context.packageName))
            stopSelf()
        }
    }

    override fun onCreate() {
        super.onCreate()
        val started = runCatching {
            createChannel(this)
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(this),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        }.isSuccess
        if (!started) {
            stopSelf()
            return
        }
        // Android 14+ 对非系统广播强制要求显式声明导出范围；本广播仅应用内使用
        runCatching {
            ContextCompat.registerReceiver(
                this,
                pauseReceiver,
                IntentFilter(ACTION_STOP_PLAYBACK),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.onFailure { stopSelf() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { unregisterReceiver(pauseReceiver) }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "xixia_playback"
        private const val NOTIFICATION_ID = 2027
        const val ACTION_STOP_PLAYBACK = "com.makise.xixia.action.STOP_PLAYBACK"
        const val ACTION_PAUSE_PLAYER = "com.makise.xixia.action.PAUSE_PLAYER"

        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, PreviewPlaybackService::class.java),
                )
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, PreviewPlaybackService::class.java)) }
        }

        private fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "后台音频播放",
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        description = "预览播放器切到后台时继续播放音频"
                        setShowBadge(false)
                    },
                )
            }
        }

        private fun buildNotification(context: Context): Notification {
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val stop = PendingIntent.getBroadcast(
                context, 1,
                Intent(ACTION_STOP_PLAYBACK).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle("析下 M3U8")
                .setContentText("正在后台播放音频")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open)
                .addAction(R.drawable.ic_stat_download, "暂停", stop)
                .build()
        }
    }
}
