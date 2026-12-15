package tech.loveace.appv3

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import tech.loveace.appv3.analytics.Analytics
import tech.loveace.appv3.diagnostics.LoginDiagnostics
import tech.loveace.appv3.service.CourseNotificationService
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveSnackHost
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.LocalExpressiveSnack
import tech.loveace.appv3.ui.designsystem.rememberExpressiveSnackController
import tech.loveace.appv3.ui.navigation.*
import tech.loveace.appv3.ui.screen.*
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.RibbonTheme
import tech.loveace.appv3.ui.theme.ThemeViewModel
import tech.loveace.appv3.ui.viewmodel.AuthState
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.LaborClubViewModel
import tech.loveace.appv3.ui.viewmodel.OtaViewModel
import tech.loveace.appv3.ui.viewmodel.SmartQrScanBridge
import tech.loveace.appv3.util.AppLogger
import tech.loveace.appv3.widget.WidgetSyncHelper

class MainActivity : FragmentActivity() {
    val pendingWidgetNav = mutableStateOf<String?>(null)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppLogger.init(this)
        Analytics.init(this)
        LoginDiagnostics.init(this)
        Analytics.trackAppStart(if (intent?.getStringExtra("navigate_to") != null) "widget" else "launcher")
        handleWidgetIntent(intent)

