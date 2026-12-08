import CoreFoundation
import Foundation
import ImageIO
import PhotosUI
import SwiftUI
import UIKit

enum OneStopTab: String, CaseIterable, Identifiable {
    case summary
    case report
    case myRecords

    var id: String { rawValue }

    var label: String {
        switch self {
        case .summary: return "问题汇总"
        case .report: return "发起上报"
        case .myRecords: return "我发起的"
        }
    }
}

enum OneStopAttachmentUploadStatus: Equatable {
    case uploading
    case uploaded(OneStopUploadedFile)
    case failed(String)
}

struct OneStopAttachmentItem: Identifiable, Equatable {
    let id: UUID
    let fileName: String
    let mimeType: String
    let sizeBytes: Int
    /// 上传中/失败时保留原始已转换数据以便重试；上传成功后置空释放大内存。
    var localData: Data?
    /// 轻量缩略图数据（约 132px），供列表行展示预览而不占大内存。
    var thumbnailData: Data?
    var status: OneStopAttachmentUploadStatus

    var uploadedFileId: String? {
        if case .uploaded(let file) = status {
            return file.fileId
        }
        return nil
    }
}

enum OneStopWithdrawFlowState: Equatable {
    case checking(OneStopLocalRecord)
    case ready(
        record: OneStopLocalRecord,
        session: OneStopFormSession,
        settings: OneStopWithdrawSettings,
        isSubmitting: Bool,
        error: String?
    )
    case notAllowed(record: OneStopLocalRecord, reason: String)

    var record: OneStopLocalRecord {
        switch self {
        case .checking(let record): return record
        case .ready(let record, _, _, _, _): return record
        case .notAllowed(let record, _): return record
        }
    }
}

@MainActor
@Observable
final class OneStopViewModel {
    // MARK: - Navigation & Session

    var activeTab: OneStopTab = .summary
    var needsLogin = false

    // MARK: - 问题汇总

    var filter = OneStopSummaryFilter()
    var searchInput = ""
    var counts: OneStopStatusCounts?
    var rows: [OneStopSummaryRow] = []
    var total = 0
    var page = 0
    var dataKey: String?
    var summaryLoaded = false
    var summaryLoading = false
    var summaryLoadingMore = false
    var summaryError: String?
    var summaryRefreshError: String?
    var summaryLoadMoreError: String?

    // MARK: - 汇总详情

    var selectedRow: OneStopSummaryRow?
    var detail: OneStopQuestionDetail?
    var detailLoading = false
    var detailError: String?

    // MARK: - 发起上报 / 草稿编辑

    var formSession: OneStopFormSession?
    var formLoading = false
    var formError: String?
    var contact = ""
    var title = ""
    var description = ""
    var attachments: [OneStopAttachmentItem] = []
    var isSavingDraft = false
    var isSubmitting = false
    var isDeletingDraft = false
    var unconfirmedSubmitLock = false
    var submittedRequestId: String?
    var formStatusMessage: String?
    var formActionError: String?

    // MARK: - 我发起的

    var localRecords: [OneStopLocalRecord] = []
    var withdrawFlow: OneStopWithdrawFlowState?

    // MARK: - 用户交流群入口

    var qqGroupManifest: QqGroupManifest?

    // MARK: - Computed Guards

    var hasUploadingAttachments: Bool {
        attachments.contains {
            if case .uploading = $0.status { return true }
            return false
        }
    }

    var uploadedAttachmentIds: [String] {
        attachments.compactMap(\.uploadedFileId)
    }

    var isFormBusy: Bool {
        isSubmitting || isSavingDraft || isDeletingDraft
    }

