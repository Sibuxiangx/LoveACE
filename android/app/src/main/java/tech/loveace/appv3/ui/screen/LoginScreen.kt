package tech.loveace.appv3.ui.screen

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import tech.loveace.appv3.R
import tech.loveace.appv3.data.model.UserCredentials
import tech.loveace.appv3.diagnostics.DiagnosticsUploadState
import tech.loveace.appv3.ui.components.QqGroupLoginEntry
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveArrival
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.viewmodel.AuthState
import tech.loveace.appv3.ui.viewmodel.AuthUiState
import tech.loveace.appv3.util.describeFullWidthChars
import tech.loveace.appv3.util.hasFullWidthChars
import tech.loveace.appv3.util.isWeakSchoolPassword

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    uiState: AuthUiState,
    rememberedCredentials: UserCredentials?,
    onLogin: (userId: String, ecPassword: String, password: String, captchaCode: String?) -> Unit,
    onUserIdChanged: (userId: String) -> Unit,
    onQuickLogin: () -> Unit,
    onSwitchUser: () -> Unit,
    diagnosticsAvailable: Boolean,
    diagnosticsUpload: DiagnosticsUploadState,
    diagnosticsAttemptCount: () -> Int,
    onUploadDiagnostics: () -> Unit,
    onDismissDiagnosticsUpload: () -> Unit,
    onDismissPasswordChange: () -> Unit = {},
) {
    val isWide = LocalIsWideScreen.current
    // 是否有已保存的凭证（可快速登录）
    var showManualLogin by remember { mutableStateOf(rememberedCredentials == null || uiState.errorMessage != null) }
    val isLoading = uiState.state == AuthState.Loading

    // 如果有保存凭证且出错了（含需要重新登录的提示），自动切到手动登录
    LaunchedEffect(uiState.state, uiState.errorMessage) {
        if ((uiState.state == AuthState.Error || uiState.errorMessage != null) && !showManualLogin) {
            showManualLogin = true
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        if (!showManualLogin && rememberedCredentials != null) {
            // ── 快速登录界面 ──
            QuickLoginView(
                userId = rememberedCredentials.userId,
                isLoading = isLoading,
                isWide = isWide,
                onQuickLogin = onQuickLogin,
                onSwitchUser = {
                    onSwitchUser()
                    showManualLogin = true
                },
            )
        } else {
            // ── 手动登录表单 ──
            ManualLoginView(
                diagnosticsAvailable = diagnosticsAvailable,
                diagnosticsUpload = diagnosticsUpload,
                diagnosticsAttemptCount = diagnosticsAttemptCount,
                onUploadDiagnostics = onUploadDiagnostics,
                onDismissDiagnosticsUpload = onDismissDiagnosticsUpload,
                uiState = uiState,
                initialUserId = rememberedCredentials?.userId ?: "",
                initialPassword = rememberedCredentials?.password ?: "",
                isLoading = isLoading,
                isWide = isWide,
                onLogin = onLogin,
                onUserIdChanged = onUserIdChanged,
            )
        }
    }

    // 学校强制改密拦截提示（不是密码错误）
    if (uiState.passwordChangeRequired) {
        PasswordChangeRequiredDialog(onDismiss = onDismissPasswordChange)
    }
}

@Composable
private fun LoginBrandLogo(size: Dp, modifier: Modifier = Modifier) {
    ExpressiveShapeBadge(
        shape = ExpressiveShapeKind.COOKIE_9,
        size = size,
        tone = ExpressiveTone.SURFACE_HIGH,
        modifier = modifier,
    ) {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = "Logo",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
private fun LoginFooter() {
    Text(
        text = "❤ Created By LoveACE Team",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun WideBrandingPane(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        ReadableContentBox(maxWidth = 420.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ExpressiveArrival(order = 0) {
                    LoginBrandLogo(size = 108.dp)
                }
                Spacer(Modifier.height(20.dp))
                ExpressiveArrival(order = 1) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "彩带小工具",
                            style = MaterialTheme.typography.headlineLargeEmphasized,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "安徽财经大学学生工具",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                ExpressiveArrival(order = 2) {
                    PreloginNoticeCard()
                }
                Spacer(Modifier.height(16.dp))
                ExpressiveArrival(order = 3) {
                    TelemetryNotice()
                }
                Spacer(Modifier.height(24.dp))
                LoginFooter()
            }
        }
    }
}

@Composable
private fun QuickLoginView(
    userId: String,
    isLoading: Boolean,
    isWide: Boolean,
    onQuickLogin: () -> Unit,
    onSwitchUser: () -> Unit,
) {
    if (isWide) {
        AdaptiveTwoPane(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 20.dp),
            leftWeight = 0.45f,
            rightWeight = 0.55f,
            horizontalGap = 28.dp,
            isWide = true,
            first = { WideBrandingPane() },
            second = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center,
                ) {
                    ReadableContentBox(maxWidth = 440.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            ExpressiveArrival(order = 1) {
                                ExpressiveCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    tone = ExpressiveTone.SURFACE_LOW,
                                    radius = 32.dp,
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
                                ) {
                                    QuickLoginCardBody(
                                        userId = userId,
                                        isLoading = isLoading,
                                        showWelcomeHeader = true,
                                        onQuickLogin = onQuickLogin,
                                        onSwitchUser = onSwitchUser,
                                    )
                                }
                            }
                            if (!isLoading) {
                                ExpressiveArrival(order = 2) {
                                    QqGroupLoginEntry()
                                }
                            }
                        }
                    }
                }
            },
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            ReadableContentBox(maxWidth = 440.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ExpressiveArrival(order = 0) {
                        LoginBrandLogo(size = 100.dp)
                    }
                    Spacer(Modifier.height(20.dp))
                    ExpressiveArrival(order = 1) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "彩带小工具",
                                style = MaterialTheme.typography.headlineMediumEmphasized,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "欢迎回来，$userId",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    ExpressiveArrival(order = 2) {
                        PreloginNoticeCard()
                    }
                    Spacer(Modifier.height(20.dp))
                    ExpressiveArrival(order = 3) {
                        ExpressiveCard(
                            modifier = Modifier.fillMaxWidth(),
                            tone = ExpressiveTone.SURFACE_LOW,
                            radius = 32.dp,
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 24.dp),
                        ) {
                            QuickLoginCardBody(
                                userId = userId,
                                isLoading = isLoading,
                                showWelcomeHeader = false,
                                onQuickLogin = onQuickLogin,
                                onSwitchUser = onSwitchUser,
                            )
                        }
                    }
                    if (!isLoading) {
                        Spacer(Modifier.height(14.dp))
                        ExpressiveArrival(order = 4) {
                            QqGroupLoginEntry()
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    TelemetryNotice()
                    Spacer(Modifier.height(28.dp))
                    LoginFooter()
                }
            }
        }
    }
}

