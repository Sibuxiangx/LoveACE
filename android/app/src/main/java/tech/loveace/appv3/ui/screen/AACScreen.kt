@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package tech.loveace.appv3.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import tech.loveace.appv3.data.model.AACCreditCategory
import tech.loveace.appv3.data.model.AACCreditInfo
import tech.loveace.appv3.data.model.AACCreditItem
import tech.loveace.appv3.ui.components.ExportDialog
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveArrival
import tech.loveace.appv3.ui.designsystem.ExpressiveBottomSheet
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveCircularProgress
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
import tech.loveace.appv3.ui.designsystem.HeroAsymmetricShape
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.SegmentedListSkeleton
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.designsystem.expressiveToneColors
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.LocalExtendedColors
import tech.loveace.appv3.ui.theme.RibbonNumeric
import tech.loveace.appv3.ui.viewmodel.AACViewModel
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.util.CsvExporter

private const val GRADUATION_TOTAL = 10.0
private const val PRACTICE_MIN = 1.0
private const val LABOR_REQUIRED = 4.0

private data class AACGraduationStats(
    val totalScore: Double,
    val practiceScore: Double,
    val laborScore: Double,
    val effectiveTotal: Double,
    val isOverflow: Boolean,
    val isTypeAdopt: Boolean,
    val typeAdoptResult: String,
)

/** 从分类列表中提取社会实践分数（三下乡/社会实践项目在劳动实践分类下）。 */
private fun calcPracticeScore(categories: List<AACCreditCategory>): Double {
    var score = 0.0
    for (cat in categories) {
        if (cat.typeName.contains("劳动实践")) {
            for (item in cat.children) {
                if (item.isSocialPractice()) {
                    score += item.score
                }
            }
        }
    }
    return score
}

/** 提取劳动实践总分。 */
private fun calcLaborScore(categories: List<AACCreditCategory>): Double =
    categories.filter { it.typeName.contains("劳动实践") }.sumOf { it.totalScore }

private fun AACCreditItem.isSocialPractice(): Boolean =
    typeName.contains("三下乡") || title.contains("三下乡") || title.contains("社会实践")

private fun buildGraduationStats(
    info: AACCreditInfo,
    categories: List<AACCreditCategory>,
): AACGraduationStats {
    val practiceScore = calcPracticeScore(categories)
    val laborScore = calcLaborScore(categories)
    val effectiveTotal = info.totalScore + practiceScore
    return AACGraduationStats(
        totalScore = info.totalScore,
        practiceScore = practiceScore,
        laborScore = laborScore,
        effectiveTotal = effectiveTotal,
        isOverflow = effectiveTotal >= GRADUATION_TOTAL,
        isTypeAdopt = info.isTypeAdopt,
        typeAdoptResult = info.typeAdoptResult,
    )
}

private data class CategoryVisualStyle(
    val shape: ExpressiveShapeKind,
    val tone: ExpressiveTone,
    val icon: ImageVector,
)

private val CategoryVisualStyles = listOf(
    CategoryVisualStyle(ExpressiveShapeKind.COOKIE_12, ExpressiveTone.PRIMARY, Icons.Rounded.School),
    CategoryVisualStyle(ExpressiveShapeKind.FLOWER, ExpressiveTone.TERTIARY, Icons.Rounded.EmojiEvents),
    CategoryVisualStyle(ExpressiveShapeKind.CLOVER_4, ExpressiveTone.SUCCESS, Icons.Rounded.VolunteerActivism),
    CategoryVisualStyle(ExpressiveShapeKind.COOKIE_7, ExpressiveTone.SECONDARY, Icons.Rounded.Groups),
    CategoryVisualStyle(ExpressiveShapeKind.ARCH, ExpressiveTone.WARNING, Icons.Rounded.WorkspacePremium),
    CategoryVisualStyle(ExpressiveShapeKind.SUNNY, ExpressiveTone.PRIMARY, Icons.Rounded.AutoAwesome),
)