    var canSubmit: Bool {
        formSession != nil &&
            !formLoading &&
            !isFormBusy &&
            !hasUploadingAttachments &&
            !unconfirmedSubmitLock &&
            submittedRequestId == nil &&
            !contact.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
            !title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
            !description.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    var canSaveDraft: Bool {
        formSession != nil &&
            !formLoading &&
            !isFormBusy &&
            !hasUploadingAttachments &&
            submittedRequestId == nil &&
            (!title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
                !description.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
                !uploadedAttachmentIds.isEmpty)
    }

    // MARK: - Private Dependencies & Generations

    private var service: PortalService?
    private let recordStore = OneStopRecordStore()
    private var activeUserId = ""
    private var didFetchQqGroup = false

    private var summaryGeneration: UInt64 = 0
    private var detailGeneration: UInt64 = 0
    private var formGeneration: UInt64 = 0
    private var uploadTask: Task<Void, Never>?

    // MARK: - Lifecycle

    func bind(service: PortalService?, userId: String) {
        let serviceChanged = self.service !== service
        let userChanged = self.activeUserId != userId
        self.service = service
        self.activeUserId = userId

        if !didFetchQqGroup {
            didFetchQqGroup = true
            Task {
                self.qqGroupManifest = await QqGroupService.fetch()
            }
        }

        guard service != nil else {
            needsLogin = true
            return
        }

        if userChanged || needsLogin {
            needsLogin = false
            localRecords = recordStore.load(userId: userId)
        }

        if (serviceChanged || !summaryLoaded) && !summaryLoading {
            loadSummary(isRefresh: false)
        }
    }

    func selectTab(_ tab: OneStopTab) {
        guard activeTab != tab else { return }
        activeTab = tab
        switch tab {
        case .summary:
            if !summaryLoaded && !summaryLoading {
                loadSummary(isRefresh: false)
            }
        case .report:
            if formSession == nil && !formLoading && submittedRequestId == nil {
                loadNewForm()
            }
        case .myRecords:
            refreshLocalRecords()
        }
    }

    // MARK: - 问题汇总

    func applyTitleSearch() {
        filter.title = searchInput.trimmingCharacters(in: .whitespacesAndNewlines)
        loadSummary(isRefresh: false)
    }

    func clearTitleSearch() {
        searchInput = ""
        filter.title = ""
        loadSummary(isRefresh: false)
    }

    func selectStatusFilter(_ status: OneStopQuestionStatus?) {
        guard filter.status != status else { return }
        filter.status = status
        loadSummary(isRefresh: false)
    }

    func selectTimeFilter(_ time: OneStopTimeFilter) {
        guard filter.time != time else { return }
        filter.time = time
        loadSummary(isRefresh: false)
    }

    func loadSummary(isRefresh: Bool = true) {
        Task {
            await performLoadSummary(isRefresh: isRefresh)
        }
    }

    func refreshSummary() async {
        await performLoadSummary(isRefresh: true)
    }

    private func performLoadSummary(isRefresh: Bool) async {
        guard let service else {
            needsLogin = true
            summaryLoading = false
            return
        }
        summaryGeneration &+= 1
        let gen = summaryGeneration
        let currentFilter = filter
        let hasExisting = !rows.isEmpty

        if isRefresh && hasExisting {
            summaryLoading = true
            summaryRefreshError = nil
            summaryLoadMoreError = nil
            needsLogin = false
        } else {
            rows = []
            total = 0
            page = 0
            dataKey = nil
            summaryLoaded = false
            summaryLoading = true
            summaryLoadingMore = false
            summaryError = nil
            summaryRefreshError = nil
            summaryLoadMoreError = nil
            needsLogin = false
        }

        do {
            let pageData = try await service.oneStopSummary(
                filter: currentFilter,
                page: 1,
                existingDataKey: nil
            )
            guard gen == summaryGeneration else { return }
            var seenIds = Set<String>()
            rows = pageData.rows.filter { seenIds.insert($0.id).inserted }
            total = pageData.total
            page = 1
            dataKey = pageData.dataKey
            if let nextCounts = pageData.counts {
                counts = nextCounts
            }
            summaryLoaded = true
            summaryLoading = false
            summaryError = nil
            summaryRefreshError = nil
        } catch {
            guard gen == summaryGeneration, !Task.isCancelled else { return }
            let message = PortalErrorMessage.text(for: error)
            summaryLoading = false
            if !rows.isEmpty {
                summaryRefreshError = message
            } else {
                summaryError = message
            }
        }
    }

    func loadMoreSummary() {
        guard let service else { return }
        guard summaryLoaded, !summaryLoading, !summaryLoadingMore else { return }
        guard rows.count < total, let key = dataKey, !key.isEmpty else { return }

        let gen = summaryGeneration
        let currentFilter = filter
        let nextPage = page + 1
        summaryLoadingMore = true
        summaryLoadMoreError = nil

        Task {
            do {
                let pageData = try await service.oneStopSummary(
                    filter: currentFilter,
                    page: nextPage,
                    existingDataKey: key
                )
                guard gen == summaryGeneration else { return }
                var existingIds = Set(rows.map(\.id))
                let incoming = pageData.rows.filter { existingIds.insert($0.id).inserted }
                let merged = rows + incoming
                rows = merged
                total = pageData.rows.isEmpty ? merged.count : pageData.total
                page = nextPage
                summaryLoadingMore = false
                summaryLoadMoreError = nil
            } catch {
                guard gen == summaryGeneration, !Task.isCancelled else { return }
                summaryLoadingMore = false
                summaryLoadMoreError = PortalErrorMessage.text(for: error)
            }
        }
    }

    func openDetail(_ row: OneStopSummaryRow) {
        guard let service else { return }
        detailGeneration &+= 1
        let gen = detailGeneration
        selectedRow = row
        detail = nil
        detailLoading = true
        detailError = nil

        Task {
            do {
                let loaded = try await service.oneStopQuestionDetail(billId: row.id)
                guard gen == detailGeneration else { return }
                detail = loaded
                detailLoading = false
                detailError = nil
            } catch {
                guard gen == detailGeneration, !Task.isCancelled else { return }
                detailLoading = false
                detailError = PortalErrorMessage.text(for: error)
            }
        }
    }

    func dismissDetail() {
        detailGeneration &+= 1
        selectedRow = nil
        detail = nil
        detailLoading = false
        detailError = nil
    }

    // MARK: - 发起上报 / 草稿编辑

    func loadNewForm(statusBanner: String? = nil) {
        guard let service else {
            needsLogin = true
            return
        }
        uploadTask?.cancel()
        uploadTask = nil
        formGeneration &+= 1
        let gen = formGeneration

        formSession = nil
        formLoading = true
        formError = nil
        contact = ""
        title = ""
        description = ""
        attachments = []
        isSavingDraft = false
        isSubmitting = false
        isDeletingDraft = false
        unconfirmedSubmitLock = false
        submittedRequestId = nil
        formStatusMessage = statusBanner
        formActionError = nil

        Task {
            do {
                let session = try await service.loadOneStopNewForm()
                guard gen == formGeneration else { return }
                applyLoadedSession(session)
            } catch {
                guard gen == formGeneration, !Task.isCancelled else { return }
                formLoading = false
                formError = PortalErrorMessage.text(for: error)
            }
        }
    }

    func loadExistingRecord(requestId: String, sessionKey: String? = nil, statusBanner: String? = nil) {
        guard let service else {
            needsLogin = true
            return
        }
        uploadTask?.cancel()
        uploadTask = nil
        formGeneration &+= 1
        let gen = formGeneration

        activeTab = .report
        formSession = nil
        formLoading = true
        formError = nil
        isSavingDraft = false
        isSubmitting = false
        isDeletingDraft = false
        unconfirmedSubmitLock = false
        submittedRequestId = nil
        formStatusMessage = statusBanner
        formActionError = nil

        Task {
            do {
                let session = try await service.loadOneStopExistingForm(
                    requestId: requestId,
                    sessionKey: sessionKey
                )
                guard gen == formGeneration else { return }
                applyLoadedSession(session)
            } catch {
                guard gen == formGeneration, !Task.isCancelled else { return }
                formLoading = false
                formError = PortalErrorMessage.text(for: error)
            }
        }
    }

    private func applyLoadedSession(_ session: OneStopFormSession) {
        formSession = session
        formLoading = false
        formError = nil
        contact = session.initialContact
        title = session.initialTitle
        description = session.initialDescription
        attachments = session.initialAttachments.map { file in
            OneStopAttachmentItem(
                id: UUID(),
                fileName: file.fileName,
                mimeType: "image/*",
                sizeBytes: 0,
                localData: nil,
                thumbnailData: nil,
                status: .uploaded(file)
            )
        }
    }

    func clearFormMessage() {
        formStatusMessage = nil
        formActionError = nil
    }

    func uploadSelectedImages(_ items: [PhotosPickerItem]) {
        guard !items.isEmpty, let session = formSession, let service else { return }
        let gen = formGeneration
        let previousTask = uploadTask

        uploadTask = Task {
            // 串行等待前一批上传完成，确保 isFirstUpload 与学校文档服务顺序一致
            await previousTask?.value
            guard !Task.isCancelled, gen == formGeneration else { return }

            for (idx, pickerItem) in items.enumerated() {
                guard !Task.isCancelled, gen == formGeneration else { return }

                let rawData: Data?
                do {
                    rawData = try await pickerItem.loadTransferable(type: Data.self)
                } catch {
                    rawData = nil
                }

                guard !Task.isCancelled, gen == formGeneration else { return }
                guard let rawData else {
                    formActionError = "无法读取所选图片，请重新选择"
                    continue
                }

                let maxMb = session.maxUploadSizeMb
                let prepared = await Task.detached(priority: .userInitiated) {
                    Self.prepareImage(rawData: rawData, maxUploadSizeMb: maxMb, index: idx + 1)
                }.value

                guard !Task.isCancelled, gen == formGeneration else { return }
                if let errorMessage = prepared.error {
                    formActionError = errorMessage
                    continue
                }

                let itemId = UUID()
                let isFirst = !attachments.contains { $0.uploadedFileId != nil }
                let placeholder = OneStopAttachmentItem(
                    id: itemId,
                    fileName: prepared.fileName,
                    mimeType: prepared.mimeType,
                    sizeBytes: prepared.data.count,
                    localData: prepared.data,
                    thumbnailData: prepared.thumbnailData,
                    status: .uploading
                )
                attachments.append(placeholder)
                formActionError = nil

                do {
                    let uploaded = try await service.uploadOneStopAttachment(
                        session: session,
                        fileName: prepared.fileName,
                        mimeType: prepared.mimeType,
                        fileData: prepared.data,
                        isFirstUpload: isFirst
                    )
                    guard gen == formGeneration else { return }
                    updateAttachment(id: itemId) { item in
                        item.status = .uploaded(uploaded)
                        item.localData = nil
                    }
                } catch {
                    guard gen == formGeneration, !Task.isCancelled else { return }
                    let message = PortalErrorMessage.text(for: error)
                    updateAttachment(id: itemId) { item in
                        item.status = .failed(message)
                    }
                }
            }
        }
    }

    func retryAttachment(id: UUID) {
        guard let target = attachments.first(where: { $0.id == id }),
              let data = target.localData,
              let session = formSession,
              let service else {
            return
        }
        let gen = formGeneration
        updateAttachment(id: id) { item in
            item.status = .uploading
        }
        formActionError = nil

        let fileName = target.fileName
        let mimeType = target.mimeType
        let isFirst = !attachments.contains { $0.uploadedFileId != nil }

        Task {
            do {
                let uploaded = try await service.uploadOneStopAttachment(
                    session: session,
                    fileName: fileName,
                    mimeType: mimeType,
                    fileData: data,
                    isFirstUpload: isFirst
                )
                guard gen == formGeneration else { return }
                updateAttachment(id: id) { item in
                    item.status = .uploaded(uploaded)
                    item.localData = nil
                }
            } catch {
                guard gen == formGeneration, !Task.isCancelled else { return }
                let message = PortalErrorMessage.text(for: error)
                updateAttachment(id: id) { item in
                    item.status = .failed(message)
                }
            }
        }
    }

    /// 仅从当前表单解除附件引用，不触发服务端删除（与学校网页一致）。
    func removeAttachment(id: UUID) {
        attachments.removeAll { $0.id == id }
    }

    private func updateAttachment(id: UUID, mutate: (inout OneStopAttachmentItem) -> Void) {
        guard let index = attachments.firstIndex(where: { $0.id == id }) else { return }
        mutate(&attachments[index])
    }

    /// 保存为学校服务端草稿（不强制描述必填，单发不重试）。
    func saveDraft() {
        guard let service, let session = formSession, canSaveDraft else { return }
        let gen = formGeneration
        let currentContact = contact
        let currentTitle = title
        let currentDescription = description
        let attachmentIds = uploadedAttachmentIds

        isSavingDraft = true
        formActionError = nil
        formStatusMessage = nil

        Task {
            do {
                let op = try await service.saveOneStopDraft(
                    session: session,
                    contact: currentContact,
                    title: currentTitle,
                    description: currentDescription,
                    attachmentIds: attachmentIds
                )
                guard gen == formGeneration else { return }

                switch op {
                case .success(let requestId, let sessionKey):
                    let effectiveKey = sessionKey ?? session.sessionKey
                    let updatedRecords = recordStore.upsert(
                        userId: activeUserId,
                        requestId: requestId,
                        title: currentTitle,
                        status: .draft,
                        attachmentCount: attachmentIds.count,
                        sessionKey: effectiveKey
                    )
                    // 静默重载编辑态上下文，刷新最新 submitParams / addrequest_submit_token
                    let reloadedSession: OneStopFormSession?
                    do {
                        reloadedSession = try await service.loadOneStopExistingForm(
                            requestId: requestId,
                            sessionKey: effectiveKey
                        )
                    } catch {
                        reloadedSession = nil
                    }
                    guard gen == formGeneration else { return }
                    let nextSession = reloadedSession ?? Self.sessionWithUpdatedIdentity(
                        session,
                        requestId: requestId,
                        sessionKey: effectiveKey
                    )
                    isSavingDraft = false
                    formSession = nextSession
                    localRecords = updatedRecords
                    formStatusMessage = "已保存为学校服务端草稿（编号 \(requestId)），可随时从「我发起的」恢复"
                    formActionError = nil

                case .rejected(let message):
                    isSavingDraft = false
                    formActionError = message

                case .unconfirmed:
                    isSavingDraft = false
                    formActionError = "无法确认草稿是否保存成功，请到学校门户「我的请求」核实后再试"
                }
            } catch {
                guard gen == formGeneration, !Task.isCancelled else { return }
                isSavingDraft = false
                formActionError = PortalErrorMessage.text(for: error)
            }
        }
    }

    /// 正式提交问题给学校一站式服务大厅（单发不重试）。
    func submitReport() {
        guard let service, let session = formSession, canSubmit else { return }
        let gen = formGeneration
        let currentContact = contact
        let currentTitle = title
        let currentDescription = description
        let attachmentIds = uploadedAttachmentIds

        isSubmitting = true
        formActionError = nil
        formStatusMessage = nil

        Task {
            do {
                let op = try await service.submitOneStopReport(
                    session: session,
                    contact: currentContact,
                    title: currentTitle,
                    description: currentDescription,
                    attachmentIds: attachmentIds
                )
                guard gen == formGeneration else { return }

                switch op {
                case .success(let requestId, let sessionKey):
                    let updatedRecords = recordStore.upsert(
                        userId: activeUserId,
                        requestId: requestId,
                        title: currentTitle,
                        status: .submitted,
                        attachmentCount: attachmentIds.count,
                        sessionKey: sessionKey ?? session.sessionKey
                    )
                    isSubmitting = false
                    submittedRequestId = requestId
                    localRecords = updatedRecords
                    formStatusMessage = "已提交至学校一站式服务大厅（流程编号 \(requestId)）"
                    formActionError = nil
                    loadSummary(isRefresh: true)

                case .rejected(let message):
                    isSubmitting = false
                    formActionError = message

                case .unconfirmed:
                    isSubmitting = false
                    unconfirmedSubmitLock = true
                    formActionError = "无法确认提交结果。为避免重复建单，请先到学校门户「我的请求」核实是否已生成该工单。"
                }
            } catch {
                guard gen == formGeneration, !Task.isCancelled else { return }
                isSubmitting = false
                formActionError = PortalErrorMessage.text(for: error)
            }
        }
    }

    /// 软删除当前编辑中的草稿 / 已撤回单据（进入学校流程回收站）。
    func deleteCurrentDraft() {
        guard let service, let session = formSession, session.isEditMode, !isDeletingDraft else { return }
        let gen = formGeneration

        isDeletingDraft = true
        formActionError = nil
        formStatusMessage = nil

        Task {
            do {
                let op = try await service.deleteOneStopDraft(session: session)
                guard gen == formGeneration else { return }

                switch op {
                case .success:
                    let remaining = recordStore.remove(userId: activeUserId, requestId: session.requestId)
                    isDeletingDraft = false
                    localRecords = remaining
                    loadNewForm(statusBanner: "草稿已移入学校流程回收站（软删除）")

                case .rejected(let message):
                    isDeletingDraft = false
                    formActionError = message

                case .unconfirmed:
                    isDeletingDraft = false
                    formActionError = "无法确认删除结果，请前往学校门户确认该流程状态"
                }
            } catch {
                guard gen == formGeneration, !Task.isCancelled else { return }
                isDeletingDraft = false
                formActionError = PortalErrorMessage.text(for: error)
            }
        }
    }

    // MARK: - 我发起的 & 撤回重填

    func refreshLocalRecords() {
        localRecords = recordStore.load(userId: activeUserId)
    }

    func removeLocalRecordIndex(requestId: String) {
        localRecords = recordStore.remove(userId: activeUserId, requestId: requestId)
    }

    func clearAllLocalRecords() {
        recordStore.clear(userId: activeUserId)
        localRecords = []
    }

    /// 第一步：向学校查询该工单当前是否允许撤回重填。
    func startWithdrawCheck(record: OneStopLocalRecord) {
        guard let service else { return }
        withdrawFlow = .checking(record)

        Task {
            do {
                let (session, settings) = try await service.getOneStopWithdrawSettings(
                    requestId: record.requestId,
                    sessionKey: record.sessionKey
                )
                guard case .checking(let activeRecord) = withdrawFlow,
                      activeRecord.requestId == record.requestId else {
                    return
                }
                if settings.allowed {
                    withdrawFlow = .ready(
                        record: record,
                        session: session,
                        settings: settings,
                        isSubmitting: false,
                        error: nil
                    )
                } else {
                    withdrawFlow = .notAllowed(
                        record: record,
                        reason: settings.reasonIfNotAllowed ?? "当前节点不支持撤回重填"
                    )
                }
            } catch {
                guard case .checking(let activeRecord) = withdrawFlow,
                      activeRecord.requestId == record.requestId,
                      !Task.isCancelled else {
                    return
                }
                withdrawFlow = .notAllowed(
                    record: record,
                    reason: PortalErrorMessage.text(for: error)
                )
            }
        }
    }

    /// 第二步：执行撤回重填（单发不重试），成功后自动重新加载表单进入可编辑态。
    func confirmWithdraw(remark: String) {
        guard let service else { return }
        guard case .ready(let record, let session, let settings, let submitting, _) = withdrawFlow,
              !submitting else {
            return
        }
        if settings.remarkRequired && remark.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            withdrawFlow = .ready(
                record: record,
                session: session,
                settings: settings,
                isSubmitting: false,
                error: "学校要求填写撤回意见"
            )
            return
        }

        withdrawFlow = .ready(
            record: record,
            session: session,
            settings: settings,
            isSubmitting: true,
            error: nil
        )

        Task {
            do {
                try await service.withdrawOneStopRequest(
                    session: session,
                    plainRemark: remark,
                    remarkRequired: settings.remarkRequired
                )
                let updatedRecords = recordStore.upsert(
                    userId: activeUserId,
                    requestId: record.requestId,
                    title: record.titlePreview,
                    status: .withdrawn,
                    attachmentCount: record.attachmentCount,
                    sessionKey: record.sessionKey
                )
                withdrawFlow = nil
                localRecords = updatedRecords
                loadExistingRecord(
                    requestId: record.requestId,
                    sessionKey: record.sessionKey,
                    statusBanner: "已撤回至「\(settings.recallNodeName)」节点（工单未删除，可修改重提或另行删除）"
                )
            } catch {
                guard !Task.isCancelled else { return }
                withdrawFlow = .ready(
                    record: record,
                    session: session,
                    settings: settings,
                    isSubmitting: false,
                    error: PortalErrorMessage.text(for: error)
                )
            }
        }
    }

