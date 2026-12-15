package tech.loveace.appv3.ui.screen

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.ElectricBolt
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.material3.ripple
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import tech.loveace.appv3.R
import tech.loveace.appv3.analytics.Analytics
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.LocalWindowWidthSizeClass
import tech.loveace.appv3.ui.designsystem.rememberExpressiveHaptics
import tech.loveace.appv3.ui.designsystem.rememberReduceMotion
import tech.loveace.appv3.ui.navigation.*
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.ThemeViewModel
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.OtaViewModel
import tech.loveace.appv3.ui.viewmodel.ProfileViewModel

data class BottomNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val route: Any,
    val useAvatar: Boolean = false,
)

/**
 * 宽屏统一类型安全导航目的地（取代原先脆弱的数组下标映射）。
 */
private enum class WideDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val section: String? = null,
    val trackFeature: Boolean = false,
) {
    HOME("首页", Icons.Filled.School, Icons.Outlined.School, section = "主要"),
    AAC("爱安财", Icons.Filled.VolunteerActivism, Icons.Outlined.VolunteerActivism),
    SCORES("成绩查询", Icons.Filled.Grade, Icons.Outlined.Grade, section = "教务服务", trackFeature = true),
    EXAM("考试安排", Icons.Filled.EventNote, Icons.Outlined.EventNote, trackFeature = true),
    SCHEDULE("课表总览", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, trackFeature = true),
    SEMESTER_SCHEDULE("学期课表", Icons.Filled.ViewWeek, Icons.Outlined.ViewWeek, trackFeature = true),
    COURSE_OFFERING("开课查询", Icons.Filled.Search, Icons.Outlined.Search, trackFeature = true),
    FREE_CLASSROOM("空闲教室", Icons.Filled.Place, Icons.Outlined.Place, trackFeature = true),
    PLAN("培养方案", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, trackFeature = true),
    EVALUATION("自动评教", Icons.Filled.RateReview, Icons.Outlined.RateReview, trackFeature = true),
    SMART_SCHEDULE("智能排课", Icons.Filled.QrCodeScanner, Icons.Outlined.QrCodeScanner, trackFeature = true),
    YKT("一卡通", Icons.Filled.CreditCard, Icons.Outlined.CreditCard, section = "校园生活", trackFeature = true),
    ELECTRICITY("电费查询", Icons.Filled.ElectricBolt, Icons.Outlined.ElectricBolt, trackFeature = true),
    ACCESS("门禁查询", Icons.Filled.MeetingRoom, Icons.Outlined.MeetingRoom, trackFeature = true),
    BORROWING("我的借阅", Icons.Filled.LibraryBooks, Icons.Outlined.LibraryBooks, trackFeature = true),
    REPAIR("零星维修", Icons.Filled.Build, Icons.Outlined.Build, trackFeature = true),
    ONE_STOP("一站式服务", Icons.Filled.SupportAgent, Icons.Outlined.SupportAgent, trackFeature = true),
    COMPETITION("竞赛获奖", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, section = "素质拓展", trackFeature = true),
    LABOR("劳动俱乐部", Icons.Filled.Handshake, Icons.Outlined.Handshake, trackFeature = true),
    SETTINGS("我的", Icons.Filled.Person, Icons.Outlined.Person, section = "设置"),
}

/**
 * 自适应主 Shell：
 * - 窄屏（Compact）：浮动胶囊 M3 1.5 [ShortNavigationBar] + 4 主 Tab + 压栈详情页
 * - 宽屏（Medium/Expanded）：M3 1.5 可折叠 [WideNavigationRail] + 全部功能直达（复用同一批单源页面）
 */
