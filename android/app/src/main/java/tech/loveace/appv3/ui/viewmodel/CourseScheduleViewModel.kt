package tech.loveace.appv3.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.loveace.appv3.data.model.CourseScheduleRecord
import tech.loveace.appv3.data.service.CourseScheduleService
import tech.loveace.appv3.data.service.CourseScheduleService.CourseScheduleOptions
import tech.loveace.appv3.data.service.CourseScheduleService.CourseScheduleQuery
import tech.loveace.appv3.data.service.CourseScheduleService.ScheduleTermItem

data class CourseScheduleUiState(
    val indexLoading: Boolean = false,
    val indexError: String? = null,
    val terms: List<ScheduleTermItem> = emptyList(),
    val options: CourseScheduleOptions = CourseScheduleOptions(),
    /** 筛选 sheet 编辑的草稿，点"查询"才生效 */
    val form: CourseScheduleQuery = CourseScheduleQuery(termCode = ""),
    /** 最近一次提交的条件；null = 还没查询过（显示引导）。翻页沿用它，不跟随草稿。 */
    val applied: CourseScheduleQuery? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    /** 首页失败：整页错误 */
    val error: String? = null,
    /** 追加页失败：列表底部重试 */
    val loadMoreError: String? = null,
    /** 分组后的课程：同课程号 + 课序号为一节课，时段合并在组内 */
    val groups: List<CourseScheduleGroup> = emptyList(),
    /** 服务端返回的原始条数（合并前），用于翻页判断 */
    val loadedRaw: Int = 0,
    val totalCount: Int = 0,
    val nextPage: Int = 1,
    val selected: CourseScheduleGroup? = null,
) {
    /** 还有未加载的页；加载中或已到末尾时为 false */
    val hasMore: Boolean
        get() = !isLoading && groups.isNotEmpty() && loadedRaw < totalCount
}

/** 同一节课的全部时段。课程级字段组内一致，取首条；时段按周几、节次排序。 */
data class CourseScheduleGroup(
    val id: String,
    val slots: List<CourseScheduleRecord>,
) {
    val first: CourseScheduleRecord get() = slots.first()

    /** 授课教师：组内去重后并列，如「甲、乙」 */
    val teacherNames: String
        get() = slots.mapNotNull { it.skjs?.takeIf { name -> name.isNotEmpty() } }.distinct().joinToString("、")
}

/** 开课记录的稳定键：同一课序同一时段视为同一条，用于精确去重 */
internal fun courseRecordKey(record: CourseScheduleRecord): String =
    listOf(record.kch, record.kxh, record.skxq, record.skjc, record.cxjc, record.skzc, record.jxlm, record.jasm)
        .joinToString("|")

/** 分组键：课程号与课序号都非空即同一节课；缺任一项的记录按自身时段键单独成组，不合并 */
internal fun courseGroupId(record: CourseScheduleRecord): String {
    val kch = record.kch
    val kxh = record.kxh
    return if (!kch.isNullOrEmpty() && !kxh.isNullOrEmpty()) "$kch\u0001$kxh" else "\u0002" + courseRecordKey(record)
}

private val SLOT_ORDER = compareBy<CourseScheduleRecord>(
    { it.skxq ?: 0 },
    { it.skjc ?: 0 },
    { courseRecordKey(it) },
)

/**
 * 把一页记录并入已有分组：精确重复（同 courseRecordKey）丢弃；同组追加时段并保持有序；新组接在末尾。
 * 已显示的组保持位置，跨页的同一课只在原组里补充时段。
 */
internal fun mergeCourseGroups(
    existing: List<CourseScheduleGroup>,
    incoming: List<CourseScheduleRecord>,
): List<CourseScheduleGroup> {
    if (incoming.isEmpty()) return existing
    val groups = existing.toMutableList()
    val indexById = HashMap<String, Int>(groups.size * 2)
    groups.forEachIndexed { i, group -> indexById[group.id] = i }
    val seenSlots = existing.flatMapTo(HashSet<String>()) { group -> group.slots.map(::courseRecordKey) }
    for (record in incoming) {
        if (!seenSlots.add(courseRecordKey(record))) continue
        val id = courseGroupId(record)
        val index = indexById[id]
        if (index == null) {
            indexById[id] = groups.size
            groups.add(CourseScheduleGroup(id, listOf(record)))
        } else {
            val group = groups[index]
            groups[index] = group.copy(slots = (group.slots + record).sortedWith(SLOT_ORDER))
        }
    }
    return groups
}