    func dismissWithdrawFlow() {
        withdrawFlow = nil
    }

    // MARK: - Helpers

    private static func sessionWithUpdatedIdentity(
        _ session: OneStopFormSession,
        requestId: String,
        sessionKey: String?
    ) -> OneStopFormSession {
        OneStopFormSession(
            workflowName: session.workflowName,
            requestId: requestId,
            internalWorkflowId: session.internalWorkflowId,
            nodeId: session.nodeId,
            formId: session.formId,
            docCategory: session.docCategory,
            maxUploadSizeMb: session.maxUploadSizeMb,
            userId: session.userId,
            userType: session.userType,
            initialContact: session.initialContact,
            initialTitle: session.initialTitle,
            initialDescription: session.initialDescription,
            initialAttachments: session.initialAttachments,
            rawFormJson: session.rawFormJson,
            linkageChangesJson: session.linkageChangesJson,
            sessionKey: sessionKey
        )
    }

    private nonisolated struct PreparedImage: Sendable {
        let fileName: String
        let mimeType: String
        let data: Data
        let thumbnailData: Data?
        let error: String?
    }

    /// 校验图片魔数（PNG / JPEG / GIF / BMP）；遇到 iPhone HEIC/HEIF/WebP 自动转为 JPEG，再做大小上限校验与缩略图生成。
    private nonisolated static func prepareImage(
        rawData: Data,
        maxUploadSizeMb: Int,
        index: Int
    ) -> PreparedImage {
        guard !rawData.isEmpty else {
            return PreparedImage(fileName: "", mimeType: "", data: Data(), thumbnailData: nil, error: "所选图片为空文件")
        }

        let mime: String
        let finalData: Data
        let ext: String

        if let sniffed = sniffImageMime(rawData) {
            mime = sniffed.mime
            ext = sniffed.ext
            finalData = rawData
        } else if let uiImage = UIImage(data: rawData),
                  let jpegData = uiImage.jpegData(compressionQuality: 0.88),
                  !jpegData.isEmpty {
            mime = "image/jpeg"
            ext = "jpg"
            finalData = jpegData
        } else {
            return PreparedImage(
                fileName: "",
                mimeType: "",
                data: Data(),
                thumbnailData: nil,
                error: "仅支持 PNG / JPG / GIF / BMP 图片附件"
            )
        }

        let effectiveMaxMb = max(maxUploadSizeMb, 1)
        let maxBytes = effectiveMaxMb * 1024 * 1024
        if finalData.count > maxBytes {
            return PreparedImage(
                fileName: "",
                mimeType: "",
                data: Data(),
                thumbnailData: nil,
                error: "所选图片超过单文件 \(effectiveMaxMb)MB 上限"
            )
        }

        let timestamp = Int64(Date().timeIntervalSince1970 * 1000)
        let fileName = "photo_\(timestamp)_\(index).\(ext)"
        let thumbData = makeThumbnailJPEG(from: finalData, maxPixelSize: 132)

        return PreparedImage(
            fileName: fileName,
            mimeType: mime,
            data: finalData,
            thumbnailData: thumbData,
            error: nil
        )
    }

