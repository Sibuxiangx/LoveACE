import Foundation

/// 一站式服务大厅工单状态。
/// 注意：检索接口 `12964` 与列表字段 `gdzt` 使用 `0/1/2`；
/// 与 `getCountData` 统计卡片的展示 `id`（`1/2/3`）不同，不能混用。
nonisolated enum OneStopQuestionStatus: String, CaseIterable, Identifiable, Sendable, Equatable {
    case pending = "0"
    case processing = "1"
    case resolved = "2"

    var id: String { rawValue }
    var code: String { rawValue }

    var label: String {
        switch self {
        case .pending: return "待处理"
        case .processing: return "处理中"
        case .resolved: return "已解决"
        }
    }

    static func fromCode(_ raw: String?) -> OneStopQuestionStatus? {
        guard let trimmed = raw?.trimmingCharacters(in: .whitespacesAndNewlines), !trimmed.isEmpty else {
            return nil
        }
        return allCases.first { $0.code == trimmed }
    }

    static func fromLabel(_ raw: String?) -> OneStopQuestionStatus? {
        guard let trimmed = raw?.trimmingCharacters(in: .whitespacesAndNewlines), !trimmed.isEmpty else {
            return nil
        }
        return allCases.first { $0.label == trimmed }
    }
}

/// 问题汇总时间筛选（仅内置已通过学校门户实测确认的编码）。
nonisolated enum OneStopTimeFilter: String, CaseIterable, Identifiable, Sendable, Equatable {
    case all = "0,,"
    case thisWeek = "2"

    var id: String { rawValue }
    var code: String { rawValue }

    var label: String {
        switch self {
        case .all: return "全部时间"
        case .thisWeek: return "本周"
        }
    }
}

nonisolated struct OneStopSummaryFilter: Sendable, Equatable {
    var title: String = ""
    var status: OneStopQuestionStatus? = nil
    var time: OneStopTimeFilter = .all
}

nonisolated struct OneStopStatusCounts: Sendable, Equatable {
    let pending: Int
    let processing: Int
    let resolved: Int

    var total: Int { pending + processing + resolved }
}

nonisolated struct OneStopSummaryRow: Identifiable, Sendable, Equatable {
    let id: String
    let title: String
    let ticketNumber: String
    let submittedDate: String
    let status: OneStopQuestionStatus?
    let statusText: String
    let department: String
    let handler: String
    let handledDate: String
    let resolvedFlag: String
    let handlingSummary: String
}

nonisolated struct OneStopSummaryPage: Sendable, Equatable {
    let rows: [OneStopSummaryRow]
    let total: Int
    let dataKey: String
    let counts: OneStopStatusCounts?
}

/// 问题详情只读视图模型。
/// 严格仅保留公开业务字段，不采集/不保留 `mainFields` 中的提交人姓名、学工号、联系方式、所在学院。
nonisolated struct OneStopQuestionDetail: Sendable, Equatable {
    let billId: String
    let ticketNumber: String
    let title: String
    let occurredDate: String
    let description: String
    let attachmentCount: Int
    let handler: String
    let department: String
    let status: OneStopQuestionStatus?
    let statusText: String
    let resolvedText: String
    let handlingSummary: String
    let replyAttachmentCount: Int
    let hasEditRight: Bool
    let hasDeleteRight: Bool
}

/// 上传到学校文档服务后的附件元数据。
/// 不持久化 `username`、`filelink`、`loadlink` 等含个人或下载令牌的字段。
nonisolated struct OneStopUploadedFile: Sendable, Equatable {
    let fileId: String
    let imageFileId: String?
    let fileName: String
    let fileSizeText: String
}

/// 一次打开「问题上报」或恢复草稿/已撤回工单后的会话上下文。
nonisolated struct OneStopFormSession: Sendable, Equatable {
    let workflowName: String
    let requestId: String
    let internalWorkflowId: String
    let nodeId: String
    let formId: String
    let docCategory: String
    let maxUploadSizeMb: Int
    let userId: String
    let userType: String
    let initialContact: String
    let initialTitle: String
    let initialDescription: String
    let initialAttachments: [OneStopUploadedFile]
    let rawFormJson: String
    let linkageChangesJson: String?
    let sessionKey: String?

    var isEditMode: Bool {
        (Int64(requestId) ?? 0) > 0
    }
}

nonisolated enum OneStopOperationMode: Sendable, Equatable {
    case submit
    case save
    case delete
}

nonisolated enum OneStopOperationResult: Sendable, Equatable {
    case success(requestId: String, sessionKey: String?)
    case rejected(message: String)
    case unconfirmed
}

nonisolated struct OneStopWithdrawSettings: Sendable, Equatable {
    let allowed: Bool
    let remarkRequired: Bool
    let recallNodeName: String
    let recallNodeId: String
    let allowWithdrawalNodeIds: [String]
    let reasonIfNotAllowed: String?
}

nonisolated enum OneStopLocalRecordStatus: String, Codable, Sendable, Equatable {
    case draft = "DRAFT"
    case submitted = "SUBMITTED"
    case withdrawn = "WITHDRAWN"

    var label: String {
        switch self {
        case .draft: return "草稿"
        case .submitted: return "已提交"
        case .withdrawn: return "已撤回 · 提交人节点"
        }
    }
}

/// 本机按学号隔离的最小工单索引，仅存 requestId 与展示摘要，不落盘正文、手机号与附件下载链接。
nonisolated struct OneStopLocalRecord: Codable, Identifiable, Sendable, Equatable {
    let requestId: String
    let titlePreview: String
    let status: OneStopLocalRecordStatus
    let attachmentCount: Int
    let updatedAtMillis: Int64
    let sessionKey: String?

    var id: String { requestId }
}
