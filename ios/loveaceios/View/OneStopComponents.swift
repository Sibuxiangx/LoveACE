import CoreFoundation
import Foundation
import ImageIO
import SwiftUI
import UIKit

// MARK: - 强边界与防误提警示卡

/// 明确告知用户本功能直连学校官方一站式服务大厅而非彩带开发者；彩带非学校官方项目。
struct OfficialSchoolNoticeCard: View {
    let compact: Bool
    let hasQqGroup: Bool
    let onOpenQqGroup: () -> Void

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "exclamationmark.triangle.fill")
                .font(compact ? .title3 : .title2)
                .foregroundStyle(.orange)
                .padding(.top, 2)
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 6) {
                Text("提交给学校官方，而非彩带开发者")
                    .font(compact ? .subheadline.weight(.semibold) : .headline)
                    .foregroundStyle(.primary)

                Text(
                    compact
                        ? "本功能直连安财一站式服务大厅，彩带小工具不是学校官方项目，请勿在此反馈 App 软件问题。"
                        : "本页面直连安徽财经大学一站式服务大厅，提交的问题与图片将直接发送至学校相关部门和值班老师，不会发给彩带小工具开发者。\n\n彩带小工具不是学校官方项目，请绝对不要在此反馈彩带 App 闪退、登录失败、课表显示异常等软件问题，也请勿提交测试内容。"
                )
                .font(.footnote)
                .foregroundStyle(.secondary)
                .fixedSize(horizontal: false, vertical: true)

                if hasQqGroup {
                    Button(action: onOpenQqGroup) {
                        Label("反馈彩带软件问题？加入用户交流群", systemImage: "person.3.fill")
                            .font(.caption.weight(.semibold))
                    }
                    .buttonStyle(.bordered)
                    .tint(.orange)
                    .controlSize(.small)
                    .padding(.top, 2)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(compact ? 12 : 16)
        .background(.orange.opacity(0.12), in: .rect(cornerRadius: 16))
        .overlay(
            RoundedRectangle(cornerRadius: 16)
                .strokeBorder(.orange.opacity(0.35), lineWidth: 1)
        )
    }
}

// MARK: - 问题汇总统计卡片

struct OneStopStatsHeroCard: View {
    let counts: OneStopStatusCounts
    let filteredTotal: Int

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .center, spacing: 12) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("全校问题汇总")
                        .font(.headline)
                    Text("学校一站式服务大厅公开工单状态统计")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Image(systemName: "megaphone.fill")
                    .font(.title3)
                    .foregroundStyle(.blue)
                    .padding(10)
                    .background(.blue.opacity(0.14), in: .circle)
                    .accessibilityHidden(true)
            }

            Divider()

            HStack(spacing: 8) {
                metricCell(label: "待处理", value: counts.pending, tint: .orange)
                metricCell(label: "处理中", value: counts.processing, tint: .blue)
                metricCell(label: "已解决", value: counts.resolved, tint: .green)
                metricCell(label: "当前筛选", value: filteredTotal, tint: .primary)
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard(tint: .blue.opacity(0.10), cornerRadius: 18)
    }

    private func metricCell(label: String, value: Int, tint: Color) -> some View {
        VStack(spacing: 3) {
            Text("\(value)")
                .font(AppFont.metric(22))
                .foregroundStyle(tint)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
            Text(label)
                .font(.caption2)
                .foregroundStyle(.secondary)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(label) \(value)")
    }
}

// MARK: - 状态徽章

struct OneStopStatusBadge: View {
    let status: OneStopQuestionStatus?
    let fallbackText: String

    private var tint: Color {
        switch status {
        case .pending: return .orange
        case .processing: return .blue
        case .resolved: return .green
        case nil: return .secondary
        }
    }

    private var displayText: String {
        let trimmed = fallbackText.trimmingCharacters(in: .whitespacesAndNewlines)
        if !trimmed.isEmpty { return trimmed }
        return status?.label ?? "未知"
    }