@Composable
private fun QuickLoginCardBody(
    userId: String,
    isLoading: Boolean,
    showWelcomeHeader: Boolean,
    onQuickLogin: () -> Unit,
    onSwitchUser: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showWelcomeHeader) {
            Text(
                text = "欢迎回来",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = userId,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
        }

        if (isLoading) {
            ExpressiveLoadingIndicator(
                modifier = Modifier.size(56.dp),
                contained = true,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "快速登录中...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Button(
                onClick = onQuickLogin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = CircleShape,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Login, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("快速登录", style = MaterialTheme.typography.titleMedium)
            }
        }

        Spacer(Modifier.height(12.dp))
        TextButton(
            onClick = onSwitchUser,
            enabled = !isLoading,
            shape = CircleShape,
        ) {
            Icon(Icons.Rounded.SwitchAccount, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("切换用户")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualLoginView(
    uiState: AuthUiState,
    initialUserId: String,
    initialPassword: String,
    isLoading: Boolean,
    isWide: Boolean,
    onLogin: (userId: String, ecPassword: String, password: String, captchaCode: String?) -> Unit,
    onUserIdChanged: (userId: String) -> Unit,
    diagnosticsAvailable: Boolean,
    diagnosticsUpload: DiagnosticsUploadState,
    diagnosticsAttemptCount: () -> Int,
    onUploadDiagnostics: () -> Unit,
    onDismissDiagnosticsUpload: () -> Unit,
) {
    var userId by remember { mutableStateOf(initialUserId) }
    var password by remember { mutableStateOf(initialPassword) }
    var captchaInput by remember { mutableStateOf("") }
    var showPwd by remember { mutableStateOf(false) }
    var showPasswordHelp by remember { mutableStateOf(false) }
    var showWeakPasswordDialog by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    // 全角字符校验：中文输入法容易混入全角数字/字母/标点，教务系统只认半角
    val fullWidthHint = when {
        hasFullWidthChars(userId) -> "学号含全角字符 ${describeFullWidthChars(userId)}，请切换为英文半角输入"
        hasFullWidthChars(password) -> "教务密码含全角字符 ${describeFullWidthChars(password)}，请切换为英文半角输入"
        else -> null
    }
    // 验证码：仅当学校要求（已有图片）时生效；去掉首尾空白后必须非空且不含全角字符
    val captchaCode = if (uiState.captchaImage != null) captchaInput.trim() else null
    val captchaOk = captchaCode == null || (captchaCode.isNotEmpty() && !hasFullWidthChars(captchaCode))
    // 冷却期内禁用登录按钮（不触网），剩余秒数每秒刷新
    val cooldownSec = rememberLoginCooldownSeconds(uiState.cooldownUntil)
    val canLogin = !isLoading && cooldownSec == 0L && fullWidthHint == null && userId.isNotBlank() && password.isNotBlank() && captchaOk

    // 学号变化：清除验证码状态，并载入该学号的冷却
    LaunchedEffect(userId) { onUserIdChanged(userId) }
    // 每张新图片（首次获取、点击刷新、验证码错误后重取）都清空已输入的验证码
    LaunchedEffect(uiState.captchaImage) { captchaInput = "" }
    // 账号或密码错误：只清空两个密码输入框，学号保留
    LaunchedEffect(uiState.passwordInvalid) {
        if (uiState.passwordInvalid) {
            password = ""
        }
    }

    fun tryLogin() {
        focusManager.clearFocus()
        if (!canLogin) return
        if (isWeakSchoolPassword(password)) {
            showWeakPasswordDialog = true
        } else {
            onLogin(userId, password, password, captchaCode)
        }
    }

    val formSection: @Composable (Boolean) -> Unit = { showHeader ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ExpressiveCard(
                modifier = Modifier.fillMaxWidth(),
                tone = ExpressiveTone.SURFACE_LOW,
                radius = 32.dp,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 24.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (showHeader) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "登录",
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                            )
                            Text(
                                text = "使用智慧校园 / 教务账号登录",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = userId,
                        onValueChange = { userId = it },
                        label = { Text("学号") },
                        leadingIcon = { Icon(Icons.Rounded.Person, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = OutlinedTextFieldDefaults.roundedShape,
                        colors = OutlinedTextFieldDefaults.tonalColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        enabled = !isLoading,
                        isError = hasFullWidthChars(userId),
                        supportingText = if (hasFullWidthChars(userId)) {
                            { Text("含全角字符 ${describeFullWidthChars(userId)}，请用英文半角", fontSize = 12.sp) }
                        } else null,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("教务密码") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                        trailingIcon = {
                            IconButton(onClick = { showPwd = !showPwd }) {
                                Icon(
                                    if (showPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "切换可见",
                                )
                            }
                        },
                        visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = OutlinedTextFieldDefaults.roundedShape,
                        colors = OutlinedTextFieldDefaults.tonalColors(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { tryLogin() }),
                        enabled = !isLoading,
                        isError = hasFullWidthChars(password),
                        supportingText = if (hasFullWidthChars(password)) {
                            { Text("含全角字符 ${describeFullWidthChars(password)}，请用英文半角", fontSize = 12.sp) }
                        } else null,
                    )
                    uiState.captchaImage?.let { image ->
                        CaptchaField(
                            image = image,
                            value = captchaInput,
                            onValueChange = { captchaInput = it },
                            onRefresh = { onLogin(userId, password, password, null) },
                            enabled = !isLoading,
                            refreshEnabled = !isLoading && cooldownSec == 0L,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Button(
                        onClick = { tryLogin() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = CircleShape,
                        enabled = canLogin,
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = if (isLoading) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                            },
                            disabledContentColor = if (isLoading) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            },
                        ),
                    ) {
                        if (isLoading) {
                            ExpressiveLoadingIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("登录中...", style = MaterialTheme.typography.titleMedium)
                        } else {
                            Text("登录", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    if (cooldownSec > 0L) {
                        Text(
                            text = "请 $cooldownSec 秒后再试",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.errorMessage != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                ExpressiveCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    tone = ExpressiveTone.ERROR,
                    radius = 24.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExpressiveShapeBadge(
                            shape = ExpressiveShapeKind.FLOWER,
                            size = 36.dp,
                            containerColor = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            icon = Icons.Rounded.Warning,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = uiState.errorMessage ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }

    val secondaryActions: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            QqGroupLoginEntry()
            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = { showPasswordHelp = true },
                shape = CircleShape,
            ) {
                Icon(Icons.AutoMirrored.Rounded.HelpOutline, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("不知道密码是什么？")
            }
            if (diagnosticsAvailable) {
                LoginDiagnosticsUploadSection(
                    state = diagnosticsUpload,
                    attemptCount = diagnosticsAttemptCount,
                    onUpload = onUploadDiagnostics,
                    onDismiss = onDismissDiagnosticsUpload,
                )
            }
        }
    }

    if (isWide) {
        AdaptiveTwoPane(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 32.dp, vertical = 20.dp),
            leftWeight = 0.45f,
            rightWeight = 0.55f,
            horizontalGap = 28.dp,
            isWide = true,
            first = { WideBrandingPane() },
            second = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center,
                ) {
                    ReadableContentBox(maxWidth = 440.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ExpressiveArrival(order = 1) {
                                formSection(true)
                            }
                            Spacer(Modifier.height(14.dp))
                            ExpressiveArrival(order = 2) {
                                secondaryActions()
                            }
                        }
                    }
                }
            },
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ReadableContentBox(maxWidth = 440.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(24.dp))
                    ExpressiveArrival(order = 0) {
                        LoginBrandLogo(size = 88.dp)
                    }
                    Spacer(Modifier.height(16.dp))
                    ExpressiveArrival(order = 1) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "彩带小工具",
                                style = MaterialTheme.typography.headlineMediumEmphasized,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "安徽财经大学学生工具",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    ExpressiveArrival(order = 2) {
                        PreloginNoticeCard()
                    }
                    Spacer(Modifier.height(18.dp))
                    ExpressiveArrival(order = 3) {
                        formSection(false)
                    }
                    Spacer(Modifier.height(16.dp))
                    TelemetryNotice()
                    Spacer(Modifier.height(14.dp))
                    ExpressiveArrival(order = 4) {
                        secondaryActions()
                    }
                    Spacer(Modifier.height(28.dp))
                    LoginFooter()
                }
            }
        }
    }

    if (showPasswordHelp) {
        PasswordHelpDialog(onDismiss = { showPasswordHelp = false })
    }

    if (showWeakPasswordDialog) {
        WeakPasswordDialog(
            onDismiss = { showWeakPasswordDialog = false },
            onConfirm = {
                showWeakPasswordDialog = false
                onLogin(userId, password, password, captchaCode)
            },
        )
    }
}

@Composable
internal fun WeakPasswordDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_7,
                size = 44.dp,
                tone = ExpressiveTone.WARNING,
                icon = Icons.Rounded.Lock,
            )
        },
        title = { Text("教务密码可能需要修改", style = MaterialTheme.typography.titleLargeEmphasized) },
        text = {
            Text("你的教务密码是 6 位数字，或 5 位数字加 1 个字母，这类密码较弱，学校系统可能会要求修改。\n\n请先登录学校教务处（智慧校园/教务处），按页面指引修改密码，再用新密码登录本 App。\n\n注意：这里指的是智慧校园/教务处的密码，不是校园网（网关）密码。")
        },
        confirmButton = {
            Button(onClick = onConfirm, shape = CircleShape) { Text("继续登录") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) { Text("取消") }
        },
    )
}

