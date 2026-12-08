import Foundation
import PhotosUI
import SwiftUI

struct OneStopView: View {
    @Environment(AuthViewModel.self) private var authVM
    @Environment(\.wideLayout) private var wideLayout

    @State private var vm = OneStopViewModel()
    @State private var selectedPhotoItems: [PhotosPickerItem] = []
    @State private var showSubmitConfirm = false
    @State private var showDeleteDraftConfirm = false
    @State private var pendingRemoveAttachmentId: UUID?
    @State private var showClearRecordsConfirm = false
    @State private var showQqPopup = false
    @FocusState private var searchFieldFocused: Bool

    var body: some View {
        NavigationStack {
            Group {
                if vm.needsLogin {
                    ContentUnavailableView {
                        Label("请先登录校园账号", systemImage: "person.crop.circle.badge.exclamationmark")
                    } description: {
                        Text("登录后即可直连学校一站式服务大厅查看汇总或提交校园问题")
                    }
                } else {
                    VStack(spacing: 0) {
                        tabPicker
                            .padding(.horizontal)
                            .padding(.vertical, 8)

                        tabContent
                    }
                }
            }
            .navigationTitle("一站式服务")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(action: handleToolbarRefresh) {
                        Image(systemName: "arrow.clockwise")
                    }
                    .disabled(vm.needsLogin || vm.summaryLoading || vm.formLoading)
                    .accessibilityLabel("刷新")
                }
            }
            .task(id: "\(authVM.userId)-\(authVM.sessionGeneration)") {
                vm.bind(service: authVM.portalService, userId: authVM.userId)
            }
            .alert("确认提交给学校一站式服务大厅？", isPresented: $showSubmitConfirm) {
                Button("确认提交给学校") {
                    vm.submitReport()
                }
                Button("返回检查", role: .cancel) {}
            } message: {
                let trimmedTitle = vm.title.trimmingCharacters(in: .whitespacesAndNewlines)
                let trimmedContact = vm.contact.trimmingCharacters(in: .whitespacesAndNewlines)
                Text(
                    "此工单将作为真实校内问题派发给学校值班老师处理，不会发送给「彩带小工具」开发者。请确认这不是彩带 App 软件反馈，也不是测试内容。\n\n标题：\(trimmedTitle)\n联系方式：\(trimmedContact)\n图片附件：\(vm.uploadedAttachmentIds.count) 张"
                )
            }
            .alert("删除学校服务端草稿？", isPresented: $showDeleteDraftConfirm) {
                Button("确认软删除", role: .destructive) {
                    vm.deleteCurrentDraft()
                }
                Button("取消", role: .cancel) {}
            } message: {
                Text("确认后将调用学校流程删除接口。请注意：这是软删除，草稿会进入学校门户的「流程回收站」并保留内容，不会永久彻底清除。")
            }
            .alert(
                "移除附件引用？",
                isPresented: Binding(
                    get: { pendingRemoveAttachmentId != nil },
                    set: { if !$0 { pendingRemoveAttachmentId = nil } }
                )
            ) {
                Button("移除", role: .destructive) {
                    if let id = pendingRemoveAttachmentId {
                        vm.removeAttachment(id: id)
                    }
                    pendingRemoveAttachmentId = nil
                }
                Button("取消", role: .cancel) {
                    pendingRemoveAttachmentId = nil
                }
            } message: {
                Text("将从当前表单移除此图片（与学校网页一致，不会请求服务器删除已上传文件）。")
            }
            .alert("清空本机记录索引？", isPresented: $showClearRecordsConfirm) {
                Button("确认清空", role: .destructive) {
                    vm.clearAllLocalRecords()
                }
                Button("取消", role: .cancel) {}
            } message: {
                Text("仅清除保存在本机列表中的工单编号索引，不会删除或影响学校一站式平台上的工单与草稿。")
            }
            .sheet(
                isPresented: Binding(
                    get: { vm.withdrawFlow != nil },
                    set: { if !$0 { vm.dismissWithdrawFlow() } }
                )
            ) {
                if let flow = vm.withdrawFlow {
                    OneStopWithdrawSheet(
                        flow: flow,
                        onConfirm: { remark in
                            vm.confirmWithdraw(remark: remark)
                        },
                        onDismiss: {
                            vm.dismissWithdrawFlow()
                        }
                    )
                }
            }
            .fullScreenCover(isPresented: $showQqPopup) {
                if let manifest = vm.qqGroupManifest {
                    QqGroupPopup(manifest: manifest)
                        .presentationBackground(.clear)
                }
            }
        }
    }

    // MARK: - Top Tab Picker & Toolbar

    private var tabPicker: some View {
        Picker(
            "功能切换",
            selection: Binding(
                get: { vm.activeTab },
                set: { vm.selectTab($0) }
            )
        ) {
            ForEach(OneStopTab.allCases) { tab in
                Text(tab.label).tag(tab)
            }
        }
        .pickerStyle(.segmented)
        .frame(maxWidth: wideLayout ? 480 : .infinity)
    }

    @ViewBuilder
    private var tabContent: some View {
        switch vm.activeTab {
        case .summary:
            summaryTab
        case .report:
            reportTab
        case .myRecords:
            myRecordsTab
        }
    }

    private func handleToolbarRefresh() {
        switch vm.activeTab {
        case .summary:
            vm.loadSummary(isRefresh: true)
        case .report:
            if let session = vm.formSession, session.isEditMode {
                vm.loadExistingRecord(requestId: session.requestId, sessionKey: session.sessionKey)
            } else {
                vm.loadNewForm()
            }
        case .myRecords:
            vm.refreshLocalRecords()
        }
    }

    // MARK: - Tab 1: 问题汇总

    @ViewBuilder
    private var summaryTab: some View {
        if wideLayout {
            HStack(spacing: 0) {
                summaryListScrollView
                    .frame(minWidth: 380, idealWidth: 440, maxWidth: 480)
                Divider()
                wideDetailPane
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        } else {
            summaryListScrollView
                .detailPanel(
                    item: Binding(
                        get: { vm.selectedRow },
                        set: { if $0 == nil { vm.dismissDetail() } }
                    )
                ) { row in
                    OneStopDetailPanel(
                        row: row,
                        detail: vm.detail,
                        isLoading: vm.detailLoading,
                        error: vm.detailError,
                        onRetry: { vm.openDetail(row) }
                    )
                }
        }
    }

    @ViewBuilder
    private var wideDetailPane: some View {
        if let selected = vm.selectedRow {
            VStack(spacing: 0) {
                HStack {
                    Text("工单详情")
                        .font(.headline)
                    Spacer()
                    Button {
                        vm.dismissDetail()
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.title3)
                            .foregroundStyle(.secondary)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("关闭详情")
                }
                .padding(.horizontal)
                .padding(.vertical, 10)

                Divider()

                OneStopDetailContentView(
                    row: selected,
                    detail: vm.detail,
                    isLoading: vm.detailLoading,
                    error: vm.detailError,
                    onRetry: { vm.openDetail(selected) }
                )
                .id(selected.id)
            }
        } else {
            EmptyStateView(
                title: "选择左侧工单查看详情",
                systemImage: "doc.text.magnifyingglass",
                description: "点击任意一条问题记录即可按需加载详情描述与学校处理回复"
            )
        }
    }

    private var summaryListScrollView: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                OfficialSchoolNoticeCard(
                    compact: true,
                    hasQqGroup: vm.qqGroupManifest != nil,
                    onOpenQqGroup: { showQqPopup = true }
                )

                if let counts = vm.counts {
                    OneStopStatsHeroCard(counts: counts, filteredTotal: vm.total)
                }

                summarySearchBar
                summaryFilterStrips

                if let refreshError = vm.summaryRefreshError, !refreshError.isEmpty {
                    InlineErrorBanner(
                        message: refreshError,
                        retryTitle: "重试",
                        onRetry: { vm.loadSummary(isRefresh: true) }
                    )
                }

                summaryListBody
            }
            .padding(.horizontal)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .refreshable {
            await vm.refreshSummary()
        }
    }

    private var summarySearchBar: some View {
        HStack(spacing: 8) {
            HStack(spacing: 6) {
                Image(systemName: "magnifyingglass")
                    .foregroundStyle(.secondary)
                    .accessibilityHidden(true)

                TextField("按问题标题关键字检索（服务端匹配）", text: $vm.searchInput)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .submitLabel(.search)
                    .focused($searchFieldFocused)
                    .onSubmit {
                        searchFieldFocused = false
                        vm.applyTitleSearch()
                    }

                if !vm.searchInput.isEmpty || !vm.filter.title.isEmpty {
                    Button {
                        searchFieldFocused = false
                        vm.clearTitleSearch()
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .foregroundStyle(.secondary)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("清除搜索")
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 9)
            .background(.fill.quaternary, in: .rect(cornerRadius: 12))

            Button("搜索") {
                searchFieldFocused = false
                vm.applyTitleSearch()
            }
            .buttonStyle(.bordered)
            .controlSize(.regular)
        }
    }

    private var summaryFilterStrips: some View {
        VStack(alignment: .leading, spacing: 8) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    filterPill(
                        title: "全部状态",
                        isSelected: vm.filter.status == nil
                    ) {
                        vm.selectStatusFilter(nil)
                    }
                    ForEach(OneStopQuestionStatus.allCases) { status in
                        filterPill(
                            title: status.label,
                            isSelected: vm.filter.status == status
                        ) {
                            vm.selectStatusFilter(status)
                        }
                    }
                }
            }

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(OneStopTimeFilter.allCases) { time in
                        filterPill(
                            title: time.label,
                            isSelected: vm.filter.time == time
                        ) {
                            vm.selectTimeFilter(time)
                        }
                    }
                }
            }
        }
    }

    private func filterPill(title: String, isSelected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(isSelected ? .semibold : .regular))
                .foregroundStyle(isSelected ? .blue : .secondary)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .glassCapsule(tint: isSelected ? .blue.opacity(0.22) : nil, interactive: isSelected)
        }
        .buttonStyle(.plain)
    }

    @ViewBuilder
    private var summaryListBody: some View {
        if vm.summaryLoading && vm.rows.isEmpty {
            LoadingView(message: "正在加载问题汇总...")
                .frame(minHeight: 220)
        } else if let error = vm.summaryError, vm.rows.isEmpty {
            ErrorView(message: error) {
                vm.loadSummary(isRefresh: false)
            }
            .frame(minHeight: 240)
        } else if vm.rows.isEmpty {
            let hasFilters = !vm.filter.title.isEmpty || vm.filter.status != nil || vm.filter.time != .all
            ContentUnavailableView {
                Label("暂无匹配的问题记录", systemImage: "doc.text.magnifyingglass")
            } description: {
                Text(hasFilters ? "试试清空标题或放宽状态/时间筛选条件" : "当前汇总列表为空，点击下方可向学校发起新问题")
            } actions: {
                if !vm.filter.title.isEmpty {
                    Button("清空搜索") { vm.clearTitleSearch() }
                        .buttonStyle(.borderedProminent)
                } else {
                    Button("发起上报") { vm.selectTab(.report) }
                        .buttonStyle(.borderedProminent)
                }
            }
            .frame(minHeight: 240)
        } else {
            HStack {
                Text("工单列表")
                    .font(.headline)
                Spacer()
                Text("已加载 \(vm.rows.count) / \(vm.total) 条")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            .padding(.horizontal, 4)
            .padding(.top, 4)

            let triggerThreshold = max(vm.rows.count - 3, 0)
            ForEach(Array(vm.rows.enumerated()), id: \.element.id) { index, row in
                OneStopSummaryRowCard(
                    row: row,
                    isSelected: wideLayout && vm.selectedRow?.id == row.id,
                    showChevron: !wideLayout
                ) {
                    vm.openDetail(row)
                }
                .onAppear {
                    if index >= triggerThreshold {
                        vm.loadMoreSummary()
                    }
                }
            }

            summaryFooter
        }
    }

    private var summaryFooter: some View {
        HStack {
            Spacer()
            if vm.summaryLoadingMore {
                HStack(spacing: 8) {
                    ProgressView()
                        .controlSize(.small)
                    Text("正在加载下一页…")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            } else if let loadMoreError = vm.summaryLoadMoreError, !loadMoreError.isEmpty {
                Button("\(loadMoreError) · 点击重试") {
                    vm.loadMoreSummary()
                }
                .font(.caption)
            } else if vm.rows.count < vm.total {
                Button("加载更多") {
                    vm.loadMoreSummary()
                }
                .buttonStyle(.bordered)
                .controlSize(.small)
            } else {
                Text("已显示全部 \(vm.rows.count) 条记录")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer()
        }
        .padding(.vertical, 10)
    }

    // MARK: - Tab 2: 发起上报 / 草稿编辑

    @ViewBuilder
    private var reportTab: some View {
        if wideLayout {
            HStack(alignment: .top, spacing: 0) {
                ScrollView {
                    VStack(spacing: 14) {
                        OfficialSchoolNoticeCard(
                            compact: false,
                            hasQqGroup: vm.qqGroupManifest != nil,
                            onOpenQqGroup: { showQqPopup = true }
                        )
                        reportGuideCard
                    }
                    .padding()
                }
                .frame(width: 340)

                Divider()

                ScrollView {
                    reportFormBody(includeNoticeCard: false)
                        .padding()
                        .readableWidth(680)
                }
                .frame(maxWidth: .infinity)
            }
        } else {
            ScrollView {
                reportFormBody(includeNoticeCard: true)
                    .padding(.horizontal)
                    .padding(.top, 4)
                    .padding(.bottom, 28)
                    .readableWidth(720)
            }
        }
    }

    private var reportGuideCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Label("操作说明", systemImage: "info.circle")
                .font(.subheadline.weight(.semibold))
            Text(
                "• 「保存草稿」会在学校 workflow 系统创建服务端草稿（非本地草稿），可在「我发起的」或学校门户「我的请求」恢复。\n" +
                "• 「删除流程」为软删除，记录会进入学校「流程回收站」。\n" +
                "• 提交后如需修改，可在「我发起的」发起「撤回重填」将流程拉回提交人节点。"
            )
            .font(.footnote)
            .foregroundStyle(.secondary)
            .fixedSize(horizontal: false, vertical: true)
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard(cornerRadius: 16)
    }

    private func reportFormBody(includeNoticeCard: Bool) -> some View {
        VStack(spacing: 14) {
            if includeNoticeCard {
                OfficialSchoolNoticeCard(
                    compact: false,
                    hasQqGroup: vm.qqGroupManifest != nil,
                    onOpenQqGroup: { showQqPopup = true }
                )
            }

            if let statusMessage = vm.formStatusMessage, !statusMessage.isEmpty {
                InlineSuccessBanner(message: statusMessage) {
                    vm.clearFormMessage()
                }
            }

            if let actionError = vm.formActionError, !actionError.isEmpty {
                InlineErrorBanner(
                    message: actionError,
                    retryTitle: vm.unconfirmedSubmitLock ? "核实后开新表单" : nil,
                    onRetry: vm.unconfirmedSubmitLock ? { vm.loadNewForm() } : nil
                )
            }

            if let submittedId = vm.submittedRequestId {
                submittedSuccessCard(requestId: submittedId)
            } else if vm.formLoading {
                LoadingView(message: "正在连接学校门户并加载上报表单…")
                    .frame(minHeight: 220)
            } else if let formError = vm.formError {
                ErrorView(message: formError) {
                    vm.loadNewForm()
                }
                .frame(minHeight: 240)
            } else if let session = vm.formSession {
                reportFormCard(session: session)
            }
        }
    }

    private func submittedSuccessCard(requestId: String) -> some View {
        VStack(spacing: 12) {
            Image(systemName: "checkmark.circle.fill")
                .font(.system(size: 46))
                .foregroundStyle(.green)
                .accessibilityHidden(true)

            Text("已提交至学校一站式服务大厅")
                .font(.title3.weight(.semibold))

            Text("流程编号：\(requestId)\n工单已进入学校「值班人员处理」节点。如需修改，可在「我发起的」发起撤回重填。")
                .font(.footnote)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)

            HStack(spacing: 10) {
                Button {
                    vm.selectTab(.myRecords)
                } label: {
                    Text("查看 / 撤回管理")
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 4)
                }
                .buttonStyle(.bordered)

                Button {
                    vm.loadNewForm()
                } label: {
                    Text("继续发起新问题")
                        .fontWeight(.semibold)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 4)
                }
                .buttonStyle(.borderedProminent)
            }
            .padding(.top, 4)
        }
        .padding(20)
        .frame(maxWidth: .infinity)
        .glassCard(tint: .green.opacity(0.10), cornerRadius: 18)
    }

    private func reportFormCard(session: OneStopFormSession) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .top, spacing: 10) {
                VStack(alignment: .leading, spacing: 3) {
                    Text(session.isEditMode ? "编辑服务端草稿 / 已撤回工单" : "填写校园问题表单")
                        .font(.headline)
                    Text(
                        session.isEditMode
                            ? "流程编号 \(session.requestId) · 保存或提交将更新同一条记录"
                            : "已连接：\(session.workflowName)"
                    )
                    .font(.caption)
                    .foregroundStyle(.secondary)
                }
                Spacer()
                if session.isEditMode {
                    GlassBadge(text: "编辑态", tint: .purple)
                }
            }

            formField(title: "联系方式（必填）") {
                TextField("手机号或其他联系方式，便于学校老师联系", text: $vm.contact)
                    .keyboardType(.phonePad)
                    .disabled(vm.isFormBusy)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 10)
                    .background(.fill.quaternary, in: .rect(cornerRadius: 12))
                    .overlay(
                        RoundedRectangle(cornerRadius: 12)
                            .strokeBorder(.separator, lineWidth: 0.5)
                    )
                    .onChange(of: vm.contact) {
                        if vm.formActionError != nil { vm.formActionError = nil }
                    }
            }

            formField(title: "问题标题（必填）") {
                TextField("请简明概括你遇到的校园问题", text: $vm.title)
                    .disabled(vm.isFormBusy)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 10)
                    .background(.fill.quaternary, in: .rect(cornerRadius: 12))
                    .overlay(
                        RoundedRectangle(cornerRadius: 12)
                            .strokeBorder(.separator, lineWidth: 0.5)
                    )
                    .onChange(of: vm.title) {
                        if vm.formActionError != nil { vm.formActionError = nil }
                    }
            }

            formField(title: "问题描述（提交必填，保存草稿可选）") {
                ZStack(alignment: .topLeading) {
                    if vm.description.isEmpty {
                        Text("请写明时间、地点及具体情况，便于学校相关部门快速核查处理")
                            .font(.body)
                            .foregroundStyle(.tertiary)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 10)
                            .allowsHitTesting(false)
                    }
                    TextEditor(text: $vm.description)
                        .scrollContentBackground(.hidden)
                        .frame(minHeight: 130)
                        .padding(6)
                        .disabled(vm.isFormBusy)
                        .onChange(of: vm.description) {
                            if vm.formActionError != nil { vm.formActionError = nil }
                        }
                }
                .background(.fill.quaternary, in: .rect(cornerRadius: 12))
                .overlay(
                    RoundedRectangle(cornerRadius: 12)
                        .strokeBorder(.separator, lineWidth: 0.5)
                )
            }

            attachmentsSection(session: session)

            HStack(spacing: 10) {
                Button {
                    vm.saveDraft()
                } label: {
                    HStack(spacing: 6) {
                        if vm.isSavingDraft {
                            ProgressView()
                                .controlSize(.small)
                            Text("保存中…")
                        } else {
                            Label("保存草稿", systemImage: "square.and.arrow.down")
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 6)
                }
                .buttonStyle(.bordered)
                .disabled(!vm.canSaveDraft)

                Button {
                    showSubmitConfirm = true
                } label: {
                    HStack(spacing: 6) {
                        if vm.isSubmitting {
                            ProgressView()
                                .controlSize(.small)
                                .tint(.white)
                            Text("提交中…")
                        } else {
                            Label("提交给学校", systemImage: "paperplane.fill")
                        }
                    }
                    .fontWeight(.semibold)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 6)
                }
                .buttonStyle(.borderedProminent)
                .tint(.blue)
                .disabled(!vm.canSubmit)
            }
            .padding(.top, 4)

            if session.isEditMode {
                HStack {
                    Button("放弃编辑并新建空白表单") {
                        vm.loadNewForm()
                    }
                    .font(.footnote)
                    .disabled(vm.isFormBusy)

                    Spacer()

                    Button(role: .destructive) {
                        showDeleteDraftConfirm = true
                    } label: {
                        Label(vm.isDeletingDraft ? "删除中…" : "删除流程", systemImage: "trash")
                            .font(.footnote)
                    }
                    .disabled(vm.isFormBusy)
                }
                .padding(.top, 2)
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard(cornerRadius: 18)
    }

    private func formField<Content: View>(
        title: String,
        @ViewBuilder content: () -> Content
    ) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(.secondary)
            content()
        }
    }

    private func attachmentsSection(session: OneStopFormSession) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .center, spacing: 10) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("图片附件（可选）")
                        .font(.subheadline.weight(.semibold))
                    Text("支持 PNG/JPG/GIF/BMP（iPhone HEIC 照片将自动转为 JPG），单张上限 \(session.maxUploadSizeMb) MB，选中即上传至学校文档服务")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }

                Spacer(minLength: 8)

                PhotosPicker(
                    selection: $selectedPhotoItems,
                    maxSelectionCount: 6,
                    matching: .images
                ) {
                    Label("添加图片", systemImage: "photo.badge.plus")
                        .font(.subheadline.weight(.medium))
                }
                .buttonStyle(.bordered)
                .controlSize(.small)
                .disabled(vm.isFormBusy)
                .onChange(of: selectedPhotoItems) { _, newItems in
                    guard !newItems.isEmpty else { return }
                    selectedPhotoItems = []
                    vm.uploadSelectedImages(newItems)
                }
            }

            if !vm.attachments.isEmpty {
                VStack(spacing: 8) {
                    ForEach(vm.attachments) { item in
                        OneStopAttachmentRow(
                            item: item,
                            onRetry: { vm.retryAttachment(id: item.id) },
                            onRequestRemove: { pendingRemoveAttachmentId = item.id }
                        )
                    }
                }
            }
        }
    }

    // MARK: - Tab 3: 我发起的

    private var myRecordsTab: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                localRecordsNoticeCard

                if vm.localRecords.isEmpty {
                    ContentUnavailableView {
                        Label("暂无本机发起记录", systemImage: "clock.arrow.circlepath")
                    } description: {
                        Text("在「发起上报」中保存草稿或提交给学校后，可在此快速恢复草稿或发起撤回重填")
                    } actions: {
                        Button("去发起上报") {
                            vm.selectTab(.report)
                            vm.loadNewForm()
                        }
                        .buttonStyle(.borderedProminent)
                    }
                    .frame(minHeight: 260)
                } else {
                    HStack {
                        GlassSectionHeader(title: "本机工单索引", icon: "tray.full")
                        Button(role: .destructive) {
                            showClearRecordsConfirm = true
                        } label: {
                            Label("清空本地记录", systemImage: "trash")
                                .font(.caption)
                        }
                        .padding(.top, 8)
                    }

                    ForEach(vm.localRecords) { record in
                        OneStopLocalRecordCard(
                            record: record,
                            formattedTime: Self.formatRecordTime(record.updatedAtMillis),
                            onOpenEdit: {
                                vm.loadExistingRecord(
                                    requestId: record.requestId,
                                    sessionKey: record.sessionKey
                                )
                            },
                            onRequestWithdraw: {
                                vm.startWithdrawCheck(record: record)
                            },
                            onRemoveIndex: {
                                vm.removeLocalRecordIndex(requestId: record.requestId)
                            }
                        )
                    }
                }
            }
            .padding(.horizontal)
            .padding(.top, 4)
            .padding(.bottom, 24)
            .readableWidth(820)
        }
    }

    private var localRecordsNoticeCard: some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: "info.circle.fill")
                .font(.subheadline)
                .foregroundStyle(.blue)
                .padding(.top, 1)
                .accessibilityHidden(true)

            Text("此处仅索引通过本设备彩带保存或提交过的工单编号（不落盘正文、手机号和附件链接）。学校网页或其他设备提交的历史单据请前往学校门户「流程管理 → 我的请求」查看。")
                .font(.footnote)
                .foregroundStyle(.secondary)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard(cornerRadius: 16)
    }

    // MARK: - Date Formatting

    private static let recordDateFormatter: DateFormatter = {
        let fmt = DateFormatter()
        fmt.locale = Locale(identifier: "zh_CN")
        fmt.dateFormat = "MM-dd HH:mm"
        return fmt
    }()

    private static func formatRecordTime(_ millis: Int64) -> String? {
        guard millis > 0 else { return nil }
        return recordDateFormatter.string(from: Date(timeIntervalSince1970: Double(millis) / 1000.0))
    }
}

