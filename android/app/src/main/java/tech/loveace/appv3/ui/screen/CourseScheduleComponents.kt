package tech.loveace.appv3.ui.screen

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.loveace.appv3.data.model.CourseScheduleRecord
import tech.loveace.appv3.data.service.CourseScheduleService.CourseScheduleOption
import tech.loveace.appv3.data.service.CourseScheduleService.CourseScheduleQuery
import tech.loveace.appv3.ui.designsystem.ExpressiveBottomSheet
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveDropdownField
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedColumn
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveSlotGrid
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.SegmentedListSkeleton
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.viewmodel.CourseScheduleGroup
import tech.loveace.appv3.ui.viewmodel.CourseScheduleUiState
import tech.loveace.appv3.ui.viewmodel.CourseScheduleViewModel

/** 上课星期：值 1..7，显示单字 */
private val WEEKDAY_OPTIONS = listOf(
    1 to "一", 2 to "二", 3 to "三", 4 to "四", 5 to "五", 6 to "六", 7 to "日",
)

/** 开始节次：教务系统固定 10 节（11–12 节不排课），与桌面时间网格一致 */
private val SESSION_OPTIONS = (1..10).map { it to "$it" }

/** 距离列表末尾还剩几条时开始加载下一页 */
private const val LOAD_MORE_THRESHOLD = 3

/** 统计除学期外已激活的筛选条件数量 */
internal fun activeFilterCount(query: CourseScheduleQuery): Int =
    listOf(query.kcm, query.kch, query.skjs, query.kkxsh, query.kkxqh, query.jxlh, query.kclb)
        .count { it.isNotBlank() } +
        listOf(query.skxq, query.skjc).count { it != null }

