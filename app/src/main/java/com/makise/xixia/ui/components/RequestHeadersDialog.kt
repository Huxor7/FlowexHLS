package com.makise.xixia.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makise.xixia.core.CustomHeaders
import com.makise.xixia.core.MotionTokens
import com.makise.xixia.ui.theme.Dimens
import com.makise.xixia.ui.theme.LocalXixiaColors
import com.makise.xixia.ui.theme.flowexTextFieldColors

/**
 * 自定义请求头编辑弹窗：供需要鉴权 / Referer 防盗链的源站使用。
 * 仅保存在本机，不随设置备份导出，诊断日志自动脱敏。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestHeadersDialog(
    current: CustomHeaders,
    onSave: (CustomHeaders) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalXixiaColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val enterMs = MotionTokens.scaled(MotionTokens.DurationStandard)
    val fieldColors = flowexTextFieldColors()

    var referer by remember { mutableStateOf(current.referer) }
    var cookie by remember { mutableStateOf(current.cookie) }
    var extraText by remember { mutableStateOf(CustomHeaders.formatLines(current.extra)) }
    var hosts by remember { mutableStateOf(current.hosts) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.sheet,
        contentColor = colors.onCard,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
    ) {
        AnimatedVisibility(
            visible = true,
            enter = fadeIn(tween(enterMs, easing = MotionTokens.EaseOutCubic)) +
                slideInVertically(tween(enterMs, easing = MotionTokens.EaseOutCubic)) { it / 5 },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.SettingRowHorizontal),
            ) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "自定义请求头",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onCard,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "用于需要登录态或防盗链的源站；留空则沿用自动 Referer。仅保存在本机，不随设置备份导出，诊断信息会自动脱敏。",
                    fontSize = 12.sp,
                    color = colors.onCardSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = referer,
                    onValueChange = { referer = it },
                    label = { Text("Referer（可选）") },
                    placeholder = { Text("https://example.com/") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = cookie,
                    onValueChange = { cookie = it },
                    label = { Text("Cookie（可选）") },
                    placeholder = { Text("name=value; name2=value2") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = extraText,
                    onValueChange = { extraText = it },
                    label = { Text("其他请求头（可选）") },
                    placeholder = { Text("Authorization: Bearer ...\nX-Custom: value") },
                    minLines = 3,
                    maxLines = 6,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "每行一条，格式「名称: 值」；Host、Content-Length 等协议头会被自动忽略。User-Agent 可在此覆盖默认浏览器标识。",
                    fontSize = 11.sp,
                    color = colors.onCardSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = hosts,
                    onValueChange = { hosts = it },
                    label = { Text("适用域名（建议填写）") },
                    placeholder = { Text("example.com, cdn.example.com") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Cookie 与其他自定义请求头只发送给这里填写的域名及其子域，多个用逗号分隔；留空则对所有请求生效。Referer 与 User-Agent 不受此限制。",
                    fontSize = 11.sp,
                    color = colors.onCardSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            referer = ""
                            cookie = ""
                            extraText = ""
                            hosts = ""
                        },
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(min = 140.dp, max = 260.dp)
                            .height(48.dp),
                        shape = RoundedCornerShape(30.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onCard),
                    ) {
                        Text("清空", fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = {
                            onSave(
                                CustomHeaders(
                                    referer = referer.trim(),
                                    cookie = cookie.trim(),
                                    extra = CustomHeaders.parseLines(extraText),
                                    hosts = hosts.trim(),
                                ),
                            )
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(min = 140.dp, max = 260.dp)
                            .height(48.dp),
                        shape = RoundedCornerShape(30.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent,
                        ),
                    ) {
                        Text("保存并生效", fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}
