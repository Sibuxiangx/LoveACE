package tech.loveace.appv3.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tech.loveace.appv3.data.model.OneStopFormSession
import tech.loveace.appv3.data.model.OneStopLocalRecord
import tech.loveace.appv3.data.model.OneStopLocalRecordStatus
import tech.loveace.appv3.data.model.OneStopOperationResult
import tech.loveace.appv3.data.model.OneStopQuestionDetail
import tech.loveace.appv3.data.model.OneStopQuestionStatus
import tech.loveace.appv3.data.model.OneStopStatusCounts
import tech.loveace.appv3.data.model.OneStopSummaryFilter
import tech.loveace.appv3.data.model.OneStopSummaryRow
import tech.loveace.appv3.data.model.OneStopTimeFilter
import tech.loveace.appv3.data.model.OneStopUploadedFile
import tech.loveace.appv3.data.model.OneStopWithdrawSettings
import tech.loveace.appv3.data.service.OneStopRecordStore
import tech.loveace.appv3.data.service.PortalService
import tech.loveace.appv3.data.service.deleteOneStopDraft
import tech.loveace.appv3.data.service.getOneStopWithdrawSettings
import tech.loveace.appv3.data.service.loadOneStopExistingForm
import tech.loveace.appv3.data.service.loadOneStopNewForm
import tech.loveace.appv3.data.service.oneStopQuestionDetail
import tech.loveace.appv3.data.service.oneStopSummary
import tech.loveace.appv3.data.service.saveOneStopDraft
import tech.loveace.appv3.data.service.submitOneStopReport
import tech.loveace.appv3.data.service.uploadOneStopAttachment
import tech.loveace.appv3.data.service.withdrawOneStopRequest
import java.util.UUID

enum class OneStopTab(val label: String) {
    SUMMARY("问题汇总"),
    REPORT("发起上报"),
    MY_RECORDS("我发起的"),
}

sealed class AttachmentUploadStatus {
    data object Uploading : AttachmentUploadStatus()
    data class Uploaded(val file: OneStopUploadedFile) : AttachmentUploadStatus()
    data class Failed(val message: String) : AttachmentUploadStatus()
}

data class OneStopAttachmentItem(
    val localId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val localUri: Uri? = null,
    val status: AttachmentUploadStatus,
) {
    val uploadedFileId: String?
        get() = (status as? AttachmentUploadStatus.Uploaded)?.file?.fileId
}

sealed class WithdrawFlowState {
    data class Checking(val record: OneStopLocalRecord) : WithdrawFlowState()
    data class Ready(
        val record: OneStopLocalRecord,
        val session: OneStopFormSession,
        val settings: OneStopWithdrawSettings,
        val isSubmitting: Boolean = false,
        val error: String? = null,
    ) : WithdrawFlowState()
    data class NotAllowed(val record: OneStopLocalRecord, val reason: String) : WithdrawFlowState()
}