class CourseScheduleViewModel : ViewModel() {
    private var service: CourseScheduleService? = null
    private val _uiState = MutableStateFlow(CourseScheduleUiState())
    val uiState: StateFlow<CourseScheduleUiState> = _uiState.asStateFlow()

    /** 每次新查询递增，过期请求的结果直接丢弃 */
    private var generation = 0
    private var job: Job? = null

    fun init(service: CourseScheduleService) {
        this.service = service
    }

    fun loadIndex() {
        val svc = service ?: return
        val current = _uiState.value
        if (current.indexLoading || current.terms.isNotEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(indexLoading = true, indexError = null) }
            val result = svc.loadIndex()
            val index = result.data
            if (result.success && index != null) {
                _uiState.update { s ->
                    val defaultTerm = index.terms.firstOrNull { it.isSelected } ?: index.terms.first()
                    s.copy(
                        indexLoading = false,
                        terms = index.terms,
                        options = index.options,
                        form = s.form.copy(termCode = s.form.termCode.ifEmpty { defaultTerm.termCode }),
                    )
                }
            } else {
                _uiState.update { it.copy(indexLoading = false, indexError = result.error ?: "获取学期列表失败") }
            }
        }
    }

    fun retryIndex() {
        _uiState.update { it.copy(indexError = null) }
        loadIndex()
    }

    fun updateForm(transform: (CourseScheduleQuery) -> CourseScheduleQuery) {
        _uiState.update { it.copy(form = transform(it.form)) }
    }

    /** 清空筛选条件，保留当前学期 */
    fun resetFilters() {
        _uiState.update { it.copy(form = CourseScheduleQuery(termCode = it.form.termCode)) }
    }

    /** 按草稿条件查询，从第一页开始。 */
    fun search() {
        val svc = service ?: return
        val form = _uiState.value.form
        if (form.termCode.isEmpty()) return
        val query = form.copy(
            kch = form.kch.trim(),
            kcm = form.kcm.trim(),
            skjs = form.skjs.trim(),
        )
        val gen = ++generation
        job?.cancel()
        _uiState.update {
            it.copy(
                applied = query,
                isLoading = true,
                isLoadingMore = false,
                error = null,
                loadMoreError = null,
                groups = emptyList(),
                loadedRaw = 0,
                totalCount = 0,
                nextPage = 1,
                selected = null,
            )
        }
        job = viewModelScope.launch { requestPage(svc, query, page = 1, gen = gen) }
    }

    fun loadMore() {
        val svc = service ?: return
        val current = _uiState.value
        val query = current.applied ?: return
        if (!current.hasMore || current.isLoadingMore) return
        val gen = generation
        _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
        job = viewModelScope.launch { requestPage(svc, query, page = current.nextPage, gen = gen) }
    }

    fun select(group: CourseScheduleGroup) {
        _uiState.update { it.copy(selected = group) }
    }

    fun dismissDetail() {
        _uiState.update { it.copy(selected = null) }
    }

    private suspend fun requestPage(
        svc: CourseScheduleService,
        query: CourseScheduleQuery,
        page: Int,
        gen: Int,
    ) {
        val result = svc.queryPage(query, page, CourseScheduleService.PAGE_SIZE)
        if (gen != generation) return
        val data = result.data
        if (result.success && data != null) {
            _uiState.update { s ->
                val loadedRaw = s.loadedRaw + data.records.size
                // 服务端返回空页即已到末尾：收敛 totalCount，避免继续请求
                val total = if (data.records.isEmpty()) loadedRaw else data.totalCount
                s.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    error = null,
                    loadMoreError = null,
                    groups = mergeCourseGroups(s.groups, data.records),
                    loadedRaw = loadedRaw,
                    totalCount = total,
                    nextPage = page + 1,
                )
            }
        } else {
            val message = result.error ?: "查询失败"
            _uiState.update { s ->
                if (page == 1) s.copy(isLoading = false, error = message)
                else s.copy(isLoadingMore = false, loadMoreError = message)
            }
        }
    }
}