@Composable
private fun TelemetryNotice() {
    Text(
        text = "登录即表示同意上传匿名使用统计（本地随机 ID、学号前四位与加盐哈希、版本和基础设备信息），不会上传密码、完整学号或业务内容。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/**
 * 学校强制改密拦截提示。
 * 这不是密码错误：不清凭据、不计失败次数、不自动重试；由用户自行前往教务系统完成改密。
 */
@Composable
private fun PasswordChangeRequiredDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_7,
                size = 44.dp,
                tone = ExpressiveTone.PRIMARY,
                icon = Icons.Rounded.Lock,
            )
        },
        title = { Text("学校要求修改密码", style = MaterialTheme.typography.titleLargeEmphasized) },
        text = {
            Text("你的账号被学校要求修改密码（通常是密码到期强制更换），这不是密码错误。\n\n请用浏览器登录学校教务系统（智慧校园/教务处），登录时会自动弹出“修改密码”页面，按提示完成修改。完成后回到本 App，用新密码重新登录即可。")
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = CircleShape) { Text("我知道了") }
        },
    )
}

@Composable
private fun PasswordHelpDialog(
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_7,
                size = 44.dp,
                tone = ExpressiveTone.PRIMARY,
                icon = Icons.AutoMirrored.Rounded.HelpOutline,
            )
        },
        title = { Text("密码说明", style = MaterialTheme.typography.titleLargeEmphasized) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PasswordHelpSection(
                    icon = Icons.Rounded.Lock,
                    title = "教务密码（UAAP）",
                    desc = "通常只需填写教务密码，彩带小工具会使用同一密码建立校内访问并登录教务系统，登录界面如下图所示：",
                )
                Image(
                    painter = painterResource(R.drawable.uaap),
                    contentDescription = "UAAP 登录界面",
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp)),
                    contentScale = ContentScale.FillWidth,
                )
                ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = ExpressiveTone.PRIMARY,
                    radius = 20.dp,
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "如果没有修改过密码，默认密码通常是身份证后六位。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = ExpressiveTone.SECONDARY,
                    radius = 20.dp,
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "忘记密码时，请通过学校官方教务系统确认或重置。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = CircleShape) { Text("我知道了") }
        },
    )
}