data class OneStopUiState(
    val activeTab: OneStopTab = OneStopTab.SUMMARY,
    val needsLogin: Boolean = false,

    // ── 问题汇总 ──
    val filter: OneStopSummaryFilter = OneStopSummaryFilter(),
    val searchInput: String = "",
    val counts: OneStopStatusCounts? = null,
    val rows: List<OneStopSummaryRow> = emptyList(),
    val total: Int = 0,
    val page: Int = 0,
    val dataKey: String? = null,
    val summaryLoaded: Boolean = false,
    val summaryLoading: Boolean = false,
    val summaryLoadingMore: Boolean = false,
    val summaryError: String? = null,
    val summaryRefreshError: String? = null,
    val summaryLoadMoreError: String? = null,

    // ── 汇总详情 ──
    val selectedRow: OneStopSummaryRow? = null,
    val detail: OneStopQuestionDetail? = null,
    val detailLoading: Boolean = false,
    val detailError: String? = null,

    // ── 上报 / 草稿编辑表单 ──
    val formSession: OneStopFormSession? = null,
    val formLoading: Boolean = false,
    val formError: String? = null,
    val contact: String = "",
    val title: String = "",
    val description: String = "",
    val attachments: List<OneStopAttachmentItem> = emptyList(),
    val isSavingDraft: Boolean = false,
    val isSubmitting: Boolean = false,
    val isDeletingDraft: Boolean = false,
    val unconfirmedSubmitLock: Boolean = false,
    val submittedRequestId: String? = null,
    val formStatusMessage: String? = null,
    val formActionError: String? = null,

    // ── 我发起的（本客户端记录） ──
    val localRecords: List<OneStopLocalRecord> = emptyList(),
    val withdrawFlow: WithdrawFlowState? = null,
) {
    val hasUploadingAttachments: Boolean
        get() = attachments.any { it.status is AttachmentUploadStatus.Uploading }

    val uploadedAttachmentIds: List<String>
        get() = attachments.mapNotNull { it.uploadedFileId }

    val canSubmit: Boolean
        get() = formSession != null &&
            !formLoading &&
            !isSubmitting &&
            !isSavingDraft &&
            !isDeletingDraft &&
            !hasUploadingAttachments &&
            !unconfirmedSubmitLock &&
            submittedRequestId == null &&
            contact.isNotBlank() &&
            title.isNotBlank() &&
            description.isNotBlank()

    val canSaveDraft: Boolean
        get() = formSession != null &&
            !formLoading &&
            !isSubmitting &&
            !isSavingDraft &&
            !isDeletingDraft &&
            !hasUploadingAttachments &&
            submittedRequestId == null &&
            (title.isNotBlank() || description.isNotBlank() || uploadedAttachmentIds.isNotEmpty())
}

class OneStopViewModel : ViewModel() {

    private var service: PortalService? = null
    private var store: OneStopRecordStore? = null
    private var activeUserId: String = ""

    private var summaryGeneration = 0L
    private var detailGeneration = 0L
    private var formGeneration = 0L

    private val _uiState = MutableStateFlow(OneStopUiState())
    val uiState: StateFlow<OneStopUiState> = _uiState.asStateFlow()

    fun bind(service: PortalService?, context: Context, userId: String) {
        val serviceChanged = this.service !== service
        val userChanged = this.activeUserId != userId
        this.service = service
        if (this.store == null) {
            this.store = OneStopRecordStore(context)
        }
        this.activeUserId = userId

        if (service == null) {
            _uiState.update { it.copy(needsLogin = true) }
            return
        }

        if (userChanged || _uiState.value.needsLogin) {
            val records = store?.load(userId).orEmpty()
            _uiState.update { it.copy(needsLogin = false, localRecords = records) }
        }

        if ((serviceChanged || !_uiState.value.summaryLoaded) && !_uiState.value.summaryLoading) {
            loadSummary(isRefresh = false)
        }
    }

    fun selectTab(tab: OneStopTab) {
        if (_uiState.value.activeTab == tab) return
        _uiState.update { it.copy(activeTab = tab) }
        when (tab) {
            OneStopTab.SUMMARY -> {
                if (!_uiState.value.summaryLoaded && !_uiState.value.summaryLoading) {
                    loadSummary(isRefresh = false)
                }
            }
            OneStopTab.REPORT -> {
                if (_uiState.value.formSession == null && !_uiState.value.formLoading && _uiState.value.submittedRequestId == null) {
                    loadNewForm()
                }
            }
            OneStopTab.MY_RECORDS -> {
                refreshLocalRecords()
            }
        }
    }

    // ==================== 问题汇总 ====================

    fun updateSearchInput(text: String) {
        _uiState.update { it.copy(searchInput = text) }
    }

    fun applyTitleSearch() {
        val nextTitle = _uiState.value.searchInput.trim()
        val nextFilter = _uiState.value.filter.copy(title = nextTitle)
        _uiState.update { it.copy(filter = nextFilter) }
        loadSummary(isRefresh = false)
    }

    fun clearTitleSearch() {
        _uiState.update {
            it.copy(
                searchInput = "",
                filter = it.filter.copy(title = ""),
            )
        }
        loadSummary(isRefresh = false)
    }