// MARK: - Extracted Row & Banner Subviews

private struct OneStopSummaryRowCard: View {
    let row: OneStopSummaryRow
    let isSelected: Bool
    let showChevron: Bool
    let onTap: () -> Void

    private var overlineText: String {
        [row.ticketNumber, row.submittedDate, row.department]
            .filter { !$0.isEmpty }
            .joined(separator: " · ")
    }

    private var subtitleText: String {
        if !row.handlingSummary.isEmpty {
            return row.handlingSummary
        }
        let parts = [
            row.handler.isEmpty ? nil : "处理人：\(row.handler)",
            row.handledDate.isEmpty ? nil : row.handledDate,
        ].compactMap { $0 }
        return parts.joined(separator: " · ")
    }

    var body: some View {
        Button(action: onTap) {
            HStack(alignment: .top, spacing: 10) {
                VStack(alignment: .leading, spacing: 6) {
                    if !overlineText.isEmpty {
                        Text(overlineText)
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }

                    Text(row.title)
                        .font(.body.weight(.medium))
                        .foregroundStyle(.primary)
                        .lineLimit(2)
                        .multilineTextAlignment(.leading)

                    if !subtitleText.isEmpty {
                        Text(subtitleText)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(2)
                            .multilineTextAlignment(.leading)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                VStack(alignment: .trailing, spacing: 8) {
                    OneStopStatusBadge(status: row.status, fallbackText: row.statusText)
                    if showChevron {
                        Image(systemName: "chevron.right")
                            .font(.caption2)
                            .foregroundStyle(.tertiary)
                            .accessibilityHidden(true)
                    }
                }
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .glassInteractiveCard(tint: isSelected ? .blue.opacity(0.18) : nil, cornerRadius: 16)
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .strokeBorder(isSelected ? Color.blue.opacity(0.45) : .clear, lineWidth: 1.5)
            )
        }
        .buttonStyle(.plain)
    }
}

private struct OneStopLocalRecordCard: View {
    let record: OneStopLocalRecord
    let formattedTime: String?
    let onOpenEdit: () -> Void
    let onRequestWithdraw: () -> Void
    let onRemoveIndex: () -> Void

    private var statusTint: Color {
        switch record.status {
        case .draft: return .secondary
        case .submitted: return .blue
        case .withdrawn: return .orange
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .top, spacing: 10) {
                Image(systemName: "clock.arrow.circlepath")
                    .font(.title3)
                    .foregroundStyle(statusTint)
                    .frame(width: 38, height: 38)
                    .background(statusTint.opacity(0.14), in: .rect(cornerRadius: 10))
                    .accessibilityHidden(true)

                VStack(alignment: .leading, spacing: 6) {
                    Text(record.titlePreview.isEmpty ? "未命名草稿" : record.titlePreview)
                        .font(.headline)
                        .lineLimit(2)

                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            GlassBadge(text: record.status.label, tint: statusTint)
                            GlassBadge(text: "流程 \(record.requestId)", tint: .secondary)
                            if record.attachmentCount > 0 {
                                GlassBadge(text: "\(record.attachmentCount) 张图", tint: .secondary)
                            }
                            if let formattedTime {
                                GlassBadge(text: formattedTime, tint: .secondary)
                            }
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }

            HStack(spacing: 10) {
                switch record.status {
                case .draft, .withdrawn:
                    Button(action: onOpenEdit) {
                        Label("从学校恢复继续编辑", systemImage: "pencil")
                            .font(.subheadline.weight(.medium))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 2)
                    }
                    .buttonStyle(.bordered)
                case .submitted:
                    Button(action: onRequestWithdraw) {
                        Label("撤回重填", systemImage: "arrow.uturn.backward")
                            .font(.subheadline.weight(.medium))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 2)
                    }
                    .buttonStyle(.bordered)
                }

                Button("移除索引", action: onRemoveIndex)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard(cornerRadius: 16)
    }
}

private struct InlineErrorBanner: View {
    let message: String
    var retryTitle: String? = nil
    var onRetry: (() -> Void)? = nil

    var body: some View {
        HStack(alignment: .center, spacing: 10) {
            Image(systemName: "exclamationmark.circle.fill")
                .foregroundStyle(.red)
                .accessibilityHidden(true)

            Text(message)
                .font(.footnote)
                .foregroundStyle(.primary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .fixedSize(horizontal: false, vertical: true)

            if let retryTitle, let onRetry {
                Button(retryTitle, action: onRetry)
                    .font(.footnote.weight(.semibold))
                    .buttonStyle(.borderless)
            }
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(.red.opacity(0.10), in: .rect(cornerRadius: 14))
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .strokeBorder(.red.opacity(0.30), lineWidth: 1)
        )
    }
}

private struct InlineSuccessBanner: View {
    let message: String
    let onDismiss: () -> Void

    var body: some View {
        HStack(alignment: .center, spacing: 10) {
            Image(systemName: "checkmark.circle.fill")
                .foregroundStyle(.green)
                .accessibilityHidden(true)

            Text(message)
                .font(.footnote)
                .foregroundStyle(.primary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .fixedSize(horizontal: false, vertical: true)

            Button(action: onDismiss) {
                Image(systemName: "xmark")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.secondary)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("关闭提示")
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(.green.opacity(0.12), in: .rect(cornerRadius: 14))
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .strokeBorder(.green.opacity(0.30), lineWidth: 1)
        )
    }
}
