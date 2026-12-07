package tech.loveace.appv3.ui.screen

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TouchApp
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.ScoreDetail
import tech.loveace.appv3.data.model.ScoreRecord
import tech.loveace.appv3.data.model.hasPublishedScore
import tech.loveace.appv3.ui.components.ExportDialog
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveBottomSheet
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
import tech.loveace.appv3.ui.viewmodel.AcademicViewModel
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.util.CsvExporter

private data class TermScoreSummary(
    val courseCount: Int,
    val publishedCount: Int,
    val totalCredits: Double,
    val weightedAverage: Double?,
    val termGpa: Double?,
    val passCount: Int,
    val failCount: Int,
    val excellentCount: Int,
    val buckets: List<ScoreDistributionBucket>,
)

private data class ScoreDistributionBucket(
    val label: String,
    val count: Int,
    val tone: ExpressiveTone,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoresScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: AcademicViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    val context = LocalContext.current

    var showExportDialog by remember { mutableStateOf(false) }
    var isPullRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(authViewModel.jwcService) {
        authViewModel.jwcService?.let {
            vm.init(it)
            vm.loadTerms()
        }
    }

    LaunchedEffect(state.scoresLoading) {
        if (!state.scoresLoading) {
            isPullRefreshing = false
        }
    }

    val refreshAction: () -> Unit = {
        val currentTerm = state.selectedTerm
        if (currentTerm != null) {
            vm.loadScores(currentTerm.termCode)
        } else {
            vm.loadTerms()
        }
    }

    val records = state.scores?.records.orEmpty()
    val summary = remember(records) { computeTermScoreSummary(records) }
    val isCurrentTerm = state.selectedTerm?.isCurrent == true
    val bottomPadding = expressiveListBottomPadding()

    // 窄屏下弹出 ExpressiveBottomSheet 查看成绩明细
    if (!isWide && state.selectedScore != null) {
        ExpressiveBottomSheet(onDismissRequest = vm::dismissScoreDetail) {
            ScoreDetailSheet(
                record = state.selectedScore!!,
                detail = state.scoreDetail,
                isLoading = state.scoreDetailLoading,
                error = state.scoreDetailError,
            )
        }
    }

    if (showExportDialog && state.scores != null && state.selectedTerm != null) {
        val termId = state.selectedTerm!!.termCode
        val termName = state.selectedTerm!!.termName
        ExportDialog(
            title = "导出学期成绩",
            description = "将导出 $termName 的成绩数据为 CSV 文件，保存到下载目录。",
            onExport = { CsvExporter.exportTermScores(context, records, termId) },
            onDismiss = { showExportDialog = false },
        )
    }

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "成绩查询",
                subtitle = state.selectedTerm?.termName,
                onBack = onBack,
                actions = {
                    if (records.isNotEmpty()) {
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
                        contentDescription = "刷新成绩",
                        onClick = {
                            isPullRefreshing = records.isNotEmpty()
                            refreshAction()
                        },
                        enabled = !state.scoresLoading,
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
            if (state.terms.isNotEmpty()) {
                val selectedTerm = state.selectedTerm ?: state.terms.first()
                ExpressiveFilterStrip(
                    options = state.terms.map { it to it.termName },
                    selected = selectedTerm,
                    onSelect = { vm.selectTerm(it) },
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                )
            }

            ExpressivePullToRefreshBox(
                isRefreshing = isPullRefreshing && state.scoresLoading,
                onRefresh = {
                    isPullRefreshing = true
                    refreshAction()
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.scoresLoading && !isPullRefreshing -> {
                        HeroAndListSkeleton(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            heroHeight = 168.dp,
                            rows = 5,
                        )
                    }

                    records.isEmpty() && state.error != null -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.ERROR,
                                title = "成绩加载失败",
                                description = state.error,
                                actionText = "重试",
                                onAction = refreshAction,
                            )
                        }
                    }

                    records.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.EMPTY,
                                title = "该学期暂无成绩",
                                description = "教务系统尚未公布该学期的课程成绩",
                            )
                        }
                    }

                    isWide -> {
                        AdaptiveTwoPane(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            leftWeight = 0.56f,
                            rightWeight = 0.44f,
                            horizontalGap = 20.dp,
                            isWide = true,
                            first = {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                                ) {
                                    item(key = "term_summary_hero") {
                                        TermSummaryHeroCard(
                                            termName = state.selectedTerm?.termName.orEmpty(),
                                            isCurrentTerm = isCurrentTerm,
                                            summary = summary,
                                            modifier = Modifier.padding(bottom = 18.dp),
                                        )
                                    }
                                    item(key = "courses_header") {
                                        ExpressiveSectionHeader(
                                            title = "课程成绩",
                                            count = records.size,
                                            countTone = ExpressiveTone.PRIMARY,
                                            trailing = if (isCurrentTerm) {
                                                {
                                                    ExpressivePillTag(
                                                        text = "点选查明细",
                                                        tone = ExpressiveTone.TERTIARY,
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            modifier = Modifier.padding(bottom = 8.dp),
                                        )
                                    }
                                    expressiveSegmentedItems(
                                        items = records,
                                        key = { _, r -> scoreRecordKey(r) },
                                    ) { index, count, record ->
                                        val canOpenDetail = isCurrentTerm && record.hasPublishedScore
                                        ScoreCourseRow(
                                            index = index,
                                            count = count,
                                            record = record,
                                            selected = if (canOpenDetail) state.selectedScore == record else null,
                                            showChevron = false,
                                            onClick = if (canOpenDetail) {
                                                { vm.loadScoreDetail(record) }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            },
                            second = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(top = 8.dp, bottom = bottomPadding),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    val selectedScore = state.selectedScore
                                    if (selectedScore != null) {
                                        ExpressiveCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            tone = ExpressiveTone.SURFACE_LOW,
                                            contentPadding = PaddingValues(20.dp),
                                        ) {
                                            ScoreDetailPanelContent(
                                                record = selectedScore,
                                                detail = state.scoreDetail,
                                                isLoading = state.scoreDetailLoading,
                                                error = state.scoreDetailError,
                                                onClose = vm::dismissScoreDetail,
                                            )
                                        }
                                    } else {
                                        ScoreDistributionOverviewCard(
                                            summary = summary,
                                            isCurrentTerm = isCurrentTerm,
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
                        ) {
                            item(key = "term_summary_hero") {
                                TermSummaryHeroCard(
                                    termName = state.selectedTerm?.termName.orEmpty(),
                                    isCurrentTerm = isCurrentTerm,
                                    summary = summary,
                                    modifier = Modifier.padding(bottom = 18.dp),
                                )
                            }
                            item(key = "courses_header") {
                                ExpressiveSectionHeader(
                                    title = "课程成绩",
                                    count = records.size,
                                    countTone = ExpressiveTone.PRIMARY,
                                    trailing = if (isCurrentTerm) {
                                        {
                                            ExpressivePillTag(
                                                text = "点击查明细",
                                                tone = ExpressiveTone.TERTIARY,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                            expressiveSegmentedItems(
                                items = records,
                                key = { _, r -> scoreRecordKey(r) },
                            ) { index, count, record ->
                                val canOpenDetail = isCurrentTerm && record.hasPublishedScore
                                ScoreCourseRow(
                                    index = index,
                                    count = count,
                                    record = record,
                                    selected = null,
                                    showChevron = canOpenDetail,
                                    onClick = if (canOpenDetail) {
                                        { vm.loadScoreDetail(record) }
                                    } else {
                                        null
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

@Composable
private fun TermSummaryHeroCard(
    termName: String,
    isCurrentTerm: Boolean,
    summary: TermScoreSummary,
    modifier: Modifier = Modifier,
) {
    val heroTone = when {
        summary.failCount > 0 -> ExpressiveTone.ERROR
        summary.publishedCount > 0 && summary.failCount == 0 && (summary.weightedAverage ?: 0.0) >= 85.0 -> ExpressiveTone.PRIMARY
        else -> ExpressiveTone.PRIMARY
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = termName.ifBlank { "学期成绩概览" },
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isCurrentTerm) {
                            ExpressivePillTag(
                                text = "本学期",
                                tone = ExpressiveTone.TERTIARY,
                            )
                        }
                        if (summary.failCount > 0) {
                            ExpressivePillTag(
                                text = "不及格 ${summary.failCount} 门",
                                tone = ExpressiveTone.ERROR,
                                filled = true,
                            )
                        } else if (summary.publishedCount > 0) {
                            ExpressivePillTag(
                                text = "已出分全过",
                                tone = ExpressiveTone.SUCCESS,
                                icon = Icons.Rounded.CheckCircle,
                            )
                        }
                        if (summary.excellentCount > 0) {
                            ExpressivePillTag(
                                text = "高分 ${summary.excellentCount} 门",
                                tone = ExpressiveTone.SECONDARY,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                ExpressiveShapeBadge(
                    shape = if (summary.failCount > 0) ExpressiveShapeKind.FLOWER else ExpressiveShapeKind.COOKIE_9,
                    size = 52.dp,
                    tone = heroTone,
                    filled = true,
                    icon = if (summary.failCount > 0) Icons.Rounded.Warning else Icons.Rounded.EmojiEvents,
                )
            }

            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ScoreHeroMetric(
                    label = "学期绩点",
                    value = summary.termGpa?.let { "%.2f".format(it) } ?: "--",
                    unit = "/ 5.0",
                    emphasized = true,
                    modifier = Modifier.weight(1f),
                )
                ScoreHeroMetric(
                    label = "加权均分",
                    value = summary.weightedAverage?.let { "%.1f".format(it) } ?: "--",
                    unit = "分",
                    emphasized = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ScoreHeroMetric(
                    label = "学期学分",
                    value = "%.1f".format(summary.totalCredits),
                    unit = "学分",
                    emphasized = false,
                    modifier = Modifier.weight(1f),
                )
                ScoreHeroMetric(
                    label = "课程数量",
                    value = "${summary.courseCount}",
                    unit = if (summary.publishedCount < summary.courseCount) "门 (${summary.publishedCount}已出)" else "门",
                    emphasized = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ScoreHeroMetric(
    label: String,
    value: String,
    unit: String,
    emphasized: Boolean,
    modifier: Modifier = Modifier,
) {
    val contentColor = LocalContentColor.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor.copy(alpha = 0.72f),
            maxLines = 1,
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = if (emphasized) RibbonNumeric.Large else RibbonNumeric.Medium,
                color = contentColor,
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = unit,
                style = RibbonNumeric.Caption,
                color = contentColor.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = if (emphasized) 4.dp else 2.dp),
            )
        }
    }
}

@Composable
private fun ScoreCourseRow(
    index: Int,
    count: Int,
    record: ScoreRecord,
    selected: Boolean?,
    showChevron: Boolean,
    onClick: (() -> Unit)?,
) {
    val semantic = scoreSemanticMeta(record)
    val scoreNum = record.score.toDoubleOrNull()
    val scoreColor = scoreValueColor(semantic.tone, record.hasPublishedScore)

    val overline = buildList {
        add("${record.credits} 学分")
        record.courseType?.takeIf { it.isNotBlank() }?.let { add(it) }
        record.examType?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" · ")

    val subtitle = buildList {
        if (record.courseNameEn.isNotBlank()) add(record.courseNameEn)
        record.makeupScore?.takeIf { it.isNotBlank() }?.let { add("补考 $it") }
        record.retakeScore?.takeIf { it.isNotBlank() }?.let { add("重修 $it") }
    }.joinToString(" · ").takeIf { it.isNotBlank() }

    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = record.courseNameCn,
        overline = overline,
        subtitle = subtitle,
        icon = semantic.icon,
        badgeShape = semantic.shape,
        badgeTone = semantic.tone,
        selected = selected,
        chevron = showChevron,
        onClick = onClick,
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = record.score.ifBlank { "暂无成绩" },
                    style = if (record.hasPublishedScore) RibbonNumeric.Large else MaterialTheme.typography.titleSmallEmphasized,
                    color = scoreColor,
                    maxLines = 1,
                )
                if (scoreNum != null) {
                    Text(
                        text = "分",
                        style = RibbonNumeric.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}

@Composable
private fun ScoreDistributionOverviewCard(
    summary: TermScoreSummary,
    isCurrentTerm: Boolean,
) {
    val extended = LocalExtendedColors.current
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.ARCH,
                    size = 44.dp,
                    tone = ExpressiveTone.SECONDARY,
                    icon = Icons.Rounded.Analytics,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "成绩分布与明细",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    Text(
                        text = if (isCurrentTerm) {
                            "点击左侧任意已出分课程查看平时/期中/期末构成"
                        } else {
                            "历史学期仅展示总评成绩分布"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (summary.publishedCount > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    summary.buckets.forEach { bucket ->
                        val ratio = if (summary.publishedCount > 0) {
                            (bucket.count.toFloat() / summary.publishedCount).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val barColor = when (bucket.tone) {
                            ExpressiveTone.SUCCESS -> extended.success
                            ExpressiveTone.PRIMARY -> MaterialTheme.colorScheme.primary
                            ExpressiveTone.WARNING -> extended.warning
                            ExpressiveTone.ERROR -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.secondary
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = bucket.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${bucket.count} 门",
                                    style = RibbonNumeric.Caption,
                                    color = barColor,
                                )
                            }
                            ExpressiveLinearProgress(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp),
                                color = barColor,
                            )
                        }
                    }
                }
            }

            if (isCurrentTerm) {
                ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = ExpressiveTone.SURFACE_HIGH,
                    radius = 20.dp,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "在左侧列表中选择一门已公布成绩的课程，即可在此处查看明细构成。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreDetailPanelContent(
    record: ScoreRecord,
    detail: ScoreDetail?,
    isLoading: Boolean,
    error: String?,
    onClose: (() -> Unit)? = null,
) {
    val semantic = scoreSemanticMeta(record)
    val scoreColor = scoreValueColor(semantic.tone, record.hasPublishedScore)
    val scoreNum = record.score.toDoubleOrNull()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveShapeBadge(
                shape = semantic.shape,
                size = 46.dp,
                tone = semantic.tone,
                icon = semantic.icon,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = record.courseNameCn,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                if (record.courseNameEn.isNotBlank()) {
                    Text(
                        text = record.courseNameEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    ExpressivePillTag("${record.credits} 学分", tone = ExpressiveTone.NEUTRAL)
                    record.courseType?.takeIf { it.isNotBlank() }?.let {
                        ExpressivePillTag(it, tone = ExpressiveTone.SECONDARY)
                    }
                    record.examType?.takeIf { it.isNotBlank() }?.let {
                        ExpressivePillTag(it, tone = ExpressiveTone.TERTIARY)
                    }
                }
            }
            if (onClose != null) {
                ExpressiveIconAction(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭明细",
                    onClick = onClose,
                    shape = ExpressiveShapeKind.CIRCLE,
                    tone = ExpressiveTone.SURFACE_HIGH,
                    size = 36.dp,
                )
            }
        }

        ExpressiveCard(
            modifier = Modifier.fillMaxWidth(),
            tone = semantic.tone,
            radius = 22.dp,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "总评成绩",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalContentColor.current.copy(alpha = 0.78f),
                    )
                    if (record.examTime.isNotBlank()) {
                        Text(
                            text = "考试时间 ${record.examTime}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalContentColor.current.copy(alpha = 0.65f),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = record.score.ifBlank { "暂无成绩" },
                        style = RibbonNumeric.Large,
                        color = scoreColor,
                    )
                    if (scoreNum != null) {
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "分",
                            style = RibbonNumeric.Caption,
                            color = LocalContentColor.current.copy(alpha = 0.75f),
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
            }
        }

        ExpressiveSectionHeader(title = "成绩明细")

        when {
            isLoading -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ExpressiveLinearProgress(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "正在获取分项成绩…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            error != null -> {
                ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = ExpressiveTone.ERROR,
                    radius = 20.dp,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            detail == null || detail.items.isEmpty() -> {
                ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = ExpressiveTone.SURFACE_HIGH,
                    radius = 20.dp,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Text(
                        text = "教务系统暂未公开该课程的分项成绩明细。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                detail.items.forEach { item ->
                    val rows = buildList {
                        add("平时成绩" to item.usualScore.ifBlank { "-" })
                        add("期中成绩" to item.midtermScore.ifBlank { "-" })
                        add("期末成绩" to item.finalScore.ifBlank { "-" })
                        add("分类总成绩" to item.categoryScore.ifBlank { "-" })
                        if (item.remark.isNotBlank()) {
                            add("备注" to item.remark)
                        }
                    }
                    ExpressiveSegmentedColumn(
                        header = if (item.scoreType.isNotBlank()) {
                            {
                                ExpressivePillTag(
                                    text = item.scoreType,
                                    tone = ExpressiveTone.PRIMARY,
                                )
                            }
                        } else {
                            null
                        },
                    ) {
                        rows.forEachIndexed { idx, (label, value) ->
                            ExpressiveSegmentedRow(
                                index = idx,
                                count = rows.size,
                                title = label,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                trailingContent = {
                                    Text(
                                        text = value,
                                        style = if (value.toDoubleOrNull() != null) RibbonNumeric.Medium else MaterialTheme.typography.bodyMediumEmphasized,
                                        color = if (label == "分类总成绩") {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScoreCard(record: ScoreRecord, onClick: (() -> Unit)? = null) {
    ScoreCourseRow(
        index = 0,
        count = 1,
        record = record,
        selected = null,
        showChevron = onClick != null,
        onClick = onClick,
    )
}

@Composable
fun ScoreDetailSheet(
    record: ScoreRecord,
    detail: ScoreDetail?,
    isLoading: Boolean,
    error: String?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp),
    ) {
        ScoreDetailPanelContent(
            record = record,
            detail = detail,
            isLoading = isLoading,
            error = error,
            onClose = null,
        )
    }
}

private data class ScoreSemanticMeta(
    val tone: ExpressiveTone,
    val shape: ExpressiveShapeKind,
    val icon: ImageVector,
)

private fun scoreSemanticMeta(record: ScoreRecord): ScoreSemanticMeta {
    if (!record.hasPublishedScore) {
        return ScoreSemanticMeta(
            tone = ExpressiveTone.NEUTRAL,
            shape = ExpressiveShapeKind.CIRCLE,
            icon = Icons.Rounded.Schedule,
        )
    }
    val numeric = record.score.toDoubleOrNull()
    if (numeric != null) {
        return when {
            numeric >= 85.0 -> ScoreSemanticMeta(
                tone = ExpressiveTone.SUCCESS,
                shape = ExpressiveShapeKind.COOKIE_9,
                icon = Icons.Rounded.EmojiEvents,
            )
            numeric >= 60.0 -> ScoreSemanticMeta(
                tone = ExpressiveTone.PRIMARY,
                shape = ExpressiveShapeKind.ARCH,
                icon = Icons.Rounded.Grade,
            )
            else -> ScoreSemanticMeta(
                tone = ExpressiveTone.ERROR,
                shape = ExpressiveShapeKind.FLOWER,
                icon = Icons.Rounded.Warning,
            )
        }
    }
    val text = record.score.trim()
    return when {
        text.contains("不及格") || text.contains("不合格") || text.contains("缺考") || text.contains("未通过") ->
            ScoreSemanticMeta(ExpressiveTone.ERROR, ExpressiveShapeKind.FLOWER, Icons.Rounded.Warning)
        text.contains("优") || text.contains("良") ->
            ScoreSemanticMeta(ExpressiveTone.SUCCESS, ExpressiveShapeKind.COOKIE_9, Icons.Rounded.EmojiEvents)
        text.contains("中") || text.contains("及格") || text.contains("合格") || text.contains("通过") ->
            ScoreSemanticMeta(ExpressiveTone.PRIMARY, ExpressiveShapeKind.ARCH, Icons.Rounded.School)
        else ->
            ScoreSemanticMeta(ExpressiveTone.NEUTRAL, ExpressiveShapeKind.CIRCLE, Icons.Rounded.School)
    }
}

@Composable
private fun scoreValueColor(tone: ExpressiveTone, hasPublishedScore: Boolean): Color {
    if (!hasPublishedScore) return MaterialTheme.colorScheme.onSurfaceVariant
    return when (tone) {
        ExpressiveTone.SUCCESS -> LocalExtendedColors.current.success
        ExpressiveTone.PRIMARY -> MaterialTheme.colorScheme.primary
        ExpressiveTone.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
}

private fun scoreRecordKey(record: ScoreRecord): String =
    "${record.termId}_${record.courseCode}_${record.courseClass}_${record.sequence}"

private fun gradePointForScore(scoreStr: String): Double? {
    val num = scoreStr.toDoubleOrNull()
    if (num != null) {
        return if (num < 60.0) 0.0 else ((num - 50.0) / 10.0).coerceIn(1.0, 5.0)
    }
    val text = scoreStr.trim()
    return when {
        text.isEmpty() -> null
        text.contains("不及格") || text.contains("不合格") || text.contains("缺考") || text.contains("未通过") -> 0.0
        text.contains("优") -> 4.5
        text.contains("良") -> 3.5
        text.contains("中") -> 2.5
        text.contains("及格") || text.contains("合格") || text.contains("通过") -> 1.5
        else -> null
    }
}

private fun isPassingRecord(record: ScoreRecord): Boolean? {
    if (!record.hasPublishedScore) return null
    val num = record.score.toDoubleOrNull()
    if (num != null) return num >= 60.0
    val text = record.score.trim()
    return when {
        text.contains("不及格") || text.contains("不合格") || text.contains("缺考") || text.contains("未通过") -> false
        text.isNotEmpty() -> true
        else -> null
    }
}

private fun computeTermScoreSummary(records: List<ScoreRecord>): TermScoreSummary {
    var totalCredits = 0.0
    var numericScoreWeightedSum = 0.0
    var numericCreditSum = 0.0
    var gpaWeightedSum = 0.0
    var gpaCreditSum = 0.0

    var publishedCount = 0
    var passCount = 0
    var failCount = 0
    var excellentCount = 0

    var count90Plus = 0
    var count80To89 = 0
    var count70To79 = 0
    var count60To69 = 0
    var countBelow60 = 0

    records.forEach { record ->
        val credits = record.credits.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        totalCredits += credits

        if (!record.hasPublishedScore) return@forEach
        publishedCount++

        val passing = isPassingRecord(record)
        if (passing == true) passCount++
        else if (passing == false) failCount++

        val numeric = record.score.toDoubleOrNull()
        if (numeric != null) {
            if (credits > 0.0) {
                numericScoreWeightedSum += numeric * credits
                numericCreditSum += credits
            }
            if (numeric >= 85.0) excellentCount++
            when {
                numeric >= 90.0 -> count90Plus++
                numeric >= 80.0 -> count80To89++
                numeric >= 70.0 -> count70To79++
                numeric >= 60.0 -> count60To69++
                else -> countBelow60++
            }
        } else {
            val text = record.score.trim()
            when {
                text.contains("不及格") || text.contains("不合格") || text.contains("缺考") || text.contains("未通过") -> countBelow60++
                text.contains("优") -> {
                    excellentCount++
                    count90Plus++
                }
                text.contains("良") -> {
                    excellentCount++
                    count80To89++
                }
                text.contains("中") -> count70To79++
                else -> count60To69++
            }
        }

        val gp = gradePointForScore(record.score)
        if (gp != null && credits > 0.0) {
            gpaWeightedSum += gp * credits
            gpaCreditSum += credits
        }
    }

    val buckets = listOf(
        ScoreDistributionBucket("90 - 100 / 优秀", count90Plus, ExpressiveTone.SUCCESS),
        ScoreDistributionBucket("80 - 89 / 良好", count80To89, ExpressiveTone.PRIMARY),
        ScoreDistributionBucket("70 - 79 / 中等", count70To79, ExpressiveTone.SECONDARY),
        ScoreDistributionBucket("60 - 69 / 及格", count60To69, ExpressiveTone.WARNING),
        ScoreDistributionBucket("60 分以下 / 不及格", countBelow60, ExpressiveTone.ERROR),
    ).filter { it.count > 0 }

    return TermScoreSummary(
        courseCount = records.size,
        publishedCount = publishedCount,
        totalCredits = totalCredits,
        weightedAverage = if (numericCreditSum > 0.0) numericScoreWeightedSum / numericCreditSum else null,
        termGpa = if (gpaCreditSum > 0.0) gpaWeightedSum / gpaCreditSum else null,
        passCount = passCount,
        failCount = failCount,
        excellentCount = excellentCount,
        buckets = buckets,
    )
}
