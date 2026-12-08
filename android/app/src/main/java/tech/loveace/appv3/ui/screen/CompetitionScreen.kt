@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package tech.loveace.appv3.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.AwardProject
import tech.loveace.appv3.data.model.CompetitionFullResponse
import tech.loveace.appv3.data.model.CreditsSummary
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveArrival
import tech.loveace.appv3.ui.designsystem.ExpressiveBottomSheet
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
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
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.designsystem.expressiveToneColors
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.RibbonNumeric
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.CompetitionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompetitionScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: CompetitionViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    val bottomPadding = expressiveListBottomPadding()

    // 保留最近一次成功数据，下拉刷新时不闪屏回退到骨架屏
    var cachedData by remember { mutableStateOf<CompetitionFullResponse?>(null) }
    LaunchedEffect(state.data) {
        if (state.data != null) cachedData = state.data
    }

    var sheetAward by remember { mutableStateOf<AwardProject?>(null) }
    var selectedAwardId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(authViewModel.competitionService) {
        authViewModel.competitionService?.let {
            vm.init(it)
            vm.loadCompetitionInfo()
        }
    }

    val displayData = state.data ?: if (state.isLoading) cachedData else null

    LaunchedEffect(displayData, isWide) {
        val awards = displayData?.awards.orEmpty()
        if (isWide && awards.isNotEmpty()) {
            val stillExists = awards.any { awardKey(it) == selectedAwardId }
            if (!stillExists) selectedAwardId = awardKey(awards.first())
        }
    }

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "竞赛获奖",
                onBack = onBack,
                actions = {
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        onClick = { vm.loadCompetitionInfo() },
                        shape = ExpressiveShapeKind.COOKIE_7,
                        enabled = !state.isLoading,
                    )
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        ExpressivePullToRefreshBox(
            isRefreshing = state.isLoading && displayData != null,
            onRefresh = { vm.loadCompetitionInfo() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.isLoading && displayData == null -> {
                    ReadableContentBox(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                    ) {
                        HeroAndListSkeleton(heroHeight = 192.dp, rows = 5)
                    }
                }
                state.error != null && displayData == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.ERROR,
                            title = "加载竞赛信息失败",
                            description = state.error,
                            actionText = "重试",
                            onAction = { vm.loadCompetitionInfo() },
                        )
                    }
                }
                displayData == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.EMPTY,
                            title = "暂无竞赛数据",
                            description = "暂未查询到创新学分与获奖记录",
                            actionText = "刷新",
                            onAction = { vm.loadCompetitionInfo() },
                        )
                    }
                }
                isWide -> {
                    val selectedAward = displayData.awards.firstOrNull { awardKey(it) == selectedAwardId }
                        ?: displayData.awards.firstOrNull()
                    AdaptiveTwoPane(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        leftWeight = 0.48f,
                        rightWeight = 0.52f,
                        horizontalGap = 20.dp,
                        isWide = true,
                        first = {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                item(key = "hero") {
                                    ExpressiveArrival(order = 0) {
                                        CompetitionSummaryHeroCard(
                                            summary = displayData.creditsSummary,
                                            awards = displayData.awards,
                                        )
                                    }
                                }
                                if (displayData.awards.isNotEmpty()) {
                                    item(key = "awards_header") {
                                        ExpressiveArrival(order = 1) {
                                            ExpressiveSectionHeader(
                                                title = "获奖项目",
                                                count = displayData.awards.size,
                                                countTone = ExpressiveTone.TERTIARY,
                                                prominent = true,
                                            )
                                        }
                                    }
                                    expressiveSegmentedItems(
                                        items = displayData.awards,
                                        key = { idx, item -> "${awardKey(item)}_$idx" },
                                    ) { index, count, award ->
                                        AwardSegmentedRow(
                                            index = index,
                                            count = count,
                                            award = award,
                                            selected = selectedAward != null && awardKey(award) == awardKey(selectedAward),
                                            onClick = { selectedAwardId = awardKey(award) },
                                        )
                                    }
                                }
                            }
                        },
                        second = {
                            if (selectedAward != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .verticalScroll(rememberScrollState())
                                        .padding(top = 12.dp, bottom = bottomPadding),
                                ) {
                                    ExpressiveCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        tone = ExpressiveTone.SURFACE_LOW,
                                        radius = 32.dp,
                                        contentPadding = PaddingValues(22.dp),
                                    ) {
                                        AwardDetailContent(award = selectedAward)
                                    }
                                }
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    ExpressiveStateView(
                                        kind = ExpressiveStateKind.EMPTY,
                                        title = "暂无获奖项目",
                                        description = "获得学科竞赛奖项后将在这里展示详情",
                                    )
                                }
                            }
                        },
                    )
                }
                else -> {
                    ReadableContentBox(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = bottomPadding,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item(key = "hero") {
                                ExpressiveArrival(order = 0) {
                                    CompetitionSummaryHeroCard(
                                        summary = displayData.creditsSummary,
                                        awards = displayData.awards,
                                    )
                                }
                            }
                            if (displayData.awards.isNotEmpty()) {
                                item(key = "awards_header") {
                                    ExpressiveArrival(order = 1) {
                                        ExpressiveSectionHeader(
                                            title = "获奖项目",
                                            count = displayData.awards.size,
                                            countTone = ExpressiveTone.TERTIARY,
                                            prominent = true,
                                        )
                                    }
                                }
                                expressiveSegmentedItems(
                                    items = displayData.awards,
                                    key = { idx, item -> "${awardKey(item)}_$idx" },
                                ) { index, count, award ->
                                    AwardSegmentedRow(
                                        index = index,
                                        count = count,
                                        award = award,
                                        selected = null,
                                        onClick = { sheetAward = award },
                                    )
                                }
                            } else {
                                item(key = "awards_empty") {
                                    ExpressiveStateView(
                                        kind = ExpressiveStateKind.EMPTY,
                                        title = "暂无获奖项目",
                                        description = "当前尚未收录竞赛获奖记录",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    sheetAward?.let { award ->
        ExpressiveBottomSheet(onDismissRequest = { sheetAward = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            ) {
                AwardDetailContent(award = award)
            }
        }
    }
}

// ── 学分与获奖汇总 Hero 卡片 ──

@Composable
private fun CompetitionSummaryHeroCard(
    summary: CreditsSummary?,
    awards: List<AwardProject>,
) {
    val totalCredits = summary?.totalCredits ?: awards.sumOf { it.credits }
    val totalBonus = awards.sumOf { it.bonus }
    val (_, onContainer) = expressiveToneColors(ExpressiveTone.PRIMARY, filled = false)

    HeroCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.PRIMARY,
        filled = false,
        contentPadding = PaddingValues(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_12,
                size = 46.dp,
                tone = ExpressiveTone.PRIMARY,
                filled = true,
                icon = Icons.Rounded.School,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "创新学分汇总",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = onContainer,
                )
                Text(
                    text = "累计获奖 ${awards.size} 项" + if (totalBonus > 0) " · 奖金 ${"%.0f".format(totalBonus)} 元" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = onContainer.copy(alpha = 0.78f),
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroMetricTile(
                label = "累计学分",
                value = "%.1f".format(totalCredits),
                unit = "学分",
                onContainer = onContainer,
                modifier = Modifier.weight(1f),
            )
            HeroMetricTile(
                label = "获奖项目",
                value = "${awards.size}",
                unit = "项",
                onContainer = onContainer,
                modifier = Modifier.weight(1f),
            )
        }

        val categories = summary?.let { s ->
            listOfNotNull(
                s.disciplineCompetitionCredits?.let { "学科竞赛" to it },
                s.scientificResearchCredits?.let { "科学研究" to it },
                s.transferableCompetitionCredits?.let { "可转竞赛" to it },
                s.innovationPracticeCredits?.let { "创新实践" to it },
                s.abilityCertificationCredits?.let { "能力认证" to it },
                s.otherProjectCredits?.let { "其他项目" to it },
            )
        }.orEmpty()

        if (categories.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { (label, value) ->
                            CreditCategoryChip(
                                label = label,
                                value = value,
                                onContainer = onContainer,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    unit: String,
    onContainer: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(onContainer.copy(alpha = 0.08f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = onContainer.copy(alpha = 0.76f),
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = RibbonNumeric.Large,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelLarge,
                color = onContainer.copy(alpha = 0.78f),
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
    }
}

@Composable
private fun CreditCategoryChip(
    label: String,
    value: Double,
    onContainer: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(onContainer.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = RibbonNumeric.Caption,
            color = onContainer.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "%.1f".format(value),
            style = RibbonNumeric.Medium,
            color = onContainer,
        )
    }
}

// ── 获奖项目分段列表行 ──

@Composable
private fun AwardSegmentedRow(
    index: Int,
    count: Int,
    award: AwardProject,
    selected: Boolean?,
    onClick: () -> Unit,
) {
    val overline = remember(award) {
        listOfNotNull(
            award.awardDate.takeIf { it.isNotEmpty() },
            award.credits.takeIf { it > 0 }?.let { "$it 学分" },
            award.bonus.takeIf { it > 0 }?.let { "$it 元" },
        ).joinToString(" · ").ifEmpty { null }
    }
    val subtitle = remember(award) {
        listOfNotNull(
            award.level.takeIf { it.isNotEmpty() },
            award.applicantName.takeIf { it.isNotEmpty() }?.let { "申请人：$it" },
        ).joinToString(" · ").ifEmpty { null }
    }

    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = award.projectName.ifEmpty { "未命名竞赛项目" },
        subtitle = subtitle,
        overline = overline,
        leadingContent = {
            ExpressiveShapeBadge(
                shape = awardBadgeShape(index),
                size = 44.dp,
                tone = awardStatusTone(award.status),
                icon = Icons.Rounded.EmojiEvents,
            )
        },
        trailingContent = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val primaryTag = award.grade.ifEmpty { award.level }
                if (primaryTag.isNotEmpty()) {
                    ExpressivePillTag(
                        text = primaryTag,
                        tone = if (award.grade.isNotEmpty()) ExpressiveTone.SECONDARY else ExpressiveTone.PRIMARY,
                    )
                }
                if (award.status.isNotEmpty()) {
                    ExpressivePillTag(
                        text = award.status,
                        tone = awardStatusTone(award.status),
                    )
                }
            }
        },
        chevron = selected == null,
        selected = selected,
        onClick = onClick,
    )
}

// ── 获奖详情内容（BottomSheet 与宽屏右栏共用）──

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AwardDetailContent(award: AwardProject) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 头部
        Row(verticalAlignment = Alignment.Top) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.FLOWER,
                size = 52.dp,
                tone = awardStatusTone(award.status),
                filled = true,
                icon = Icons.Rounded.EmojiEvents,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = award.projectName.ifEmpty { "竞赛项目详情" },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (award.level.isNotEmpty()) {
                        ExpressivePillTag(award.level, tone = ExpressiveTone.PRIMARY)
                    }
                    if (award.grade.isNotEmpty()) {
                        ExpressivePillTag(award.grade, tone = ExpressiveTone.SECONDARY)
                    }
                    if (award.status.isNotEmpty()) {
                        ExpressivePillTag(award.status, tone = awardStatusTone(award.status), filled = true)
                    }
                }
            }
        }

        // 学分 / 奖金亮点卡片
        if (award.credits > 0 || award.bonus > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (award.credits > 0) {
                    ExpressiveCard(
                        modifier = Modifier.weight(1f),
                        tone = ExpressiveTone.WARNING,
                        radius = 22.dp,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Star, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("认定学分", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("${award.credits} 学分", style = RibbonNumeric.Medium)
                    }
                }
                if (award.bonus > 0) {
                    ExpressiveCard(
                        modifier = Modifier.weight(1f),
                        tone = ExpressiveTone.SUCCESS,
                        radius = 22.dp,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Paid, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("奖励金额", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("${award.bonus} 元", style = RibbonNumeric.Medium)
                    }
                }
            }
        }

        // 详细信息分段列表
        val detailRows = buildList {
            if (award.awardDate.isNotEmpty()) {
                add(Triple("获奖日期", award.awardDate, Icons.Rounded.CalendarMonth))
            }
            if (award.applicantName.isNotEmpty()) {
                val applicant = if (award.applicantId.isNotEmpty()) {
                    "${award.applicantName}（${award.applicantId}）"
                } else {
                    award.applicantName
                }
                add(Triple("申请人", applicant, Icons.Rounded.Person))
            }
            if (award.order > 0) {
                add(Triple("个人排名", "第 ${award.order} 名", Icons.Rounded.MilitaryTech))
            }
            if (award.verificationStatus.isNotEmpty()) {
                add(Triple("审核状态", award.verificationStatus, Icons.Rounded.Verified))
            }
            if (award.projectId.isNotEmpty()) {
                add(Triple("项目编号", award.projectId, Icons.Rounded.ConfirmationNumber))
            }
        }

        if (detailRows.isNotEmpty()) {
            ExpressiveSegmentedColumn(
                header = { ExpressiveSectionHeader(title = "详细信息") },
            ) {
                detailRows.forEachIndexed { idx, (label, value, icon) ->
                    ExpressiveSegmentedRow(
                        index = idx,
                        count = detailRows.size,
                        title = value,
                        overline = label,
                        icon = icon,
                        badgeShape = ExpressiveShapeKind.SQUARE,
                        badgeTone = ExpressiveTone.SURFACE_HIGH,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    )
                }
            }
        }
    }
}

private fun awardKey(award: AwardProject): String =
    award.projectId.ifEmpty { "${award.projectName}_${award.awardDate}_${award.grade}" }

private fun awardBadgeShape(index: Int): ExpressiveShapeKind = when (index % 4) {
    0 -> ExpressiveShapeKind.COOKIE_9
    1 -> ExpressiveShapeKind.FLOWER
    2 -> ExpressiveShapeKind.CLOVER_4
    else -> ExpressiveShapeKind.SOFT_BURST
}

private fun awardStatusTone(status: String): ExpressiveTone = when {
    status.contains("通过") || status.contains("认定") -> ExpressiveTone.SUCCESS
    status.contains("审核") || status.contains("待") -> ExpressiveTone.WARNING
    status.contains("驳回") || status.contains("拒") -> ExpressiveTone.ERROR
    else -> ExpressiveTone.PRIMARY
}
