package tech.loveace.appv3.ui.screen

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveCountBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.CourseScheduleUiState
import tech.loveace.appv3.ui.viewmodel.CourseScheduleViewModel

/**
 * 开课查询（更多 → 教务服务）：
 * - 窄屏：右上角「筛选」打开条件 sheet 编辑草稿，点「查询」生效后分页列出结果；
 * - 宽屏：左侧内联筛选面板 + 右侧分页结果双栏联动；
 * - 点击结果项弹出详情 sheet。
 */
@Composable
fun CourseScheduleScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: CourseScheduleViewModel = viewModel(),
) {
    CourseScheduleScaffold(authViewModel = authViewModel, vm = vm, onBack = onBack)
}

/** 竖屏与横屏共用的页面骨架；横屏没有返回键（由导航壳负责）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CourseScheduleScaffold(
    authViewModel: AuthViewModel,
    vm: CourseScheduleViewModel,
    onBack: (() -> Unit)?,
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var filtersOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(authViewModel.courseScheduleService) {
        authViewModel.courseScheduleService?.let { vm.init(it); vm.loadIndex() }
    }

    val appliedTermName = state.applied?.let { applied ->
        state.terms.firstOrNull { it.termCode == applied.termCode }?.termName
    }
    val activeCount = activeFilterCount(state.applied ?: state.form)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            ExpressiveTopAppBar(
                title = "开课查询",
                subtitle = appliedTermName,
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    if (!isWide) {
                        FilledTonalButton(
                            onClick = { filtersOpen = true },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "筛选",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (activeCount > 0) {
                                Spacer(Modifier.width(6.dp))
                                ExpressiveCountBadge(
                                    text = activeCount.toString(),
                                    tone = ExpressiveTone.PRIMARY,
                                    filled = true,
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding)
        val indexBlocked = state.applied == null && (state.indexError != null || state.indexLoading)

        when {
            isWide && indexBlocked -> {
                Box(contentModifier, contentAlignment = Alignment.Center) {
                    if (state.indexError != null) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.ERROR,
                            title = "无法加载学期",
                            description = state.indexError,
                            actionText = "重试",
                            onAction = vm::retryIndex,
                        )
                    } else {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.LOADING,
                            title = "正在加载学期…",
                        )
                    }
                }
            }
            isWide -> {
                AdaptiveTwoPane(
                    modifier = contentModifier.padding(horizontal = 20.dp),
                    leftWeight = 0.38f,
                    rightWeight = 0.62f,
                    horizontalGap = 20.dp,
                    isWide = true,
                    first = {
                        CourseInlineFilterPane(
                            state = state,
                            vm = vm,
                            onSearch = vm::search,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 8.dp, bottom = 16.dp),
                        )
                    },
                    second = {
                        CourseResultsPane(
                            state = state,
                            vm = vm,
                            isWide = true,
                            onOpenFilters = null,
                            modifier = Modifier.fillMaxSize(),
                        )
                    },
                )
            }
            else -> {
                ReadableContentBox(modifier = contentModifier) {
                    CourseResultsPane(
                        state = state,
                        vm = vm,
                        isWide = false,
                        onOpenFilters = { filtersOpen = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    if (!isWide && filtersOpen) {
        CourseFilterSheet(
            state = state,
            vm = vm,
            onDismiss = { filtersOpen = false },
            onSearch = {
                vm.search()
                filtersOpen = false
            },
        )
    }

    state.selected?.let { record ->
        CourseDetailSheet(record = record, onDismiss = vm::dismissDetail)
    }
}

/** 宽屏左侧内联筛选面板：与窄屏 Sheet 共用同一套草稿表单与动态下拉隐藏规则。 */
@Composable
private fun CourseInlineFilterPane(
    state: CourseScheduleUiState,
    vm: CourseScheduleViewModel,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val draftActiveCount = activeFilterCount(state.form)
    ExpressiveCard(
        modifier = modifier,
        tone = ExpressiveTone.SURFACE_LOW,
        radius = 28.dp,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "筛选条件",
                style = MaterialTheme.typography.titleLargeEmphasized,
                modifier = Modifier.weight(1f),
            )
            if (draftActiveCount > 0) {
                ExpressiveCountBadge(
                    text = draftActiveCount.toString(),
                    tone = ExpressiveTone.PRIMARY,
                )
            }
            TextButton(onClick = vm::resetFilters) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("重置")
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CourseFilterFormContent(state = state, vm = vm)
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onSearch,
            enabled = state.form.termCode.isNotEmpty() && !state.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = CircleShape,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("查询", style = MaterialTheme.typography.titleMediumEmphasized)
        }
    }
}
