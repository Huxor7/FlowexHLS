@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.makise.xixia

import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.rounded.PictureInPictureAlt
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
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.makise.xixia.core.AppSettings
import com.makise.xixia.data.DirectMediaDetector
import com.makise.xixia.data.DownloadEngine
import com.makise.xixia.data.DownloadRepository
import com.makise.xixia.data.DownloadRequest
import com.makise.xixia.data.PreviewPlaybackService
import com.makise.xixia.data.PreviewSizeEstimator
import com.makise.xixia.data.Progress
import com.makise.xixia.ui.components.AnimatedProgressBar
import com.makise.xixia.ui.components.BentoCard
import com.makise.xixia.ui.components.BottomSelectDialog
import com.makise.xixia.ui.components.AbsoluteSlider
import com.makise.xixia.ui.theme.LocalXixiaColors
import com.makise.xixia.ui.theme.LocalUiDesign
import com.makise.xixia.ui.theme.XixiaTheme
import com.makise.xixia.ui.theme.cardShape
import com.makise.xixia.ui.theme.iconShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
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
        const val EXTRA_DIRECT = "preview_direct"
        const val EXTRA_DOWNLOAD_URL = "preview_download_url"
        const val EXTRA_FROM_PREVIEW = "preview_from_preview"

        /** 预览时选中的清晰度 / 音轨地址，返回下载时原样回传以自动恢复选择 */
        const val EXTRA_PREFER_VARIANT_URI = "preview_prefer_variant_uri"
        const val EXTRA_PREFER_AUDIO_URI = "preview_prefer_audio_uri"

        fun start(
            context: Context,
            url: String,
            title: String,
            isLocal: Boolean = false,
            isDirectVideo: Boolean = false,
            variantUri: String? = null,
            audioUri: String? = null,
        ) {
            context.startActivity(
                Intent(context, PreviewActivity::class.java).apply {
                    putExtra(EXTRA_URL, url)
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_LOCAL, isLocal)
                    putExtra(EXTRA_DIRECT, isDirectVideo)
                    putExtra(EXTRA_PREFER_VARIANT_URI, variantUri)
                    putExtra(EXTRA_PREFER_AUDIO_URI, audioUri)
                },
            )
        }
    }

    private var initialBrightness: Float = 0.8f
    private var player: ExoPlayer? = null
    private val pipActive = MutableStateFlow(false)

    private val pauseReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            player?.pause()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        initialBrightness = runCatching {
            Settings.System.getFloat(contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        }.getOrDefault(0.8f).coerceIn(0.1f, 1f)

        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE)?.ifBlank { "视频预览" } ?: "视频预览"
        val isLocal = intent.getBooleanExtra(EXTRA_LOCAL, false)
        val isDirect = intent.getBooleanExtra(EXTRA_DIRECT, false) ||
            DirectMediaDetector.looksLikeDirectMediaUrl(url)
        val preferVariantUri = intent.getStringExtra(EXTRA_PREFER_VARIANT_URI)
        val preferAudioUri = intent.getStringExtra(EXTRA_PREFER_AUDIO_URI)
        val app = application as App
        var playError: String? = null
        val createdPlayer = runCatching {
            createPlayer(context = this, url = url, isDirect = isDirect) { message -> playError = message }
        }.getOrElse { err ->
            com.makise.xixia.core.DiagnosticLog.error("preview", "createPlayer failed: ${err.message}")
            playError = "播放器初始化失败：${err.message ?: "未知错误"}"
            ExoPlayer.Builder(this).build()
        }
        player = createdPlayer
        val exoPlayer = createdPlayer
        // 暂停广播接收器跟随 Activity 生命周期（而非 onStart/onStop）：
        // 退到后台播放时 Activity 已处于 stopped，后台音频服务仍需能通过通知栏暂停播放器
        runCatching {
            ContextCompat.registerReceiver(
                this,
                pauseReceiver,
                IntentFilter(PreviewPlaybackService.ACTION_PAUSE_PLAYER),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.onFailure {
            com.makise.xixia.core.DiagnosticLog.error("preview", "register pauseReceiver failed: ${it.message}")
        }

        setContent {
            val settings by app.settingsStore.settings.collectAsState(initial = AppSettings())
            val inPip by pipActive.collectAsState()
            XixiaTheme(settings) {
                PreviewScreen(
                    player = exoPlayer,
                    initialError = playError,
                    url = url,
                    title = title,
                    isLocal = isLocal,
                    isDirect = isDirect,
                    inPip = inPip,
                    initialBrightness = initialBrightness,
                    settings = settings,
                    repository = app.repository,
                    onApplyBrightness = ::applyBrightness,
                    onFullscreenChange = ::applyFullscreen,
                    onEnterPip = ::enterPip,
                    onClose = { finish() },
                    onDownload = { downloadUrl ->
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                putExtra(EXTRA_DOWNLOAD_URL, downloadUrl)
                                putExtra(EXTRA_FROM_PREVIEW, true)
                                // 回传预览页已确定的标题，避免首页重新解析后用页面标题覆盖用户改过的文件名
                                putExtra(Intent.EXTRA_TITLE, title)
                                // 回传预览时选中的清晰度 / 音轨，重新解析后自动恢复选择
                                putExtra(EXTRA_PREFER_VARIANT_URI, preferVariantUri)
                                putExtra(EXTRA_PREFER_AUDIO_URI, preferAudioUri)
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            },
                        )
                        finish()
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        PreviewPlaybackService.stop(this)
    }

    override fun onResume() {
        super.onResume()
        PreviewPlaybackService.stop(this)
        // 提前写入 PiP 参数（含自动进入与源区域），用户按 Home 时系统可用更好的过渡动画
        runCatching { setPictureInPictureParams(buildPipParams()) }
    }

    override fun onStop() {
        // 仅在「退到后台」而非「关闭返回」时启用后台音频服务，避免销毁路径上 startForeground 与 stopService 竞态崩溃
        if (!isFinishing && !isDestroyed && player?.isPlaying == true && !isInPictureInPictureMode) {
            PreviewPlaybackService.start(this)
        }
        super.onStop()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // 返回 / 关闭预览时不进入画中画，避免 PiP 与 finish 冲突
        if (!isFinishing && !isDestroyed && player?.isPlaying == true && !isInPictureInPictureMode) {
            enterPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipActive.value = isInPictureInPictureMode
        if (isInPictureInPictureMode) PreviewPlaybackService.stop(this)
    }

    private fun enterPip() {
        runCatching {
            val params = buildPipParams()
            runCatching { setPictureInPictureParams(params) }
            enterPictureInPictureMode(params)
        }
    }

    /**
     * 构建 PiP 参数：带上视频画面当前屏幕区域（sourceRectHint），
     * 让系统在进入 / 退出画中画时从画面位置平滑缩放；Android 12+ 同时启用自动进入。
     */
    private fun buildPipParams(): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
        videoSourceRect()?.let { builder.setSourceRectHint(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(true)
        }
        return builder.build()
    }

    private fun videoSourceRect(): Rect? {
        val root = window?.decorView ?: return null
        val playerView = findPlayerView(root) ?: return null
        if (playerView.width <= 0 || playerView.height <= 0) return null
        val rect = Rect()
        return if (playerView.getGlobalVisibleRect(rect)) rect else null
    }

    private fun findPlayerView(view: View): PlayerView? {
        if (view is PlayerView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                findPlayerView(view.getChildAt(i))?.let { return it }
            }
        }
        return null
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
        val currentPlayer = player
        player = null
        runCatching { unregisterReceiver(pauseReceiver) }
        runCatching { currentPlayer?.release() }
        runCatching { restoreBrightness() }
        runCatching { PreviewPlaybackService.stop(this) }
        super.onDestroy()
    }
}

@Composable
private fun PreviewScreen(
    player: ExoPlayer,
    initialError: String? = null,
    url: String,
    title: String,
    isLocal: Boolean,
    isDirect: Boolean,
    inPip: Boolean,
    initialBrightness: Float,
    settings: AppSettings,
    repository: DownloadRepository,
    onApplyBrightness: (Float) -> Unit,
    onFullscreenChange: (Boolean) -> Unit,
    onEnterPip: () -> Unit,
    onClose: () -> Unit,
    onDownload: (String) -> Unit,
) {
    val colors = LocalXixiaColors.current
    val design = LocalUiDesign.current

    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var seeking by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(1f) }
    var brightness by remember { mutableFloatStateOf(initialBrightness) }
    var error by remember { mutableStateOf<String?>(initialError) }
    var fullscreen by remember { mutableStateOf(false) }
    var dragPreviewMs by remember { mutableStateOf<Long?>(null) }
    var dragBaseMs by remember { mutableLongStateOf(0L) }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    var verticalGesture by remember { mutableStateOf<String?>(null) }
    var gestureHint by remember { mutableStateOf<String?>(null) }
    var speed by remember { mutableFloatStateOf(1f) }
    var speedDialog by remember { mutableStateOf(false) }
    var estimatedBytes by remember { mutableLongStateOf(0L) }
    var liveSpeedBps by remember { mutableLongStateOf(0L) }
    var cacheTaskId by remember { mutableStateOf<String?>(null) }
    var switchedToLocal by remember { mutableStateOf(false) }
    val tasks by repository.tasks.collectAsState()
    val cacheTask = cacheTaskId?.let { id -> tasks.firstOrNull { it.id == id } }
    val displaySpeedBps = cacheTask?.progress?.speedBps?.takeIf { it > 0 } ?: liveSpeedBps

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

    LaunchedEffect(url, isDirect) {
        estimatedBytes = withContext(Dispatchers.IO) {
            if (isDirect) {
                runCatching {
                    val engine = DownloadEngine()
                    val probe = DirectMediaDetector.probe(DownloadEngine.defaultClient(), url) {
                        engine.requestBuilder(it)
                    }
                    probe.contentLength.coerceAtLeast(0L)
                }.getOrDefault(0L)
            } else {
                PreviewSizeEstimator.estimate(url) ?: 0L
            }
        }
    }

    val speedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
    if (speedDialog) {
        BottomSelectDialog(
            title = "播放速度",
            options = speedOptions,
            selected = speed,
            onSelect = {
                speed = it
                player.setPlaybackSpeed(it)
            },
            onDismiss = { speedDialog = false },
            optionLabel = { if (it == 1f) "1.0×（正常）" else "${it}×" },
        )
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

    if (inPip) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            videoContent()
        }
        return
    }

    if (fullscreen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            videoContent()
            // 全屏垂直手势：左半屏调亮度，右半屏调音量（不消费水平手势，与 ±75 秒快进共存）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { verticalGesture = null },
                            onVerticalDrag = { change, dragAmount ->
                                val left = change.position.x < size.width / 2f
                                val kind = if (left) "brightness" else "volume"
                                if (verticalGesture == null) verticalGesture = kind
                                if (verticalGesture == kind) {
                                    change.consume()
                                    val delta = -dragAmount / size.height.coerceAtLeast(1) * 1.2f
                                    if (left) {
                                        brightness = (brightness + delta).coerceIn(0.1f, 1f)
                                        onApplyBrightness(brightness)
                                        gestureHint = "亮度 ${(brightness * 100).toInt()}%"
                                    } else {
                                        volume = (volume + delta).coerceIn(0f, 1f)
                                        player.volume = volume
                                        gestureHint = "音量 ${(volume * 100).toInt()}%"
                                    }
                                }
                            },
                            onDragEnd = {
                                verticalGesture = null
                                gestureHint = null
                            },
                            onDragCancel = {
                                verticalGesture = null
                                gestureHint = null
                            },
                        )
                    },
            )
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
            if (gestureHint != null && dragPreviewMs == null) {
                Text(
                    gestureHint!!,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.65f), design.cardShape())
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
            if (error != null) {
                Text(
                    error!!,
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(24.dp),
                )
            }
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onEnterPip,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape),
                ) {
                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "画中画", tint = Color.White)
                }
                IconButton(
                    onClick = { fullscreen = false },
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape),
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = "退出全屏", tint = Color.White)
                }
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
                Row(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onEnterPip,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                    ) {
                        Icon(
                            Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "画中画",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    IconButton(
                        onClick = { fullscreen = true },
                        modifier = Modifier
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
                                if (duration > 0) {
                                    "拖动滑块调整进度；全屏左右滑动 ±75 秒，左侧上下调亮度、右侧上下调音量"
                                } else "正在加载视频信息…",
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
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { speedDialog = true }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("播放速度", fontSize = 12.sp, color = colors.onCardSecondary)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${speed}×",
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
                                        tempDir = File(repository.workDir(), "download_work"),
                                        directMedia = isDirect,
                                        directMediaExt = DirectMediaDetector.extensionOf(url) ?: "mp4",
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
    isDirect: Boolean,
    onError: (String) -> Unit,
): ExoPlayer {
    val httpFactory = DefaultHttpDataSource.Factory()
    httpFactory.setUserAgent(com.makise.xixia.core.ActiveRequestHeaders.userAgent())
    httpFactory.setAllowCrossProtocolRedirects(true)
    httpFactory.setConnectTimeoutMs(15_000)
    httpFactory.setReadTimeoutMs(30_000)
    httpFactory.setDefaultRequestProperties(com.makise.xixia.core.ActiveRequestHeaders.media3Properties(url))
    // DefaultMediaSourceFactory 同时支持 HLS 播放列表与 mp4/m4v/mov/webm 等渐进式文件
    val mediaItem = MediaItem.Builder()
        .setUri(url)
        .apply {
            // 解析阶段已确定是 HLS 播放列表：为无扩展名地址显式指定 MIME，避免被误判为渐进式视频
            if (!isDirect) setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
        }
        .build()
    val mediaSource = DefaultMediaSourceFactory(DefaultDataSource.Factory(context, httpFactory))
        .createMediaSource(mediaItem)
    val player = ExoPlayer.Builder(context).build()
    player.setMediaSource(mediaSource)
    player.setAudioAttributes(
        AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build(),
        true,
    )
    player.setWakeMode(C.WAKE_MODE_LOCAL)
    player.prepare()
    player.playWhenReady = true
    player.addListener(object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) = onError("播放失败：${error.errorCodeName}，请检查地址或网络")
    })
    return player
}