/**
 * 筛选 sheet：学期、课程名称、课程号、教师、星期、开始节次；
 * 院系/校区/教学楼/类别收进“更多条件”。草稿在 sheet 里编辑，点“查询”才生效。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CourseFilterSheet(
    state: CourseScheduleUiState,
    vm: CourseScheduleViewModel,
    onDismiss: () -> Unit,
    onSearch: () -> Unit,
) {
    ExpressiveBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "筛选",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    modifier = Modifier.weight(1f),
                )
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
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CourseFilterFormContent(state = state, vm = vm)
            }
            Button(
                onClick = onSearch,
                enabled = state.form.termCode.isNotEmpty(),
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
}

/** 筛选表单内容：窄屏 BottomSheet 与宽屏左侧面板共用，保持所有动态隐藏规则一致。 */
@Composable
internal fun CourseFilterFormContent(
    state: CourseScheduleUiState,
    vm: CourseScheduleViewModel,
) {
    val form = state.form
    val options = state.options

    if (state.terms.isNotEmpty()) {
        ExpressiveSectionHeader(title = "学期")
        val termOptions = state.terms.map { it.termCode to it.termName }
        val selectedTermText = termOptions.firstOrNull { it.first == form.termCode }?.second.orEmpty()
        ExpressiveDropdownField(
            label = "学期",
            selectedText = selectedTermText,
            options = termOptions,
            onSelect = { code -> vm.updateForm { it.copy(termCode = code) } },
        )
    }

    ExpressiveSectionHeader(title = "课程与教师")
    FormTextField(label = "课程名称", value = form.kcm) { value ->
        vm.updateForm { it.copy(kcm = value) }
    }
    FormTextField(label = "课程号", value = form.kch) { value ->
        vm.updateForm { it.copy(kch = value) }
    }
    FormTextField(label = "授课教师", value = form.skjs) { value ->
        vm.updateForm { it.copy(skjs = value) }
    }

    ExpressiveSectionHeader(title = "上课时间")
    FormSubLabel("上课星期")
    ExpressiveSlotGrid(
        options = WEEKDAY_OPTIONS,
        selected = setOfNotNull(form.skxq),
        columns = 7,
        onToggle = { day ->
            vm.updateForm { it.copy(skxq = if (it.skxq == day) null else day) }
        },
    )
    FormSubLabel("开始节次")
    ExpressiveSlotGrid(
        options = SESSION_OPTIONS,
        selected = setOfNotNull(form.skjc),
        columns = 5,
        onToggle = { section ->
            vm.updateForm { it.copy(skjc = if (it.skjc == section) null else section) }
        },
    )
    Text(
        text = "开始节次是单选，只匹配课程从该节开始的记录。例如 1–2 节的课，要选 1 才能查到。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val hasScope = options.departments.isNotEmpty() || options.campuses.isNotEmpty() ||
        options.buildings.isNotEmpty() || options.categories.isNotEmpty()
    if (hasScope) {
        MoreFilters(state = state, vm = vm)
    }
}

/** 低频条件折叠区：标题行显示已选数量，展开后仅渲染后端返回了选项的下拉 */
@Composable
private fun MoreFilters(state: CourseScheduleUiState, vm: CourseScheduleViewModel) {
    val form = state.form
    val options = state.options
    var expanded by rememberSaveable { mutableStateOf(false) }
    val activeCount = listOf(form.kkxsh, form.kkxqh, form.jxlh, form.kclb).count { it.isNotEmpty() }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { expanded = !expanded }
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "更多条件",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (activeCount > 0) {
                ExpressivePillTag(text = "已选 $activeCount", tone = ExpressiveTone.PRIMARY)
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起更多条件" else "展开更多条件",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (options.departments.isNotEmpty()) {
                    OptionalFilterDropdown(
                        label = "开课院系",
                        options = withAll(options.departments),
                        selectedCode = form.kkxsh,
                        onSelect = { code -> vm.updateForm { it.copy(kkxsh = code) } },
                    )
                }
                if (options.campuses.isNotEmpty()) {
                    OptionalFilterDropdown(
                        label = "开课校区",
                        options = withAll(options.campuses),
                        selectedCode = form.kkxqh,
                        onSelect = { code -> vm.updateForm { it.copy(kkxqh = code) } },
                    )
                }
                if (options.buildings.isNotEmpty()) {
                    OptionalFilterDropdown(
                        label = "教学楼",
                        options = withAll(options.buildings),
                        selectedCode = form.jxlh,
                        onSelect = { code -> vm.updateForm { it.copy(jxlh = code) } },
                    )
                }
                if (options.categories.isNotEmpty()) {
                    OptionalFilterDropdown(
                        label = "课程类别",
                        options = withAll(options.categories),
                        selectedCode = form.kclb,
                        onSelect = { code -> vm.updateForm { it.copy(kclb = code) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun FormSubLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * 结果区：未查询时引导筛选；学期加载失败给重试；查询中骨架屏、失败、空结果、分页分段列表。
 */
@Composable
internal fun CourseResultsPane(
    state: CourseScheduleUiState,
    vm: CourseScheduleViewModel,
    modifier: Modifier = Modifier,
    isWide: Boolean = false,
    onOpenFilters: (() -> Unit)? = null,
) {
    val applied = state.applied
    when {
        applied == null && state.indexError != null -> ExpressiveStateView(
            kind = ExpressiveStateKind.ERROR,
            title = "无法加载学期",
            description = state.indexError,
            actionText = "重试",
            onAction = vm::retryIndex,
            modifier = modifier,
        )
        applied == null && state.indexLoading -> ExpressiveStateView(
            kind = ExpressiveStateKind.LOADING,
            title = "正在加载学期…",
            modifier = modifier,
        )
        applied == null -> ExpressiveStateView(
            kind = ExpressiveStateKind.EMPTY,
            title = "开课查询",
            description = if (isWide) {
                "在左侧选择学期与条件，点击「查询」查看开课列表。"
            } else {
                "点击右上角的「筛选」，选择学期和条件，再点「查询」。"
            },
            actionText = if (onOpenFilters != null) "设置筛选条件" else null,
            onAction = onOpenFilters,
            modifier = modifier,
        )
        state.isLoading -> Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = if (isWide) 4.dp else 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppliedFilterChipsRow(state = state)
            SegmentedListSkeleton(rows = 6)
        }
        state.error != null && state.groups.isEmpty() -> ExpressiveStateView(
            kind = ExpressiveStateKind.ERROR,
            title = "查询失败",
            description = state.error,
            actionText = "重试",
            onAction = vm::search,
            modifier = modifier,
        )
        state.groups.isEmpty() -> Column(
            modifier = modifier.fillMaxSize(),
        ) {
            Box(Modifier.padding(horizontal = if (isWide) 4.dp else 16.dp, vertical = 12.dp)) {
                AppliedFilterChipsRow(state = state)
            }
            ExpressiveStateView(
                kind = ExpressiveStateKind.EMPTY,
                title = "没有符合条件的开课",
                description = "换个学期或放宽筛选条件试试。",
                actionText = if (onOpenFilters != null) "调整筛选" else null,
                onAction = onOpenFilters,
                modifier = Modifier.weight(1f),
            )
        }
        else -> CourseResultList(state = state, vm = vm, isWide = isWide, modifier = modifier)
    }
}

private data class AppliedChipData(
    val text: String,
    val tone: ExpressiveTone,
    val icon: ImageVector? = null,
)

/** 已生效的筛选条件摘要胶囊行（来源于 state.applied，不跟随草稿变动）。 */
@Composable
private fun AppliedFilterChipsRow(state: CourseScheduleUiState) {
    val applied = state.applied ?: return
    val chips = buildList {
        state.terms.firstOrNull { it.termCode == applied.termCode }?.let { term ->
            add(AppliedChipData(term.termName, ExpressiveTone.PRIMARY, Icons.Rounded.CalendarMonth))
        }
        if (applied.kcm.isNotBlank()) add(AppliedChipData("课程: ${applied.kcm}", ExpressiveTone.SECONDARY))
        if (applied.kch.isNotBlank()) add(AppliedChipData("课程号: ${applied.kch}", ExpressiveTone.NEUTRAL))
        if (applied.skjs.isNotBlank()) add(AppliedChipData("教师: ${applied.skjs}", ExpressiveTone.TERTIARY))
        applied.skxq?.let { day ->
            WEEKDAY_OPTIONS.firstOrNull { it.first == day }?.let {
                add(AppliedChipData("周${it.second}", ExpressiveTone.SECONDARY))
            }
        }
        applied.skjc?.let { add(AppliedChipData("第 $it 节开始", ExpressiveTone.SECONDARY)) }
        if (applied.kkxsh.isNotBlank()) {
            val name = state.options.departments.firstOrNull { it.code == applied.kkxsh }?.name ?: applied.kkxsh
            add(AppliedChipData(name, ExpressiveTone.NEUTRAL))
        }
        if (applied.kkxqh.isNotBlank()) {
            val name = state.options.campuses.firstOrNull { it.code == applied.kkxqh }?.name ?: applied.kkxqh
            add(AppliedChipData(name, ExpressiveTone.NEUTRAL))
        }
        if (applied.jxlh.isNotBlank()) {
            val name = state.options.buildings.firstOrNull { it.code == applied.jxlh }?.name ?: applied.jxlh
            add(AppliedChipData(name, ExpressiveTone.NEUTRAL))
        }
        if (applied.kclb.isNotBlank()) {
            val name = state.options.categories.firstOrNull { it.code == applied.kclb }?.name ?: applied.kclb
            add(AppliedChipData(name, ExpressiveTone.NEUTRAL))
        }
    }
    if (chips.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chips.forEach { chip ->
            ExpressivePillTag(
                text = chip.text,
                tone = chip.tone,
                icon = chip.icon,
            )
        }
    }
}

/** 结果列表：顶部已选条件胶囊与计数 → 分段记录行 → 底部分页状态；接近末尾时加载下一页。 */
@Composable
private fun CourseResultList(
    state: CourseScheduleUiState,
    vm: CourseScheduleViewModel,
    isWide: Boolean,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val bottomPad = expressiveListBottomPadding(hasBottomNav = false)
    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last ->
                if (last >= vm.uiState.value.groups.size - LOAD_MORE_THRESHOLD) vm.loadMore()
            }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(
            start = if (isWide) 4.dp else 16.dp,
            end = if (isWide) 4.dp else 16.dp,
            top = 12.dp,
            bottom = bottomPad,
        ),
    ) {
        item(key = "summary") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppliedFilterChipsRow(state = state)
                ExpressiveSectionHeader(
                    title = "查询结果",
                    count = state.totalCount,
                    countText = "共 ${state.totalCount} 条记录 · 已加载 ${state.groups.size} 门课",
                    countTone = ExpressiveTone.PRIMARY,
                )
            }
        }
        expressiveSegmentedItems(
            items = state.groups,
            key = { _, group -> group.id },
        ) { index, count, group ->
            CourseGroupRow(
                index = index,
                count = count,
                group = group,
                onClick = { vm.select(group) },
            )
        }
        item(key = "footer") {
            ResultFooter(state = state, vm = vm)
        }
    }
}

@Composable
private fun ResultFooter(state: CourseScheduleUiState, vm: CourseScheduleViewModel) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        val loadMoreError = state.loadMoreError
        when {
            state.isLoadingMore -> ExpressiveLoadingIndicator(modifier = Modifier.size(36.dp))
            loadMoreError != null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = loadMoreError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                FilledTonalButton(onClick = vm::loadMore, shape = CircleShape) {
                    Text("重试加载")
                }
            }
            state.hasMore -> Spacer(Modifier.height(1.dp))
            else -> Text(
                text = "已显示全部 ${state.groups.size} 门课",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 列表里每课最多展开的时段数，超出部分折叠为「另 N 个时段」 */
private const val MAX_SHOWN_SLOTS = 2

/** 分段列表项：一节课一行。课程名 → 教师 · 课序 · 校区（组内一致时）→ 各时段 → 余量容量 → 选课备注预览；右侧学分、时段数与余量胶囊 */
@Composable
internal fun CourseGroupRow(
    index: Int,
    count: Int,
    group: CourseScheduleGroup,
    onClick: () -> Unit,
) {
    val first = group.first
    val campus = group.slots.mapNotNull { it.xqm ?: it.kkxqm }.distinct().singleOrNull()
    val overline = listOfNotNull(
        group.teacherNames.ifEmpty { "教师待定" },
        "课序 ${first.kxh ?: "-"}",
        campus,
    ).joinToString(" · ")
    val shownSlots = group.slots.take(MAX_SHOWN_SLOTS)
    val hiddenSlots = group.slots.size - shownSlots.size
    val capacity = "余量 ${first.bkskyl ?: "-"} / 容量 ${first.bkskrl ?: "-"}"
    val remark = first.xkbz?.replace('\n', ' ')?.replace('\r', ' ')?.trim().orEmpty()

    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = first.kcm ?: "未知课程",
        overline = overline,
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                shownSlots.forEach { slot ->
                    Text(
                        text = slot.scheduleDescription.ifEmpty { "时间待定" },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (hiddenSlots > 0) {
                    Text(
                        text = "另 $hiddenSlots 个时段",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = capacity,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (remark.isNotEmpty()) {
                    Text(
                        text = "备注：$remark",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        trailingContent = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                first.xf?.let {
                    ExpressivePillTag(text = "$it 学分", tone = ExpressiveTone.PRIMARY)
                }
                if (group.slots.size > 1) {
                    ExpressivePillTag(text = "${group.slots.size} 个时段", tone = ExpressiveTone.SECONDARY)
                }
                first.bkskyl?.let { remaining ->
                    ExpressivePillTag(
                        text = if (remaining > 0) "余 $remaining" else "已满",
                        tone = if (remaining > 0) ExpressiveTone.SUCCESS else ExpressiveTone.NEUTRAL,
                    )
                }
            }
        },
        chevron = true,
        onClick = onClick,
    )
}

/** 时段行：星期、节次、周次、校区、教学楼、教室 */
private fun slotItems(slot: CourseScheduleRecord): List<Pair<String, String?>> = listOf(
    "上课星期" to slot.weekdayStr,
    "上课节次" to slot.classTimeStr?.let { "第${it}节" },
    "上课周次" to slot.zcsm,
    "校区" to (slot.xqm ?: slot.kkxqm),
    "教学楼" to slot.jxlm,
    "教室" to slot.jasm,
)

/** 第二层：点击列表项弹出的详情，数据已在列表项中，不再请求。多个时段各自分节，课程信息只显示一次。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CourseDetailSheet(group: CourseScheduleGroup, onDismiss: () -> Unit) {
    val first = group.first
    val hasRemaining = (first.bkskyl ?: 0) > 0
    val metaItems = listOf(
        "授课教师" to group.teacherNames,
        "课程类别" to first.kclbmc,
        "开课院系" to first.kkxsjc,
        "考试类型" to first.kslxmc,
        "课容量 / 余量" to "${first.bkskrl ?: "-"} / ${first.bkskyl ?: "-"}",
        "选课模式" to first.xkmssm,
        "面向班级" to first.mxbj,
        "学生数" to first.xss?.toString(),
    )

    ExpressiveBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.SOFT_BURST,
                    size = 48.dp,
                    tone = ExpressiveTone.PRIMARY,
                    icon = Icons.Rounded.MenuBook,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = first.kcm ?: "未知课程",
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "课程号 ${first.kch ?: "-"} · 课序 ${first.kxh ?: "-"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressivePillTag(text = "${first.xf ?: "-"} 学分", tone = ExpressiveTone.PRIMARY)
                ExpressivePillTag(text = "${first.xs ?: "-"} 学时", tone = ExpressiveTone.SECONDARY)
                ExpressivePillTag(
                    text = "余量 ${first.bkskyl ?: "-"} / ${first.bkskrl ?: "-"}",
                    tone = if (hasRemaining) ExpressiveTone.SUCCESS else ExpressiveTone.NEUTRAL,
                )
            }

            first.xkbz?.takeIf { it.isNotBlank() }?.let { remark ->
                CourseRemarkCard(text = remark)
            }
            group.slots.forEachIndexed { index, slot ->
                CourseDetailSection(
                    title = if (group.slots.size > 1) "时段 ${index + 1}" else "时间与地点",
                    rows = slotItems(slot),
                )
            }
            CourseDetailSection(title = "课程信息", rows = metaItems)
        }
    }
}

/** 选课备注可能较长，单独用卡片承载，避免塞进两列信息行。 */
@Composable
private fun CourseRemarkCard(text: String) {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SECONDARY,
        radius = 24.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "选课备注",
                style = MaterialTheme.typography.titleSmallEmphasized,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun CourseDetailSection(
    title: String,
    rows: List<Pair<String, String?>>,
) {
    ExpressiveSegmentedColumn(
        header = { ExpressiveSectionHeader(title = title) },
    ) {
        rows.forEachIndexed { index, (label, value) ->
            ExpressiveSegmentedRow(
                index = index,
                count = rows.size,
                overline = label,
                title = value?.takeIf { it.isNotBlank() } ?: "—",
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormTextField(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = modifier,
        shape = OutlinedTextFieldDefaults.roundedShape,
        colors = OutlinedTextFieldDefaults.tonalColors(),
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清空$label",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else null,
    )
}

/** 可选下拉：未选（空代码）时字段留空、显示「不限」占位，菜单首项「不限」清空选择 */
@Composable
private fun OptionalFilterDropdown(
    label: String,
    options: List<Pair<String, String>>,
    selectedCode: String,
    onSelect: (String) -> Unit,
) {
    val selectedName = if (selectedCode.isEmpty()) {
        ""
    } else {
        options.firstOrNull { it.first == selectedCode }?.second.orEmpty()
    }
    ExpressiveDropdownField(
        label = label,
        selectedText = selectedName,
        options = options,
        onSelect = onSelect,
        placeholder = "不限",
    )
}

/** 下拉选项前追加“不限”（空代码 = 不限） */
private fun withAll(options: List<CourseScheduleOption>): List<Pair<String, String>> =
    listOf("" to "不限") + options.map { it.code to it.name }
