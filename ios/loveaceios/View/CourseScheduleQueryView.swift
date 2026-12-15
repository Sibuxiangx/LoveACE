import SwiftUI

/// 开课查询：没有搜索框，条件全部在右上角"筛选"里设置；结果分页加载，同一节课的多个时段合并为一行。
struct CourseScheduleQueryView: View {
    @Environment(AuthViewModel.self) private var authVM
    @Environment(\.inNavigationStack) private var inNavigationStack
    @State private var vm = CourseScheduleQueryViewModel()
    @State private var showFilters = false
    @State private var selected: CourseScheduleGroup?

    var body: some View {
        if inNavigationStack {
            page
        } else {
            NavigationStack { page }
        }
    }

    private var page: some View {
        content
            .navigationTitle("开课查询")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button { showFilters = true } label: {
                        Label("筛选", systemImage: "line.3.horizontal.decrease.circle")
                    }
                }
            }
            .sheet(isPresented: $showFilters) {
                CourseScheduleFilterSheet(vm: vm)
            }
            .detailPanel(item: $selected) { group in
                CourseScheduleDetailSheet(group: group)
            }
            .task {
                guard let service = authVM.courseScheduleService else { return }
                vm.initialize(service: service)
                await vm.loadIndex()
            }
    }

    @ViewBuilder
    private var content: some View {
        if !vm.hasSearched {
            if let error = vm.indexError {
                ContentUnavailableView {
                    Label("无法加载学期", systemImage: "exclamationmark.triangle")
                } description: {
                    Text(error)
                } actions: {
                    Button("重试") { Task { await vm.loadIndex() } }
                        .buttonStyle(.borderedProminent)
                }
            } else {
                ContentUnavailableView {
                    Label("开课查询", systemImage: "book.closed")
                } description: {
                    Text("点击右上角的「筛选」，选择学期和条件，再点「查询」。")
                }
            }
        } else if vm.groups.isEmpty && vm.isLoadingPage {
            ProgressView("正在查询…")
        } else if vm.groups.isEmpty {
            if let error = vm.pageError {
                ContentUnavailableView {
                    Label("查询失败", systemImage: "exclamationmark.triangle")
                } description: {
                    Text(error)
                } actions: {
                    Button("重试") { Task { await vm.loadNextPage() } }
                        .buttonStyle(.borderedProminent)
                }
            } else {
                ContentUnavailableView(
                    "没有符合条件的开课",
                    systemImage: "magnifyingglass",
                    description: Text("换个学期或放宽筛选条件试试。")
                )
            }
        } else {
            resultList
        }
    }

    private var resultList: some View {
        List {
            Section {
                ForEach(Array(vm.groups.enumerated()), id: \.element.id) { index, group in
                    Button { selected = group } label: {
                        CourseScheduleRow(group: group)
                    }
                    .buttonStyle(.plain)
                    .onAppear {
                        if index >= vm.groups.count - 5 {
                            Task { await vm.loadNextPage() }
                        }
                    }
                }
                pagingFooter
            } header: {
                Text(vm.summary)
            }
        }
        .listStyle(.insetGrouped)
        .refreshable { await vm.search() }
    }

    @ViewBuilder
    private var pagingFooter: some View {
        if vm.isLoadingPage {
            HStack {
                Spacer()
                ProgressView()
                Spacer()
            }
        } else if let error = vm.pageError {
            HStack {
                Text(error)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                Spacer()
                Button("重试") { Task { await vm.loadNextPage() } }
            }
        }
    }
}

/// 开课分组行：课程名 + 时段数；教师 · 课程号-课序 · 学分；每个时段一行（超过上限折叠）；选课备注截断预览。
struct CourseScheduleRow: View {
    let group: CourseScheduleGroup

