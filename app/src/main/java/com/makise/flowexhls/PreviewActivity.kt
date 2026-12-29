@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.makise.flowexhls

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.makise.flowexhls.core.AppSettings
import com.makise.flowexhls.data.DownloadEngine
import com.makise.flowexhls.data.DownloadRepository
import com.makise.flowexhls.data.DownloadRequest
import com.makise.flowexhls.data.PreviewSizeEstimator
import com.makise.flowexhls.data.Progress
import com.makise.flowexhls.ui.components.AnimatedProgressBar
import com.makise.flowexhls.ui.components.BentoCard
import com.makise.flowexhls.ui.components.AbsoluteSlider
import com.makise.flowexhls.ui.theme.LocalFlowexColors
import com.makise.flowexhls.ui.theme.LocalUiDesign
import com.makise.flowexhls.ui.theme.FlowexHLSTheme
import com.makise.flowexhls.ui.theme.cardShape
import com.makise.flowexhls.ui.theme.iconShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.URI
import java.io.File
import java.util.Locale

/**
 * 独立不透明预览播放器：播放/暂停、可拖动进度、音量、亮度、全屏手势快进与「下载此视频」。
 * 每次打开都是全新 Activity，彻底杜绝更换地址后仍显示上一个视频的问题。
 */
class PreviewActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URL = "preview_url"
        const val EXTRA_TITLE = "preview_title"
        const val EXTRA_LOCAL = "preview_local"
        const val EXTRA_DOWNLOAD_URL = "preview_download_url"

        fun start(context: Context, url: String, title: String, isLocal: Boolean = false) {
            context.startActivity(
                Intent(context, PreviewActivity::class.java).apply {
                    putExtra(EXTRA_URL, url)
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_LOCAL, isLocal)
                },
            )
        }
    }

    private var initialBrightness: Float = 0.8f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        initialBrightness = runCatching {
            Settings.System.getFloat(contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        }.getOrDefault(0.8f).coerceIn(0.1f, 1f)

        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE)?.ifBlank { "视频预览" } ?: "视频预览"
        val isLocal = intent.getBooleanExtra(EXTRA_LOCAL, false)
        val app = application as App

        setContent {
            val settings by app.settingsStore.settings.collectAsState(initial = AppSettings())
            FlowexHLSTheme(settings) {
                PreviewScreen(
                    url = url,
                    title = title,
                    isLocal = isLocal,
                    initialBrightness = initialBrightness,
                    settings = settings,
                    repository = app.repository,
                    onApplyBrightness = ::applyBrightness,
                    onFullscreenChange = ::applyFullscreen,
                    onClose = { finish() },
                    onDownload = { downloadUrl ->
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                putExtra(EXTRA_DOWNLOAD_URL, downloadUrl)
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            },
                        )
                        finish()
                    },
                )
            }
        }
    }

    private fun applyBrightness(value: Float) {
        runCatching {
            window.attributes = window.attributes.apply { screenBrightness = value }
        }
    }

    private fun applyFullscreen(fullscreen: Boolean) {
        runCatching {
            requestedOrientation = if (fullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            WindowCompat.setDecorFitsSystemWindows(window, !fullscreen)
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (fullscreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    private fun restoreBrightness() {
        runCatching {
            window.attributes = window.attributes.apply {
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }

    override fun onDestroy() {
        restoreBrightness()
        super.onDestroy()
    }
}

@Composable
private fun PreviewScreen(
    url: String,
    title: String,
    isLocal: Boolean,
    initialBrightness: Float,
    settings: AppSettings,
    repository: DownloadRepository,
    onApplyBrightness: (Float) -> Unit,
    onFullscreenChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onDownload: (String) -> Unit,
) {
    val colors = LocalFlowexColors.current
    val design = LocalUiDesign.current
    val context = LocalContext.current

    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var seeking by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(1f) }
    var brightness by remember { mutableFloatStateOf(initialBrightness) }
    var error by remember { mutableStateOf<String?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
    var dragPreviewMs by remember { mutableStateOf<Long?>(null) }
    var dragBaseMs by remember { mutableLongStateOf(0L) }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    var estimatedBytes by remember { mutableLongStateOf(0L) }
    var liveSpeedBps by remember { mutableLongStateOf(0L) }
    var cacheTaskId by remember { mutableStateOf<String?>(null) }
    var switchedToLocal by remember { mutableStateOf(false) }
    val tasks by repository.tasks.collectAsState()
    val cacheTask = cacheTaskId?.let { id -> tasks.firstOrNull { it.id == id } }
    val displaySpeedBps = cacheTask?.progress?.speedBps?.takeIf { it > 0 } ?: liveSpeedBps

    val player = remember(url) {
        createPlayer(context, url) { message -> error = message }
    }

    LaunchedEffect(fullscreen) { onFullscreenChange(fullscreen) }
    BackHandler(enabled = fullscreen) { fullscreen = false }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playing = playWhenReady
            }
            override fun onPlayerError(e: PlaybackException) {
                error = "播放失败：${e.errorCodeName}，可能是地址失效、需要登录或网络受限"
            }
        }
        val analytics = object : AnalyticsListener {
            override fun onBandwidthEstimate(
                eventTime: AnalyticsListener.EventTime,
                totalItemsLoaded: Int,
                timeSinceLoadMs: Long,
                networkBandwidthBitPerSec: Long,
            ) {
                val sample = networkBandwidthBitPerSec / 8L
                if (sample > 0L) {
                    Handler(Looper.getMainLooper()).post {
                        liveSpeedBps = if (liveSpeedBps <= 0L) sample
                        else (liveSpeedBps * 0.5f + sample * 0.5f).toLong()
                    }
                }
            }
        }
        player.addListener(listener)
        player.addAnalyticsListener(analytics)
        onDispose {
            player.removeListener(listener)
            player.removeAnalyticsListener(analytics)
            runCatching { player.release() }
        }
    }

    LaunchedEffect(player) {
        while (true) {
            if (!seeking && dragPreviewMs == null) {
                position = player.currentPosition.coerceAtLeast(0L)
                duration = player.duration.takeIf { it > 0 } ?: 0L
            }
            delay(250)
        }
    }

    LaunchedEffect(url) {
        estimatedBytes = withContext(Dispatchers.IO) {
            PreviewSizeEstimator.estimate(url) ?: 0L
        }
    }


    val videoContent: @Composable () -> Unit = {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    this.player = player
                }
            },
            modifier = if (fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            update = { it.player = player },
            onRelease = { it.player = null },
        )
    }

    if (fullscreen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            videoContent()
            // 全屏手势层：左右滑动按屏幕宽度比例最多调整 ±75 秒
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(fullscreen, duration) {
                        if (!fullscreen) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragBaseMs = player.currentPosition.coerceAtLeast(0L)
                                dragTotal = 0f
                                dragPreviewMs = dragBaseMs
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragTotal += dragAmount
                                val width = size.width.coerceAtLeast(1)
                                val maxMs = 75_000L
                                val shift = ((dragTotal / width) * maxMs)
                                    .toLong()
                                    .coerceIn(-maxMs, maxMs)
                                dragPreviewMs = (dragBaseMs + shift).coerceIn(0L, duration.coerceAtLeast(0L))
                            },
                            onDragEnd = {
                                dragPreviewMs?.let {
                                    player.seekTo(it)
                                    position = it
                                }
                                dragPreviewMs = null
                            },
                            onDragCancel = { dragPreviewMs = null },
                        )
                    },
            )
            dragPreviewMs?.let { target ->
                val delta = target - dragBaseMs
                val sign = if (delta >= 0) "+" else "-"
                Column(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.65f), design.cardShape())
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "$sign${Math.abs(delta) / 1000} 秒",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${formatTime(target)} / ${formatTime(duration)}",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                    )
                }
            }
            if (error != null) {
                Text(
                    error!!,
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(24.dp),
                )
            }
            IconButton(
                onClick = { fullscreen = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape),
            ) {
                Icon(Icons.Rounded.FullscreenExit, contentDescription = "退出全屏", tint = Color.White)
            }
        }
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            // 视频画面（不透明黑底，禁用系统默认控制条，避免与自定义控制重叠）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                videoContent()
                if (error != null) {
                    Text(
                        error!!,
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(24.dp),
                    )
                }
                IconButton(
                    onClick = { fullscreen = true },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                ) {
                    Icon(
                        Icons.Rounded.Fullscreen,
                        contentDescription = "全屏",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BentoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                playing = !playing
                                player.playWhenReady = playing
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .background(MaterialTheme.colorScheme.primary, design.iconShape()),
                        ) {
                            Icon(
                                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playing) "暂停" else "播放",
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${formatTime(position)} / ${formatTime(duration)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                if (duration > 0) "拖动滑块可调整播放进度，全屏后左右滑动最多 ±75 秒" else "正在加载视频信息…",
                                fontSize = 11.sp,
                                color = colors.onCardSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    AbsoluteSlider(
                        value = position.toFloat().coerceIn(0f, duration.coerceAtLeast(1L).toFloat()),
                        onValueChange = {
                            if (duration > 0) {
                                seeking = true
                                position = it.toLong().coerceIn(0L, duration)
                            }
                        },
                        valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
                        onValueChangeFinished = {
                            if (duration > 0) player.seekTo(position)
                            seeking = false
                        },
                    )
                }

                BentoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("预估文件大小", fontSize = 12.sp, color = colors.onCardSecondary)
                        Spacer(Modifier.weight(1f))
                        Text(
                            when {
                                estimatedBytes > 0L -> formatFileSize(estimatedBytes)
                                isLocal -> "本地文件"
                                else -> "估算中…"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("实时网速", fontSize = 12.sp, color = colors.onCardSecondary)
                        Spacer(Modifier.weight(1f))
                        Text(
                            when {
                                displaySpeedBps > 0L -> "${formatFileSize(displaySpeedBps)}/s"
                                playing -> "测速中…"
                                else -> "已暂停"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                BentoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("音量", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(4.dp))
                        AbsoluteSlider(
                            value = volume,
                            onValueChange = {
                                volume = it
                                player.volume = it
                            },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("${(volume * 100).toInt()}%", fontSize = 11.sp, color = colors.onCardSecondary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.BrightnessMedium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("亮度", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(4.dp))
                        AbsoluteSlider(
                            value = brightness,
                            onValueChange = {
                                brightness = it
                                onApplyBrightness(it)
                            },
                            valueRange = 0.1f..1f,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("${(brightness * 100).toInt()}%", fontSize = 11.sp, color = colors.onCardSecondary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "亮度仅作用于当前预览页面，关闭后自动恢复系统亮度。",
                        fontSize = 11.sp,
                        color = colors.onCardSecondary,
                    )
                }

                if (!isLocal) {
                    if (cacheTask == null) {
                        OutlinedButton(
                            onClick = {
                                val cfg = settings
                                cacheTaskId = repository.start(
                                    DownloadRequest(
                                        url = url,
                                        title = title,
                                        autoMerge = cfg.autoMerge,
                                        concurrency = cfg.concurrency,
                                        outputDir = repository.resolveOutputDir(cfg.usePublicDir),
                                        cleanupSegments = cfg.cleanupSegments,
                                        tempDir = File(repository.cacheWorkDir(), "download_work"),
                                    ),
                                )
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = design.cardShape(),
                        ) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("边下边播（后台缓存 MP4）")
                        }
                    } else {
                        val cp = cacheTask.progress
                        val cacheActive = cp.stage in listOf(
                            Progress.Stage.QUEUED,
                            Progress.Stage.PARSING,
                            Progress.Stage.DOWNLOADING,
                            Progress.Stage.MERGING,
                        )
                        BentoCard {
                            Text(
                                "边下边播 · ${cacheStageText(cp)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (cp.stage == Progress.Stage.DOWNLOADING || cp.stage == Progress.Stage.MERGING) {
                                Spacer(Modifier.height(8.dp))
                                AnimatedProgressBar(
                                    progress = if (cp.stage == Progress.Stage.MERGING) null else cp.ratio,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            if (cp.stage == Progress.Stage.DONE && cacheTask.output?.exists() == true) {
                                val out = cacheTask.output
                                Text(
                                    "已缓存为 ${out.name}（${formatFileSize(out.length())}）",
                                    fontSize = 11.sp,
                                    color = colors.onCardSecondary,
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(out)))
                                        player.prepare()
                                        player.playWhenReady = true
                                        switchedToLocal = true
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                                    shape = design.cardShape(),
                                ) {
                                    Text(if (switchedToLocal) "正在播放本地缓存" else "切换播放本地缓存")
                                }
                            } else if (cacheActive) {
                                Text(
                                    "网络播放不受影响，缓存完成后可直接切换为本地 MP4",
                                    fontSize = 11.sp,
                                    color = colors.onCardSecondary,
                                )
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = {
                                        repository.cancel(cacheTask.id)
                                        cacheTaskId = null
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = design.cardShape(),
                                ) { Text("取消后台缓存") }
                            } else {
                                Text(
                                    "缓存${cp.message.ifBlank { "未完成" }}，可重新发起",
                                    fontSize = 11.sp,
                                    color = colors.onCardSecondary,
                                )
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { cacheTaskId = null },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = design.cardShape(),
                                ) { Text("关闭提示") }
                            }
                        }
                    }
                    Button(
                        onClick = { onDownload(url) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = design.cardShape(),
                    ) {
                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("下载此视频")
                    }
                }
                OutlinedButton(
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    shape = design.cardShape(),
                ) {
                    Text("关闭预览")
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return String.format(Locale.US, "%.1f %s", value, units[index])
}

private fun cacheStageText(p: Progress): String = when (p.stage) {
    Progress.Stage.QUEUED -> "排队中"
    Progress.Stage.PARSING -> "解析播放列表"
    Progress.Stage.DOWNLOADING -> "下载中 ${(p.ratio * 100).toInt()}%"
    Progress.Stage.MERGING -> "正在封装 MP4"
    Progress.Stage.DONE -> "缓存完成"
    Progress.Stage.FAILED -> "缓存失败"
    Progress.Stage.CANCELLED -> "已取消"
}

private fun formatTime(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private fun createPlayer(
    context: Context,
    url: String,
    onError: (String) -> Unit,
): ExoPlayer {
    val httpFactory = DefaultHttpDataSource.Factory()
    httpFactory.setUserAgent(DownloadEngine.BROWSER_UA)
    httpFactory.setAllowCrossProtocolRedirects(true)
    httpFactory.setConnectTimeoutMs(15_000)
    httpFactory.setReadTimeoutMs(30_000)
    runCatching {
        val uri = URI(url)
        if (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) {
            val port = if (uri.port > 0) ":${uri.port}" else ""
            httpFactory.setDefaultRequestProperties(mapOf("Referer" to "${uri.scheme}://${uri.host}$port/"))
        }
    }
    val mediaSource = HlsMediaSource.Factory(httpFactory).createMediaSource(MediaItem.fromUri(url))
    val player = ExoPlayer.Builder(context).build()
    player.setMediaSource(mediaSource)
    player.prepare()
    player.playWhenReady = true
    player.addListener(object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) = onError("播放失败：${error.errorCodeName}，请检查地址或网络")
    })
    return player
}
