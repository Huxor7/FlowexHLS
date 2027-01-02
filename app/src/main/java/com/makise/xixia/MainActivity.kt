package com.makise.xixia

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import com.makise.xixia.core.MainViewModel
import com.makise.xixia.core.MotionTokens
import com.makise.xixia.ui.components.FloatingNavigationBar
import com.makise.xixia.ui.components.NavItem
import com.makise.xixia.ui.page.AboutPage
import com.makise.xixia.ui.page.HistoryPage
import com.makise.xixia.ui.page.HomePage
import com.makise.xixia.ui.page.InterfaceDesignPage
import com.makise.xixia.ui.page.MergePage
import com.makise.xixia.ui.page.SettingsPage
import com.makise.xixia.ui.page.TasksPage
import com.makise.xixia.ui.theme.Dimens
import com.makise.xixia.ui.theme.XixiaTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val vm: MainViewModel = ViewModelProvider(this)[MainViewModel::class.java]
        handleIncomingIntent(intent, vm)

        setContent {
            val settings by vm.settings.collectAsState()
            XixiaTheme(settings) {
                XixiaM3U8App(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val vm: MainViewModel = ViewModelProvider(this)[MainViewModel::class.java]
        handleIncomingIntent(intent, vm)
    }

    /** 处理其他应用跳转进来的 VIEW / SEND 请求：一律直接进入「预览下载」流程 */
    private fun handleIncomingIntent(intent: Intent, vm: MainViewModel) {
        val data = intent.data
        val hintTitle = extractTitleHint(intent)
        val referrer = extractReferrer(intent)
        when {
            data != null && (data.scheme.equals("http", true) || data.scheme.equals("https", true)) ->
                vm.openExternalUrl(data.toString(), hintTitle, referrer)
            data != null && (data.scheme.equals("content", true) || data.scheme.equals("file", true)) -> {
                val mime = intent.type ?: runCatching { contentResolver.getType(data) }.getOrNull()
                if (isLocalMediaMime(mime)) {
                    // 本地视频 / 音频：直接进入预览播放，不当作 m3u8 文本导入
                    PreviewActivity.start(
                        context = this,
                        url = data.toString(),
                        title = localMediaTitle(data),
                        isLocal = true,
                        isDirectVideo = true,
                    )
                } else {
                    vm.openExternalFile(data)
                }
            }
            intent.getStringExtra(PreviewActivity.EXTRA_DOWNLOAD_URL)?.isNotBlank() == true -> {
                val downloadUrl = intent.getStringExtra(PreviewActivity.EXTRA_DOWNLOAD_URL)!!
                val fromPreview = intent.getBooleanExtra(PreviewActivity.EXTRA_FROM_PREVIEW, false)
                val preferVariantUri = intent.getStringExtra(PreviewActivity.EXTRA_PREFER_VARIANT_URI)
                val preferAudioUri = intent.getStringExtra(PreviewActivity.EXTRA_PREFER_AUDIO_URI)
                // 立即消费一次性 extra，避免重建或返回时重复解析 / 重复拉起预览
                intent.removeExtra(PreviewActivity.EXTRA_DOWNLOAD_URL)
                intent.removeExtra(PreviewActivity.EXTRA_FROM_PREVIEW)
                intent.removeExtra(PreviewActivity.EXTRA_PREFER_VARIANT_URI)
                intent.removeExtra(PreviewActivity.EXTRA_PREFER_AUDIO_URI)
                vm.openExternalUrl(
                    downloadUrl,
                    hintTitle,
                    referrer,
                    autoPreview = !fromPreview,
                    variantUri = preferVariantUri,
                    audioUri = preferAudioUri,
                )
            }
            intent.action == Intent.ACTION_SEND -> {
                val stream = sharedStream(intent)
                if (stream != null) {
                    val streamMime = intent.type
                        ?: runCatching { contentResolver.getType(stream) }.getOrNull()
                    if (isLocalMediaMime(streamMime)) {
                        // 分享本地视频 / 音频（EXTRA_STREAM）：直接进入预览播放
                        PreviewActivity.start(
                            context = this,
                            url = stream.toString(),
                            title = localMediaTitle(stream),
                            isLocal = true,
                            isDirectVideo = true,
                        )
                        return
                    }
                }
                val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                val url = extractUrlFromText(text)
                if (url != null) {
                    vm.openExternalUrl(url, hintTitle ?: titleFromText(text, url), referrer)
                }
            }
        }
    }

    /** 本地视频 / 音频 MIME 判断（排除 m3u8 播放列表文本类型） */
    private fun isLocalMediaMime(mime: String?): Boolean =
        mime != null &&
            (mime.startsWith("video/", true) || mime.startsWith("audio/", true)) &&
            !mime.contains("mpegurl", true)

    /** 提取 ACTION_SEND 分享的本地媒体 Uri（EXTRA_STREAM 优先，其次 ClipData） */
    private fun sharedStream(intent: Intent): Uri? {
        val direct = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (direct != null) return direct
        val clip = intent.clipData ?: return null
        return if (clip.itemCount > 0) clip.getItemAt(0).uri else null
    }

    /** 本地视频 / 音频文件的显示名（去掉扩展名），作为预览页标题 */
    private fun localMediaTitle(uri: android.net.Uri): String {
        val raw = runCatching {
            contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull() ?: uri.lastPathSegment ?: return "本地媒体"
        return raw.substringBeforeLast('.').ifBlank { "本地媒体" }
    }

    /** 外部应用带来的页面标题（浏览器标签页标题、分享标题等） */
    private fun extractTitleHint(intent: Intent): String? {
        val extras = runCatching { intent.extras }.getOrNull() ?: return null
        val candidates = listOfNotNull(
            extras.get(Intent.EXTRA_TITLE)?.toString(),
            extras.get("document_title")?.toString(),
            extras.get("org.chromium.chrome.browser.document_title")?.toString(),
            extras.get(Intent.EXTRA_SUBJECT)?.toString(),
            runCatching { intent.clipData?.description?.label?.toString() }.getOrNull(),
        )
        return candidates.firstOrNull { isUsableTitle(it) }
    }

    /** 来源页面地址：标题缺失时用它读取原网站当前页面的标题 */
    private fun extractReferrer(intent: Intent): String? {
        val extras = runCatching { intent.extras }.getOrNull() ?: return null
        val raw = runCatching { extras.get(Intent.EXTRA_REFERRER)?.toString() }.getOrNull() ?: return null
        return raw.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
    }

    private fun isUsableTitle(raw: String?): Boolean {
        val value = raw?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        if (value.isEmpty() || value.length > 160) return false
        if (value.startsWith("http://", true) || value.startsWith("https://", true)) return false
        if (value.startsWith("//")) return false
        return true
    }

    private fun extractUrlFromText(text: String): String? =
        Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE).find(text)?.value?.trimEnd('.', ',', '。', '，')

    private fun titleFromText(text: String, url: String): String? {
        val rest = text.replace(url, " ").replace(Regex("\\s+"), " ").trim()
        return rest.takeIf { isUsableTitle(it) }
    }
}

private const val SCREEN_MAIN = "main"
private const val SCREEN_DESIGN = "design"
private const val SCREEN_ABOUT = "about"
private const val SCREEN_HISTORY = "history"

@Composable
private fun XixiaM3U8App(vm: MainViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var screen by rememberSaveable { mutableStateOf(SCREEN_MAIN) }
    var dockDragging by remember { mutableStateOf(false) }
    val settings by vm.settings.collectAsState()
    val context = LocalContext.current
    val activity = context as? Activity
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    fun hasNotification(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    var notificationGranted by remember { mutableStateOf(hasNotification()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationGranted = hasNotification()
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotification()) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // 向窗口系统声明刷新率偏好；0 表示跟随系统动态刷新率
    LaunchedEffect(settings.ui.refreshRate) {
        val attrs = activity?.window?.attributes
        if (attrs != null) {
            attrs.preferredRefreshRate = settings.ui.refreshRate.toFloat()
            activity.window?.attributes = attrs
        }
    }

    BackHandler(enabled = screen != SCREEN_MAIN) {
        screen = SCREEN_MAIN
    }

    val items = remember {
        listOf(
            NavItem("下载", Icons.Rounded.Download),
            NavItem("任务", Icons.AutoMirrored.Rounded.ListAlt),
            NavItem("合并", Icons.AutoMirrored.Rounded.MergeType),
            NavItem("设置", Icons.Rounded.Settings),
        )
    }

    val pageState = rememberSaveableStateHolder()
    val pageMs = MotionTokens.scaled(if (dockDragging) 170 else MotionTokens.DurationPage)
    val exitMs = MotionTokens.scaled(if (dockDragging) 150 else MotionTokens.DurationExit)
    val fadeSpec = tween<Float>(pageMs, easing = MotionTokens.EaseOutCubic)
    val slideSpec = tween<IntOffset>(pageMs, easing = MotionTokens.EaseOutCubic)
    val exitFadeSpec = tween<Float>(exitMs, easing = MotionTokens.EaseOutCubic)
    val exitSlideSpec = tween<IntOffset>(exitMs, easing = MotionTokens.EaseOutCubic)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                (fadeIn(fadeSpec) + slideInHorizontally(slideSpec) { it / 24 }) togetherWith
                    (fadeOut(exitFadeSpec) + slideOutHorizontally(exitSlideSpec) { -it / 32 })
            },
            label = "secondary_page_transition",
        ) { current ->
            when (current) {
                SCREEN_DESIGN -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                ) {
                    InterfaceDesignPage(vm = vm, onBack = { screen = SCREEN_MAIN })
                }

                SCREEN_ABOUT -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                ) {
                    AboutPage(onBack = { screen = SCREEN_MAIN })
                }

                SCREEN_HISTORY -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                ) {
                    HistoryPage(
                        vm = vm,
                        onBack = { screen = SCREEN_MAIN },
                        onEntrySelected = {
                            tab = 0
                            screen = SCREEN_MAIN
                        },
                    )
                }

                else -> Box(Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        Box(Modifier.weight(1f)) {
                            AnimatedContent(
                                targetState = tab,
                                transitionSpec = {
                                    val direction = if (targetState > initialState) 1 else -1
                                    (fadeIn(fadeSpec) + slideInHorizontally(slideSpec) { direction * it / 18 }) togetherWith
                                        (fadeOut(exitFadeSpec) + slideOutHorizontally(exitSlideSpec) { -direction * it / 24 })
                                },
                                label = "tab_pages_transition",
                                modifier = Modifier.fillMaxSize(),
                            ) { page ->
                                pageState.SaveableStateProvider(page) {
                                    Box(Modifier.fillMaxSize()) {
                                        when (page) {
                                            0 -> HomePage(
                                                vm = vm,
                                                onGoTasks = { tab = 1 },
                                                onOpenHistory = { screen = SCREEN_HISTORY },
                                                notificationGranted = notificationGranted,
                                                onRequestNotification = {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    }
                                                },
                                            )
                                            1 -> TasksPage(vm)
                                            2 -> MergePage(vm)
                                            else -> SettingsPage(
                                                vm = vm,
                                                onOpenInterfaceDesign = { screen = SCREEN_DESIGN },
                                                onOpenAbout = { screen = SCREEN_ABOUT },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    FloatingNavigationBar(
                        items = items,
                        selected = tab,
                        onSelect = { tab = it },
                        backgroundAlpha = settings.ui.dockBackgroundAlpha,
                        splitIcons = settings.ui.dockSplitIcons,
                        splitIconSize = settings.ui.dockSplitIconSize.dp,
                        splitIconGap = settings.ui.dockSplitIconGap.dp,
                        onDragStateChange = { dockDragging = it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                horizontal = Dimens.FloatingNavHorizontal,
                                vertical = Dimens.FloatingNavBottom,
                            ),
                    )
                }
            }
        }
    }
}
