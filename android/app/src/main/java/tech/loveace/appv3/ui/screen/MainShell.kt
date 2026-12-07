package tech.loveace.appv3.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.ElectricBolt
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    YKT("一卡通", Icons.Filled.CreditCard, Icons.Outlined.CreditCard, section = "校园生活", trackFeature = true),
    ELECTRICITY("电费查询", Icons.Filled.ElectricBolt, Icons.Outlined.ElectricBolt, trackFeature = true),
    ACCESS("门禁查询", Icons.Filled.MeetingRoom, Icons.Outlined.MeetingRoom, trackFeature = true),
    BORROWING("我的借阅", Icons.Filled.LibraryBooks, Icons.Outlined.LibraryBooks, trackFeature = true),
    REPAIR("零星维修", Icons.Filled.Build, Icons.Outlined.Build, trackFeature = true),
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
        BottomNavItem("首页", Icons.Filled.School, Icons.Outlined.School, HomeRoute),
        BottomNavItem("爱安财", Icons.Filled.VolunteerActivism, Icons.Outlined.VolunteerActivism, AACRoute),
        BottomNavItem("更多", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz, MoreRoute),
        BottomNavItem("我的", Icons.Filled.Person, Icons.Outlined.Person, SettingsRoute, useAvatar = true),
    )
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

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
            modifier = Modifier.fillMaxSize(),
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

        // 浮动胶囊 M3E 1.5 ShortNavigationBar
        ShortNavigationBar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .shadow(elevation = 6.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .wrapContentWidth(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            windowInsets = WindowInsets(0),
        ) {
            navItems.forEach { item ->
                val selected = currentRoute == item.route::class.qualifiedName
                ShortNavigationBarItem(
                    selected = selected,
                    onClick = {
                        if (!selected) {
                            haptics.tick()
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    icon = {
                        if (item.useAvatar) {
                            AvatarIcon(avatarUri = profileState.avatarUri, size = 24)
                        } else {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                            )
                        }
                    },
                    label = {
                        Text(
                            text = item.label,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    colors = ShortNavigationBarItemDefaults.colors(
                        selectedIndicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColorTopIconPosition = MaterialTheme.colorScheme.primary,
                        selectedTextColorStartIconPosition = MaterialTheme.colorScheme.primary,
                    ),
                )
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
            is ElectricityRoute -> selected = WideDestination.ELECTRICITY
            is AccessRecordsRoute -> selected = WideDestination.ACCESS
            is BorrowingRoute -> selected = WideDestination.BORROWING
            is RepairRoute -> selected = WideDestination.REPAIR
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
                    WideDestination.YKT -> YKTScreen(authViewModel, onBack = null)
                    WideDestination.ELECTRICITY -> ElectricityScreen(authViewModel, onBack = null)
                    WideDestination.ACCESS -> AccessRecordsScreen(authViewModel, onBack = null)
                    WideDestination.BORROWING -> BorrowingScreen(authViewModel, onBack = null)
                    WideDestination.REPAIR -> RepairScreen(authViewModel, onBack = null)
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