    private nonisolated static func sniffImageMime(_ data: Data) -> (mime: String, ext: String)? {
        guard data.count >= 4 else { return nil }
        let b0 = data[data.startIndex]
        let b1 = data[data.startIndex + 1]
        let b2 = data[data.startIndex + 2]
        let b3 = data[data.startIndex + 3]

        // PNG: 89 50 4E 47
        if b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47 {
            return ("image/png", "png")
        }
        // JPEG: FF D8 FF
        if b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF {
            return ("image/jpeg", "jpg")
        }
        // GIF: 47 49 46 38
        if b0 == 0x47 && b1 == 0x49 && b2 == 0x46 && b3 == 0x38 {
            return ("image/gif", "gif")
        }
        // BMP: 42 4D
        if b0 == 0x42 && b1 == 0x4D {
            return ("image/bmp", "bmp")
        }
        return nil
    }

    private nonisolated static func makeThumbnailJPEG(from data: Data, maxPixelSize: Int) -> Data? {
        let sourceOptions: [CFString: Any] = [kCGImageSourceShouldCache: false]
        guard let source = CGImageSourceCreateWithData(data as CFData, sourceOptions as CFDictionary) else {
            return nil
        }
        let thumbOptions: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixelSize,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceShouldCacheImmediately: true,
        ]
        guard let cgImage = CGImageSourceCreateThumbnailAtIndex(source, 0, thumbOptions as CFDictionary) else {
            return nil
        }
        return UIImage(cgImage: cgImage).jpegData(compressionQuality: 0.75)
    }
}