    private static let maxShownSlots = 2

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .firstTextBaseline, spacing: 8) {
                Text(group.first.kcm ?? "未命名课程")
                    .font(.headline)
                    .lineLimit(2)
                Spacer(minLength: 0)
                if group.slots.count > 1 {
                    GlassBadge(text: "\(group.slots.count) 个时段", tint: .secondary)
                }
            }
            Text(group.identityLine)
                .font(.subheadline)
                .foregroundStyle(.secondary)
            ForEach(group.slots.prefix(Self.maxShownSlots)) { slot in
                Text(slot.scheduleLine)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            if group.slots.count > Self.maxShownSlots {
                Text("另 \(group.slots.count - Self.maxShownSlots) 个时段")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            if let remark = group.first.xkbz {
                Text("备注：\(remark)")
                    .font(.caption)
                    .foregroundStyle(.tint)
                    .lineLimit(1)
            }
        }
        .padding(.vertical, 2)
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
    }
}

extension CourseScheduleGroup {
    /// 教师 · 课程号-课序 · 学分
    var identityLine: String {
        var parts: [String] = []
        if !teacherNames.isEmpty { parts.append(teacherNames) }
        if let kch = first.kch { parts.append(first.kxh.map { "\(kch)-\($0)" } ?? kch) }
        if let xf = first.xf { parts.append("\(xf) 学分") }
        return parts.joined(separator: " · ")
    }
}

extension CourseScheduleRecord {
    /// 周几 · 第 x-y 节 · 周次 · 教学楼 教室（周次用可读的 zcsm，skzc 是位图不用于展示）
    var scheduleLine: String {
        var parts: [String] = []
        if let weekdayStr { parts.append(weekdayStr) }
        if let classTimeStr { parts.append("第 \(classTimeStr) 节") }
        if let zcsm { parts.append(zcsm) }
        let place = [jxlm, jasm].compactMap { $0 }.joined(separator: " ")
        if !place.isEmpty { parts.append(place) }
        return parts.joined(separator: " · ")
    }
}

/// 开课分组详情：课程信息；选课备注有则单独一节；多个时段按「时段 N」分节。
struct CourseScheduleDetailSheet: View {
    let group: CourseScheduleGroup
    @DetailDismiss private var dismiss

    var body: some View {
        NavigationStack {
            Form {
                Section("课程") {
                    LabeledContent("课程名", value: group.first.kcm ?? "—")
                    LabeledContent("课程号", value: group.first.kch ?? "—")
                    LabeledContent("课序号", value: group.first.kxh ?? "—")
                    LabeledContent("学分", value: group.first.xf.map { "\($0)" } ?? "—")
                    LabeledContent("授课教师", value: group.teacherNames.isEmpty ? "—" : group.teacherNames)
                    LabeledContent("课程类别", value: group.first.kclbmc ?? "—")
                    LabeledContent("考试类型", value: group.first.kslxmc ?? "—")
                }
                if let remark = group.first.xkbz {
                    Section("选课备注") {
                        Text(remark)
                    }
                }
                if group.slots.count == 1 {
                    Section("时间地点") { timeRows(group.first) }
                } else {
                    ForEach(Array(group.slots.enumerated()), id: \.element.id) { index, slot in
                        Section("时段 \(index + 1)") { timeRows(slot) }
                    }
                }
            }
            .navigationTitle(group.first.kcm ?? "课程详情")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("关闭") { dismiss() } }
            }
        }
        .presentationDetents([.medium, .large])
    }

    @ViewBuilder
    private func timeRows(_ slot: CourseScheduleRecord) -> some View {
        LabeledContent("上课星期", value: slot.weekdayStr ?? "—")
        LabeledContent("上课节次", value: slot.classTimeStr.map { "第 \($0) 节" } ?? "—")
        LabeledContent("周次", value: slot.zcsm ?? "—")
        LabeledContent("校区", value: slot.xqm ?? slot.kkxqm ?? "—")
        LabeledContent("教学楼", value: slot.jxlm ?? "—")
        LabeledContent("教室", value: slot.jasm ?? "—")
    }
}