    var body: some View {
        GlassBadge(text: displayText, tint: tint)
    }
}

// MARK: - 问题详情内容 & 面板

/// 详情内容主体（窄屏由 `OneStopDetailPanel` 包装 `NavigationStack`；宽屏可直接内嵌右侧栏）。
struct OneStopDetailContentView: View {
    let row: OneStopSummaryRow
    let detail: OneStopQuestionDetail?
    let isLoading: Bool
    let error: String?
    let onRetry: () -> Void

    private var effectiveStatus: OneStopQuestionStatus? {
        detail?.status ?? row.status
    }

    private var effectiveTitle: String {
        if let title = detail?.title.trimmingCharacters(in: .whitespacesAndNewlines), !title.isEmpty {
            return title
        }
        return row.title
    }

    private var effectiveTicketNumber: String {
        if let ticket = detail?.ticketNumber.trimmingCharacters(in: .whitespacesAndNewlines), !ticket.isEmpty {
            return ticket
        }
        return row.ticketNumber
    }

    private var statusIcon: String {
        switch effectiveStatus {
        case .resolved: return "checkmark.circle.fill"
        case .processing: return "hourglass"
        case .pending: return "clock.fill"
        case nil: return "doc.text.fill"
        }
    }

    private var statusTint: Color {
        switch effectiveStatus {
        case .pending: return .orange
        case .processing: return .blue
        case .resolved: return .green
        case nil: return .secondary
        }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                headerCard

                if isLoading {
                    LoadingView(message: "加载工单详情...")
                        .frame(minHeight: 180)
                } else if let error {
                    ErrorView(message: error, retryAction: onRetry)
                        .frame(minHeight: 200)
                } else if let detail {
                    descriptionSection(detail)
                    handlingSection(detail)
                    privacyFootnote
                }
            }
            .padding()
        }
    }

    private var headerCard: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: statusIcon)
                .font(.title2)
                .foregroundStyle(statusTint)
                .frame(width: 40, height: 40)
                .background(statusTint.opacity(0.14), in: .rect(cornerRadius: 12))
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 8) {
                Text(effectiveTitle)
                    .font(.headline)
                    .foregroundStyle(.primary)
                    .fixedSize(horizontal: false, vertical: true)

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        OneStopStatusBadge(
                            status: effectiveStatus,
                            fallbackText: detail?.statusText ?? row.statusText
                        )
                        if !effectiveTicketNumber.isEmpty {
                            GlassBadge(text: "工单 \(effectiveTicketNumber)", tint: .secondary)
                        }
                        if !row.submittedDate.isEmpty {
                            GlassBadge(text: row.submittedDate, tint: .secondary)
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(14)
        .glassCard(cornerRadius: 16)
    }

    @ViewBuilder
    private func descriptionSection(_ detail: OneStopQuestionDetail) -> some View {
        let trimmed = detail.description.trimmingCharacters(in: .whitespacesAndNewlines)
        if !trimmed.isEmpty {
            let metaParts = [
                detail.occurredDate.isEmpty ? nil : "发生日期：\(detail.occurredDate)",
                detail.attachmentCount > 0 ? "附带 \(detail.attachmentCount) 个问题附件（可在学校门户查看原件）" : nil,
            ].compactMap { $0 }

            sectionCard(
                title: "问题描述",
                icon: "text.alignleft",
                bodyText: trimmed,
                footnote: metaParts.isEmpty ? nil : metaParts.joined(separator: " · "),
                tint: nil
            )
        }
    }

    private func handlingSection(_ detail: OneStopQuestionDetail) -> some View {
        let handlingText = detail.handlingSummary.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            ? row.handlingSummary.trimmingCharacters(in: .whitespacesAndNewlines)
            : detail.handlingSummary.trimmingCharacters(in: .whitespacesAndNewlines)
        let dept = detail.department.isEmpty ? row.department : detail.department
        let handler = detail.handler.isEmpty ? row.handler : detail.handler

        var metaLines: [String] = []
        if !dept.isEmpty { metaLines.append("处理部门：\(dept)") }
        if !handler.isEmpty { metaLines.append("处理人：\(handler)") }
        if !row.handledDate.isEmpty { metaLines.append("处理时间：\(row.handledDate)") }
        if !detail.resolvedText.isEmpty { metaLines.append("结果：\(detail.resolvedText)") }
        if detail.replyAttachmentCount > 0 {
            metaLines.append("回复附带 \(detail.replyAttachmentCount) 个附件（可在学校门户查看）")
        }

        return sectionCard(
            title: "处理进展与回复",
            icon: "checkmark.bubble",
            bodyText: handlingText.isEmpty ? "学校相关部门尚未填写回复内容" : handlingText,
            footnote: metaLines.isEmpty ? nil : metaLines.joined(separator: "\n"),
            tint: detail.status == .resolved ? .green.opacity(0.08) : nil
        )
    }

    private func sectionCard(
        title: String,
        icon: String,
        bodyText: String,
        footnote: String?,
        tint: Color?
    ) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Label(title, systemImage: icon)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(.secondary)

            Text(bodyText)
                .font(.body)
                .foregroundStyle(.primary)
                .textSelection(.enabled)
                .fixedSize(horizontal: false, vertical: true)

            if let footnote, !footnote.isEmpty {
                Divider()
                    .padding(.vertical, 2)
                Text(footnote)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard(tint: tint, cornerRadius: 16)
    }

    private var privacyFootnote: some View {
        HStack(alignment: .top, spacing: 8) {
            Image(systemName: "info.circle")
                .font(.footnote)
                .foregroundStyle(.secondary)
                .padding(.top, 1)
                .accessibilityHidden(true)
            Text("为保护隐私，本页仅展示公开工单内容，不显示提交人个人资料；当前为只读视图。")
                .font(.caption)
                .foregroundStyle(.secondary)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(.fill.quaternary, in: .rect(cornerRadius: 12))
    }
}

/// 窄屏/Inspector 详情面板（自带 `NavigationStack` + `@DetailDismiss` 关闭按钮）。
struct OneStopDetailPanel: View {
    let row: OneStopSummaryRow
    let detail: OneStopQuestionDetail?
    let isLoading: Bool
    let error: String?
    let onRetry: () -> Void

    @DetailDismiss private var dismiss

    var body: some View {
        NavigationStack {
            OneStopDetailContentView(
                row: row,
                detail: detail,
                isLoading: isLoading,
                error: error,
                onRetry: onRetry
            )
            .navigationTitle("工单详情")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") { dismiss() }
                }
            }
        }
    }
}

