import Foundation

/// 本机按学号隔离的「一站式服务」最小工单索引存储。
/// 仅记录 requestId、40 字以内标题预览、状态、附件数、时间戳与可选 sessionKey；
/// 严禁落盘问题描述正文、联系方式、附件下载链接或服务端令牌。
nonisolated struct OneStopRecordStore: Sendable {
    private static let suiteName = "one_stop_records"
    private static let maxRecords = 50
    private static let maxTitlePreviewLength = 40

    private let suiteOverride: String?

    init(defaults: UserDefaults? = nil) {
        if defaults == nil {
            self.suiteOverride = Self.suiteName
        } else {
            self.suiteOverride = nil
        }
    }

    /// 供测试或自定义隔离域使用的 suite 初始化。
    init(suiteName: String) {
        self.suiteOverride = suiteName
    }

    private func resolvedDefaults() -> UserDefaults {
        if let suiteOverride, let suite = UserDefaults(suiteName: suiteOverride) {
            return suite
        }
        return .standard
    }

    private func storageKey(for userId: String) -> String {
        "records_\(userId)"
    }

    func load(userId: String) -> [OneStopLocalRecord] {
        let uid = userId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !uid.isEmpty else { return [] }
        let defaults = resolvedDefaults()
        guard let data = defaults.data(forKey: storageKey(for: uid)) else { return [] }
        guard let decoded = try? JSONDecoder().decode([OneStopLocalRecord].self, from: data) else {
            return []
        }
        return decoded
            .filter { !$0.requestId.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
            .sorted { $0.updatedAtMillis > $1.updatedAtMillis }
    }

    @discardableResult
    func upsert(
        userId: String,
        requestId: String,
        title: String,
        status: OneStopLocalRecordStatus,
        attachmentCount: Int,
        sessionKey: String? = nil,
        nowMillis: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) -> [OneStopLocalRecord] {
        let uid = userId.trimmingCharacters(in: .whitespacesAndNewlines)
        let reqId = requestId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !uid.isEmpty, !reqId.isEmpty else { return load(userId: userId) }

        let trimmedTitle = title.trimmingCharacters(in: .whitespacesAndNewlines)
        let preview = trimmedTitle.isEmpty
            ? "未命名草稿"
            : String(trimmedTitle.prefix(Self.maxTitlePreviewLength))
        let cleanSessionKey = sessionKey?.trimmingCharacters(in: .whitespacesAndNewlines)
        let effectiveSessionKey = (cleanSessionKey?.isEmpty == false) ? cleanSessionKey : nil

        let updated = OneStopLocalRecord(
            requestId: reqId,
            titlePreview: preview,
            status: status,
            attachmentCount: max(0, attachmentCount),
            updatedAtMillis: nowMillis,
            sessionKey: effectiveSessionKey
        )

        var list = load(userId: uid).filter { $0.requestId != reqId }
        list.append(updated)
        list.sort { $0.updatedAtMillis > $1.updatedAtMillis }
        if list.count > Self.maxRecords {
            list = Array(list.prefix(Self.maxRecords))
        }
        persist(list, userId: uid)
        return list
    }

    @discardableResult
    func remove(userId: String, requestId: String) -> [OneStopLocalRecord] {
        let uid = userId.trimmingCharacters(in: .whitespacesAndNewlines)
        let reqId = requestId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !uid.isEmpty else { return [] }
        let remaining = load(userId: uid).filter { $0.requestId != reqId }
        persist(remaining, userId: uid)
        return remaining
    }

    func clear(userId: String) {
        let uid = userId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !uid.isEmpty else { return }
        resolvedDefaults().removeObject(forKey: storageKey(for: uid))
    }

    private func persist(_ records: [OneStopLocalRecord], userId: String) {
        guard let data = try? JSONEncoder().encode(records) else { return }
        resolvedDefaults().set(data, forKey: storageKey(for: userId))
    }
}