    fun selectStatusFilter(status: OneStopQuestionStatus?) {
        if (_uiState.value.filter.status == status) return
        _uiState.update { it.copy(filter = it.filter.copy(status = status)) }
        loadSummary(isRefresh = false)
    }

    fun selectTimeFilter(time: OneStopTimeFilter) {
        if (_uiState.value.filter.time == time) return
        _uiState.update { it.copy(filter = it.filter.copy(time = time)) }
        loadSummary(isRefresh = false)
    }

    fun loadSummary(isRefresh: Boolean = true) {
        val svc = service
        if (svc == null) {
            _uiState.update { it.copy(needsLogin = true, summaryLoading = false) }
            return
        }
        val gen = ++summaryGeneration
        val filter = _uiState.value.filter
        val hasExisting = _uiState.value.rows.isNotEmpty()
        _uiState.update {
            if (isRefresh && hasExisting) {
                it.copy(
                    summaryLoading = true,
                    summaryRefreshError = null,
                    summaryLoadMoreError = null,
                    needsLogin = false,
                )
            } else {
                it.copy(
                    rows = emptyList(),
                    total = 0,
                    page = 0,
                    dataKey = null,
                    summaryLoaded = false,
                    summaryLoading = true,
                    summaryLoadingMore = false,
                    summaryError = null,
                    summaryRefreshError = null,
                    summaryLoadMoreError = null,
                    needsLogin = false,
                )
            }
        }
        viewModelScope.launch {
            val res = svc.oneStopSummary(filter = filter, page = 1, existingDataKey = null)
            if (gen != summaryGeneration) return@launch
            if (res.success) {
                val pageData = res.data
                _uiState.update {
                    it.copy(
                        rows = pageData?.rows.orEmpty(),
                        total = pageData?.total ?: 0,
                        page = 1,
                        dataKey = pageData?.dataKey,
                        counts = pageData?.counts ?: it.counts,
                        summaryLoaded = true,
                        summaryLoading = false,
                        summaryError = null,
                        summaryRefreshError = null,
                    )
                }
            } else {
                val msg = res.error ?: "加载问题汇总失败，请稍后重试"
                _uiState.update {
                    if (it.rows.isNotEmpty()) {
                        it.copy(summaryLoading = false, summaryRefreshError = msg)
                    } else {
                        it.copy(summaryLoading = false, summaryError = msg)
                    }
                }
            }
        }
    }

    fun loadMoreSummary() {
        val svc = service ?: return
        val cur = _uiState.value
        if (!cur.summaryLoaded || cur.summaryLoading || cur.summaryLoadingMore) return
        if (cur.rows.size >= cur.total || cur.dataKey.isNullOrBlank()) return
        val gen = summaryGeneration
        val nextPage = cur.page + 1
        _uiState.update { it.copy(summaryLoadingMore = true, summaryLoadMoreError = null) }
        viewModelScope.launch {
            val res = svc.oneStopSummary(
                filter = cur.filter,
                page = nextPage,
                existingDataKey = cur.dataKey,
            )
            if (gen != summaryGeneration) return@launch
            if (res.success) {
                val pageData = res.data
                val existingIds = _uiState.value.rows.mapTo(HashSet()) { it.id }
                val incoming = pageData?.rows.orEmpty().filter { existingIds.add(it.id) }
                val merged = _uiState.value.rows + incoming
                val newTotal = if (pageData == null || pageData.rows.isEmpty()) merged.size else pageData.total
                _uiState.update {
                    it.copy(
                        rows = merged,
                        total = newTotal,
                        page = nextPage,
                        summaryLoadingMore = false,
                        summaryLoadMoreError = null,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        summaryLoadingMore = false,
                        summaryLoadMoreError = res.error ?: "加载更多失败",
                    )
                }
            }
        }
    }

    fun openDetail(row: OneStopSummaryRow) {
        val svc = service ?: return
        val gen = ++detailGeneration
        _uiState.update {
            it.copy(
                selectedRow = row,
                detail = null,
                detailLoading = true,
                detailError = null,
            )
        }
        viewModelScope.launch {
            val res = svc.oneStopQuestionDetail(row.id)
            if (gen != detailGeneration) return@launch
            if (res.success && res.data != null) {
                _uiState.update {
                    it.copy(
                        detail = res.data,
                        detailLoading = false,
                        detailError = null,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        detailLoading = false,
                        detailError = res.error ?: "加载问题详情失败",
                    )
                }
            }
        }
    }