// MARK: - 附件行

struct OneStopAttachmentRow: View {
    let item: OneStopAttachmentItem
    let onRetry: () -> Void
    let onRequestRemove: () -> Void

    @State private var thumbnailImage: UIImage?

    private var previewData: Data? {
        item.thumbnailData ?? item.localData
    }

    var body: some View {
        HStack(spacing: 10) {
            thumbnailView
                .frame(width: 44, height: 44)
                .clipShape(.rect(cornerRadius: 10))

            VStack(alignment: .leading, spacing: 3) {
                Text(item.fileName)
                    .font(.subheadline.weight(.medium))
                    .lineLimit(1)
                    .truncationMode(.middle)

                statusSubtitle
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            if case .failed = item.status, item.localData != nil {
                Button(action: onRetry) {
                    Image(systemName: "arrow.clockwise")
                        .font(.body)
                }
                .buttonStyle(.borderless)
                .tint(.blue)
                .accessibilityLabel("重试上传")
            }

            if case .uploading = item.status {
                EmptyView()
            } else {
                Button(role: .destructive, action: onRequestRemove) {
                    Image(systemName: "trash")
                        .font(.body)
                }
                .buttonStyle(.borderless)
                .tint(.secondary)
                .accessibilityLabel("移除附件")
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .glassCard(cornerRadius: 14)
        .task(id: item.id) {
            guard let data = previewData else {
                thumbnailImage = nil
                return
            }
            thumbnailImage = await Task.detached(priority: .utility) {
                Self.decodeDownsampled(data: data, maxPixelSize: 132)
            }.value
        }
    }

    @ViewBuilder
    private var thumbnailView: some View {
        if let thumbnailImage {
            Image(uiImage: thumbnailImage)
                .resizable()
                .scaledToFill()
        } else {
            ZStack {
                Color.secondary.opacity(0.14)
                Image(systemName: "photo")
                    .font(.body)
                    .foregroundStyle(.secondary)
            }
        }
    }

    @ViewBuilder
    private var statusSubtitle: some View {
        switch item.status {
        case .uploading:
            HStack(spacing: 6) {
                ProgressView()
                    .controlSize(.mini)
                Text("正在上传至学校文档服务…")
                    .font(.caption)
                    .foregroundStyle(.blue)
            }
        case .uploaded(let file):
            let sizeText = file.fileSizeText.isEmpty ? Self.formatBytes(item.sizeBytes) : file.fileSizeText
            Text(sizeText.isEmpty ? "已上传至学校文档服务" : "已上传 · \(sizeText)")
                .font(.caption)
                .foregroundStyle(.secondary)
        case .failed(let message):
            Label(message, systemImage: "exclamationmark.circle.fill")
                .font(.caption)
                .foregroundStyle(.red)
                .lineLimit(2)
        }
    }

    private nonisolated static func decodeDownsampled(data: Data, maxPixelSize: Int) -> UIImage? {
        let sourceOptions: [CFString: Any] = [kCGImageSourceShouldCache: false]
        guard let source = CGImageSourceCreateWithData(data as CFData, sourceOptions as CFDictionary) else {
            return UIImage(data: data)
        }
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixelSize,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceShouldCacheImmediately: true,
        ]
        guard let cgImage = CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary) else {
            return UIImage(data: data)
        }
        return UIImage(cgImage: cgImage)
    }

    private static func formatBytes(_ bytes: Int) -> String {
        guard bytes > 0 else { return "" }
        if bytes < 1024 { return "\(bytes)B" }
        if bytes < 1024 * 1024 { return "\(bytes / 1024)KB" }
        return String(format: "%.1fMB", Double(bytes) / (1024.0 * 1024.0))
    }
}

// MARK: - 撤回重填两步 Sheet

struct OneStopWithdrawSheet: View {
    let flow: OneStopWithdrawFlowState
    let onConfirm: (String) -> Void
    let onDismiss: () -> Void