private fun categoryStyleFor(index: Int): CategoryVisualStyle =
    CategoryVisualStyles[index % CategoryVisualStyles.size]

@Composable
fun AACScreen(authViewModel: AuthViewModel, vm: AACViewModel = viewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    val context = LocalContext.current

    LaunchedEffect(authViewModel.aacService) {
        authViewModel.aacService?.let { vm.init(it); vm.loadAll() }
    }

    var showExportDialog by remember { mutableStateOf(false) }
    var userRefreshing by remember { mutableStateOf(false) }
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var compactSheetOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(userRefreshing, state.isLoading) {
        if (userRefreshing && !state.isLoading) {
            delay(200)
            userRefreshing = false
        }
    }

    LaunchedEffect(isWide) {
        if (isWide) compactSheetOpen = false
    }

    fun triggerRefresh() {
        userRefreshing = true
        vm.loadAll()
    }

    if (showExportDialog && state.categories.isNotEmpty()) {
        ExportDialog(
            title = "导出爱安财数据",
            description = "将导出所有爱安财分类及明细数据为 CSV 文件，保存到下载目录。",
            onExport = { CsvExporter.exportAACScores(context, state.categories) },
            onDismiss = { showExportDialog = false },
        )
    }

    val info = state.creditInfo
    val categories = state.categories
    val stats = remember(info, categories) {
        info?.let { buildGraduationStats(it, categories) }
    }

    val activeWideCategory = remember(categories, selectedCategoryId) {
        categories.firstOrNull { it.id == selectedCategoryId }
            ?: categories.firstOrNull { it.children.isNotEmpty() }
            ?: categories.firstOrNull()
    }

    val activeSheetCategory = remember(categories, selectedCategoryId, compactSheetOpen) {
        if (compactSheetOpen) categories.firstOrNull { it.id == selectedCategoryId } else null
    }

    val subtitleText = remember(info, categories) {
        when {
            info != null -> "总分 ${"%.1f".format(info.totalScore)} 分 · ${categories.size} 个分类"
            categories.isNotEmpty() -> "${categories.size} 个学分分类"
            else -> "第二课堂学分统计"
        }
    }

    val bottomPadding = expressiveListBottomPadding(hasBottomNav = true)

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "爱安财",
                subtitle = subtitleText,
                flexible = false,
                actions = {
                    if (categories.isNotEmpty()) {
                        ExpressiveIconAction(
                            icon = Icons.Rounded.FileDownload,
                            contentDescription = "导出CSV",
                            onClick = { showExportDialog = true },
                            shape = ExpressiveShapeKind.COOKIE_9,
                            tone = ExpressiveTone.SURFACE_HIGH,
                        )
                    }
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        onClick = ::triggerRefresh,
                        shape = ExpressiveShapeKind.COOKIE_7,
                        tone = ExpressiveTone.SURFACE_HIGH,
                        enabled = !state.isLoading,
                    )
                },
            )
        },
    ) { padding ->
        ExpressivePullToRefreshBox(
            isRefreshing = userRefreshing && state.isLoading,
            onRefresh = ::triggerRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.isLoading -> {
                    if (isWide) {
                        AdaptiveTwoPane(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            leftWeight = 0.46f,
                            rightWeight = 0.54f,
                            isWide = true,
                            first = { HeroAndListSkeleton(heroHeight = 208.dp, rows = 4) },
                            second = { SegmentedListSkeleton(rows = 6) },
                        )
                    } else {
                        HeroAndListSkeleton(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            heroHeight = 216.dp,
                            rows = 5,
                        )
                    }
                }

                state.error != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.ERROR,
                            title = "获取爱安财数据失败",
                            description = state.error,
                            actionText = "重新加载",
                            onAction = { vm.loadAll() },
                        )
                    }
                }

                stats == null && categories.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.EMPTY,
                            title = "暂无爱安财记录",
                            description = "下拉刷新或稍后重试查看第二课堂学分明细",
                            actionText = "刷新",
                            onAction = ::triggerRefresh,
                        )
                    }
                }

                isWide -> {
                    AdaptiveTwoPane(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        leftWeight = 0.46f,
                        rightWeight = 0.54f,
                        horizontalGap = 20.dp,
                        isWide = true,
                        first = {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                if (stats != null) {
                                    ExpressiveArrival(order = 0) {
                                        GraduationProgressCard(stats)
                                    }
                                }
                                if (categories.isNotEmpty()) {
                                    ExpressiveArrival(order = 1) {
                                        CategorySegmentedList(
                                            categories = categories,
                                            selectedId = activeWideCategory?.id,
                                            onSelect = { selectedCategoryId = it.id },
                                        )
                                    }
                                }
                            }
                        },
                        second = {
                            ExpressiveCard(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = bottomPadding),
                                tone = ExpressiveTone.SURFACE,
                                radius = 28.dp,
                                contentPadding = PaddingValues(18.dp),
                            ) {
                                if (activeWideCategory != null) {
                                    val styleIdx = categories.indexOfFirst { it.id == activeWideCategory.id }.coerceAtLeast(0)
                                    val style = categoryStyleFor(styleIdx)
                                    CategoryDetailHeader(
                                        category = activeWideCategory,
                                        style = style,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    if (activeWideCategory.children.isEmpty()) {
                                        ExpressiveStateView(
                                            kind = ExpressiveStateKind.EMPTY,
                                            title = "暂无活动记录",
                                            description = "该分类下还没有已登记的学分项目",
                                            modifier = Modifier.weight(1f),
                                        )
                                    } else {
                                        LazyColumn(
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(bottom = 12.dp),
                                        ) {
                                            expressiveSegmentedItems(
                                                items = activeWideCategory.children,
                                                key = { idx, item -> "${item.id}_$idx" },
                                            ) { idx, count, item ->
                                                CreditActivityRow(
                                                    index = idx,
                                                    count = count,
                                                    item = item,
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    ExpressiveStateView(
                                        kind = ExpressiveStateKind.EMPTY,
                                        title = "选择左侧分类",
                                        description = "点击左侧学分分类查看对应活动记录",
                                        modifier = Modifier.fillMaxSize(),
                                    )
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
                            top = 8.dp,
                            bottom = bottomPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (stats != null) {
                            item(key = "hero") {
                                ExpressiveArrival(order = 0) {
                                    GraduationProgressCard(stats)
                                }
                            }
                        }
                        if (categories.isNotEmpty()) {
                            item(key = "categories") {
                                ExpressiveArrival(order = 1) {
                                    CategorySegmentedList(
                                        categories = categories,
                                        selectedId = null,
                                        onSelect = { category ->
                                            selectedCategoryId = category.id
                                            compactSheetOpen = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 窄屏点击分类弹出的活动明细 Sheet
    if (!isWide && activeSheetCategory != null) {
        val styleIdx = categories.indexOfFirst { it.id == activeSheetCategory.id }.coerceAtLeast(0)
        val style = categoryStyleFor(styleIdx)
        ExpressiveBottomSheet(
            onDismissRequest = { compactSheetOpen = false },
            skipPartiallyExpanded = false,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
            ) {
                CategoryDetailHeader(
                    category = activeSheetCategory,
                    style = style,
                )
                Spacer(Modifier.height(14.dp))
                if (activeSheetCategory.children.isEmpty()) {
                    ExpressiveStateView(
                        kind = ExpressiveStateKind.EMPTY,
                        title = "暂无活动记录",
                        description = "该分类下还没有已登记的学分项目",
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        expressiveSegmentedItems(
                            items = activeSheetCategory.children,
                            key = { idx, item -> "${item.id}_$idx" },
                        ) { idx, count, item ->
                            CreditActivityRow(
                                index = idx,
                                count = count,
                                item = item,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GraduationProgressCard(stats: AACGraduationStats) {
    val colors = MaterialTheme.colorScheme
    val extended = LocalExtendedColors.current

    HeroCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.PRIMARY,
        filled = false,
        shape = HeroAsymmetricShape,
        contentPadding = PaddingValues(22.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // 标题 + 达标状态胶囊
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "毕业要求",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = colors.onPrimaryContainer,
                    )
                    Text(
                        text = "毕业需 ${GRADUATION_TOTAL.toInt()} 分",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onPrimaryContainer.copy(alpha = 0.78f),
                    )
                }
                ExpressivePillTag(
                    text = if (stats.isTypeAdopt) "已达标" else "进行中",
                    tone = if (stats.isTypeAdopt) ExpressiveTone.SUCCESS else ExpressiveTone.WARNING,
                    filled = true,
                    icon = if (stats.isTypeAdopt) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                )
            }

            // 主分数展示
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "%.1f".format(stats.totalScore),
                    style = RibbonNumeric.Large,
                    color = colors.primary,
                )
                if (stats.practiceScore > 0) {
                    Text(
                        text = " + %.1f".format(stats.practiceScore),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = colors.primary.copy(alpha = 0.72f),
                    )
                }
                Text(
                    text = " / ${GRADUATION_TOTAL.toInt()} 分",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onPrimaryContainer.copy(alpha = 0.78f),
                )
            }

            // 波形进度条：溢出用不确定波浪动画，未满用确定波形进度
            if (stats.isOverflow) {
                ExpressiveLinearProgress(
                    modifier = Modifier.fillMaxWidth().height(12.dp),
                    color = colors.tertiary,
                    trackColor = colors.onPrimaryContainer.copy(alpha = 0.16f),
                )
            } else {
                ExpressiveLinearProgress(
                    progress = { (stats.effectiveTotal / GRADUATION_TOTAL).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(12.dp),
                    color = colors.primary,
                    trackColor = colors.onPrimaryContainer.copy(alpha = 0.16f),
                )
            }

            // 社会实践 & 劳动教育分项波形环指标卡
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RequirementWavyCard(
                    label = "社会实践",
                    current = stats.practiceScore,
                    required = PRACTICE_MIN,
                    modifier = Modifier.weight(1f),
                )
                RequirementWavyCard(
                    label = "劳动教育",
                    current = stats.laborScore,
                    required = LABOR_REQUIRED,
                    modifier = Modifier.weight(1f),
                )
            }

            // 未达标提示
            if (!stats.isTypeAdopt && stats.typeAdoptResult.isNotEmpty()) {
                Surface(
                    color = extended.warningContainer,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = extended.onWarningContainer,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stats.typeAdoptResult,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.onWarningContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RequirementWavyCard(
    label: String,
    current: Double,
    required: Double,
    modifier: Modifier = Modifier,
) {
    val met = current >= required
    val progress = (current / required).toFloat().coerceIn(0f, 1f)
    val extended = LocalExtendedColors.current
    val tone = if (met) ExpressiveTone.SUCCESS else ExpressiveTone.SURFACE
    val (_, contentColor) = expressiveToneColors(tone, filled = false)
    val ringColor = if (met) extended.success else MaterialTheme.colorScheme.primary
    val requiredText = if (required == required.toLong().toDouble()) {
        required.toInt().toString()
    } else {
        "%.1f".format(required)
    }

    ExpressiveCard(
        modifier = modifier,
        tone = tone,
        radius = 22.dp,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ExpressiveCircularProgress(
                progress = { if (met) 1f else progress },
                modifier = Modifier.size(38.dp),
                color = ringColor,
                trackColor = if (met) contentColor.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${"%.1f".format(current)}/$requiredText",
                    style = RibbonNumeric.Medium,
                    color = contentColor,
                    maxLines = 1,
                )
            }
            if (met) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = ringColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun CategorySegmentedList(
    categories: List<AACCreditCategory>,
    selectedId: String?,
    onSelect: (AACCreditCategory) -> Unit,
) {
    ExpressiveSegmentedColumn(
        header = {
            ExpressiveSectionHeader(
                title = "学分分类",
                count = categories.size,
                prominent = true,
            )
        },
    ) {
        categories.forEachIndexed { index, category ->
            val style = categoryStyleFor(index)
            val isSelected = selectedId != null && category.id == selectedId
            val targetScore = if (category.typeName.contains("劳动实践")) LABOR_REQUIRED else GRADUATION_TOTAL
            val ratio = (category.totalScore / targetScore).toFloat().coerceIn(0f, 1f)
            val (accentContainer, accentContent) = expressiveToneColors(style.tone, filled = false)
            val progressColor = if (isSelected) MaterialTheme.colorScheme.primary else accentContent

            val subtitle = if (category.typeName.contains("劳动实践")) {
                "${category.children.size} 项记录 · 需满 ${LABOR_REQUIRED.toInt()} 分"
            } else {
                "${category.children.size} 项记录 · ${"%.1f".format(category.totalScore)}/${GRADUATION_TOTAL.toInt()} 分"
            }

            ExpressiveSegmentedRow(
                index = index,
                count = categories.size,
                title = category.typeName,
                subtitle = subtitle,
                selected = if (selectedId != null) isSelected else null,
                chevron = true,
                leadingContent = {
                    ExpressiveShapeBadge(
                        shape = style.shape,
                        size = 44.dp,
                        tone = style.tone,
                        filled = isSelected,
                        icon = style.icon,
                    )
                },
                trailingContent = {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        ExpressivePillTag(
                            text = "${"%.1f".format(category.totalScore)} 分",
                            tone = style.tone,
                            filled = isSelected,
                        )
                        ExpressiveLinearProgress(
                            progress = { ratio },
                            modifier = Modifier.width(56.dp).height(6.dp),
                            color = progressColor,
                            trackColor = accentContainer.copy(alpha = 0.5f),
                        )
                    }
                },
                onClick = { onSelect(category) },
            )
        }
    }
}

@Composable
private fun CategoryDetailHeader(
    category: AACCreditCategory,
    style: CategoryVisualStyle,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExpressiveShapeBadge(
            shape = style.shape,
            size = 46.dp,
            tone = style.tone,
            icon = style.icon,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = category.typeName,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "共 ${category.children.size} 项活动记录",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ExpressivePillTag(
            text = "${"%.1f".format(category.totalScore)} 分",
            tone = style.tone,
            filled = true,
        )
    }
}

@Composable
private fun CreditActivityRow(
    index: Int,
    count: Int,
    item: AACCreditItem,
    containerColor: Color,
) {
    val isPractice = item.isSocialPractice()
    val scoreTone = when {
        item.score >= 10 -> ExpressiveTone.ERROR
        item.score >= 5 -> ExpressiveTone.WARNING
        item.score >= 2 -> ExpressiveTone.PRIMARY
        else -> ExpressiveTone.SUCCESS
    }

    val overline = when {
        isPractice && item.typeName.isNotBlank() -> "社会实践 · ${item.typeName}"
        isPractice -> "社会实践"
        item.typeName.isNotBlank() -> item.typeName
        else -> null
    }

    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = item.title,
        overline = overline,
        subtitle = item.addTime.takeIf { it.isNotBlank() },
        icon = if (isPractice) Icons.Rounded.VolunteerActivism else Icons.Rounded.Verified,
        badgeShape = if (isPractice) ExpressiveShapeKind.HEART else ExpressiveShapeKind.COOKIE_6,
        badgeTone = if (isPractice) ExpressiveTone.PRIMARY else scoreTone,
        containerColor = containerColor,
        trailingContent = {
            ExpressivePillTag(
                text = "+${"%.1f".format(item.score)}",
                tone = scoreTone,
            )
        },
    )
}