    fun dismissDetail() {
        detailGeneration++
        _uiState.update {
            it.copy(selectedRow = null, detail = null, detailLoading = false, detailError = null)
        }
    }

    // ==================== 发起上报 / 草稿编辑 ====================

    fun loadNewForm() {
        val svc = service
        if (svc == null) {
            _uiState.update { it.copy(needsLogin = true) }
            return
        }
        val gen = ++formGeneration
        _uiState.update {
            it.copy(
                formSession = null,
                formLoading = true,
                formError = null,
                contact = "",
                title = "",
                description = "",
                attachments = emptyList(),
                isSavingDraft = false,
                isSubmitting = false,
                isDeletingDraft = false,
                unconfirmedSubmitLock = false,
                submittedRequestId = null,
                formStatusMessage = null,
                formActionError = null,
            )
        }
        viewModelScope.launch {
            val res = svc.loadOneStopNewForm()
            if (gen != formGeneration) return@launch
            val session = res.data
            if (res.success && session != null) {
                _uiState.update {
                    it.copy(
                        formSession = session,
                        formLoading = false,
                        formError = null,
                        contact = session.initialContact,
                        title = session.initialTitle,
                        description = session.initialDescription,
                        attachments = session.initialAttachments.map { file ->
                            OneStopAttachmentItem(
                                localId = UUID.randomUUID().toString(),
                                fileName = file.fileName,
                                mimeType = "image/*",
                                sizeBytes = 0L,
                                status = AttachmentUploadStatus.Uploaded(file),
                            )
                        },
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        formLoading = false,
                        formError = res.error ?: "加载学校上报表单失败，请稍后重试",
                    )
                }
            }
        }
    }

    fun loadExistingRecord(requestId: String, sessionKey: String? = null, statusBanner: String? = null) {
        val svc = service
        if (svc == null) {
            _uiState.update { it.copy(needsLogin = true) }
            return
        }
        val gen = ++formGeneration
        _uiState.update {
            it.copy(
                activeTab = OneStopTab.REPORT,
                formSession = null,
                formLoading = true,
                formError = null,
                isSavingDraft = false,
                isSubmitting = false,
                isDeletingDraft = false,
                unconfirmedSubmitLock = false,
                submittedRequestId = null,
                formStatusMessage = statusBanner,
                formActionError = null,
            )
        }
        viewModelScope.launch {
            val res = svc.loadOneStopExistingForm(requestId = requestId, sessionKey = sessionKey)
            if (gen != formGeneration) return@launch
            val session = res.data
            if (res.success && session != null) {
                _uiState.update {
                    it.copy(
                        formSession = session,
                        formLoading = false,
                        formError = null,
                        contact = session.initialContact,
                        title = session.initialTitle,
                        description = session.initialDescription,
                        attachments = session.initialAttachments.map { file ->
                            OneStopAttachmentItem(
                                localId = UUID.randomUUID().toString(),
                                fileName = file.fileName,
                                mimeType = "image/*",
                                sizeBytes = 0L,
                                status = AttachmentUploadStatus.Uploaded(file),
                            )
                        },
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        formLoading = false,
                        formError = res.error ?: "从学校恢复草稿失败，请前往门户「我的请求」确认",
                    )
                }
            }
        }
    }

    fun updateContact(value: String) {
        _uiState.update { it.copy(contact = value, formActionError = null) }
    }

    fun updateTitle(value: String) {
        _uiState.update { it.copy(title = value, formActionError = null) }
    }

    fun updateDescription(value: String) {
        _uiState.update { it.copy(description = value, formActionError = null) }
    }

    fun clearFormMessage() {
        _uiState.update { it.copy(formStatusMessage = null, formActionError = null) }
    }

