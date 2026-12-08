package tech.loveace.appv3.ui.screen

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import tech.loveace.appv3.ui.designsystem.ExpressiveArrival
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.designsystem.LocalExpressiveSnack
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.rememberExpressiveHaptics
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.MailPasswordViewModel

/** 拷贝后的剪贴板清除延迟：Android 无法给剪贴板设置过期时间，只能自行延时清除 */
private const val CLIPBOARD_CLEAR_DELAY_MS = 60_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MailPasswordScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: MailPasswordViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val bottomPadding = expressiveListBottomPadding(hasBottomNav = false)

    LaunchedEffect(authViewModel.portalService) { vm.load(authViewModel.portalService) }
    // 离开页面后清除内存中的初始密码，迟到的请求结果也会被 generation 丢弃
    DisposableEffect(Unit) { onDispose { vm.clear() } }

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "企业邮箱初始密码",
                onBack = onBack?.let { back ->
                    {
                        vm.clear()
                        back()
                    }
                },
                actions = {
                    if (state.hasLoaded && !state.isLoading) {
                        ExpressiveIconAction(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "刷新",
                            onClick = { vm.load(authViewModel.portalService) },
                            shape = ExpressiveShapeKind.COOKIE_7,
                            tone = ExpressiveTone.SURFACE_HIGH,
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        ReadableContentBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            maxWidth = 520.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val password = state.password
                when {
                    password != null -> {
                        ExpressiveArrival(order = 0) {
                            MailPasswordHeroRevealCard(
                                loginId = password.loginId,
                                password = password.password,
                            )
                        }
                        state.error?.let { message ->
                            ExpressiveArrival(order = 1) {
                                RefreshErrorCard(message) { vm.load(authViewModel.portalService) }
                            }
                        }
                    }

                    state.isLoading || !state.hasLoaded -> {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.LOADING,
                            title = "正在获取初始密码",
                            description = "正在从学校门户安全读取记录",
                        )
                    }

                    state.error != null -> {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.ERROR,
                            title = "无法获取初始密码",
                            description = state.error,
                            actionText = "重试",
                            onAction = { vm.load(authViewModel.portalService) },
                        )
                    }

                    else -> {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.EMPTY,
                            title = "暂无初始密码",
                            description = "学校系统中没有这条记录。",
                        )
                    }
                }

                ExpressiveArrival(order = 2) {
                    SecurityNoticeCard()
                }
            }
        }
    }
}

@Composable
private fun MailPasswordHeroRevealCard(
    loginId: String,
    password: String,
) {
    val context = LocalContext.current
    val snack = LocalExpressiveSnack.current
    val haptics = rememberExpressiveHaptics()

    var revealed by remember(password) { mutableStateOf(false) }
    var copyCount by remember(password) { mutableIntStateOf(0) }
    var showCopied by remember(password) { mutableStateOf(false) }

    LaunchedEffect(copyCount) {
        if (copyCount > 0) {
            showCopied = true
            delay(2_000)
            showCopied = false
        }
    }

    val maskedText = remember(password) {
        "•".repeat(password.length.coerceIn(8, 16))
    }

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
                icon = Icons.Rounded.VpnKey,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "初始密码凭证",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                Text(
                    text = if (revealed) "已明文展示，注意周围环境" else "默认隐藏以防旁人窥视",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                )
            }
        }

        if (loginId.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            ExpressivePillTag(
                text = "登录名：$loginId",
                tone = ExpressiveTone.SURFACE_LOW,
                icon = Icons.Rounded.AlternateEmail,
                shape = CircleShape,
            )
        }

        Spacer(Modifier.height(18.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.86f))
                .padding(horizontal = 20.dp, vertical = 26.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = revealed,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "mail_password_reveal",
            ) { isRevealed ->
                Text(
                    text = if (isRevealed) password else maskedText,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = if (isRevealed) 1.5.sp else 4.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = {
                    haptics.tick()
                    revealed = !revealed
                },
                modifier = Modifier.weight(1f),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (revealed) "隐藏密码" else "显示密码")
            }

            Button(
                onClick = {
                    copyPasswordToClipboard(context, password)
                    haptics.confirm()
                    copyCount += 1
                    snack?.show(
                        message = "已复制，60 秒后自动清除",
                        icon = Icons.Rounded.ContentCopy,
                        tone = ExpressiveTone.SUCCESS,
                    )
                },
                modifier = Modifier.weight(1f),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = if (showCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (showCopied) "已复制" else "复制密码")
            }
        }
    }
}

@Composable
private fun RefreshErrorCard(
    message: String,
    onRetry: () -> Unit,
) {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.ERROR,
        filled = false,
        radius = 22.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text("重试")
            }
        }
    }
}

@Composable
private fun SecurityNoticeCard() {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        radius = 24.dp,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.SQUARE,
                size = 40.dp,
                tone = ExpressiveTone.WARNING,
                icon = Icons.Rounded.Security,
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "隐私与安全提示",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
                Text(
                    text = "初始密码仅暂存于本页内存中，离开页面后自动清除。复制的内容已标记为敏感信息，并在 60 秒后从剪贴板自动清除。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun copyPasswordToClipboard(context: Context, password: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    val clip = ClipData.newPlainText("", password)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    clipboard.setPrimaryClip(clip)
    // Android 不能给剪贴板设置过期时间，这里延时检查并清除
    val appContext = context.applicationContext
    Handler(Looper.getMainLooper()).postDelayed(
        { clearClipboardIfUnchanged(appContext, password) },
        CLIPBOARD_CLEAR_DELAY_MS,
    )
}

/** 仅当剪贴板仍是同一段密码文本时才清除；读取失败（后台限制）则跳过 */
private fun clearClipboardIfUnchanged(context: Context, password: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    try {
        val clip = clipboard.primaryClip ?: return
        if (clip.itemCount == 0 || clip.getItemAt(0).text?.toString() != password) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    } catch (_: SecurityException) {
        // 无法读取剪贴板时跳过清除
    }
}
