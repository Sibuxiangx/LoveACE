import Foundation

/// 开课分组规则（纯函数，不做网络请求）。与 Android `CourseScheduleViewModel.kt` 的 `courseGroupId` / `mergeCourseGroups` 保持一致。
/// 同一课程号 + 课序号是同一节课：学校把它的每个上课时段各返回一条记录，这里合并为一组。
/// 一次查询只有一个学期，分组键不含学期。
enum CourseScheduleRules {
    /// 分组键：课程号与课序号都非空为同一节课；缺任一项的记录按自身时段键单独成组，不合并。
    static func groupID(for record: CourseScheduleRecord) -> String {
        if let kch = record.kch, let kxh = record.kxh {
            return kch + "\u{1}" + kxh
        }
        return "\u{2}" + record.id
    }
}

/// 同一节课的全部时段。课程级字段（名称、教师、学分、容量、备注）组内一致，取首条；时段按周几、节次排序。
struct CourseScheduleGroup: Identifiable {
    let id: String
    private(set) var slots: [CourseScheduleRecord]

    init(id: String, slots: [CourseScheduleRecord]) {
        self.id = id
        self.slots = slots
    }

    var first: CourseScheduleRecord { slots[0] }

    /// 授课教师：组内去重后并列，如「甲、乙」。
    var teacherNames: String {
        var names: [String] = []
        for case let name? in slots.map(\.skjs) where !names.contains(name) {
            names.append(name)
        }
        return names.joined(separator: "、")
    }

    /// 按（周几、节次、id）有序插入；同一时段键（id）只保留一条，精确重复不重复显示。
    mutating func insert(_ record: CourseScheduleRecord) {
        guard !slots.contains(where: { $0.id == record.id }) else { return }
        let order = (record.skxq ?? 0, record.skjc ?? 0, record.id)
        let index = slots.firstIndex(where: { ($0.skxq ?? 0, $0.skjc ?? 0, $0.id) > order }) ?? slots.count
        slots.insert(record, at: index)
    }
}

/// 分组表：按分组键合并时段。跨页时同一课的新时段追加进已有组，已显示的组不重排。
struct CourseScheduleGroupTable {
    private(set) var groups: [CourseScheduleGroup] = []
    private var indexByID: [String: Int] = [:]

    mutating func add(_ record: CourseScheduleRecord) {
        let id = CourseScheduleRules.groupID(for: record)
        if let index = indexByID[id] {
            groups[index].insert(record)
        } else {
            indexByID[id] = groups.count
            groups.append(CourseScheduleGroup(id: id, slots: [record]))
        }
    }

    mutating func removeAll() {
        groups = []
        indexByID = [:]
    }
}