    /** 选中图片后按队列顺序逐个校验并上传至学校文档服务 */
    fun uploadSelectedImages(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val session = _uiState.value.formSession ?: return
        val svc = service ?: return
        val appContext = context.applicationContext

        viewModelScope.launch {
            for (uri in uris) {
                val prepared = withContext(Dispatchers.IO) { readValidatedImage(appContext, uri, session.maxUploadSizeMb) }
                if (prepared.error != null) {
                    _uiState.update { it.copy(formActionError = prepared.error) }
                    continue
                }
                val itemId = UUID.randomUUID().toString()
                val isFirst = _uiState.value.attachments.none { it.uploadedFileId != null }
                val placeholder = OneStopAttachmentItem(
                    localId = itemId,
                    fileName = prepared.fileName,
                    mimeType = prepared.mimeType,
                    sizeBytes = prepared.bytes.size.toLong(),
                    localUri = uri,
                    status = AttachmentUploadStatus.Uploading,
                )
                _uiState.update {
                    it.copy(
                        attachments = it.attachments + placeholder,
                        formActionError = null,
                    )
                }
                val res = svc.uploadOneStopAttachment(
                    session = session,
                    fileName = prepared.fileName,
                    mimeType = prepared.mimeType,
                    fileBytes = prepared.bytes,
                    localUri = uri.toString(),
                    isFirstUpload = isFirst,
                )
                val uploaded = res.data
                _uiState.update { state ->
                    state.copy(
                        attachments = state.attachments.map { item ->
                            if (item.localId != itemId) item
                            else if (res.success && uploaded != null) {
                                item.copy(status = AttachmentUploadStatus.Uploaded(uploaded))
                            } else {
                                item.copy(status = AttachmentUploadStatus.Failed(res.error ?: "上传失败"))
                            }
                        },
                    )
                }
            }
        }
    }

