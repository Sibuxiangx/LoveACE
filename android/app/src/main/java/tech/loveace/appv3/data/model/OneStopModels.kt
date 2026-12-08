package tech.loveace.appv3.data.model

/** 一站式问题汇总工单状态（检索值来自 gdzt，非 getCountData 的展示 id） */
enum class OneStopQuestionStatus(val code: String, val label: String) {
    PENDING("0", "待处理"),
    PROCESSING("1", "处理中"),
    RESOLVED("2", "已解决");

    companion object {
        fun fromCode(raw: String?): OneStopQuestionStatus? = when (raw?.trim()) {
            "0" -> PENDING
            "1" -> PROCESSING
            "2" -> RESOLVED
            else -> null
        }

        fun fromLabel(raw: String?): OneStopQuestionStatus? = when (raw?.trim()) {
            "待处理" -> PENDING
            "处理中" -> PROCESSING
            "已解决" -> RESOLVED
            else -> null
        }
    }
}

/** 汇总时间筛选（仅开放研究文档中已实测确认的编码） */
enum class OneStopTimeFilter(val code: String, val label: String) {
    ALL("0,,", "全部时间"),
    THIS_WEEK("2", "本周"),
}

data class OneStopSummaryFilter(
    val title: String = "",
    val status: OneStopQuestionStatus? = null,
    val time: OneStopTimeFilter = OneStopTimeFilter.ALL,
)

data class OneStopStatusCounts(
    val pending: Int = 0,
    val processing: Int = 0,
    val resolved: Int = 0,
) {
    val total: Int get() = pending + processing + resolved
}

data class OneStopSummaryRow(
    val id: String,
    val title: String,
    val ticketNumber: String,
    val submittedDate: String,
    val status: OneStopQuestionStatus?,
    val statusText: String,
    val department: String,
    val handler: String,
    val handledDate: String,
    val resolvedFlag: String,
    val handlingSummary: String,
)

data class OneStopSummaryPage(
    val rows: List<OneStopSummaryRow>,
    val total: Int,
    val dataKey: String,
    val counts: OneStopStatusCounts? = null,
)

/**
 * 问题详情：严格只包含非个人展示字段；
 * 服务端 mainFields 附带的隐藏个人字段（field12950/12952/12960/12953）不映射、不缓存、不展示。
 */
data class OneStopQuestionDetail(
    val billId: String,
    val ticketNumber: String,
    val title: String,
    val occurredDate: String,
    val description: String,
    val attachmentCount: Int,
    val handler: String,
    val department: String,
    val status: OneStopQuestionStatus?,
    val statusText: String,
    val resolvedText: String,
    val handlingSummary: String,
    val replyAttachmentCount: Int,
    val hasEditRight: Boolean,
    val hasDeleteRight: Boolean,
)

/** 已上传到学校文档服务的附件（仅保留最小引用，不持久化 token URL） */
data class OneStopUploadedFile(
    val fileId: String,
    val imageFileId: String? = null,
    val fileName: String,
    val fileSizeText: String = "",
    val localUri: String? = null,
)

/** 内存中持有的问题上报/草稿编辑表单上下文 */
data class OneStopFormSession(
    val workflowName: String,
    val requestId: String,
    val internalWorkflowId: String,
    val nodeId: String,
    val formId: String,
    val docCategory: String,
    val maxUploadSizeMb: Int,
    val userId: String,
    val userType: String,
    val initialContact: String,
    val initialTitle: String,
    val initialDescription: String,
    val initialAttachments: List<OneStopUploadedFile>,
    val rawFormJson: String,
    val linkageChangesJson: String? = null,
    val sessionKey: String? = null,
) {
    val isEditMode: Boolean
        get() = requestId.toLongOrNull()?.let { it > 0L } == true
}

/** 提交 / 保存 / 删除流程操作结果（单发不重试，防止重复建单） */
sealed class OneStopOperationResult {
    data class Success(val requestId: String, val sessionKey: String? = null) : OneStopOperationResult()
    data class Rejected(val message: String) : OneStopOperationResult()
    data object Unconfirmed : OneStopOperationResult()
}

data class OneStopWithdrawSettings(
    val allowed: Boolean,
    val remarkRequired: Boolean,
    val recallNodeName: String,
    val recallNodeId: String,
    val allowWithdrawalNodeIds: List<String>,
    val reasonIfNotAllowed: String? = null,
)

enum class OneStopLocalRecordStatus(val label: String) {
    DRAFT("草稿"),
    SUBMITTED("已提交"),
    WITHDRAWN("已撤回 · 提交人节点"),
}

/**
 * 本地「我发起的」最小索引：仅存 requestId、标题摘要与状态，不存联系方式、正文或附件下载链接。
 */
data class OneStopLocalRecord(
    val requestId: String,
    val titlePreview: String,
    val status: OneStopLocalRecordStatus,
    val attachmentCount: Int,
    val updatedAtMillis: Long,
    val sessionKey: String? = null,
)
