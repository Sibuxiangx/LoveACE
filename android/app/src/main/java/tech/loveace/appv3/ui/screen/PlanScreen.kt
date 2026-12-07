package tech.loveace.appv3.ui.screen

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.PlanCategory
import tech.loveace.appv3.data.model.PlanCompletionInfo
import tech.loveace.appv3.data.model.PlanCourse
import tech.loveace.appv3.ui.components.ExportDialog
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveFilterStrip
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressiveLinearProgress
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressivePullToRefreshBox
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedColumn
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.HeroAndListSkeleton
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.LocalExtendedColors
import tech.loveace.appv3.ui.theme.RibbonNumeric
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.PlanViewModel
import tech.loveace.appv3.util.CsvExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: PlanViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    val context = LocalContext.current

    var showExportDialog by remember { mutableStateOf(false) }
    var isPullRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(authViewModel.planService) {
        authViewModel.planService?.let {
            vm.init(it)
            vm.loadPlan()
        }
    }

    LaunchedEffect(state.isLoading) {
        if (!state.isLoading) {
            isPullRefreshing = false
        }
    }

    if (showExportDialog && state.planInfo != null) {
        val plan = state.planInfo!!
        ExportDialog(
            title = "导出培养方案",
            description = "将导出培养方案完成情况为 CSV 文件，保存到下载目录。",
            onExport = { CsvExporter.exportPlanCompletion(context, plan) },
            onDismiss = { showExportDialog = false },
        )
    }

    val bottomPadding = expressiveListBottomPadding()

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "培养方案",
                subtitle = state.planInfo?.major?.takeIf { it.isNotBlank() },
                onBack = onBack,
                actions = {
                    if (state.planInfo != null) {
                        ExpressiveIconAction(
                            icon = Icons.Rounded.FileDownload,
                            contentDescription = "导出CSV",
                            onClick = { showExportDialog = true },
                            shape = ExpressiveShapeKind.COOKIE_9,
                            tone = ExpressiveTone.SECONDARY,
                        )
                    }
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新培养方案",
                        onClick = {
                            isPullRefreshing = state.planInfo != null
                            vm.loadPlan()
                        },
                        enabled = !state.isLoading,
                        shape = ExpressiveShapeKind.COOKIE_7,
                        tone = ExpressiveTone.SURFACE_HIGH,
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.planOptions.size > 1 && state.planInfo != null) {
                ExpressiveFilterStrip(
                    options = state.planOptions.mapIndexed { idx, opt -> idx to opt.planName },
                    selected = state.selectedTabIndex,
                    onSelect = { vm.selectTab(it) },
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                )
            }

            ExpressivePullToRefreshBox(
                isRefreshing = isPullRefreshing && state.isLoading,
                onRefresh = {
                    isPullRefreshing = true
                    vm.loadPlan()
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.isLoading && !isPullRefreshing -> {
                        HeroAndListSkeleton(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            heroHeight = 200.dp,
                            rows = 5,
                        )
                    }

                    state.error != null -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.ERROR,
                                title = "加载失败",
                                description = state.error,
                                actionText = "重试",
                                onAction = { vm.loadPlan() },
                            )
                        }
                    }

                    state.planInfo == null -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.EMPTY,
                                title = "暂无培养方案数据",
                                description = "教务系统暂未返回培养方案完成情况",
                            )
                        }
                    }

                    isWide -> {
                        val plan = state.planInfo!!
                        WidePlanContent(
                            plan = plan,
                            bottomPadding = bottomPadding,
                        )
                    }

                    else -> {
                        val plan = state.planInfo!!
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = bottomPadding,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item(key = "plan_summary_hero") {
                                PlanSummaryHeroCard(plan = plan)
                            }
                            item(key = "plan_modules_header") {
                                ExpressiveSectionHeader(
                                    title = "课程模块",
                                    count = plan.categories.size,
                                    countTone = ExpressiveTone.PRIMARY,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            items(plan.categories, key = { it.categoryId }) { category ->
                                PlanCategoryExpandableCard(
                                    category = category,
                                    depth = 0,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidePlanContent(
    plan: PlanCompletionInfo,
    bottomPadding: Dp,
) {
    var selectedCategoryId by remember(plan.planName, plan.categories) {
        mutableStateOf(plan.categories.firstOrNull()?.categoryId)
    }
    val selectedCategory = remember(plan.categories, selectedCategoryId) {
        plan.categories.firstOrNull { it.categoryId == selectedCategoryId }
            ?: plan.categories.firstOrNull()
    }

    AdaptiveTwoPane(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        leftWeight = 0.42f,
        rightWeight = 0.58f,
        horizontalGap = 20.dp,
        isWide = true,
        first = {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
            ) {
                item(key = "wide_plan_hero") {
                    PlanSummaryHeroCard(
                        plan = plan,
                        modifier = Modifier.padding(bottom = 18.dp),
                    )
                }
                item(key = "wide_modules_header") {
                    ExpressiveSectionHeader(
                        title = "课程模块",
                        count = plan.categories.size,
                        countTone = ExpressiveTone.PRIMARY,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                expressiveSegmentedItems(
                    items = plan.categories,
                    key = { _, category -> category.categoryId },
                ) { index, count, category ->
                    val isSelected = category.categoryId == selectedCategory?.categoryId
                    val pctText = if (category.minCredits > 0) {
                        "${"%.0f".format(category.completionPercentage)}%"
                    } else if (category.isCompleted) {
                        "达标"
                    } else {
                        "${category.passedCourses}/${category.totalCourses}"
                    }
                    val subtitle = buildString {
                        if (category.minCredits > 0) {
                            append("已修 ${"%.1f".format(category.completedCredits)} / ${"%.1f".format(category.minCredits)} 学分")
                            append(" · ")
                        }
                        append("已过 ${category.passedCourses}/${category.totalCourses} 门")
                        if (category.failedCourses > 0) {
                            append(" · 不及格 ${category.failedCourses} 门")
                        }
                    }

                    ExpressiveSegmentedRow(
                        index = index,
                        count = count,
                        title = category.categoryName,
                        subtitle = subtitle,
                        icon = if (category.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Category,
                        badgeShape = if (category.isCompleted) ExpressiveShapeKind.COOKIE_9 else ExpressiveShapeKind.SQUARE,
                        badgeTone = categoryTone(category),
                        selected = isSelected,
                        onClick = { selectedCategoryId = category.categoryId },
                        trailingContent = {
                            ExpressivePillTag(
                                text = pctText,
                                tone = categoryTone(category),
                                filled = isSelected,
                            )
                        },
                    )
                }
            }
        },
        second = {
            if (selectedCategory == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ExpressiveStateView(
                        kind = ExpressiveStateKind.EMPTY,
                        title = "请选择左侧课程模块",
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                ) {
                    item(key = "selected_module_overview_${selectedCategory.categoryId}") {
                        PlanModuleOverviewCard(
                            category = selectedCategory,
                            modifier = Modifier.padding(bottom = 16.dp),
                        )
                    }

                    if (selectedCategory.courses.isNotEmpty()) {
                        item(key = "selected_module_courses_header_${selectedCategory.categoryId}") {
                            ExpressiveSectionHeader(
                                title = "模块课程",
                                count = selectedCategory.courses.size,
                                countTone = ExpressiveTone.SECONDARY,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        expressiveSegmentedItems(
                            items = selectedCategory.courses,
                            key = { idx, course -> "${selectedCategory.categoryId}_${idx}_${course.courseCode}_${course.courseName}" },
                        ) { index, count, course ->
                            PlanCourseSegmentedRow(
                                index = index,
                                count = count,
                                course = course,
                            )
                        }
                    }

                    if (selectedCategory.subcategories.isNotEmpty()) {
                        item(key = "selected_module_sub_spacer_${selectedCategory.categoryId}") {
                            Spacer(Modifier.height(if (selectedCategory.courses.isNotEmpty()) 18.dp else 0.dp))
                        }
                        item(key = "selected_module_sub_header_${selectedCategory.categoryId}") {
                            ExpressiveSectionHeader(
                                title = "子模块",
                                count = selectedCategory.subcategories.size,
                                countTone = ExpressiveTone.TERTIARY,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        items(
                            items = selectedCategory.subcategories,
                            key = { it.categoryId },
                        ) { sub ->
                            PlanCategoryExpandableCard(
                                category = sub,
                                depth = 0,
                                initiallyExpanded = true,
                                modifier = Modifier.padding(bottom = 12.dp),
                            )
                        }
                    }

                    if (selectedCategory.courses.isEmpty() && selectedCategory.subcategories.isEmpty()) {
                        item(key = "selected_module_empty_${selectedCategory.categoryId}") {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.EMPTY,
                                title = "该模块暂无课程明细",
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun PlanSummaryHeroCard(
    plan: PlanCompletionInfo,
    modifier: Modifier = Modifier,
) {
    val extended = LocalExtendedColors.current
    val totalPassedCredits = remember(plan.categories) {
        plan.categories.sumOf { it.completedCredits }
    }
    val creditProgress = if (plan.estimatedGraduationCredits > 0.0) {
        (totalPassedCredits / plan.estimatedGraduationCredits).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val heroTone = when {
        plan.failedCourses > 0 -> ExpressiveTone.ERROR
        creditProgress >= 1f -> ExpressiveTone.SUCCESS
        else -> ExpressiveTone.PRIMARY
    }
    val barColor = when {
        creditProgress >= 1f -> extended.success
        plan.failedCourses > 0 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    HeroCard(
        modifier = modifier.fillMaxWidth(),
        tone = heroTone,
        filled = false,
        contentPadding = PaddingValues(22.dp),
    ) {
        val contentColor = LocalContentColor.current
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = plan.planName,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = contentColor,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (plan.major.isNotBlank()) {
                            ExpressivePillTag(text = "专业 · ${plan.major}", tone = ExpressiveTone.SECONDARY)
                        }
                        if (plan.grade.isNotBlank()) {
                            ExpressivePillTag(text = "年级 · ${plan.grade}", tone = ExpressiveTone.TERTIARY)
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                ExpressiveShapeBadge(
                    shape = if (plan.failedCourses > 0) ExpressiveShapeKind.FLOWER else ExpressiveShapeKind.COOKIE_9,
                    size = 50.dp,
                    tone = heroTone,
                    filled = true,
                    icon = if (plan.failedCourses > 0) Icons.Rounded.Warning else Icons.Rounded.School,
                )
            }

            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))

            // 总学分波形进度
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "已修学分 / 毕业要求",
                            style = MaterialTheme.typography.labelMedium,
                            color = contentColor.copy(alpha = 0.72f),
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "%.1f".format(totalPassedCredits),
                                style = RibbonNumeric.Large,
                                color = barColor,
                            )
                            Text(
                                text = " / ${"%.1f".format(plan.estimatedGraduationCredits)} 学分",
                                style = MaterialTheme.typography.bodyMedium,
                                color = contentColor.copy(alpha = 0.78f),
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }
                    }
                    Text(
                        text = "${"%.0f".format(creditProgress * 100)}%",
                        style = RibbonNumeric.Medium,
                        color = barColor,
                    )
                }
                ExpressiveLinearProgress(
                    progress = { creditProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                )
            }

            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))

            // 各项课程统计
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressivePillTag(
                    text = "总分类 ${plan.totalCategories} 个",
                    tone = ExpressiveTone.NEUTRAL,
                )
                ExpressivePillTag(
                    text = "已修 ${plan.totalCourses} 门",
                    tone = ExpressiveTone.TERTIARY,
                )
                ExpressivePillTag(
                    text = "已过 ${plan.passedCourses} 门",
                    tone = ExpressiveTone.SUCCESS,
                    icon = Icons.Rounded.CheckCircle,
                )
                ExpressivePillTag(
                    text = "尚不及格 ${plan.failedCourses} 门",
                    tone = if (plan.failedCourses > 0) ExpressiveTone.ERROR else ExpressiveTone.NEUTRAL,
                    filled = plan.failedCourses > 0,
                )
                if (plan.missingRequiredCourses > 0) {
                    ExpressivePillTag(
                        text = "必修缺修 ${plan.missingRequiredCourses} 门",
                        tone = ExpressiveTone.WARNING,
                    )
                }
            }

            if (plan.missingRequiredCourses > 0) {
                Text(
                    text = "* 必修缺修数据来源于教务处标记",
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.65f),
                )
            }
        }
    }
}

@Composable
private fun PlanModuleOverviewCard(
    category: PlanCategory,
    modifier: Modifier = Modifier,
) {
    val pColor = planProgressColor(category.completionPercentage)
    ExpressiveCard(
        modifier = modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExpressiveShapeBadge(
                    shape = if (category.isCompleted) ExpressiveShapeKind.COOKIE_9 else ExpressiveShapeKind.SQUARE,
                    size = 44.dp,
                    tone = categoryTone(category),
                    icon = if (category.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Category,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = category.categoryName,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                    if (category.minCredits > 0.0) {
                        Text(
                            text = "最低 ${"%.1f".format(category.minCredits)} 学分 · 已通过 ${"%.1f".format(category.completedCredits)} 学分",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (category.isCompleted) {
                    ExpressivePillTag(
                        text = "已达标",
                        tone = ExpressiveTone.SUCCESS,
                        icon = Icons.Rounded.CheckCircle,
                    )
                }
            }

            if (category.minCredits > 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ExpressiveLinearProgress(
                        progress = { (category.completionPercentage / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp),
                        color = pColor,
                    )
                    Text(
                        text = "${"%.0f".format(category.completionPercentage)}%",
                        style = RibbonNumeric.Medium,
                        color = pColor,
                    )
                }
            }

            CategoryStatTags(category)
        }
    }
}

@Composable
private fun PlanCategoryExpandableCard(
    category: PlanCategory,
    depth: Int,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
) {
    var expanded by remember(category.categoryId) { mutableStateOf(initiallyExpanded) }
    val hasChildren = category.courses.isNotEmpty() || category.subcategories.isNotEmpty()
    val pColor = planProgressColor(category.completionPercentage)

    ExpressiveCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = (depth * 10).dp)
            .animateContentSize(),
        tone = if (depth == 0) ExpressiveTone.SURFACE_LOW else ExpressiveTone.SURFACE,
        radius = if (depth == 0) 28.dp else 22.dp,
        contentPadding = PaddingValues(0.dp),
    ) {
        Column {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (depth == 0) 28.dp else 22.dp))
                    .clickable(enabled = hasChildren) { expanded = !expanded }
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ExpressiveShapeBadge(
                        shape = if (category.isCompleted) ExpressiveShapeKind.COOKIE_9 else ExpressiveShapeKind.SQUARE,
                        size = 38.dp,
                        tone = categoryTone(category),
                        icon = if (category.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Category,
                    )
                    Text(
                        text = category.categoryName,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (category.isCompleted) {
                        ExpressivePillTag(
                            text = "已达标",
                            tone = ExpressiveTone.SUCCESS,
                        )
                    }
                    if (hasChildren) {
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (expanded) "收起" else "展开",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                if (category.minCredits > 0.0) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "最低 ${"%.1f".format(category.minCredits)} 学分 · 已过 ${"%.1f".format(category.completedCredits)} 学分",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${"%.0f".format(category.completionPercentage)}%",
                                style = RibbonNumeric.Caption,
                                color = pColor,
                            )
                        }
                        ExpressiveLinearProgress(
                            progress = { (category.completionPercentage / 100.0).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                            color = pColor,
                        )
                    }
                }

                CategoryStatTags(category)
            }

            if (expanded && hasChildren) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (category.courses.isNotEmpty()) {
                        ExpressiveSegmentedColumn {
                            category.courses.forEachIndexed { idx, course ->
                                PlanCourseSegmentedRow(
                                    index = idx,
                                    count = category.courses.size,
                                    course = course,
                                    containerColor = if (depth == 0) {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                )
                            }
                        }
                    }

                    if (category.subcategories.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            category.subcategories.forEach { sub ->
                                PlanCategoryExpandableCard(
                                    category = sub,
                                    depth = depth + 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryStatTags(category: PlanCategory) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ExpressivePillTag("已修 ${category.totalCourses}门", tone = ExpressiveTone.NEUTRAL)
        ExpressivePillTag("已过 ${category.passedCourses}门", tone = ExpressiveTone.SUCCESS)
        if (category.failedCourses > 0) {
            ExpressivePillTag("尚不及格 ${category.failedCourses}门", tone = ExpressiveTone.ERROR)
        }
        if (category.missingRequiredCourses > 0) {
            ExpressivePillTag("必修缺修 ${category.missingRequiredCourses}门", tone = ExpressiveTone.WARNING)
        }
    }
}

@Composable
private fun PlanCourseSegmentedRow(
    index: Int,
    count: Int,
    course: PlanCourse,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    val statusMeta = courseStatusMeta(course)
    val overline = buildList {
        if (course.courseCode.isNotEmpty()) add(course.courseCode)
        if (course.courseType.isNotEmpty()) add(course.courseType)
    }.joinToString(" · ").takeIf { it.isNotEmpty() }

    val subtitle = buildList {
        course.credits?.let { add("${it} 学分") }
        course.score?.takeIf { it.isNotBlank() }?.let { add("成绩 $it") }
        course.examDate?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" · ").takeIf { it.isNotEmpty() }

    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = course.courseName.ifEmpty { course.courseCode },
        overline = overline,
        subtitle = subtitle,
        icon = statusMeta.icon,
        badgeShape = statusMeta.shape,
        badgeTone = statusMeta.tone,
        containerColor = containerColor,
        trailingContent = {
            ExpressivePillTag(
                text = statusMeta.label,
                tone = statusMeta.tone,
            )
        },
    )
}

private data class CourseStatusMeta(
    val label: String,
    val tone: ExpressiveTone,
    val shape: ExpressiveShapeKind,
    val icon: ImageVector,
)

private fun courseStatusMeta(course: PlanCourse): CourseStatusMeta = when {
    course.statusDescription == "已通过" || course.isPassed -> CourseStatusMeta(
        label = course.statusDescription.ifBlank { "已通过" },
        tone = ExpressiveTone.SUCCESS,
        shape = ExpressiveShapeKind.COOKIE_9,
        icon = Icons.Rounded.Check,
    )
    course.statusDescription == "未通过" -> CourseStatusMeta(
        label = "未通过",
        tone = ExpressiveTone.ERROR,
        shape = ExpressiveShapeKind.FLOWER,
        icon = Icons.Rounded.Cancel,
    )
    else -> CourseStatusMeta(
        label = course.statusDescription.ifBlank { "未修读" },
        tone = ExpressiveTone.NEUTRAL,
        shape = ExpressiveShapeKind.CIRCLE,
        icon = Icons.Rounded.RadioButtonUnchecked,
    )
}

private fun categoryTone(category: PlanCategory): ExpressiveTone = when {
    category.failedCourses > 0 -> ExpressiveTone.ERROR
    category.isCompleted -> ExpressiveTone.SUCCESS
    category.completionPercentage >= 80.0 -> ExpressiveTone.PRIMARY
    category.missingRequiredCourses > 0 -> ExpressiveTone.WARNING
    else -> ExpressiveTone.PRIMARY
}

@Composable
private fun planProgressColor(percentage: Double): Color = when {
    percentage >= 100.0 -> LocalExtendedColors.current.success
    percentage >= 80.0 -> MaterialTheme.colorScheme.primary
    else -> LocalExtendedColors.current.warning
}