    fun retryAttachment(context: Context, localId: String) {
        val target = _uiState.value.attachments.firstOrNull { it.localId == localId } ?: return
        val uri = target.localUri ?: return
        val session = _uiState.value.formSession ?: return
        val svc = service ?: return
        val appContext = context.applicationContext

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    attachments = state.attachments.map {
                        if (it.localId == localId) it.copy(status = AttachmentUploadStatus.Uploading) else it
                    },
                    formActionError = null,
                )
            }
            val prepared = withContext(Dispatchers.IO) { readValidatedImage(appContext, uri, session.maxUploadSizeMb) }
            if (prepared.error != null) {
                _uiState.update { state ->
                    state.copy(
                        attachments = state.attachments.map {
                            if (it.localId == localId) it.copy(status = AttachmentUploadStatus.Failed(prepared.error)) else it
                        },
                    )
                }
                return@launch
            }
            val isFirst = _uiState.value.attachments.none { it.uploadedFileId != null }
            val res = svc.uploadOneStopAttachment(
                session = session,
                fileName = prepared.fileName,
                mimeType = prepared.mimeType,
                fileBytes = prepared.bytes,
                localUri = uri.toString(),
                isFirstUpload = isFirst,
            )
            val uploaded = res.data
            _uiState.update { state ->
                state.copy(
                    attachments = state.attachments.map {
                        if (it.localId != localId) it
                        else if (res.success && uploaded != null) it.copy(status = AttachmentUploadStatus.Uploaded(uploaded))
                        else it.copy(status = AttachmentUploadStatus.Failed(res.error ?: "上传失败"))
                    },
                )
            }
        }
    }

    /** 仅从当前表单解除附件引用，不触发服务端删除（与学校网页一致） */
    fun removeAttachment(localId: String) {
        _uiState.update { state ->
            state.copy(attachments = state.attachments.filterNot { it.localId == localId })
        }
    }

    /** 保存为学校服务端草稿（不强制描述必填） */
    fun saveDraft() {
        val svc = service ?: return
        val cur = _uiState.value
        val session = cur.formSession ?: return
        if (!cur.canSaveDraft) return

        _uiState.update { it.copy(isSavingDraft = true, formActionError = null, formStatusMessage = null) }
        viewModelScope.launch {
            val res = svc.saveOneStopDraft(
                session = session,
                contact = cur.contact,
                title = cur.title,
                description = cur.description,
                attachmentIds = cur.uploadedAttachmentIds,
            )
            if (!res.success) {
                _uiState.update { it.copy(isSavingDraft = false, formActionError = res.error ?: "保存草稿失败") }
                return@launch
            }
            when (val op = res.data ?: OneStopOperationResult.Unconfirmed) {
                is OneStopOperationResult.Success -> {
                    val updatedRecords = recordLocal(
                        requestId = op.requestId,
                        title = cur.title,
                        status = OneStopLocalRecordStatus.DRAFT,
                        attachmentCount = cur.uploadedAttachmentIds.size,
                        sessionKey = op.sessionKey ?: session.sessionKey,
                    )
                    // 静默重载编辑态上下文，刷新最新 submitParams / addrequest_submit_token
                    val reloaded = svc.loadOneStopExistingForm(op.requestId, op.sessionKey ?: session.sessionKey)
                    _uiState.update { state ->
                        val nextSession = if (reloaded.success && reloaded.data != null) {
                            reloaded.data
                        } else {
                            session.copy(requestId = op.requestId, sessionKey = op.sessionKey ?: session.sessionKey)
                        }
                        state.copy(
                            isSavingDraft = false,
                            formSession = nextSession,
                            localRecords = updatedRecords,
                            formStatusMessage = "已保存为学校服务端草稿（编号 ${op.requestId}），可随时从「我发起的」恢复",
                            formActionError = null,
                        )
                    }
                }
                is OneStopOperationResult.Rejected -> {
                    _uiState.update { it.copy(isSavingDraft = false, formActionError = op.message) }
                }
                OneStopOperationResult.Unconfirmed -> {
                    _uiState.update {
                        it.copy(
                            isSavingDraft = false,
                            formActionError = "无法确认草稿是否保存成功，请到学校门户「我的请求」核实后再试",
                        )
                    }
                }
            }
        }
    }

    /** 正式提交问题给学校一站式服务大厅（单发不重试） */
    fun submitReport() {
        val svc = service ?: return
        val cur = _uiState.value
        val session = cur.formSession ?: return
        if (!cur.canSubmit) return

        _uiState.update { it.copy(isSubmitting = true, formActionError = null, formStatusMessage = null) }
        viewModelScope.launch {
            val res = svc.submitOneStopReport(
                session = session,
                contact = cur.contact,
                title = cur.title,
                description = cur.description,
                attachmentIds = cur.uploadedAttachmentIds,
            )
            if (!res.success) {
                _uiState.update { it.copy(isSubmitting = false, formActionError = res.error ?: "提交失败") }
                return@launch
            }
            when (val op = res.data ?: OneStopOperationResult.Unconfirmed) {
                is OneStopOperationResult.Success -> {
                    val updatedRecords = recordLocal(
                        requestId = op.requestId,
                        title = cur.title,
                        status = OneStopLocalRecordStatus.SUBMITTED,
                        attachmentCount = cur.uploadedAttachmentIds.size,
                        sessionKey = op.sessionKey ?: session.sessionKey,
                    )
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            submittedRequestId = op.requestId,
                            localRecords = updatedRecords,
                            formStatusMessage = "已提交至学校一站式服务大厅（流程编号 ${op.requestId}）",
                            formActionError = null,
                        )
                    }
                    // 静默刷新汇总，方便用户立即看到状态变化
                    loadSummary(isRefresh = true)
                }
                is OneStopOperationResult.Rejected -> {
                    _uiState.update { it.copy(isSubmitting = false, formActionError = op.message) }
                }
                OneStopOperationResult.Unconfirmed -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            unconfirmedSubmitLock = true,
                            formActionError = "无法确认提交结果。为避免重复建单，请先到学校门户「我的请求」核实是否已生成该工单。",
                        )
                    }
                }
            }
        }
    }

    /** 软删除当前编辑中的草稿 / 已撤回单据（进入学校流程回收站） */
    fun deleteCurrentDraft() {
        val svc = service ?: return
        val session = _uiState.value.formSession ?: return
        if (!session.isEditMode || _uiState.value.isDeletingDraft) return

        _uiState.update { it.copy(isDeletingDraft = true, formActionError = null, formStatusMessage = null) }
        viewModelScope.launch {
            val res = svc.deleteOneStopDraft(session)
            if (!res.success) {
                _uiState.update { it.copy(isDeletingDraft = false, formActionError = res.error ?: "删除草稿失败") }
                return@launch
            }
            when (val op = res.data ?: OneStopOperationResult.Unconfirmed) {
                is OneStopOperationResult.Success -> {
                    val remaining = store?.remove(activeUserId, session.requestId).orEmpty()
                    _uiState.update {
                        it.copy(
                            isDeletingDraft = false,
                            localRecords = remaining,
                        )
                    }
                    loadNewForm()
                    _uiState.update {
                        it.copy(formStatusMessage = "草稿已移入学校流程回收站（软删除）")
                    }
                }
                is OneStopOperationResult.Rejected -> {
                    _uiState.update { it.copy(isDeletingDraft = false, formActionError = op.message) }
                }
                OneStopOperationResult.Unconfirmed -> {
                    _uiState.update {
                        it.copy(
                            isDeletingDraft = false,
                            formActionError = "无法确认删除结果，请前往学校门户确认该流程状态",
                        )
                    }
                }
            }
        }
    }

    // ==================== 我发起的 & 撤回重填 ====================

    fun refreshLocalRecords() {
        val records = store?.load(activeUserId).orEmpty()
        _uiState.update { it.copy(localRecords = records) }
    }

    fun removeLocalRecordIndex(requestId: String) {
        val remaining = store?.remove(activeUserId, requestId).orEmpty()
        _uiState.update { it.copy(localRecords = remaining) }
    }

    fun clearAllLocalRecords() {
        store?.clear(activeUserId)
        _uiState.update { it.copy(localRecords = emptyList()) }
    }

    /** 第一步：向学校查询该工单当前是否允许撤回重填 */
    fun startWithdrawCheck(record: OneStopLocalRecord) {
        val svc = service ?: return
        _uiState.update { it.copy(withdrawFlow = WithdrawFlowState.Checking(record)) }
        viewModelScope.launch {
            val res = svc.getOneStopWithdrawSettings(record.requestId, record.sessionKey)
            val pair = res.data
            if (res.success && pair != null) {
                val (session, settings) = pair
                _uiState.update {
                    it.copy(
                        withdrawFlow = if (settings.allowed) {
                            WithdrawFlowState.Ready(record = record, session = session, settings = settings)
                        } else {
                            WithdrawFlowState.NotAllowed(
                                record = record,
                                reason = settings.reasonIfNotAllowed ?: "当前节点不支持撤回重填",
                            )
                        },
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        withdrawFlow = WithdrawFlowState.NotAllowed(
                            record = record,
                            reason = res.error ?: "查询撤回状态失败，请前往学校门户确认",
                        ),
                    )
                }
            }
        }
    }

    /** 第二步：执行撤回重填（单发不重试），成功后自动重新加载表单进入可编辑态 */
    fun confirmWithdraw(remark: String) {
        val svc = service ?: return
        val ready = _uiState.value.withdrawFlow as? WithdrawFlowState.Ready ?: return
        if (ready.isSubmitting) return
        if (ready.settings.remarkRequired && remark.isBlank()) {
            _uiState.update {
                it.copy(withdrawFlow = ready.copy(error = "学校要求填写撤回意见"))
            }
            return
        }

        _uiState.update { it.copy(withdrawFlow = ready.copy(isSubmitting = true, error = null)) }
        viewModelScope.launch {
            val res = svc.withdrawOneStopRequest(
                session = ready.session,
                plainRemark = remark,
                remarkRequired = ready.settings.remarkRequired,
            )
            if (res.success) {
                val updatedRecords = recordLocal(
                    requestId = ready.record.requestId,
                    title = ready.record.titlePreview,
                    status = OneStopLocalRecordStatus.WITHDRAWN,
                    attachmentCount = ready.record.attachmentCount,
                    sessionKey = ready.record.sessionKey,
                )
                _uiState.update {
                    it.copy(
                        withdrawFlow = null,
                        localRecords = updatedRecords,
                    )
                }
                loadExistingRecord(
                    requestId = ready.record.requestId,
                    sessionKey = ready.record.sessionKey,
                    statusBanner = "已撤回至「${ready.settings.recallNodeName}」节点（工单未删除，可修改重提或另行删除）",
                )
            } else {
                _uiState.update {
                    it.copy(
                        withdrawFlow = ready.copy(
                            isSubmitting = false,
                            error = res.error ?: "撤回失败，请前往学校门户核实工单当前节点",
                        ),
                    )
                }
            }
        }
    }

    fun dismissWithdrawFlow() {
        _uiState.update { it.copy(withdrawFlow = null) }
    }

    private fun recordLocal(
        requestId: String,
        title: String,
        status: OneStopLocalRecordStatus,
        attachmentCount: Int,
        sessionKey: String?,
    ): List<OneStopLocalRecord> {
        val record = OneStopLocalRecord(
            requestId = requestId,
            titlePreview = title,
            status = status,
            attachmentCount = attachmentCount,
            updatedAtMillis = System.currentTimeMillis(),
            sessionKey = sessionKey,
        )
        return store?.upsert(activeUserId, record) ?: _uiState.value.localRecords
    }

    private data class PreparedImage(
        val fileName: String = "",
        val mimeType: String = "",
        val bytes: ByteArray = ByteArray(0),
        val error: String? = null,
    )

    private fun readValidatedImage(context: Context, uri: Uri, maxMb: Int): PreparedImage {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri)?.lowercase().orEmpty()
        var displayName = "image_${System.currentTimeMillis()}.jpg"
        var declaredSize = -1L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) declaredSize = cursor.getLong(sizeIdx)
            }
        }

        val maxBytes = maxMb.toLong().coerceAtLeast(1L) * 1024L * 1024L
        if (declaredSize > maxBytes) {
            return PreparedImage(error = "图片「$displayName」超过单文件 ${maxMb}MB 上限")
        }

        val bytes = try {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (_: Exception) {
            null
        } ?: return PreparedImage(error = "无法读取所选图片「$displayName」")

        if (bytes.isEmpty()) {
            return PreparedImage(error = "图片「$displayName」为空文件")
        }
        if (bytes.size.toLong() > maxBytes) {
            return PreparedImage(error = "图片「$displayName」超过单文件 ${maxMb}MB 上限")
        }

        val detectedMime = sniffImageMime(bytes) ?: rawMime
        if (detectedMime !in ALLOWED_IMAGE_MIMES) {
            return PreparedImage(error = "仅支持 PNG / JPG / GIF / BMP 图片附件")
        }

        val finalName = ensureImageExtension(displayName, detectedMime)
        return PreparedImage(fileName = finalName, mimeType = detectedMime, bytes = bytes)
    }

    private fun sniffImageMime(bytes: ByteArray): String? {
        if (bytes.size < 4) return null
        // PNG: 89 50 4E 47
        if (bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()) {
            return "image/png"
        }
        // JPEG: FF D8 FF
        if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) {
            return "image/jpeg"
        }
        // GIF: 47 49 46 38
        if (bytes[0] == 0x47.toByte() && bytes[1] == 0x49.toByte() && bytes[2] == 0x46.toByte() && bytes[3] == 0x38.toByte()) {
            return "image/gif"
        }
        // BMP: 42 4D
        if (bytes[0] == 0x42.toByte() && bytes[1] == 0x4D.toByte()) {
            return "image/bmp"
        }
        return null
    }

    private fun ensureImageExtension(name: String, mime: String): String {
        val ext = when (mime) {
            "image/png" -> ".png"
            "image/gif" -> ".gif"
            "image/bmp" -> ".bmp"
            else -> ".jpg"
        }
        val lower = name.lowercase()
        return if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".gif") || lower.endsWith(".bmp")) {
            name
        } else {
            "$name$ext"
        }
    }

    companion object {
        private val ALLOWED_IMAGE_MIMES = setOf(
            "image/png",
            "image/jpeg",
            "image/gif",
            "image/bmp",
        )
    }
}