        // 请求设备支持的最高刷新率（120Hz / 90Hz 等）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.supportedModes
                ?.maxByOrNull { it.refreshRate }
                ?.let { preferredMode ->
                    window.attributes = window.attributes.also {
                        it.preferredDisplayModeId = preferredMode.modeId
                    }
                }
        } else {
            @Suppress("DEPRECATION")
            window.attributes = window.attributes.also {
                it.preferredRefreshRate = 120f
            }
        }

        setContent {
            val themeViewModel: ThemeViewModel = viewModel()
            val windowSizeClass = calculateWindowSizeClass(this)
            RibbonTheme(
                themeViewModel = themeViewModel,
                windowWidthSizeClass = windowSizeClass.widthSizeClass,
            ) {
                RibbonApp(themeViewModel = themeViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        intent?.getStringExtra("navigate_to")?.let {
            pendingWidgetNav.value = it
        }
    }
}

@Composable
fun RibbonApp(
    authViewModel: AuthViewModel = viewModel(),
    themeViewModel: ThemeViewModel = viewModel(),
    otaViewModel: OtaViewModel = viewModel(),
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val diagnosticsAvailable by authViewModel.diagnosticsAvailable.collectAsStateWithLifecycle()
    val diagnosticsUpload by authViewModel.diagnosticsUpload.collectAsStateWithLifecycle()
    val otaState by otaViewModel.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackController = rememberExpressiveSnackController()
    val notifPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val activity = context as? MainActivity
    val widgetNavTarget by (activity?.pendingWidgetNav ?: remember { mutableStateOf(null) })
    var widgetScheduleNav by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { authViewModel.restoreSession() }
    LaunchedEffect(Unit) { otaViewModel.checkForUpdate(silent = true) }

    if (otaState.showAnnouncementDialog && otaState.announcement != null) {
        AnnouncementDialog(otaState.announcement!!, otaViewModel)
    } else if (otaState.showUpdateDialog && otaState.updateInfo != null) {
        UpdateDialog(otaState.updateInfo!!, otaViewModel)
    }

    // 登录成功后立即同步 widget 数据
    LaunchedEffect(authState.state) {
        when (authState.state) {
            AuthState.Authenticated -> {
                val navTarget = widgetNavTarget
                navController.navigate(MainRoute) {
                    popUpTo(0) { inclusive = true }
                }
                if (navTarget == "schedule") {
                    activity?.pendingWidgetNav?.value = null
                    activity?.intent?.removeExtra("navigate_to")
                    widgetScheduleNav = true
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                scope.launch {
                    WidgetSyncHelper.syncWidgetData(
                        context = context,
                        jwcService = authViewModel.jwcService,
                        scheduleService = authViewModel.studentScheduleService,
                    )
                }
            }
            AuthState.Unauthenticated, AuthState.Error -> {
                // 已经在登录页时不重建路由：重建会销毁登录表单，输入的学号和密码会被清空
                if (navController.currentDestination?.route != LoginRoute::class.java.name) {
                    navController.navigate(LoginRoute) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }
            else -> {}
        }
    }

    LaunchedEffect(widgetNavTarget) {
        if (widgetNavTarget == "schedule" && authState.state == AuthState.Authenticated) {
            activity?.pendingWidgetNav?.value = null
            activity?.intent?.removeExtra("navigate_to")
            widgetScheduleNav = true
        }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            Log.d("MainActivity", "App resumed, refreshing widgets")
            if (authState.state == AuthState.Authenticated) {
                WidgetSyncHelper.syncWidgetData(
                    context = context,
                    jwcService = authViewModel.jwcService,
                    scheduleService = authViewModel.studentScheduleService,
                )
            }
        }
    }

    val themeConfig by themeViewModel.themeConfig.collectAsStateWithLifecycle()
    LaunchedEffect(themeConfig.courseNotificationEnabled) {
        if (themeConfig.courseNotificationEnabled) {
            CourseNotificationService.start(context)
        } else {
            CourseNotificationService.stop(context)
        }
    }

    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    CompositionLocalProvider(LocalExpressiveSnack provides snackController) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            NavHost(
                navController = navController,
                startDestination = SplashRoute,
                enterTransition = {
                    slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Start,
                        animationSpec = spatialSpec,
                        initialOffset = { it / 6 },
                    ) + fadeIn(animationSpec = effectsSpec)
                },
                exitTransition = {
                    scaleOut(targetScale = 0.96f) + fadeOut(animationSpec = effectsSpec)
                },
                popEnterTransition = {
                    scaleIn(initialScale = 0.96f) + fadeIn(animationSpec = effectsSpec)
                },
                popExitTransition = {
                    slideOutOfContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.End,
                        animationSpec = spatialSpec,
                        targetOffset = { it / 6 },
                    ) + fadeOut(animationSpec = effectsSpec)
                },
            ) {
                composable<SplashRoute>(
                    enterTransition = { fadeIn(effectsSpec) },
                    exitTransition = { fadeOut(effectsSpec) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ExpressiveShapeBadge(
                                shape = ExpressiveShapeKind.COOKIE_9,
                                size = 96.dp,
                                tone = ExpressiveTone.SURFACE_HIGH,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.logo),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                            Spacer(Modifier.height(28.dp))
                            ExpressiveLoadingIndicator(
                                modifier = Modifier.size(52.dp),
                                contained = true,
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "正在连接校园服务...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                composable<LoginRoute>(
                    enterTransition = { fadeIn(effectsSpec) },
                    exitTransition = { fadeOut(effectsSpec) },
                ) {
                    val remembered = authViewModel.getRememberedCredentials()
                    LoginScreen(
                        uiState = authState,
                        rememberedCredentials = remembered,
                        onLogin = { uid, ec, pwd, code -> authViewModel.login(uid, ec, pwd, code) },
                        onUserIdChanged = { authViewModel.onUserIdChanged(it) },
                        onQuickLogin = { authViewModel.restoreSession() },
                        onSwitchUser = { authViewModel.clearSavedCredentials() },
                        diagnosticsAvailable = diagnosticsAvailable,
                        diagnosticsUpload = diagnosticsUpload,
                        diagnosticsAttemptCount = { authViewModel.diagnosticsAttemptCount() },
                        onUploadDiagnostics = { authViewModel.uploadLoginDiagnostics() },
                        onDismissDiagnosticsUpload = { authViewModel.dismissDiagnosticsUpload() },
                        onDismissPasswordChange = { authViewModel.dismissPasswordChange() },
                    )
                }

                composable<MainRoute>(
                    enterTransition = { fadeIn(effectsSpec) },
                    exitTransition = { fadeOut(effectsSpec) },
                ) {
                    MainShell(
                        authViewModel = authViewModel,
                        themeViewModel = themeViewModel,
                        otaViewModel = otaViewModel,
                        onNavigateToDetail = { route -> navController.navigate(route) },
                        navigateToSchedule = widgetScheduleNav,
                        onScheduleNavigated = { widgetScheduleNav = false },
                    )
                }

                composable<ScoresRoute> {
                    ScoresScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<ExamRoute> {
                    ExamScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<YKTRoute> {
                    YKTScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<ElectricityRoute> {
                    ElectricityScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<CompetitionRoute> {
                    CompetitionScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<LaborClubRoute> {
                    LaborClubScreen(
                        authViewModel,
                        onBack = { navController.popBackStack() },
                        onNavigateToScan = { navController.navigate(QRScanRoute) },
                    )
                }
                composable<ScheduleRoute> {
                    ScheduleScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<SemesterScheduleRoute> {
                    SemesterScheduleScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<PlanRoute> {
                    PlanScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<CourseScheduleRoute> {
                    CourseScheduleScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<FreeClassroomRoute> {
                    FreeClassroomScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<RepairRoute> {
                    RepairScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<TeacherEvaluationRoute> {
                    TeacherEvaluationScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<AccessRecordsRoute> {
                    AccessRecordsScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<BorrowingRoute> {
                    BorrowingScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<MailPasswordRoute> {
                    MailPasswordScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<OneStopRoute> {
                    OneStopScreen(authViewModel, onBack = { navController.popBackStack() })
                }
                composable<SmartScheduleRoute> {
                    SmartScheduleScreen(
                        authViewModel = authViewModel,
                        onBack = { navController.popBackStack() },
                        onNavigateToScan = { navController.navigate(SmartQRScanRoute) },
                    )
                }
                composable<SmartQRScanRoute> {
                    QRScanScreen(
                        onBack = { navController.popBackStack() },
                        onScanned = { qrData ->
                            navController.previousBackStackEntry
                                ?.savedStateHandle
                                ?.set("smart_qr_data", qrData)
                            SmartQrScanBridge.deliver(qrData)
                            navController.popBackStack()
                        },
                        title = "扫码授权登录",
                    )
                }
                composable<QRScanRoute> { backStackEntry ->
                    val parentEntry = remember(backStackEntry) {
                        runCatching { navController.getBackStackEntry(LaborClubRoute) }
                            .getOrElse { navController.getBackStackEntry(MainRoute) }
                    }
                    val laborVm: LaborClubViewModel = viewModel(parentEntry)
                    QRScanScreen(
                        onBack = { navController.popBackStack() },
                        onScanned = { qrData ->
                            laborVm.scanSignIn(qrData)
                            navController.popBackStack()
                        },
                    )
                }
            }

            ExpressiveSnackHost(
                controller = snackController,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
