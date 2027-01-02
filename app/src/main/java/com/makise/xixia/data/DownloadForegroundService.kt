package com.makise.xixia.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.makise.xixia.App
import com.makise.xixia.MainActivity
import com.makise.xixia.R
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 下载前台服务：常驻汇总通知显示所有进行中任务的总体进度与总速度，
 * 多任务时另发逐任务通知，每条通知的「取消」精确绑定到对应任务，
 * 并持有 PARTIAL_WAKE_LOCK 防止后台或锁屏时系统暂停下载。
 */
class DownloadForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        running = true
        createChannel(this)
        acquireWakeLock(this)
        ServiceCompat.startForeground(
            this,
            SUMMARY_NOTIFICATION_ID,
            buildSummaryNotification(this, emptyList()),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_ALL -> (application as App).repository.cancelAllActive()
            ACTION_CANCEL_TASK -> {
                val id = intent.getStringExtra(EXTRA_TASK_ID)
                if (!id.isNullOrBlank()) (application as App).repository.cancel(id)
            }
            ACTION_STOP -> stopSelf()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running = false
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "xixia_download"
        private const val SUMMARY_NOTIFICATION_ID = 2026
        private const val FIRST_TASK_NOTIFICATION_ID = 3000
        private const val ACTION_CANCEL_ALL = "com.makise.xixia.action.CANCEL_ALL"
        private const val ACTION_CANCEL_TASK = "com.makise.xixia.action.CANCEL_TASK"
        private const val ACTION_STOP = "com.makise.xixia.action.STOP"
        private const val EXTRA_TASK_ID = "task_id"

        /** WakeLock 单次持有时长与自动续期间隔：长下载每 45 分钟续期，避免 2 小时后失去保活 */
        private const val WAKE_LOCK_TIMEOUT_MS = 2 * 60 * 60 * 1000L
        private const val WAKE_LOCK_RENEW_INTERVAL_MS = 45 * 60 * 1000L

        @Volatile
        private var running = false
        @Volatile
        private var wakeLock: PowerManager.WakeLock? = null
        @Volatile
        private var lastWakeLockAt = 0L
        private val taskNotificationIds = HashMap<String, Int>()

        private fun acquireWakeLock(context: Context) {
            runCatching {
                val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    ?: return@runCatching
                wakeLock?.let { old -> runCatching { if (old.isHeld) old.release() } }
                val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "XixiaM3U8:DownloadWakeLock")
                lock.setReferenceCounted(false)
                lock.acquire(WAKE_LOCK_TIMEOUT_MS)
                wakeLock = lock
                lastWakeLockAt = SystemClock.elapsedRealtime()
            }
        }

        private fun releaseWakeLock() {
            runCatching { wakeLock?.let { if (it.isHeld) it.release() } }
            wakeLock = null
            lastWakeLockAt = 0L
        }

        /** 下载持续进行时定期续期 WakeLock；sync 会在进度回调节流下频繁调用，这里只在临近超时时重新获取 */
        private fun renewWakeLockIfNeeded(context: Context) {
            if (!running) return
            val now = SystemClock.elapsedRealtime()
            if (now - lastWakeLockAt < WAKE_LOCK_RENEW_INTERVAL_MS) return
            acquireWakeLock(context)
        }

        fun start(context: Context) {
            if (running) return
            ContextCompat.startForegroundService(
                context,
                Intent(context, DownloadForegroundService::class.java),
            )
        }

        fun stop(context: Context) {
            if (!running) return
            // 立即翻转标记，避免「刚停止又有新任务」时 sync 误判服务仍在运行
            running = false
            context.stopService(Intent(context, DownloadForegroundService::class.java))
        }

        /** 同步汇总通知与逐任务通知：避免多任务时通知互相覆盖，并确保取消按钮绑定具体任务 */
        fun sync(context: Context, tasks: List<DownloadTask>) {
            val active = tasks.filter { it.isActive() }
            val manager = NotificationManagerCompat.from(context)
            val activeIds = active.map { it.id }.toSet()
            synchronized(taskNotificationIds) {
                val stale = taskNotificationIds.keys - activeIds
                stale.forEach { id ->
                    taskNotificationIds.remove(id)?.let { runCatching { manager.cancel(it) } }
                }
            }
            if (active.isEmpty()) {
                runCatching { manager.cancel(SUMMARY_NOTIFICATION_ID) }
                stop(context)
                return
            }
            start(context)
            renewWakeLockIfNeeded(context)
            // Android 13+ 需要运行时通知权限；内联判断便于 Lint 确认权限守卫
            val canPostNotification = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            if (canPostNotification) {
                runCatching {
                    manager.notify(SUMMARY_NOTIFICATION_ID, buildSummaryNotification(context, active))
                }
                // 仅一个任务时汇总通知本身即是该任务通知，避免重复推送
                if (active.size > 1) {
                    active.forEach { task ->
                        val nid = taskNotificationId(task.id)
                        runCatching { manager.notify(nid, buildTaskNotification(context, task)) }
                    }
                }
            }
        }

        private fun taskNotificationId(taskId: String): Int = synchronized(taskNotificationIds) {
            taskNotificationIds.getOrPut(taskId) {
                var candidate = FIRST_TASK_NOTIFICATION_ID + taskNotificationIds.size
                while (taskNotificationIds.values.contains(candidate)) candidate++
                candidate
            }
        }

        private fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "下载进度",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "显示 m3u8、直接视频下载与合并进度"
                    setShowBadge(false)
                }
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
            }
        }

        private fun openPendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun cancelAllPendingIntent(context: Context): PendingIntent = PendingIntent.getService(
            context, 10,
            Intent(context, DownloadForegroundService::class.java).setAction(ACTION_CANCEL_ALL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun cancelTaskPendingIntent(context: Context, taskId: String): PendingIntent {
            val requestCode = 100 + (taskId.hashCode() and 0x7FFFFFFF)
            return PendingIntent.getService(
                context, requestCode,
                Intent(context, DownloadForegroundService::class.java)
                    .setAction(ACTION_CANCEL_TASK)
                    .putExtra(EXTRA_TASK_ID, taskId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun buildSummaryNotification(context: Context, active: List<DownloadTask>): Notification {
            val single = active.takeIf { it.size == 1 }?.first()
            val title = when {
                single != null -> single.title
                active.isNotEmpty() -> "析下 M3U8 · ${active.size} 个任务下载中"
                else -> "析下 M3U8"
            }
            val text = if (active.isEmpty()) "准备下载" else summaryText(active)
            val avgRatio = active.map { it.progress.ratio }.average().toFloat().coerceIn(0f, 1f)
            val indeterminate = active.isEmpty() || active.any {
                it.progress.stage == Progress.Stage.PARSING ||
                    it.progress.stage == Progress.Stage.QUEUED ||
                    it.progress.stage == Progress.Stage.MERGING
            }
            val cancelIntent = if (single != null) {
                cancelTaskPendingIntent(context, single.id)
            } else cancelAllPendingIntent(context)
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle(title)
                .setContentText(text)
                .setProgress(100, (avgRatio * 100).toInt(), indeterminate)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(openPendingIntent(context))
                .addAction(
                    R.drawable.ic_stat_download,
                    if (single != null) "取消" else "全部取消",
                    cancelIntent,
                )
                .build()
        }

        private fun buildTaskNotification(context: Context, task: DownloadTask): Notification =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle(task.title)
                .setContentText(taskText(task))
                .setProgress(100, (task.progress.ratio * 100).toInt().coerceIn(0, 100), false)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(openPendingIntent(context))
                .addAction(
                    R.drawable.ic_stat_download,
                    "取消",
                    cancelTaskPendingIntent(context, task.id),
                )
                .build()

        /** 汇总文案（纯函数，便于单元测试） */
        fun summaryText(active: List<DownloadTask>): String {
            if (active.isEmpty()) return "准备下载"
            if (active.size == 1) return taskText(active.first())
            val speed = active.sumOf { it.progress.speedBps }
            val downloading = active.count { it.progress.stage == Progress.Stage.DOWNLOADING }
            val avg = (active.map { it.progress.ratio }.average() * 100).roundToInt().coerceIn(0, 100)
            val speedPart = if (speed > 0) " · ${formatRate(speed)}" else ""
            return "$downloading 个下载中 · 平均 $avg%$speedPart"
        }

        /** 单任务文案（纯函数，按分片或字节显示） */
        fun taskText(task: DownloadTask): String {
            val p = task.progress
            return when (p.stage) {
                Progress.Stage.QUEUED -> p.message.ifBlank { "排队中…" }
                Progress.Stage.PARSING -> p.message.ifBlank { "解析播放列表…" }
                Progress.Stage.DOWNLOADING -> {
                    val pct = (p.ratio * 100).toInt().coerceIn(0, 100)
                    val progressPart = if (p.measure == ProgressMeasure.BYTES) {
                        "${formatBytes(p.bytesDownloaded)}/${formatBytes(p.totalBytes)}"
                    } else "${p.completed}/${p.total} 分片"
                    val speedPart = if (p.speedBps > 0) " · ${formatRate(p.speedBps)}" else ""
                    "下载中 $pct% · $progressPart$speedPart"
                }
                Progress.Stage.MERGING -> p.message.ifBlank { "正在封装 MP4…" }
                else -> p.message.ifBlank { "下载已结束" }
            }
        }

        private fun formatRate(bps: Long): String = "${formatBytes(bps)}/s"

        internal fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB")
            var value = bytes.toDouble()
            var index = 0
            while (value >= 1024.0 && index < units.lastIndex) {
                value /= 1024.0
                index++
            }
            return if (index == 0) "${bytes} B" else String.format(Locale.US, "%.1f %s", value, units[index])
        }
    }
}

private fun DownloadTask.isActive(): Boolean = progress.stage in listOf(
    Progress.Stage.QUEUED,
    Progress.Stage.PARSING,
    Progress.Stage.DOWNLOADING,
    Progress.Stage.MERGING,
)
