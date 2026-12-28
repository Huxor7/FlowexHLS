package com.makise.streamtie

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import com.makise.streamtie.core.GlassQuality
import com.makise.streamtie.core.MainViewModel
import com.makise.streamtie.ui.components.DockItem
import com.makise.streamtie.ui.components.LiquidGlassDock
import com.makise.streamtie.ui.page.HomePage
import com.makise.streamtie.ui.page.InterfaceDesignPage
import com.makise.streamtie.ui.page.MergePage
import com.makise.streamtie.ui.page.SettingsPage
import com.makise.streamtie.ui.page.TasksPage
import com.makise.streamtie.ui.theme.StreamTieTheme
import top.yukonga.miuix.kmp.blur.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val vm: MainViewModel = ViewModelProvider(this)[MainViewModel::class.java]
        intent.data?.toString()?.takeIf { it.contains("m3u8", ignoreCase = true) }?.let(vm::setUrl)
        intent.getStringExtra(PreviewActivity.EXTRA_DOWNLOAD_URL)?.let { downloadUrl ->
            vm.setUrl(downloadUrl)
            vm.resolve()
        }

        setContent {
            val settings by vm.settings.collectAsState()
            StreamTieTheme(settings) {
                StreamTieApp(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val downloadUrl = intent.getStringExtra(PreviewActivity.EXTRA_DOWNLOAD_URL) ?: return
        val vm: MainViewModel = ViewModelProvider(this)[MainViewModel::class.java]
        vm.setUrl(downloadUrl)
        vm.resolve()
    }
}

@Composable
private fun StreamTieApp(vm: MainViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showInterfaceDesign by remember { mutableStateOf(false) }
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

    BackHandler(enabled = showInterfaceDesign) {
        showInterfaceDesign = false
    }

    // 页面内容通过 layerBackdrop 录制成背景层，Dock 才能对它做实时模糊与折射（关闭液态玻璃时不录制，节省开销）
    val backdrop = rememberLayerBackdrop()
    val glassEnabled = settings.ui.glassQuality != GlassQuality.OFF && isRuntimeShaderSupported()

    val items = remember {
        listOf(
            DockItem("下载", Icons.Rounded.Download),
            DockItem("任务", Icons.AutoMirrored.Rounded.ListAlt),
            DockItem("合并", Icons.AutoMirrored.Rounded.MergeType),
            DockItem("设置", Icons.Rounded.Settings),
        )
    }

    if (showInterfaceDesign) {
        // 独立二级页面：不显示底部 Dock，由顶部返回键或系统返回键回到设置
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colors.background)
                .statusBarsPadding(),
        ) {
            InterfaceDesignPage(vm = vm, onBack = { showInterfaceDesign = false })
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colors.background),
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(if (glassEnabled) Modifier.layerBackdrop(backdrop) else Modifier)
                ) {
                    when (tab) {
                        0 -> HomePage(
                            vm = vm,
                            onGoTasks = { tab = 1 },
                            notificationGranted = notificationGranted,
                            onRequestNotification = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                        )
                        1 -> TasksPage(vm)
                        2 -> MergePage(vm)
                        else -> SettingsPage(vm, onOpenInterfaceDesign = { showInterfaceDesign = true })
                    }
                }
                LiquidGlassDock(
                    items = items,
                    selected = tab,
                    onSelect = { tab = it },
                    backdrop = if (glassEnabled) backdrop else null,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp),
                )
            }
        }
    }
}