    @State private var remark = ""
    @State private var confirmStep = false

    private var isSubmitting: Bool {
        if case .ready(_, _, _, let submitting, _) = flow { return submitting }
        return false
    }

    var body: some View {
        NavigationStack {
            content
                .padding()
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                .navigationTitle(navigationTitle)
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button(cancelButtonTitle) {
                            if confirmStep {
                                confirmStep = false
                            } else {
                                onDismiss()
                            }
                        }
                        .disabled(isSubmitting)
                    }
                }
        }
        .presentationDetents([.medium, .large])
        .interactiveDismissDisabled(isSubmitting)
        .onChange(of: flow.record.requestId) {
            remark = ""
            confirmStep = false
        }
    }

    private var navigationTitle: String {
        switch flow {
        case .checking: return "正在查询撤回状态"
        case .notAllowed: return "当前不可撤回重填"
        case .ready: return confirmStep ? "确认撤回" : "撤回重填"
        }
    }

    private var cancelButtonTitle: String {
        if case .ready = flow, confirmStep {
            return "返回修改意见"
        }
        return "取消"
    }

    @ViewBuilder
    private var content: some View {
        switch flow {
        case .checking(let record):
            VStack(spacing: 16) {
                Spacer(minLength: 24)
                ProgressView()
                    .controlSize(.large)
                Text("正在向学校确认工单 \(record.requestId) 当前是否允许撤回重填…")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                Spacer()
            }

        case .notAllowed(_, let reason):
            VStack(spacing: 16) {
                ContentUnavailableView {
                    Label("当前不可撤回重填", systemImage: "info.circle")
                } description: {
                    Text(reason)
                } actions: {
                    Button("我知道了", action: onDismiss)
                        .buttonStyle(.borderedProminent)
                }
            }

        case .ready(let record, _, let settings, let submitting, let error):
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    if confirmStep {
                        HStack(alignment: .top, spacing: 10) {
                            Image(systemName: "arrow.uturn.backward.circle.fill")
                                .font(.title2)
                                .foregroundStyle(.orange)
                                .accessibilityHidden(true)
                            VStack(alignment: .leading, spacing: 6) {
                                Text("确定撤回到「\(settings.recallNodeName)」节点吗？")
                                    .font(.headline)
                                Text("撤回后工单将回到可编辑态（工单不会取消或删除，也无法保证值班老师未收到过通知）。如需移除，撤回后需另行删除流程。")
                                    .font(.subheadline)
                                    .foregroundStyle(.secondary)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                        }
                        .padding(14)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(.orange.opacity(0.12), in: .rect(cornerRadius: 14))

                        if !remark.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("撤回意见")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                                Text(remark.trimmingCharacters(in: .whitespacesAndNewlines))
                                    .font(.subheadline)
                            }
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .glassCard(cornerRadius: 12)
                        }
                    } else {
                        Text("「撤回重填」会将流程（编号 \(record.requestId)）从当前处理节点拉回「\(settings.recallNodeName)」节点供修改后重新提交，并非取消或删除工单。")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .fixedSize(horizontal: false, vertical: true)

                        VStack(alignment: .leading, spacing: 6) {
                            Text(settings.remarkRequired ? "撤回意见（必填）" : "撤回意见（可选）")
                                .font(.subheadline.weight(.medium))

                            ZStack(alignment: .topLeading) {
                                if remark.isEmpty {
                                    Text("例如：信息填写有误，需补充修改")
                                        .font(.body)
                                        .foregroundStyle(.tertiary)
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 10)
                                        .allowsHitTesting(false)
                                }
                                TextEditor(text: $remark)
                                    .scrollContentBackground(.hidden)
                                    .frame(minHeight: 90)
                                    .padding(6)
                                    .disabled(submitting)
                            }
                            .background(.fill.quaternary, in: .rect(cornerRadius: 12))
                            .overlay(
                                RoundedRectangle(cornerRadius: 12)
                                    .strokeBorder(.separator, lineWidth: 0.5)
                            )
                        }
                    }

                    if let error, !error.isEmpty {
                        Label(error, systemImage: "exclamationmark.circle.fill")
                            .font(.footnote)
                            .foregroundStyle(.red)
                    }

                    actionButtons(settings: settings, submitting: submitting)
                        .padding(.top, 4)
                }
            }
        }
    }

    @ViewBuilder
    private func actionButtons(settings: OneStopWithdrawSettings, submitting: Bool) -> some View {
        if confirmStep {
            Button {
                onConfirm(remark)
            } label: {
                HStack(spacing: 8) {
                    if submitting {
                        ProgressView()
                            .tint(.white)
                    }
                    Text(submitting ? "正在撤回…" : "确认撤回")
                        .fontWeight(.semibold)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 6)
            }
            .buttonStyle(.borderedProminent)
            .tint(.orange)
            .disabled(submitting)
        } else {
            let remarkMissing = settings.remarkRequired &&
                remark.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            Button {
                confirmStep = true
            } label: {
                Text("下一步")
                    .fontWeight(.semibold)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 6)
            }
            .buttonStyle(.borderedProminent)
            .disabled(submitting || remarkMissing)
        }
    }
}
