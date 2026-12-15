@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package tech.loveace.appv3.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.designsystem.LocalExpressiveSnack
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.rememberExpressiveHaptics
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.SmartQrScanBridge
import tech.loveace.appv3.ui.viewmodel.SmartScheduleUiState
import tech.loveace.appv3.ui.viewmodel.SmartScheduleViewModel

private const val SMART_SCHEDULE_MAIN_URL = "https://class.loveace.top"
private const val SMART_SCHEDULE_BACKUP_URL = "https://class.linota.cn"

private data class SmartScheduleNotice(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val tone: ExpressiveTone,
    val shape: ExpressiveShapeKind,
)

private val SMART_SCHEDULE_NOTICES = listOf(
    SmartScheduleNotice(
        icon = Icons.Rounded.Computer,
        title = "仅支持电脑与平板",
        body = "仅支持电脑与平板（横屏）浏览器打开网页端智能排课，不支持在手机端直接打开排课网页。",
        tone = ExpressiveTone.PRIMARY,
        shape = ExpressiveShapeKind.COOKIE_9,
    ),
    SmartScheduleNotice(
        icon = Icons.Rounded.Info,
        title = "辅助排课，不代提交",
        body = "本工具仅提供智能排课、冲突检测与选课模拟，无法代您提交选课；正式选课请按「选课清单」在教务系统手动完成。",
        tone = ExpressiveTone.WARNING,
        shape = ExpressiveShapeKind.SUNNY,
    ),
    SmartScheduleNotice(
        icon = Icons.Rounded.Storage,
        title = "本地缓存，拥堵可用",
        body = "支持个人课表与排课方案缓存，学校服务拥堵时仍可离线查看。",
        tone = ExpressiveTone.SECONDARY,
        shape = ExpressiveShapeKind.SOFT_BURST,
    ),
    SmartScheduleNotice(
        icon = Icons.Rounded.Security,
        title = "扫码授权，避免误输密码",
        body = "网页端仅支持手机端「彩带小工具」扫码授权登录，避免密码误输引发学校网关拥堵。",
        tone = ExpressiveTone.SUCCESS,
        shape = ExpressiveShapeKind.CLOVER_4,
    ),
)

