package com.makise.streamtie.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makise.streamtie.core.GlassQuality
import com.makise.streamtie.core.MotionTokens
import com.makise.streamtie.ui.theme.CapsuleShape
import com.makise.streamtie.ui.theme.LocalExtendedColors
import com.makise.streamtie.ui.theme.LocalUiDesign
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.colorControls
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.isRuntimeShaderSupported

data class DockItem(val label: String, val icon: ImageVector)

/**
 * 悬浮 Dock：外层栏背景完全透明，只保留每个按钮自身的胶囊背景。
 * 选中按钮应用液态玻璃效果：
 * - FULL：SDF 胶囊折射 + 边缘色散 + 背景模糊
 * - LITE：背景模糊与增饱和
 * - OFF：纯半透明/主题色胶囊
 * [backdrop] 来自页面内容（由 MainActivity 通过 layerBackdrop 录制）。
 */
@Composable
fun LiquidGlassDock(
    items: List<DockItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val ext = LocalExtendedColors.current
    val design = LocalUiDesign.current
    val shaderSupported = backdrop != null && isRuntimeShaderSupported()
    val selectedTint = if (ext.isDark) {
        ext.primaryContainer.copy(alpha = 0.88f)
    } else {
        Color.White.copy(alpha = 0.94f)
    }
    val unselectedTint = if (ext.isDark) Color(0x381E293B) else Color(0x40FFFFFF)
    val selectedIconTint = if (ext.isDark) ext.onPrimaryContainer else MaterialTheme.colors.primary

    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val active = selected == index
            val interaction = remember { MutableInteractionSource() }
            val alpha by animateFloatAsState(
                targetValue = if (active) 1f else 0.72f,
                animationSpec = MotionTokens.standard(),
                label = "dock_alpha",
            )

            val itemModifier = Modifier
                .weight(1f)
                .height(52.dp)
                .clip(CapsuleShape)
                .then(
                    if (active && shaderSupported) {
                        when (design.glassQuality) {
                            GlassQuality.FULL -> Modifier.drawBackdrop(
                                backdrop = backdrop!!,
                                shape = { CapsuleShape },
                                effects = {
                                    padding = maxOf(padding, 16.dp.toPx())
                                    colorControls(brightness = 0f, contrast = 1f, saturation = 1.4f)
                                    blur(3.dp.toPx(), 3.dp.toPx())
                                    lens(
                                        refractionHeight = 10.dp.toPx(),
                                        refractionAmount = 14.dp.toPx(),
                                        chromaticAberration = 0.1f,
                                    )
                                },
                                onDrawSurface = { drawRect(selectedTint) },
                            )
                            GlassQuality.LITE -> Modifier.drawBackdrop(
                                backdrop = backdrop!!,
                                shape = { CapsuleShape },
                                effects = {
                                    padding = maxOf(padding, 10.dp.toPx())
                                    colorControls(brightness = 0f, contrast = 1f, saturation = 1.25f)
                                    blur(6.dp.toPx(), 6.dp.toPx())
                                },
                                onDrawSurface = { drawRect(selectedTint) },
                            )
                            GlassQuality.OFF -> Modifier.background(
                                if (ext.isDark) Color(0xE61E293B) else Color(0xEBFFFFFF),
                                CapsuleShape,
                            )
                        }
                    } else if (active) {
                        Modifier.background(
                            if (ext.isDark) Color(0xE61E293B) else Color(0xEBFFFFFF),
                            CapsuleShape,
                        )
                    } else {
                        Modifier.background(unselectedTint, CapsuleShape)
                    }
                )
                // 去掉默认矩形水波纹，始终为胶囊形
                .clickable(interactionSource = interaction, indication = null) { onSelect(index) }

            Box(
                modifier = itemModifier,
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (active) selectedIconTint else MaterialTheme.colors.onSurface.copy(alpha = alpha),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = item.label,
                        color = if (active) selectedIconTint else MaterialTheme.colors.onSurface.copy(alpha = alpha),
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
