package com.makise.flowexhls.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import com.makise.flowexhls.ui.components.AnimatedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.makise.flowexhls.core.MainViewModel
import com.makise.flowexhls.ui.theme.Dimens
import com.makise.flowexhls.ui.theme.LocalFlowexColors

/** 权限状态卡片：通知权限（进度通知）+ 全部文件权限（公共下载目录） */
@Composable
fun PermissionCards(
    vm: MainViewModel,
    notificationGranted: Boolean,
    onRequestNotification: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalFlowexColors.current
    var hasAllFiles by remember { mutableStateOf(vm.repository.hasAllFilesAccess()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAllFiles = vm.repository.hasAllFilesAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!notificationGranted) {
        BentoCard {
            SectionTitle("开启通知权限", "用于在通知栏实时显示下载进度与取消按钮")
            Spacer(Modifier.height(8.dp))
            AnimatedButton(
                modifier = Modifier.height(Dimens.ButtonHeight).widthIn(min = Dimens.ButtonMinWidth, max = Dimens.ButtonMaxWidth),
                onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    onRequestNotification()
                } else {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    })
                }
            }) {
                Text(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "允许通知" else "前往通知设置",
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !hasAllFiles) {
        BentoCard {
            SectionTitle("全部文件访问权限", "可选：授权后可将文件保存到公共「下载/FlowexHLS」，方便其他播放器直接读取")
            Spacer(Modifier.height(4.dp))
            Text(
                "Android 11+ 系统限制，需手动前往系统设置开启；不授权时默认保存在应用私有目录，不影响下载与合并。",
                fontSize = 12.sp,
                color = colors.onCardSecondary,
            )
            Spacer(Modifier.height(8.dp))
            AnimatedButton(
                modifier = Modifier.height(Dimens.ButtonHeight).widthIn(min = Dimens.ButtonMinWidth, max = Dimens.ButtonMaxWidth),
                onClick = {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        )
                    )
                }.onFailure {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }) {
                Text("前往系统设置开启", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}
