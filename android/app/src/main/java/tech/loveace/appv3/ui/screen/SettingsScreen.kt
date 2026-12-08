package tech.loveace.appv3.ui.screen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import tech.loveace.appv3.R
import tech.loveace.appv3.service.AppAnnouncement
import tech.loveace.appv3.service.CourseNotificationService
import tech.loveace.appv3.service.OtaService
import tech.loveace.appv3.service.QqGroupManifest
import tech.loveace.appv3.service.QqGroupService
import tech.loveace.appv3.service.UpdateInfo
import tech.loveace.appv3.ui.components.CropShape
import tech.loveace.appv3.ui.components.ImageCropDialog
import tech.loveace.appv3.ui.components.QqGroupPopup
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveArrival
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressiveLinearProgress
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedColumn
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedSelector
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.designsystem.LocalExpressiveSnack
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.rememberExpressiveHaptics
import tech.loveace.appv3.ui.designsystem.rememberReduceMotion
import tech.loveace.appv3.ui.navigation.MailPasswordRoute
import tech.loveace.appv3.ui.theme.DarkMode
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.RibbonNumeric
import tech.loveace.appv3.ui.theme.ThemeConfig
import tech.loveace.appv3.ui.theme.ThemePresets
import tech.loveace.appv3.ui.theme.ThemeViewModel
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.OtaDialogMode
import tech.loveace.appv3.ui.viewmodel.OtaViewModel
import tech.loveace.appv3.ui.viewmodel.ProfileViewModel
import tech.loveace.appv3.util.AppLogger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    authViewModel: AuthViewModel,
    themeViewModel: ThemeViewModel,
    onBack: (() -> Unit)? = null,
    profileViewModel: ProfileViewModel = viewModel(),
    otaViewModel: OtaViewModel,
    onNavigateToDetail: (Any) -> Unit,
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val themeConfig by themeViewModel.themeConfig.collectAsStateWithLifecycle()
    val profile by profileViewModel.state.collectAsStateWithLifecycle()
    val otaState by otaViewModel.state.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val isWide = LocalIsWideScreen.current
    val snack = LocalExpressiveSnack.current
    val bottomPadding = expressiveListBottomPadding(hasBottomNav = true)
    val currentVersion = remember(context) { OtaService.getCurrentVersion(context) }

    var showNicknameDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showRewardDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var qqGroupManifest by remember { mutableStateOf<QqGroupManifest?>(null) }
    var showQqGroupPopup by remember { mutableStateOf(false) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(Unit) {
        qqGroupManifest = QqGroupService.fetch()
    }

    otaState.noUpdateMessage?.let { msg ->
        LaunchedEffect(msg) {
            snack?.show(msg, icon = Icons.Rounded.Info)
            delay(3000)
            otaViewModel.clearMessage()
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: Exception) {}
            pendingCropUri = uri
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            themeViewModel.setCourseNotification(true)
            CourseNotificationService.start(context)
        }
    }

    fun toggleCourseNotification(enabled: Boolean) {
        if (enabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                themeViewModel.setCourseNotification(true)
                CourseNotificationService.start(context)
            }
        } else {
            themeViewModel.setCourseNotification(false)
            CourseNotificationService.stop(context)
        }
    }

    // 头像裁切对话框
    if (pendingCropUri != null) {
        ImageCropDialog(
            imageUri = pendingCropUri!!,
            cropShape = CropShape.Circle,
            onCropped = { croppedUri ->
                profileViewModel.setAvatarUri(croppedUri.toString())
                pendingCropUri = null
            },
            onDismiss = { pendingCropUri = null },
        )
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val leftPane: @Composable () -> Unit = {
        ExpressiveArrival(order = 0) {
            ProfileHeroCard(
                nickname = profile.nickname,
                userId = authState.userId,
                avatarUri = profile.avatarUri,
                onPickAvatar = { avatarPicker.launch("image/*") },
                onEditNickname = { showNicknameDialog = true },
            )
        }

        ExpressiveArrival(order = 1) {
            AppearanceAndThemeCard(
                themeConfig = themeConfig,
                isWide = isWide,
                onSelectPreset = { themeViewModel.setPreset(it) },
                onSelectDarkMode = { themeViewModel.setDarkMode(it) },
                onToggleDynamicColor = { themeViewModel.setDynamicColor(it) },
            )
        }
    }

    val rightPane: @Composable () -> Unit = {
        // 账号与隐私
        ExpressiveArrival(order = 2) {
            ExpressiveSegmentedColumn(
                header = { ExpressiveSectionHeader("账号与隐私") },
            ) {
                ExpressiveSegmentedRow(
                    index = 0,
                    count = 3,
                    title = "企业邮箱初始密码",
                    subtitle = "查看学校企业邮箱初始密码",
                    icon = Icons.Rounded.Email,
                    badgeShape = ExpressiveShapeKind.SQUARE,
                    badgeTone = ExpressiveTone.PRIMARY,
                    chevron = true,
                    onClick = { onNavigateToDetail(MailPasswordRoute) },
                )
                ExpressiveSegmentedRow(
                    index = 1,
                    count = 3,
                    title = "导出运行日志",
                    subtitle = "分享本地运行日志用于排查问题",
                    icon = Icons.Rounded.Share,
                    badgeShape = ExpressiveShapeKind.COOKIE_6,
                    badgeTone = ExpressiveTone.SECONDARY,
                    chevron = true,
                    onClick = { AppLogger.shareLogFile(context) },
                )
                ExpressiveSegmentedRow(
                    index = 2,
                    count = 3,
                    title = "清除运行日志",
                    subtitle = "清理本地缓存的调试日志",
                    icon = Icons.Rounded.DeleteOutline,
                    badgeShape = ExpressiveShapeKind.COOKIE_7,
                    badgeTone = ExpressiveTone.NEUTRAL,
                    onClick = {
                        AppLogger.clearLogs()
                        snack?.show("已清除本地日志", icon = Icons.Rounded.DeleteOutline)
                    },
                )
            }
        }

        // 通知与体验
        ExpressiveArrival(order = 3) {
            ExpressiveSegmentedColumn(
                header = { ExpressiveSectionHeader("通知与体验") },
            ) {
                ExpressiveSegmentedRow(
                    index = 0,
                    count = 1,
                    title = "常驻通知栏课程提示",
                    subtitle = "在通知栏显示下一节课信息，上课时显示进度",
                    icon = Icons.Rounded.NotificationsActive,
                    badgeShape = ExpressiveShapeKind.CLOVER_4,
                    badgeTone = ExpressiveTone.TERTIARY,
                    trailingContent = {
                        Switch(
                            checked = themeConfig.courseNotificationEnabled,
                            onCheckedChange = { toggleCourseNotification(it) },
                        )
                    },
                    onClick = { toggleCourseNotification(!themeConfig.courseNotificationEnabled) },
                )
            }
        }

        // 交流与关于
        ExpressiveArrival(order = 4) {
            val hasQqGroup = qqGroupManifest != null
            val aboutCount = if (hasQqGroup) 4 else 3
            var rowIdx = 0

            ExpressiveSegmentedColumn(
                header = { ExpressiveSectionHeader("交流与关于") },
            ) {
                val manifest = qqGroupManifest
                if (manifest != null) {
                    ExpressiveSegmentedRow(
                        index = rowIdx++,
                        count = aboutCount,
                        title = "加入交流群",
                        subtitle = "${manifest.title} · 查看群号与二维码",
                        icon = Icons.Rounded.Groups,
                        badgeShape = ExpressiveShapeKind.COOKIE_9,
                        badgeTone = ExpressiveTone.PRIMARY,
                        chevron = true,
                        onClick = { showQqGroupPopup = true },
                    )
                }

                ExpressiveSegmentedRow(
                    index = rowIdx++,
                    count = aboutCount,
                    title = if (otaState.checking) "正在检查更新" else "检查更新",
                    subtitle = otaState.noUpdateMessage ?: "当前版本 v$currentVersion",
                    icon = Icons.Rounded.SystemUpdate,
                    badgeShape = ExpressiveShapeKind.SUNNY,
                    badgeTone = ExpressiveTone.SECONDARY,
                    enabled = !otaState.checking,
                    chevron = !otaState.checking,
                    trailingContent = if (otaState.checking) {
                        { ExpressiveLoadingIndicator(modifier = Modifier.size(22.dp)) }
                    } else null,
                    onClick = { otaViewModel.checkForUpdate(silent = false) },
                )

                ExpressiveSegmentedRow(
                    index = rowIdx++,
                    count = aboutCount,
                    title = "赞赏开发者",
                    subtitle = "如果觉得好用，可以请我喝杯咖啡 ☕",
                    icon = Icons.Rounded.Favorite,
                    badgeShape = ExpressiveShapeKind.HEART,
                    badgeTone = ExpressiveTone.TERTIARY,
                    chevron = true,
                    onClick = { showRewardDialog = true },
                )

                ExpressiveSegmentedRow(
                    index = rowIdx,
                    count = aboutCount,
                    title = "彩带小工具 v3",
                    subtitle = "v$currentVersion · Material 3 Expressive · 开源许可",
                    icon = Icons.Rounded.Code,
                    badgeShape = ExpressiveShapeKind.FLOWER,
                    badgeTone = ExpressiveTone.NEUTRAL,
                    trailingContent = {
                        ExpressivePillTag(
                            text = "v$currentVersion",
                            tone = ExpressiveTone.PRIMARY,
                        )
                    },
                    chevron = true,
                    onClick = { showLicensesDialog = true },
                )
            }
        }

        // 退出登录
        ExpressiveArrival(order = 5) {
            ExpressiveCard(
                modifier = Modifier.fillMaxWidth(),
                tone = ExpressiveTone.ERROR,
                filled = false,
                radius = 24.dp,
                pressedRadius = 16.dp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                onClick = { showLogoutDialog = true },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExpressiveShapeBadge(
                        shape = ExpressiveShapeKind.FLOWER,
                        size = 42.dp,
                        tone = ExpressiveTone.ERROR,
                        filled = true,
                        icon = Icons.AutoMirrored.Rounded.Logout,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "退出登录",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Text(
                            text = "清除当前会话并返回登录页",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.82f),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    Scaffold(
        modifier = if (!isWide) Modifier.nestedScroll(scrollBehavior.nestedScrollConnection) else Modifier,
        topBar = {
            ExpressiveTopAppBar(
                title = "我的",
                subtitle = if (!isWide) "个人资料 · 外观与偏好设置" else null,
                onBack = onBack,
                flexible = !isWide,
                scrollBehavior = if (!isWide) scrollBehavior else null,
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        if (isWide) {
            AdaptiveTwoPane(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp),
                leftWeight = 0.44f,
                rightWeight = 0.56f,
                horizontalGap = 24.dp,
                isWide = true,
                first = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        leftPane()
                    }
                },
                second = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        rightPane()
                    }
                },
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                leftPane()
                rightPane()
            }
        }
    }

    if (showNicknameDialog) {
        NicknameDialog(
            currentNickname = profile.nickname,
            onDismiss = { showNicknameDialog = false },
            onConfirm = {
                profileViewModel.setNickname(it)
                showNicknameDialog = false
            },
        )
    }

    if (showLogoutDialog) {
        LogoutConfirmDialog(
            onDismiss = { showLogoutDialog = false },
            onConfirm = {
                showLogoutDialog = false
                authViewModel.logout()
            },
        )
    }

    if (showRewardDialog) {
        RewardDeveloperDialog(onDismiss = { showRewardDialog = false })
    }

    if (showLicensesDialog) {
        AboutLicensesDialog(
            version = currentVersion,
            onDismiss = { showLicensesDialog = false },
        )
    }

    val currentGroup = qqGroupManifest
    if (showQqGroupPopup && currentGroup != null) {
        QqGroupPopup(
            manifest = currentGroup,
            onDismiss = { showQqGroupPopup = false },
        )
    }
}

@Composable
private fun ProfileHeroCard(
    nickname: String,
    userId: String,
    avatarUri: String?,
    onPickAvatar: () -> Unit,
    onEditNickname: () -> Unit,
) {
    val displayName = nickname.ifEmpty { userId.ifEmpty { "未设置昵称" } }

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
            Box(Modifier.size(74.dp)) {
                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable(onClick = onPickAvatar),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarUri != null) {
                        AsyncImage(
                            model = avatarUri,
                            contentDescription = "头像",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Image(
                            painter = painterResource(R.drawable.logo),
                            contentDescription = "头像",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onPickAvatar),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = "更换头像",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (userId.isNotBlank()) {
                    ExpressivePillTag(
                        text = userId,
                        tone = ExpressiveTone.SURFACE_LOW,
                        icon = Icons.Rounded.Badge,
                        shape = CircleShape,
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            ExpressiveIconAction(
                icon = Icons.Rounded.Edit,
                contentDescription = "修改昵称",
                onClick = onEditNickname,
                shape = ExpressiveShapeKind.COOKIE_7,
                tone = ExpressiveTone.SURFACE_LOW,
                size = 42.dp,
            )
        }
    }
}

@Composable
private fun AppearanceAndThemeCard(
    themeConfig: ThemeConfig,
    isWide: Boolean,
    onSelectPreset: (String) -> Unit,
    onSelectDarkMode: (DarkMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
) {
    val selectedPreset = ThemePresets.byId(themeConfig.presetId)
    val reduceMotion = rememberReduceMotion()
    val haptics = rememberExpressiveHaptics()

    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        radius = 28.dp,
        contentPadding = PaddingValues(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_9,
                size = 38.dp,
                tone = ExpressiveTone.PRIMARY,
                icon = Icons.Rounded.Palette,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "外观与主题",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Text(
                    text = "色彩预设与深色模式",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExpressivePillTag(
                text = selectedPreset.name,
                tone = ExpressiveTone.PRIMARY,
                shape = CircleShape,
            )
        }

        Spacer(Modifier.height(16.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ThemePresets.ALL.forEach { option ->
                val isSelected = themeConfig.presetId == option.id
                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.08f else 1f,
                    animationSpec = if (reduceMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec<Float>(),
                    label = "theme_swatch_scale_${option.id}",
                )
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = false, radius = 24.dp),
                            onClick = {
                                if (!isSelected) {
                                    haptics.tick()
                                    onSelectPreset(option.id)
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveShapeBadge(
                        shape = if (isSelected) ExpressiveShapeKind.COOKIE_9 else ExpressiveShapeKind.CIRCLE,
                        size = 46.dp,
                        containerColor = Color(option.seedArgb),
                        contentColor = Color.White,
                        icon = if (isSelected) Icons.Rounded.Check else null,
                        iconFraction = 0.46f,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "深色模式",
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        ExpressiveSegmentedSelector(
            options = listOf(
                DarkMode.SYSTEM to "跟随系统",
                DarkMode.LIGHT to "浅色",
                DarkMode.DARK to "深色",
            ),
            selected = themeConfig.darkMode,
            onSelect = onSelectDarkMode,
            iconFor = if (isWide) {
                { mode ->
                    when (mode) {
                        DarkMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                        DarkMode.LIGHT -> Icons.Rounded.LightMode
                        DarkMode.DARK -> Icons.Rounded.DarkMode
                    }
                }
            } else null,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { onToggleDynamicColor(!themeConfig.useDynamicColor) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "壁纸动态取色",
                        style = MaterialTheme.typography.titleSmallEmphasized,
                    )
                    Text(
                        text = "使用系统壁纸颜色（部分 ROM 不支持）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = themeConfig.useDynamicColor,
                    onCheckedChange = onToggleDynamicColor,
                )
            }
        }
    }
}

@Composable
fun UpdateDialog(info: UpdateInfo, vm: OtaViewModel) {
    val otaState by vm.state.collectAsStateWithLifecycle()
    val mode = otaState.dialogMode
    val isDownloading = mode == OtaDialogMode.DOWNLOADING

    AlertDialog(
        onDismissRequest = {
            if (!isDownloading && !info.forceUpdate) vm.dismissUpdateDialog()
        },
        shape = RoundedCornerShape(32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            val (badgeShape, badgeTone, badgeIcon) = when (mode) {
                OtaDialogMode.INFO -> Triple(
                    ExpressiveShapeKind.COOKIE_9,
                    ExpressiveTone.PRIMARY,
                    Icons.Rounded.SystemUpdate,
                )
                OtaDialogMode.DOWNLOADING -> Triple(
                    ExpressiveShapeKind.SUNNY,
                    ExpressiveTone.PRIMARY,
                    Icons.Rounded.Download,
                )
                OtaDialogMode.ERROR -> Triple(
                    ExpressiveShapeKind.FLOWER,
                    ExpressiveTone.ERROR,
                    Icons.Rounded.ErrorOutline,
                )
            }
            ExpressiveShapeBadge(
                shape = badgeShape,
                size = 52.dp,
                tone = badgeTone,
                icon = badgeIcon,
            )
        },
        title = {
            Text(
                text = when (mode) {
                    OtaDialogMode.INFO -> "发现新版本 v${info.latestVersion}"
                    OtaDialogMode.DOWNLOADING -> "正在下载更新"
                    OtaDialogMode.ERROR -> "更新失败"
                },
                style = MaterialTheme.typography.titleLargeEmphasized,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (mode) {
                    OtaDialogMode.INFO -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ExpressivePillTag(
                                text = "当前 v${info.currentVersion}",
                                tone = ExpressiveTone.NEUTRAL,
                                shape = CircleShape,
                            )
                            info.latestBuild?.let { build ->
                                ExpressivePillTag(
                                    text = "构建 $build",
                                    tone = ExpressiveTone.SECONDARY,
                                    shape = CircleShape,
                                )
                            }
                        }
                        if (info.content.isNotEmpty()) {
                            Text(
                                text = info.content,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (info.changelog.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "更新日志",
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                info.changelog.forEach { entry ->
                                    Text(
                                        text = "• ${entry.changes}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                        if (info.forceUpdate) {
                            ExpressivePillTag(
                                text = "此版本为强制更新",
                                tone = ExpressiveTone.ERROR,
                                shape = CircleShape,
                            )
                        }
                    }

                    OtaDialogMode.DOWNLOADING -> {
                        Spacer(Modifier.height(4.dp))
                        ExpressiveLinearProgress(
                            progress = { otaState.downloadProgress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${"%.0f".format(otaState.downloadProgress * 100)}%",
                            style = RibbonNumeric.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "请勿关闭此页面",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }

                    OtaDialogMode.ERROR -> {
                        Text(
                            text = otaState.downloadError ?: "未知错误",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (mode) {
                OtaDialogMode.INFO -> {
                    Button(
                        onClick = { vm.startDownload() },
                        shape = CircleShape,
                    ) {
                        Text(if (otaState.downloadedFile != null) "继续安装" else "立即更新")
                    }
                }
                OtaDialogMode.DOWNLOADING -> {}
                OtaDialogMode.ERROR -> {
                    Button(
                        onClick = { vm.retryDownload() },
                        shape = CircleShape,
                    ) {
                        Text(if (otaState.downloadedFile != null) "重试安装" else "重试")
                    }
                }
            }
        },
        dismissButton = {
            when (mode) {
                OtaDialogMode.INFO -> {
                    if (!info.forceUpdate) {
                        Row {
                            TextButton(onClick = { vm.ignoreUpdate() }) { Text("忽略此版本") }
                            TextButton(onClick = { vm.dismissUpdateDialog() }) { Text("稍后再说") }
                        }
                    }
                }
                OtaDialogMode.DOWNLOADING -> {}
                OtaDialogMode.ERROR -> {
                    if (!info.forceUpdate) {
                        TextButton(onClick = { vm.dismissUpdateDialog() }) { Text("取消") }
                    }
                }
            }
        },
    )
}

@Composable
fun AnnouncementDialog(info: AppAnnouncement, vm: OtaViewModel) {
    val otaState by vm.state.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = {
            if (!info.requireConfirmation) vm.dismissAnnouncement()
        },
        shape = RoundedCornerShape(32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_7,
                size = 52.dp,
                tone = ExpressiveTone.SECONDARY,
                icon = Icons.Rounded.Campaign,
            )
        },
        title = {
            Text(
                text = info.title.ifEmpty { "公告" },
                style = MaterialTheme.typography.titleLargeEmphasized,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Text(
                text = info.content,
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = { vm.dismissAnnouncement() },
                enabled = !otaState.dismissingAnnouncement,
                shape = CircleShape,
            ) {
                Text("我知道了")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NicknameDialog(
    currentNickname: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(currentNickname) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.SQUARE,
                size = 50.dp,
                tone = ExpressiveTone.PRIMARY,
                icon = Icons.Rounded.Edit,
            )
        },
        title = {
            Text(
                text = "修改昵称",
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("昵称") },
                singleLine = true,
                shape = OutlinedTextFieldDefaults.roundedShape,
                colors = OutlinedTextFieldDefaults.tonalColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                shape = CircleShape,
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun LogoutConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.FLOWER,
                size = 52.dp,
                tone = ExpressiveTone.ERROR,
                icon = Icons.AutoMirrored.Rounded.Logout,
            )
        },
        title = {
            Text(
                text = "退出登录",
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        },
        text = {
            Text(
                text = "退出后将清除当前登录会话，需要重新验证身份才能使用教务与校园服务。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text("确认退出")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun RewardDeveloperDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.HEART,
                size = 50.dp,
                tone = ExpressiveTone.TERTIARY,
                icon = Icons.Rounded.Favorite,
            )
        },
        title = {
            Text(
                text = "赞赏开发者",
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "如果觉得好用，可以请我喝杯咖啡 ☕",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Image(
                    painter = painterResource(R.drawable.mm_reward_qrcode),
                    contentDescription = "赞赏码",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(22.dp)),
                    contentScale = ContentScale.Fit,
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = CircleShape) {
                Text("关闭")
            }
        },
    )
}

@Composable
private fun AboutLicensesDialog(
    version: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_9,
                size = 52.dp,
                tone = ExpressiveTone.PRIMARY,
                icon = Icons.Rounded.Code,
            )
        },
        title = {
            Text(
                text = "彩带小工具 v3",
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "v$version · Material 3 Expressive\n❤️ Created By LoveACE Team",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "主要开源组件",
                        style = MaterialTheme.typography.titleSmallEmphasized,
                    )
                    Text(
                        text = "• Jetpack Compose & Material 3 (Apache 2.0)\n" +
                            "• OkHttp & Kotlinx Serialization (Apache 2.0)\n" +
                            "• Coil Image Loader (Apache 2.0)\n" +
                            "• Jsoup HTML Parser (MIT)\n" +
                            "• ZXing Core & CameraX (Apache 2.0)\n" +
                            "• Material Color Utilities (Apache 2.0)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = CircleShape) {
                Text("关闭")
            }
        },
    )
}
