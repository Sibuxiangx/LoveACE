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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.UnifiedExamInfo
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressivePullToRefreshBox
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.HeroAndListSkeleton
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.RibbonNumeric
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.ExamViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private data class ExamCountdownMeta(
    val daysUntil: Long?,
    val label: String,
    val tone: ExpressiveTone,
    val filled: Boolean,
    val isPast: Boolean,
    val badgeShape: ExpressiveShapeKind,
    val icon: ImageVector,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: ExamViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    var isPullRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(authViewModel.jwcService) {
        authViewModel.jwcService?.let {
            vm.init(it)
            vm.loadExams()
        }
    }

    LaunchedEffect(state.isLoading) {
        if (!state.isLoading) {
            isPullRefreshing = false
        }
    }

    val (upcomingExams, pastExams) = remember(state.exams) {
        state.exams.partition { exam ->
            val days = parseExamDaysUntil(exam.examDate)
            days == null || days >= 0L
        }
    }

    val subtitle = remember(state.exams, upcomingExams, pastExams) {
        when {
            state.exams.isEmpty() -> null
            upcomingExams.isNotEmpty() -> "待考 ${upcomingExams.size} 场 · 已结束 ${pastExams.size} 场"
            else -> "本学期 ${pastExams.size} 场考试已全部结束"
        }
    }
    val bottomPadding = expressiveListBottomPadding()

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "考试安排",
                subtitle = subtitle,
                onBack = onBack,
                actions = {
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新考试安排",
                        onClick = {
                            isPullRefreshing = state.exams.isNotEmpty()
                            vm.loadExams()
                        },
                        enabled = !state.isLoading,
                        shape = ExpressiveShapeKind.COOKIE_7,
                        tone = ExpressiveTone.SURFACE_HIGH,
                    )
                },
            )
        },
    ) { padding ->
        ExpressivePullToRefreshBox(
            isRefreshing = isPullRefreshing && state.isLoading,
            onRefresh = {
                isPullRefreshing = true
                vm.loadExams()
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.isLoading && !isPullRefreshing -> {
                    ReadableContentBox(
                        maxWidth = 820.dp,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        HeroAndListSkeleton(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            heroHeight = 160.dp,
                            rows = 4,
                        )
                    }
                }

                state.error != null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.ERROR,
                            title = "加载失败",
                            description = state.error,
                            actionText = "重试",
                            onAction = { vm.loadExams() },
                        )
                    }
                }

                state.exams.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.EMPTY,
                            title = "暂无考试安排",
                            description = "教务系统暂未公布本学期考试信息",
                        )
                    }
                }

                isWide && upcomingExams.isNotEmpty() && pastExams.isNotEmpty() -> {
                    AdaptiveTwoPane(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        leftWeight = 0.54f,
                        rightWeight = 0.46f,
                        horizontalGap = 20.dp,
                        isWide = true,
                        first = {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                            ) {
                                item(key = "exam_countdown_hero") {
                                    ExamCountdownHeroCard(
                                        upcomingExams = upcomingExams,
                                        pastCount = pastExams.size,
                                        modifier = Modifier.padding(bottom = 18.dp),
                                    )
                                }
                                item(key = "upcoming_header") {
                                    ExpressiveSectionHeader(
                                        title = "即将考试",
                                        count = upcomingExams.size,
                                        countTone = ExpressiveTone.PRIMARY,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                                expressiveSegmentedItems(
                                    items = upcomingExams,
                                    key = { idx, exam -> examItemKey(idx, exam) },
                                ) { index, count, exam ->
                                    ExamSegmentedRow(index = index, count = count, exam = exam)
                                }
                            }
                        },
                        second = {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                            ) {
                                item(key = "past_header") {
                                    ExpressiveSectionHeader(
                                        title = "已结束",
                                        count = pastExams.size,
                                        countTone = ExpressiveTone.NEUTRAL,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                                expressiveSegmentedItems(
                                    items = pastExams,
                                    key = { idx, exam -> examItemKey(idx, exam) },
                                ) { index, count, exam ->
                                    ExamSegmentedRow(index = index, count = count, exam = exam)
                                }
                            }
                        },
                    )
                }

                else -> {
                    ReadableContentBox(
                        maxWidth = 820.dp,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = bottomPadding,
                            ),
                        ) {
                            item(key = "exam_countdown_hero") {
                                ExamCountdownHeroCard(
                                    upcomingExams = upcomingExams,
                                    pastCount = pastExams.size,
                                    modifier = Modifier.padding(bottom = 18.dp),
                                )
                            }

                            if (upcomingExams.isNotEmpty()) {
                                item(key = "upcoming_header") {
                                    ExpressiveSectionHeader(
                                        title = "即将考试",
                                        count = upcomingExams.size,
                                        countTone = ExpressiveTone.PRIMARY,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                                expressiveSegmentedItems(
                                    items = upcomingExams,
                                    key = { idx, exam -> examItemKey(idx, exam) },
                                ) { index, count, exam ->
                                    ExamSegmentedRow(index = index, count = count, exam = exam)
                                }
                            }

                            if (pastExams.isNotEmpty()) {
                                item(key = "past_spacer") {
                                    Spacer(Modifier.height(if (upcomingExams.isNotEmpty()) 20.dp else 0.dp))
                                }
                                item(key = "past_header") {
                                    ExpressiveSectionHeader(
                                        title = "已结束",
                                        count = pastExams.size,
                                        countTone = ExpressiveTone.NEUTRAL,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                                expressiveSegmentedItems(
                                    items = pastExams,
                                    key = { idx, exam -> examItemKey(idx, exam) },
                                ) { index, count, exam ->
                                    ExamSegmentedRow(index = index, count = count, exam = exam)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamCountdownHeroCard(
    upcomingExams: List<UnifiedExamInfo>,
    pastCount: Int,
    modifier: Modifier = Modifier,
) {
    val nextDatedExam = remember(upcomingExams) {
        upcomingExams.firstOrNull { parseExamDaysUntil(it.examDate) != null }
    }
    val nextMeta = remember(nextDatedExam) {
        nextDatedExam?.let { examCountdownMeta(it.examDate) }
    }

    val heroTone = when {
        upcomingExams.isEmpty() -> ExpressiveTone.SUCCESS
        nextMeta != null -> nextMeta.tone
        else -> ExpressiveTone.PRIMARY
    }

    HeroCard(
        modifier = modifier.fillMaxWidth(),
        tone = heroTone,
        filled = false,
        contentPadding = PaddingValues(22.dp),
    ) {
        val contentColor = LocalContentColor.current
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ExpressivePillTag(
                            text = if (upcomingExams.isEmpty()) "全部完成" else "下一场考试",
                            tone = heroTone,
                            filled = true,
                        )
                        if (upcomingExams.isNotEmpty()) {
                            ExpressivePillTag(
                                text = "待考 ${upcomingExams.size} 场",
                                tone = ExpressiveTone.SECONDARY,
                            )
                        }
                        if (pastCount > 0) {
                            ExpressivePillTag(
                                text = "已结束 $pastCount 场",
                                tone = ExpressiveTone.NEUTRAL,
                            )
                        }
                    }

                    if (nextDatedExam != null && nextMeta != null) {
                        val headline = when (val d = nextMeta.daysUntil) {
                            0L -> "今天开考"
                            1L -> "明天开考"
                            null -> "待定时间"
                            else -> "还有 $d 天"
                        }
                        Text(
                            text = headline,
                            style = RibbonNumeric.Large,
                            color = contentColor,
                        )
                    } else if (upcomingExams.isNotEmpty()) {
                        Text(
                            text = "${upcomingExams.size} 场待考",
                            style = RibbonNumeric.Large,
                            color = contentColor,
                        )
                    } else {
                        Text(
                            text = "本学期考试已结束",
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = contentColor,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                ExpressiveShapeBadge(
                    shape = when {
                        upcomingExams.isEmpty() -> ExpressiveShapeKind.COOKIE_9
                        nextMeta?.tone == ExpressiveTone.ERROR -> ExpressiveShapeKind.SUNNY
                        else -> ExpressiveShapeKind.COOKIE_7
                    },
                    size = 54.dp,
                    tone = heroTone,
                    filled = true,
                    icon = when {
                        upcomingExams.isEmpty() -> Icons.Rounded.EventAvailable
                        nextMeta?.tone == ExpressiveTone.ERROR -> Icons.Rounded.Warning
                        else -> Icons.Rounded.EventNote
                    },
                )
            }

            if (nextDatedExam != null) {
                HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = nextDatedExam.courseName,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (nextDatedExam.examType.isNotBlank()) {
                            ExpressivePillTag(
                                text = nextDatedExam.examType,
                                tone = ExpressiveTone.NEUTRAL,
                            )
                        }
                    }
                    ExamInfoInlineLine(
                        icon = Icons.Rounded.CalendarToday,
                        text = listOf(nextDatedExam.examDate, nextDatedExam.examTime)
                            .filter { it.isNotBlank() }
                            .joinToString("  "),
                    )
                    if (nextDatedExam.examLocation.isNotBlank()) {
                        ExamInfoInlineLine(
                            icon = Icons.Rounded.Place,
                            text = nextDatedExam.examLocation,
                        )
                    }
                    if (nextDatedExam.note.isNotBlank()) {
                        ExamInfoInlineLine(
                            icon = Icons.Rounded.EventSeat,
                            text = nextDatedExam.note,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamInfoInlineLine(
    icon: ImageVector,
    text: String,
) {
    val contentColor = LocalContentColor.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = contentColor.copy(alpha = 0.78f),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = contentColor.copy(alpha = 0.85f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ExamSegmentedRow(
    index: Int,
    count: Int,
    exam: UnifiedExamInfo,
) {
    val meta = remember(exam.examDate) { examCountdownMeta(exam.examDate) }
    val dateTimeLine = listOf(exam.examDate, exam.examTime)
        .filter { it.isNotBlank() }
        .joinToString("  ")
    val hasSupporting = dateTimeLine.isNotBlank() || exam.examLocation.isNotBlank() || exam.note.isNotBlank()

    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = exam.courseName,
        overline = exam.examType.takeIf { it.isNotBlank() },
        supportingContent = if (hasSupporting) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (dateTimeLine.isNotBlank()) {
                        Text(
                            text = dateTimeLine,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (exam.examLocation.isNotBlank()) {
                        Text(
                            text = "地点 · ${exam.examLocation}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (exam.note.isNotBlank()) {
                        Text(
                            text = exam.note,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else null,
        icon = meta.icon,
        badgeShape = meta.badgeShape,
        badgeTone = meta.tone,
        dimmed = meta.isPast,
        trailingContent = {
            ExpressivePillTag(
                text = meta.label,
                tone = meta.tone,
                filled = meta.filled,
            )
        },
    )
}

@Composable
fun ExamCard(exam: UnifiedExamInfo) {
    val meta = remember(exam.examDate) { examCountdownMeta(exam.examDate) }
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = exam.courseName,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                ExpressivePillTag(
                    text = meta.label,
                    tone = meta.tone,
                    filled = meta.filled,
                )
            }
            if (exam.examType.isNotBlank()) {
                ExpressivePillTag(text = exam.examType, tone = ExpressiveTone.NEUTRAL)
            }
            val dateTime = listOf(exam.examDate, exam.examTime)
                .filter { it.isNotBlank() }
                .joinToString("  ")
            if (dateTime.isNotBlank()) {
                ExamInfoInlineLine(icon = Icons.Rounded.AccessTime, text = dateTime)
            }
            if (exam.examLocation.isNotBlank()) {
                ExamInfoInlineLine(icon = Icons.Rounded.Place, text = exam.examLocation)
            }
            if (exam.note.isNotBlank()) {
                ExamInfoInlineLine(icon = Icons.Rounded.EventSeat, text = exam.note)
            }
        }
    }
}

private fun examItemKey(index: Int, exam: UnifiedExamInfo): String =
    "${index}_${exam.courseName}_${exam.examDate}_${exam.examTime}"

private fun parseExamDaysUntil(dateStr: String): Long? {
    val match = Regex("""(\d{4})[-/.年](\d{1,2})[-/.月](\d{1,2})""").find(dateStr) ?: return null
    return runCatching {
        val date = LocalDate.of(
            match.groupValues[1].toInt(),
            match.groupValues[2].toInt(),
            match.groupValues[3].toInt(),
        )
        ChronoUnit.DAYS.between(LocalDate.now(), date)
    }.getOrNull()
}

private fun examCountdownMeta(dateStr: String): ExamCountdownMeta {
    val days = parseExamDaysUntil(dateStr)
    return when {
        days == null -> ExamCountdownMeta(
            daysUntil = null,
            label = "待定",
            tone = ExpressiveTone.PRIMARY,
            filled = false,
            isPast = false,
            badgeShape = ExpressiveShapeKind.SQUARE,
            icon = Icons.Rounded.EventNote,
        )
        days < 0L -> ExamCountdownMeta(
            daysUntil = days,
            label = "已结束",
            tone = ExpressiveTone.NEUTRAL,
            filled = false,
            isPast = true,
            badgeShape = ExpressiveShapeKind.CIRCLE,
            icon = Icons.Rounded.CheckCircle,
        )
        days == 0L -> ExamCountdownMeta(
            daysUntil = 0L,
            label = "今天",
            tone = ExpressiveTone.ERROR,
            filled = true,
            isPast = false,
            badgeShape = ExpressiveShapeKind.SUNNY,
            icon = Icons.Rounded.Warning,
        )
        days == 1L -> ExamCountdownMeta(
            daysUntil = 1L,
            label = "明天",
            tone = ExpressiveTone.ERROR,
            filled = true,
            isPast = false,
            badgeShape = ExpressiveShapeKind.SUNNY,
            icon = Icons.Rounded.Warning,
        )
        days <= 3L -> ExamCountdownMeta(
            daysUntil = days,
            label = "${days}天后",
            tone = ExpressiveTone.ERROR,
            filled = false,
            isPast = false,
            badgeShape = ExpressiveShapeKind.FLOWER,
            icon = Icons.Rounded.Warning,
        )
        days <= 7L -> ExamCountdownMeta(
            daysUntil = days,
            label = "${days}天后",
            tone = ExpressiveTone.WARNING,
            filled = false,
            isPast = false,
            badgeShape = ExpressiveShapeKind.COOKIE_7,
            icon = Icons.Rounded.EventNote,
        )
        else -> ExamCountdownMeta(
            daysUntil = days,
            label = "${days}天后",
            tone = ExpressiveTone.PRIMARY,
            filled = false,
            isPast = false,
            badgeShape = ExpressiveShapeKind.COOKIE_9,
            icon = Icons.Rounded.EventNote,
        )
    }
}
