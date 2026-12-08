package tech.loveace.appv3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import tech.loveace.appv3.service.QqGroupManifest
import tech.loveace.appv3.service.QqGroupService
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.LocalExpressiveSnack
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind

/**
 * 登录页 / "我的"页的交流群入口：拉取 qq_group_v1.json，失败或未启用时整体不渲染。
 */
@Composable
fun QqGroupLoginEntry(modifier: Modifier = Modifier) {
    var manifest by remember { mutableStateOf<QqGroupManifest?>(null) }
    var showPopup by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        manifest = QqGroupService.fetch()
    }

    val current = manifest ?: return
    QqGroupEntryCard(manifest = current, onClick = { showPopup = true }, modifier = modifier)
    if (showPopup) {
        QqGroupPopup(manifest = current, onDismiss = { showPopup = false })
    }
}

/** "我的"页的交流群设置行：拉取失败或未启用时不渲染。 */
@Composable
fun QqGroupSettingsRow(modifier: Modifier = Modifier) {
    QqGroupSettingsItem(index = 0, count = 1, modifier = modifier)
}

/** 支持嵌入分段设置列表的交流群设置项：拉取失败或未启用时不渲染。 */
@Composable
fun QqGroupSettingsItem(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    var manifest by remember { mutableStateOf<QqGroupManifest?>(null) }
    var showPopup by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        manifest = QqGroupService.fetch()
    }

    val current = manifest ?: return
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = "加入交流群",
        subtitle = "${current.title} · 群号 ${current.groupNumber}",
        icon = Icons.Rounded.Groups,
        badgeShape = ExpressiveShapeKind.COOKIE_7,
        badgeTone = ExpressiveTone.PRIMARY,
        chevron = true,
        onClick = { showPopup = true },
        modifier = modifier,
    )
    if (showPopup) {
        QqGroupPopup(manifest = current, onDismiss = { showPopup = false })
    }
}

/** 登录页醒目入口卡片：全宽，点击打开群号与二维码弹窗。 */
@Composable
fun QqGroupEntryCard(
    manifest: QqGroupManifest,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ExpressiveCard(
        modifier = modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE,
        radius = 24.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_7,
                size = 42.dp,
                tone = ExpressiveTone.PRIMARY,
                icon = Icons.Rounded.Groups,
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "加入交流群",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${manifest.title} · 点击查看群号与二维码",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 交流群弹窗：居中卡片 + 半透明遮罩，可通过关闭按钮或点击遮罩关闭。
 */
@Composable
fun QqGroupPopup(
    manifest: QqGroupManifest,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val snack = LocalExpressiveSnack.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .pointerInput(onDismiss) { detectTapGestures(onTap = { onDismiss() }) },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    // 吞掉卡片内的点击，避免冒泡到遮罩导致误关闭
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) },
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ExpressiveShapeBadge(
                        shape = ExpressiveShapeKind.COOKIE_7,
                        size = 56.dp,
                        tone = ExpressiveTone.PRIMARY,
                        icon = Icons.Rounded.Groups,
                    )
                    Text(
                        text = manifest.title,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        textAlign = TextAlign.Center,
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ) {
                        AsyncImage(
                            model = manifest.qrImageUrl,
                            contentDescription = "交流群二维码",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Fit,
                            placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceContainerHighest),
                        )
                    }
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.SURFACE,
                        radius = 20.dp,
                        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "QQ 群号",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = manifest.groupNumber,
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(manifest.groupNumber))
                                    copied = true
                                    snack?.show(
                                        message = "已复制群号 ${manifest.groupNumber}",
                                        icon = Icons.Rounded.Check,
                                        tone = ExpressiveTone.SUCCESS,
                                    )
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (copied) "已复制" else "复制", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { runCatching { uriHandler.openUri(manifest.shareUrl) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = CircleShape,
                        ) {
                            Text("打开加群链接", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                        ) {
                            Text("关闭")
                        }
                    }
                }
            }
        }
    }
}