@Composable
fun MainShell(
    authViewModel: AuthViewModel,
    themeViewModel: ThemeViewModel,
    otaViewModel: OtaViewModel,
    onNavigateToDetail: (Any) -> Unit,
    profileViewModel: ProfileViewModel = viewModel(),
    navigateToSchedule: Boolean = false,
    onScheduleNavigated: () -> Unit = {},
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current

    LaunchedEffect(authState.userId) {
        if (authState.userId.isNotEmpty()) {
            profileViewModel.setActiveUserId(authState.userId)
        }
    }

    if (isWide) {
        WideShell(
            authViewModel = authViewModel,
            themeViewModel = themeViewModel,
            otaViewModel = otaViewModel,
            profileViewModel = profileViewModel,
            onNavigateToDetail = onNavigateToDetail,
            navigateToSchedule = navigateToSchedule,
            onScheduleNavigated = onScheduleNavigated,
        )
    } else {
        LaunchedEffect(navigateToSchedule) {
            if (navigateToSchedule) {
                onScheduleNavigated()
                onNavigateToDetail(ScheduleRoute)
            }
        }
        CompactShell(
            authViewModel = authViewModel,
            themeViewModel = themeViewModel,
            otaViewModel = otaViewModel,
            onNavigateToDetail = onNavigateToDetail,
            profileViewModel = profileViewModel,
        )
    }
}