@Composable
private fun PasswordHelpSection(
    icon: ImageVector,
    title: String,
    desc: String,
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmallEmphasized)
            Spacer(Modifier.height(2.dp))
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 学校网关验证码行：图片固定 44dp 高（保持宽高比），点击刷新；输入框只接受半角 ASCII。
 * 图片为 GIF 原始字节，由 BitmapFactory 解码首帧。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CaptchaField(
    image: ByteArray,
    value: String,
    onValueChange: (String) -> Unit,
    onRefresh: () -> Unit,
    enabled: Boolean,
    refreshEnabled: Boolean,
) {
    val bitmap = remember(image) { BitmapFactory.decodeByteArray(image, 0, image.size)?.asImageBitmap() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text("验证码") },
            singleLine = true,
            modifier = Modifier.weight(1f),
            shape = OutlinedTextFieldDefaults.roundedShape,
            colors = OutlinedTextFieldDefaults.tonalColors(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii,
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            enabled = enabled,
            isError = hasFullWidthChars(value),
            supportingText = if (hasFullWidthChars(value)) {
                { Text("验证码含全角字符，请用英文半角", fontSize = 12.sp) }
            } else null,
        )
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "验证码，点击刷新",
                modifier = Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = refreshEnabled, onClick = onRefresh),
                contentScale = ContentScale.FillHeight,
            )
        }
    }
}

/** 登录冷却剩余秒数（向上取整），每秒刷新一次，归零后自动恢复 */
@Composable
internal fun rememberLoginCooldownSeconds(cooldownUntil: Long): Long {
    val remainingSec by produceState(initialValue = 0L, cooldownUntil) {
        while (true) {
            val leftMs = cooldownUntil - System.currentTimeMillis()
            value = if (leftMs > 0L) (leftMs + 999L) / 1000L else 0L
            if (leftMs <= 0L) break
            delay(1000L)
        }
    }
    return remainingSec
}
