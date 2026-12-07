@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package tech.loveace.appv3.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveArrival
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressivePullToRefreshBox
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.navigation.ScoresRoute
import tech.loveace.appv3.ui.navigation.YKTRoute
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.viewmodel.AACViewModel
import tech.loveace.appv3.ui.viewmodel.AcademicViewModel
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.ProfileViewModel
import tech.loveace.appv3.ui.viewmodel.SemesterStatus
import tech.loveace.appv3.ui.viewmodel.SemesterViewModel
import tech.loveace.appv3.ui.viewmodel.YKTViewModel

@Composable
fun HomeScreen(
    authViewModel: AuthViewModel,
    onNavigateToDetail: (Any) -> Unit,
    academicVm: AcademicViewModel = viewModel(),
    aacVm: AACViewModel = viewModel(),
    yktVm: YKTViewModel = viewModel(),
    semesterVm: SemesterViewModel = viewModel(),
    profileVm: ProfileViewModel = viewModel(),
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val academicState by academicVm.uiState.collectAsStateWithLifecycle()
    val aacState by aacVm.uiState.collectAsStateWithLifecycle()
    val yktState by yktVm.uiState.collectAsStateWithLifecycle()
    val semesterState by semesterVm.uiState.collectAsStateWithLifecycle()
    val profileState by profileVm.state.collectAsStateWithLifecycle()

    val isWide = LocalIsWideScreen.current
    val displayName = profileState.nickname.ifEmpty { authState.userId }

    LaunchedEffect(authViewModel.jwcService) {
        authViewModel.jwcService?.let {
            academicVm.init(it)
            academicVm.loadAcademicInfo()
        }
    }
    LaunchedEffect(authViewModel.aacService) {
        authViewModel.aacService?.let { aacVm.init(it); aacVm.loadAll() }
    }
    LaunchedEffect(authViewModel.yktService) {
        authViewModel.yktService?.let { yktVm.init(it, authViewModel.portalService); yktVm.loadBalance() }
    }

    val semStatus = semesterState.status
    val info = academicState.academicInfo
    val balance = yktState.balance
    val aacInfo = aacState.creditInfo

    val anyLoading = academicState.isLoading ||
        aacState.isLoading ||
        yktState.isLoading ||
        semStatus is SemesterStatus.Loading

    val hasAnyContent = info != null ||
        balance != null ||
        aacInfo != null ||
        (semStatus !is SemesterStatus.Loading && semStatus !is SemesterStatus.Error)

    var userRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(userRefreshing, anyLoading) {
        if (userRefreshing && !anyLoading) {
            delay(200)
            userRefreshing = false
        }
    }

    fun refreshAll() {
        userRefreshing = true
        semesterVm.loadSemesterInfo()
        authViewModel.jwcService?.let {
            academicVm.init(it)
            academicVm.loadAcademicInfo()
        }
        authViewModel.aacService?.let {
            aacVm.init(it)
            aacVm.loadAll()
        }
        authViewModel.yktService?.let {
            yktVm.init(it, authViewModel.portalService)
            yktVm.loadBalance()
        }
    }

    val showTools = balance != null || yktState.isLoading || aacInfo != null || aacState.isLoading
    val bottomPadding = expressiveListBottomPadding(hasBottomNav = true)

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "彩带小工具",
                subtitle = "$displayName 同学，你好",
                flexible = false,
                actions = {
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        onClick = ::refreshAll,
                        shape = ExpressiveShapeKind.COOKIE_7,
                        tone = ExpressiveTone.SURFACE_HIGH,
                        enabled = !anyLoading,
                    )
                },
            )
        },
    ) { padding ->
        ExpressivePullToRefreshBox(
            isRefreshing = userRefreshing && anyLoading,
            onRefresh = ::refreshAll,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                !hasAnyContent && anyLoading -> {
                    HomeBentoSkeleton(
                        isWide = isWide,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = if (isWide) 20.dp else 16.dp,
                                end = if (isWide) 20.dp else 16.dp,
                                top = 8.dp,
                                bottom = bottomPadding,
                            ),
                    )
                }

                isWide -> {
                    AdaptiveTwoPane(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        leftWeight = 0.54f,
                        rightWeight = 0.46f,
                        horizontalGap = 20.dp,
                        isWide = true,
                        first = {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                ExpressiveArrival(order = 0) {
                                    SemesterBannerSlot(semStatus)
                                }
                                ExpressiveArrival(order = 1) {
                                    when {
                                        info != null -> AcademicCard(
                                            info = info,
                                            onClick = { onNavigateToDetail(ScoresRoute) },
                                        )
                                        academicState.isLoading -> AcademicCardSkeleton()
                                    }
                                }
                            }
                        },
                        second = {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                if (showTools) {
                                    ExpressiveArrival(order = 2) {
                                        BentoToolsRow(
                                            balanceText = balance?.let { "¥${"%.2f".format(it.balance)}" },
                                            yktLoading = yktState.isLoading,
                                            aacInfo = aacInfo,
                                            aacLoading = aacState.isLoading,
                                            onOpenYkt = { onNavigateToDetail(YKTRoute) },
                                        )
                                    }
                                }
                                ExpressiveArrival(order = 3) {
                                    HomeQuickAccessGrid(onNavigateToDetail = onNavigateToDetail)
                                }
                            }
                        },
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = bottomPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // ── 学期状态横幅 ──
                        if (semStatus !is SemesterStatus.Error) {
                            item(key = "semester") {
                                ExpressiveArrival(order = 0) {
                                    SemesterBannerSlot(semStatus)
                                }
                            }
                        }

                        // ── 学业 Hero 卡 ──
                        if (info != null || academicState.isLoading) {
                            item(key = "academic") {
                                ExpressiveArrival(order = 1) {
                                    if (info != null) {
                                        AcademicCard(
                                            info = info,
                                            onClick = { onNavigateToDetail(ScoresRoute) },
                                        )
                                    } else {
                                        AcademicCardSkeleton()
                                    }
                                }
                            }
                        }

                        // ── 一卡通 + 爱安财等高双卡 ──
                        if (showTools) {
                            item(key = "tools") {
                                ExpressiveArrival(order = 2) {
                                    BentoToolsRow(
                                        balanceText = balance?.let { "¥${"%.2f".format(it.balance)}" },
                                        yktLoading = yktState.isLoading,
                                        aacInfo = aacInfo,
                                        aacLoading = aacState.isLoading,
                                        onOpenYkt = { onNavigateToDetail(YKTRoute) },
                                    )
                                }
                            }
                        }

                        // ── 快捷入口 ──
                        item(key = "quick-access") {
                            ExpressiveArrival(order = 3) {
                                HomeQuickAccessGrid(onNavigateToDetail = onNavigateToDetail)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SemesterBannerSlot(semStatus: SemesterStatus) {
    when (semStatus) {
        is SemesterStatus.Loading -> SemesterBannerSkeleton()
        is SemesterStatus.Vacation, is SemesterStatus.InSession, is SemesterStatus.ExamWeek -> {
            ExpressiveCard(
                modifier = Modifier.fillMaxWidth(),
                tone = ExpressiveTone.SURFACE_LOW,
                radius = 28.dp,
                contentPadding = PaddingValues(18.dp),
            ) {
                SemesterStatusRow(semStatus)
            }
        }
        is SemesterStatus.Error -> Unit
    }
}

@Composable
private fun BentoToolsRow(
    balanceText: String?,
    yktLoading: Boolean,
    aacInfo: tech.loveace.appv3.data.model.AACCreditInfo?,
    aacLoading: Boolean,
    onOpenYkt: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            balanceText != null -> YktTile(
                balanceText = balanceText,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onOpenYkt,
            )
            yktLoading -> HalfTileSkeleton(Modifier.weight(1f).fillMaxHeight())
            else -> Spacer(Modifier.weight(1f))
        }
        when {
            aacInfo != null -> AacTile(
                info = aacInfo,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            aacLoading -> HalfTileSkeleton(Modifier.weight(1f).fillMaxHeight())
            else -> Spacer(Modifier.weight(1f))
        }
    }
}