@Composable
private fun CompactShell(
    authViewModel: AuthViewModel,
    themeViewModel: ThemeViewModel,
    otaViewModel: OtaViewModel,
    onNavigateToDetail: (Any) -> Unit,
    profileViewModel: ProfileViewModel,
) {
    val navController = rememberNavController()
    val profileState by profileViewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberExpressiveHaptics()

    val navItems = listOf(
        BottomNavItem("首页", Icons.Rounded.Home, Icons.Outlined.Home, HomeRoute),
        BottomNavItem("爱安财", Icons.Rounded.VolunteerActivism, Icons.Outlined.VolunteerActivism, AACRoute),
        BottomNavItem("更多", Icons.Rounded.GridView, Icons.Outlined.GridView, MoreRoute),
        BottomNavItem("我的", Icons.Rounded.Person, Icons.Outlined.Person, SettingsRoute, useAvatar = true),
    )
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    // Android 12+ 启用局部降采样硬件模糊（仅模糊底栏胶囊区域，0.5x 降采样，静止零开销）
    val supportsBackdropBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val density = LocalDensity.current
    val contentLayer = rememberGraphicsLayer()
    val blurLayer = rememberGraphicsLayer()
    val capsulePath = remember { Path() }
    var navBarBounds by remember { mutableStateOf(Rect.Zero) }
    val downscale = 0.5f

    if (supportsBackdropBlur) {
        val blurRadiusPx = with(density) { 16.dp.toPx() * downscale }
        LaunchedEffect(blurRadiusPx) {
            blurLayer.renderEffect = BlurEffect(blurRadiusPx, blurRadiusPx, TileMode.Clamp)
            blurLayer.clip = true
        }
    }

    LaunchedEffect(currentRoute) {
        currentRoute?.substringAfterLast('.')?.let { Analytics.trackScreen(it) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (supportsBackdropBlur) {
                        Modifier.drawWithContent {
                            contentLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(contentLayer)

                            val bounds = navBarBounds
                            if (!bounds.isEmpty && bounds.width > 1f && bounds.height > 1f) {
                                val lw = (bounds.width * downscale).roundToInt().coerceAtLeast(1)
                                val lh = (bounds.height * downscale).roundToInt().coerceAtLeast(1)
                                blurLayer.record(size = IntSize(lw, lh)) {
                                    scale(scaleX = downscale, scaleY = downscale, pivot = Offset.Zero) {
                                        translate(left = -bounds.left, top = -bounds.top) {
                                            drawLayer(contentLayer)
                                        }
                                    }
                                }
                                val corner = bounds.height / 2f
                                capsulePath.reset()
                                capsulePath.addRoundRect(
                                    RoundRect(
                                        rect = bounds,
                                        cornerRadius = CornerRadius(corner, corner),
                                    ),
                                )
                                clipPath(capsulePath) {
                                    translate(left = bounds.left, top = bounds.top) {
                                        scale(
                                            scaleX = 1f / downscale,
                                            scaleY = 1f / downscale,
                                            pivot = Offset.Zero,
                                        ) {
                                            drawLayer(blurLayer)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
            enterTransition = { fadeIn(effectsSpec) },
            exitTransition = { fadeOut(effectsSpec) },
        ) {
            composable<HomeRoute> { HomeScreen(authViewModel, onNavigateToDetail, profileVm = profileViewModel) }
            composable<AACRoute> { AACScreen(authViewModel) }
            composable<MoreRoute> { MoreScreen(onNavigateToDetail) }
            composable<SettingsRoute> {
                SettingsScreen(
                    authViewModel = authViewModel,
                    themeViewModel = themeViewModel,
                    profileViewModel = profileViewModel,
                    otaViewModel = otaViewModel,
                    onNavigateToDetail = onNavigateToDetail,
                )
            }
        }

        // 轻量磨砂玻璃浮动胶囊底栏（API 31+ 硬件局部模糊，低版本轻透明降级）
        ExpressiveFloatingNavBar(
            items = navItems,
            currentRoute = currentRoute,
            avatarUri = profileState.avatarUri,
            backdropBlurred = supportsBackdropBlur,
            onBoundsInParentChanged = { rect ->
                if (rect != navBarBounds) navBarBounds = rect
            },
            onSelect = { item ->
                haptics.tick()
                navController.navigate(item.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun ExpressiveFloatingNavBar(
    items: List<BottomNavItem>,
    currentRoute: String?,
    avatarUri: String?,
    backdropBlurred: Boolean,
    onBoundsInParentChanged: (Rect) -> Unit,
    onSelect: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val selectedIndex = items.indexOfFirst { currentRoute == it.route::class.qualifiedName }.coerceAtLeast(0)
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val dockPadding = 5.dp
    val itemHeight = 50.dp

    val glassTint = when {
        backdropBlurred && isDark -> colors.surfaceContainerHigh.copy(alpha = 0.62f)
        backdropBlurred -> colors.surfaceContainerLowest.copy(alpha = 0.68f)
        isDark -> colors.surfaceContainerHigh.copy(alpha = 0.90f)
        else -> colors.surfaceContainer.copy(alpha = 0.90f)
    }
    val glassBorderBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.16f),
                colors.outlineVariant.copy(alpha = 0.18f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.72f),
                colors.outlineVariant.copy(alpha = 0.28f),
            )
        },
    )
    val activePillColor = colors.primaryContainer.copy(alpha = if (backdropBlurred) 0.84f else 0.94f)

    Surface(
        modifier = modifier
            .widthIn(max = 340.dp)
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                onBoundsInParentChanged(coords.boundsInParent())
            },
        shape = CircleShape,
        color = glassTint,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, glassBorderBrush),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dockPadding),
        ) {
            val slotWidth = if (items.isNotEmpty()) maxWidth / items.size else 0.dp
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = if (reduceMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "nav_pill_offset",
            )

            // 弹簧滑动指示胶囊（与外层 CircleShape 保持同心圆角）
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .height(itemHeight)
                    .clip(CircleShape)
                    .background(activePillColor),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == selectedIndex
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        animationSpec = if (reduceMotion) snap() else MaterialTheme.motionScheme.defaultEffectsSpec(),
                        label = "nav_item_color_$index",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.06f else 1f,
                        animationSpec = if (reduceMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                        label = "nav_icon_scale_$index",
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(itemHeight)
                            .clip(CircleShape)
                            .semantics {
                                selected = isSelected
                                role = Role.Tab
                            }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true),
                                onClick = {
                                    if (!isSelected) onSelect(item)
                                },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (item.useAvatar) {
                                Box(
                                    modifier = Modifier
                                        .size(23.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(1.5.dp, colors.primary, CircleShape)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AvatarIcon(avatarUri = avatarUri, size = 21)
                                }
                            } else {
                                Icon(
                                    imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(21.dp),
                                    tint = contentColor,
                                )
                            }
                        }
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WideShell(
    authViewModel: AuthViewModel,
    themeViewModel: ThemeViewModel,
    otaViewModel: OtaViewModel,
    profileViewModel: ProfileViewModel,
    onNavigateToDetail: (Any) -> Unit,
    navigateToSchedule: Boolean,
    onScheduleNavigated: () -> Unit,
) {
    val profileState by profileViewModel.state.collectAsStateWithLifecycle()
    val widthClass = LocalWindowWidthSizeClass.current
    val railState = rememberWideNavigationRailState(
        initialValue = if (widthClass == WindowWidthSizeClass.Expanded) {
            WideNavigationRailValue.Expanded
        } else {
            WideNavigationRailValue.Collapsed
        },
    )
    val railExpanded = railState.targetValue == WideNavigationRailValue.Expanded
    val scope = rememberCoroutineScope()
    val haptics = rememberExpressiveHaptics()

    var selected by rememberSaveable {
        mutableStateOf(if (navigateToSchedule) WideDestination.SCHEDULE else WideDestination.HOME)
    }
    var mailPasswordOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(selected) {
        mailPasswordOpen = false
        Analytics.trackScreen(selected.label)
    }

    LaunchedEffect(navigateToSchedule) {
        if (navigateToSchedule) {
            selected = WideDestination.SCHEDULE
            onScheduleNavigated()
        }
    }

    fun navigateFromHomeOrSettings(route: Any) {
        when (route) {
            is YKTRoute -> selected = WideDestination.YKT
            is ScoresRoute -> selected = WideDestination.SCORES
            is ExamRoute -> selected = WideDestination.EXAM
            is ScheduleRoute -> selected = WideDestination.SCHEDULE
            is SemesterScheduleRoute -> selected = WideDestination.SEMESTER_SCHEDULE
            is CourseScheduleRoute -> selected = WideDestination.COURSE_OFFERING
            is FreeClassroomRoute -> selected = WideDestination.FREE_CLASSROOM
            is PlanRoute -> selected = WideDestination.PLAN
            is TeacherEvaluationRoute -> selected = WideDestination.EVALUATION
            is SmartScheduleRoute -> selected = WideDestination.SMART_SCHEDULE
            is ElectricityRoute -> selected = WideDestination.ELECTRICITY
            is AccessRecordsRoute -> selected = WideDestination.ACCESS
            is BorrowingRoute -> selected = WideDestination.BORROWING
            is RepairRoute -> selected = WideDestination.REPAIR
            is OneStopRoute -> selected = WideDestination.ONE_STOP
            is CompetitionRoute -> selected = WideDestination.COMPETITION
            is LaborClubRoute -> selected = WideDestination.LABOR
            is MailPasswordRoute -> {
                selected = WideDestination.SETTINGS
                mailPasswordOpen = true
            }
            else -> onNavigateToDetail(route)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        WideNavigationRail(
            state = railState,
            colors = WideNavigationRailDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            header = {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = if (railExpanded) Alignment.Start else Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ExpressiveIconAction(
                            icon = if (railExpanded) Icons.Rounded.MenuOpen else Icons.Rounded.Menu,
                            contentDescription = if (railExpanded) "收起导航栏" else "展开导航栏",
                            onClick = { scope.launch { railState.toggle() } },
                            shape = ExpressiveShapeKind.COOKIE_7,
                            tone = ExpressiveTone.PRIMARY,
                        )
                        if (railExpanded) {
                            ExpressiveShapeBadge(
                                shape = ExpressiveShapeKind.COOKIE_9,
                                size = 36.dp,
                                tone = ExpressiveTone.SURFACE_HIGH,
                            ) {
                                AvatarIcon(avatarUri = profileState.avatarUri, size = 36)
                            }
                            Column {
                                Text(
                                    text = "彩带小工具",
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = profileState.nickname.ifBlank { "校园工具箱" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
            ) {
                WideDestination.entries.forEach { dest ->
                    if (railExpanded && dest.section != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = dest.section,
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                        )
                    }
                    val isSelected = selected == dest
                    WideNavigationRailItem(
                        selected = isSelected,
                        onClick = {
                            if (!isSelected || mailPasswordOpen) {
                                haptics.tick()
                                selected = dest
                                mailPasswordOpen = false
                                if (dest.trackFeature) Analytics.trackFeature(dest.label)
                            }
                        },
                        railExpanded = railExpanded,
                        icon = {
                            if (dest == WideDestination.SETTINGS && profileState.avatarUri != null) {
                                AvatarIcon(avatarUri = profileState.avatarUri, size = 24)
                            } else {
                                Icon(
                                    imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                )
                            }
                        },
                        label = {
                            Text(
                                text = dest.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            AnimatedContent(
                targetState = Pair(selected, mailPasswordOpen),
                transitionSpec = { fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec) },
                label = "wide_content_switch",
            ) { (dest, mailOpen) ->
                when (dest) {
                    WideDestination.HOME -> HomeScreen(
                        authViewModel = authViewModel,
                        onNavigateToDetail = ::navigateFromHomeOrSettings,
                        profileVm = profileViewModel,
                    )
                    WideDestination.AAC -> AACScreen(authViewModel)
                    WideDestination.SCORES -> ScoresScreen(authViewModel, onBack = null)
                    WideDestination.EXAM -> ExamScreen(authViewModel, onBack = null)
                    WideDestination.SCHEDULE -> ScheduleScreen(authViewModel, onBack = null)
                    WideDestination.SEMESTER_SCHEDULE -> SemesterScheduleScreen(authViewModel, onBack = null)
                    WideDestination.COURSE_OFFERING -> CourseScheduleScreen(authViewModel, onBack = null)
                    WideDestination.FREE_CLASSROOM -> FreeClassroomScreen(authViewModel, onBack = null)
                    WideDestination.PLAN -> PlanScreen(authViewModel, onBack = null)
                    WideDestination.EVALUATION -> TeacherEvaluationScreen(authViewModel, onBack = null)
                    WideDestination.SMART_SCHEDULE -> SmartScheduleScreen(
                        authViewModel = authViewModel,
                        onBack = null,
                        onNavigateToScan = { onNavigateToDetail(SmartQRScanRoute) },
                    )
                    WideDestination.YKT -> YKTScreen(authViewModel, onBack = null)
                    WideDestination.ELECTRICITY -> ElectricityScreen(authViewModel, onBack = null)
                    WideDestination.ACCESS -> AccessRecordsScreen(authViewModel, onBack = null)
                    WideDestination.BORROWING -> BorrowingScreen(authViewModel, onBack = null)
                    WideDestination.REPAIR -> RepairScreen(authViewModel, onBack = null)
                    WideDestination.ONE_STOP -> OneStopScreen(authViewModel, onBack = null)
                    WideDestination.COMPETITION -> CompetitionScreen(authViewModel, onBack = null)
                    WideDestination.LABOR -> LaborClubScreen(
                        authViewModel = authViewModel,
                        onBack = null,
                        onNavigateToScan = { onNavigateToDetail(QRScanRoute) },
                    )
                    WideDestination.SETTINGS -> {
                        if (mailOpen) {
                            MailPasswordScreen(
                                authViewModel = authViewModel,
                                onBack = { mailPasswordOpen = false },
                            )
                        } else {
                            SettingsScreen(
                                authViewModel = authViewModel,
                                themeViewModel = themeViewModel,
                                profileViewModel = profileViewModel,
                                otaViewModel = otaViewModel,
                                onNavigateToDetail = ::navigateFromHomeOrSettings,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 头像图标：有自定义头像用 AsyncImage，否则用 logo */
@Composable
fun AvatarIcon(avatarUri: String?, size: Int = 24) {
    if (avatarUri != null) {
        AsyncImage(
            model = avatarUri,
            contentDescription = "头像",
            modifier = Modifier.size(size.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = "Logo",
            modifier = Modifier.size(size.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    }
}