@Composable
fun SmartScheduleScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    onNavigateToScan: () -> Unit,
    vm: SmartScheduleViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val pendingScan by SmartQrScanBridge.pending.collectAsStateWithLifecycle()
    val bottomPadding = expressiveListBottomPadding(hasBottomNav = false)
    val context = LocalContext.current
    val snack = LocalExpressiveSnack.current
    val haptics = rememberExpressiveHaptics()

    LaunchedEffect(pendingScan) {
        val raw = pendingScan ?: return@LaunchedEffect
        SmartQrScanBridge.consume()
        vm.onQrScanned(raw)
    }

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "智能排课",
                onBack = onBack,
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        ReadableContentBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            maxWidth = 720.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SmartScheduleHeroCard(
                    accountMasked = state.accountMasked.ifBlank {
                        authState.userId.takeIf { it.isNotBlank() }
                            ?.let { SmartScheduleViewModel.maskAccount(it) }
                            .orEmpty()
                    },
                    isBusy = state.isBusy,
                    onScanClick = {
                        if (!state.isBusy) {
                            haptics.tick()
                            onNavigateToScan()
                        }
                    },
                    onCopyUrl = {
                        copyPlainText(context, SMART_SCHEDULE_MAIN_URL)
                        haptics.confirm()
                        snack?.show(
                            message = "已复制主站网址",
                            icon = Icons.Rounded.ContentCopy,
                            tone = ExpressiveTone.SUCCESS,
                        )
                    },
                    onOpenBrowser = {
                        if (!state.isBusy) {
                            haptics.tick()
                            openInBrowser(context, SMART_SCHEDULE_MAIN_URL)
                        }
                    },
                )

                state.statusMessage?.let { message ->
                    SmartScheduleStatusCard(
                        message = message,
                        success = state.statusSuccess,
                        onRetry = null,
                    )
                }
                state.errorMessage?.let { message ->
                    SmartScheduleStatusCard(
                        message = message,
                        success = false,
                        onRetry = { vm.clearMessages() },
                    )
                }

                ExpressiveSectionHeader(title = "使用说明", prominent = true)
                SMART_SCHEDULE_NOTICES.forEach { notice ->
                    SmartScheduleNoticeCard(notice)
                }
            }
        }
    }

    val captcha = state.captcha
    if (captcha != null) {
        SmartQrCaptchaDialog(
            imageBytes = captcha.imageBytes,
            isBusy = state.isBusy,
            onDismiss = { vm.dismissCaptcha() },
            onSubmit = { code -> vm.submitCaptcha(code) },
        )
    }

    val pendingQr = state.pendingQrUri
    if (pendingQr != null) {
        AlertDialog(
            onDismissRequest = { vm.cancelAuthorization() },
            title = {
                Text(
                    text = "确认授权登录网页端智能排课？",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
            },
            text = {
                Text(
                    text = "将使用当前账号（${state.accountMasked.ifBlank { "当前账号" }}）安全加密授权登录网页端「彩带小工具」智能排课。登录凭证仅通过端到端加密通道发送，不会以明文形式暴露在网页端。",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = { vm.confirmAuthorization() },
                    enabled = !state.isBusy,
                    shape = CircleShape,
                ) {
                    Text("确认授权")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { vm.cancelAuthorization() },
                    enabled = !state.isBusy,
                ) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun SmartScheduleHeroCard(
    accountMasked: String,
    isBusy: Boolean,
    onScanClick: () -> Unit,
    onCopyUrl: () -> Unit,
    onOpenBrowser: () -> Unit,
) {
    HeroCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.PRIMARY,
        filled = false,
        contentPadding = PaddingValues(22.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_9,
                size = 48.dp,
                tone = ExpressiveTone.PRIMARY,
                filled = true,
                icon = Icons.Rounded.AutoAwesome,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "彩带小工具 | 智能排课",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "主站：$SMART_SCHEDULE_MAIN_URL",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "备用节点：$SMART_SCHEDULE_BACKUP_URL",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (accountMasked.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            ExpressivePillTag(
                text = "当前账号：$accountMasked",
                tone = ExpressiveTone.SURFACE_LOW,
                icon = Icons.Rounded.Security,
                shape = CircleShape,
            )
        }

        Spacer(Modifier.height(18.dp))

        Button(
            onClick = onScanClick,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        ) {
            if (isBusy) {
                ExpressiveLoadingIndicator(
                    modifier = Modifier.size(18.dp),
                    contained = false,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isBusy) "正在授权…" else "扫描网页端二维码授权登录",
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onCopyUrl,
                enabled = !isBusy,
                modifier = Modifier.weight(1f),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("复制主站网址")
            }
            FilledTonalButton(
                onClick = onOpenBrowser,
                enabled = !isBusy,
                modifier = Modifier.weight(1f),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("浏览器打开")
            }
        }
    }
}

@Composable
private fun SmartScheduleNoticeCard(notice: SmartScheduleNotice) {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        radius = 22.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            ExpressiveShapeBadge(
                shape = notice.shape,
                size = 40.dp,
                tone = notice.tone,
                icon = notice.icon,
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = notice.title,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = notice.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SmartScheduleStatusCard(
    message: String,
    success: Boolean,
    onRetry: (() -> Unit)?,
) {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = if (success) ExpressiveTone.SUCCESS else ExpressiveTone.ERROR,
        filled = false,
        radius = 22.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text("知道了")
                }
            }
        }
    }
}

@Composable
private fun SmartQrCaptchaDialog(
    imageBytes: ByteArray,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var code by remember(imageBytes) { mutableStateOf("") }
    val bitmap = remember(imageBytes) {
        runCatching { BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) }.getOrNull()
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text(
                text = "需要输入验证码",
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "学校网关要求输入验证码，请输入图片中的字符后继续授权。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "验证码图片",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Text(
                        text = "验证码图片解析失败，请取消后重新扫码。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = code,
                    onValueChange = { value -> code = value.take(8) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("验证码") },
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(code) },
                enabled = !isBusy && code.isNotBlank(),
                shape = CircleShape,
            ) {
                if (isBusy) {
                    ExpressiveLoadingIndicator(
                        modifier = Modifier.size(16.dp),
                        contained = false,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text("提交验证码")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
            ) {
                Text("取消")
            }
        },
    )
}

private fun copyPlainText(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("", text))
}

private fun openInBrowser(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
