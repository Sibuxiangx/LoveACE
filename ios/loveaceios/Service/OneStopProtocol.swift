import Foundation

/// 一站式服务大厅纯协议编解码与安全校验层（无网络、无 UI 依赖，全部 `nonisolated` 以兼容 Swift 6.2 MainActor 默认隔离）。
nonisolated enum OneStopProtocol {
    // MARK: - Constants

    /// 服务大厅入口菜单的 workflowid（loadForm 响应会将其映射为内部 workflowid，例如 113530）
    static let entryWorkflowId = "4025"

    /// 问题汇总 cube 常量
    static let summaryCustomId = "1501"
    static let summaryModeId = "2001"
    static let summaryFormId = "-37"
    static let summaryPageSize = 10
    static let summaryMenuIds = "-40,-14"
    static let summaryMenuPathIds = "-40,-1007,-12,-14"

    /// 表单可见字段与附件元数据
    static let fieldTitle = "field12974"
    static let fieldDescription = "field12976"
    static let fieldAttachment = "field12977"
    static let fieldContact = "field12978"
    static let fieldDate = "field12967"
    static let fieldCreator = "field12966"
    static let fieldDutyStaff = "field306578"
    static let fieldStudentNo = "field12968"

    static let attachmentFieldId = "12977"
    static let defaultDocCategory = ",,3041"
    static let defaultMaxUploadMb = 200

    /// 提交/保存时系统字段键名重映射
    private static let systemFieldRemap: [String: String] = [
        "field-1": "requestname",
        "field-2": "requestlevel",
        "field-3": "messageType",
        "field-5": "chatsType",
    ]

    private static let commonSubmitKeys = [
        "signatureAttributesStr",
        "signatureSecretKey",
        "wfTestStr",
        "f_weaver_belongto_userid",
        "f_weaver_belongto_usertype",
        "selectNextFlow",
        "openDataVerify",
    ]

    /// 详情 `mainFields` 中明确屏蔽的隐藏个人字段（禁止读取、映射、日志或展示）
    private static let blockedPersonalFieldIds: Set<String> = [
        "12950", "field12950", // 提交人姓名 sqr
        "12952", "field12952", // 学工号 xgh
        "12960", "field12960", // 联系方式 lxfs
        "12953", "field12953", // 所在学院 szxy
    ]

    private static let blockedPersonalFieldNames: Set<String> = [
        "sqr", "xgh", "lxfs", "szxy",
    ]

    /// 详情允许提取的非个人公开字段白名单（规范名与对应 fieldid 映射）
    private static let allowedDetailFieldNames: Set<String> = [
        "gdbh", "bt", "wtfsrq", "wtms", "fj", "clr", "wtclrszbm", "gdzt", "sfjj", "clqk", "xgfj",
    ]

    private static let detailFieldIdToName: [String: String] = [
        "12962": "gdbh", "field12962": "gdbh",
        "12961": "bt", "field12961": "bt",
        "12955": "wtfsrq", "field12955": "wtfsrq",
        "12958": "wtms", "field12958": "wtms",
        "12959": "fj", "field12959": "fj",
        "306084": "clr", "field306084": "clr",
        "306076": "wtclrszbm", "field306076": "wtclrszbm",
        "12964": "gdzt", "field12964": "gdzt",
        "31506": "sfjj", "field31506": "sfjj",
        "31507": "clqk", "field31507": "clqk",
        "31508": "xgfj", "field31508": "xgfj",
    ]

    // MARK: - Malformed JSON Sanitizer

    /// 修复 `table/datas` 响应中服务端生成的非法裸键 `null:`（如 `{"sqsj":"...",null:""}` 或 `{null:""}`）。
    /// 使用字符状态机跟踪 JSON 字符串字面量，严禁修改引号内的任何内容（包括 `\"` 与 `\\` 转义）。
    static func sanitizeMalformedNullKeys(_ raw: String) -> String {
        guard raw.contains("null") else { return raw }
        let bytes = Array(raw.utf8)
        let n = bytes.count
        var out: [UInt8] = []
        out.reserveCapacity(n + 16)

        var i = 0
        var inString = false
        var escaped = false
        var expectingKey = false

        @inline(__always)
        func isJsonWhitespace(_ b: UInt8) -> Bool {
            b == 0x20 || b == 0x09 || b == 0x0D || b == 0x0A
        }

        while i < n {
            let b = bytes[i]
            if inString {
                out.append(b)
                if escaped {
                    escaped = false
                } else if b == 0x5C { // '\'
                    escaped = true
                } else if b == 0x22 { // '"'
                    inString = false
                }
                i += 1
                continue
            }

            if b == 0x22 { // '"'
                inString = true
                expectingKey = false
                out.append(b)
                i += 1
                continue
            }

            if b == 0x7B || b == 0x2C { // '{' or ','
                expectingKey = true
                out.append(b)
                i += 1
                continue
            }

            if isJsonWhitespace(b) {
                out.append(b)
                i += 1
                continue
            }

            if expectingKey,
               i + 4 <= n,
               bytes[i] == 0x6E,     // 'n'
               bytes[i + 1] == 0x75, // 'u'
               bytes[i + 2] == 0x6C, // 'l'
               bytes[i + 3] == 0x6C  // 'l'
            {
                var j = i + 4
                while j < n && isJsonWhitespace(bytes[j]) {
                    j += 1
                }
                if j < n && bytes[j] == 0x3A { // ':'
                    out.append(0x22) // '"'
                    out.append(0x6E) // 'n'
                    out.append(0x75) // 'u'
                    out.append(0x6C) // 'l'
                    out.append(0x6C) // 'l'
                    out.append(0x22) // '"'
                    expectingKey = false
                    i += 4
                    continue
                }
            }

            expectingKey = false
            out.append(b)
            i += 1
        }

        return String(decoding: out, as: UTF8.self)
    }

    static func isHtmlOrVpnLoginPage(_ raw: String) -> Bool {
        let head = raw.prefix(512).lowercased()
        return head.contains("<html") || head.contains("login_auth.csp") || head.contains("svpn_name")
    }

    // MARK: - Summary (Cube 1501)

    static func buildSummaryQueryForm(
        userId: String,
        filter: OneStopSummaryFilter,
        windowWidth: String = "390"
    ) -> [String: String] {
        let trimmedTitle = filter.title.trimmingCharacters(in: .whitespacesAndNewlines)
        let hasQuickFilter = !trimmedTitle.isEmpty || filter.status != nil || filter.time != .all

        var form: [String: String] = [
            "12951": filter.time.code,
            "customid": summaryCustomId,
            "hrmResourceID": userId,
            "menuIds": summaryMenuIds,
            "menuPathIds": summaryMenuPathIds,
            "guid": "search",
            "displayType": "",
            "isTempSearch": "",
            "windowWidth": windowWidth,
            "isTreeType": "",
        ]

        if hasQuickFilter {
            form["12961"] = trimmedTitle
            form["12964"] = filter.status?.code ?? ""
            form["306076"] = ""
            form["isQuickSearch"] = "1"
            form["groupValue"] = "all"
            form["isOnlyQuick"] = "1"
        } else {
            form["canIsQuickSearch"] = "1"
            form["isNewTableSearch"] = "1"
        }
        return form
    }

    static func parseStatusCounts(_ json: [String: Any]) -> OneStopStatusCounts? {
        guard let list = json["countData"] as? [[String: Any]], !list.isEmpty else {
            return nil
        }
        var pending = 0
        var processing = 0
        var resolved = 0
        var matchedAny = false

        for item in list {
            let name = stringValue(item["name"]).trimmingCharacters(in: .whitespacesAndNewlines)
            let id = stringValue(item["id"]).trimmingCharacters(in: .whitespacesAndNewlines)
            let count = intValue(item["countnum"]) ?? 0

            if name.contains("待处理") {
                pending = count
                matchedAny = true
            } else if name.contains("处理中") {
                processing = count
                matchedAny = true
            } else if name.contains("已解决") {
                resolved = count
                matchedAny = true
            } else if name.isEmpty {
                switch id {
                case "1":
                    pending = count
                    matchedAny = true
                case "2":
                    processing = count
                    matchedAny = true
                case "3":
                    resolved = count
                    matchedAny = true
                default:
                    break
                }
            }
        }
        return matchedAny ? OneStopStatusCounts(pending: pending, processing: processing, resolved: resolved) : nil
    }

    static func parseSummaryRows(_ json: [String: Any]) -> [OneStopSummaryRow] {
        let columns = json["columns"] as? [[String: Any]] ?? []
        var titleToField: [String: String] = [:]
        for col in columns {
            let title = stringValue(col["title"]).trimmingCharacters(in: .whitespacesAndNewlines)
            let dbField = stringValue(col["dbField"]).trimmingCharacters(in: .whitespacesAndNewlines)
            if !title.isEmpty, !dbField.isEmpty {
                titleToField[title] = dbField
            }
        }

        let datas = json["datas"] as? [[String: Any]] ?? []
        return datas.enumerated().map { index, row in
            func fieldText(rawKey: String, columnTitle: String, spanKey: String? = nil, strip: Bool = false) -> String {
                let candidateKeys = [rawKey, titleToField[columnTitle]].compactMap { $0 }
                for key in candidateKeys {
                    let val = stringValue(row[key]).trimmingCharacters(in: .whitespacesAndNewlines)
                    if !val.isEmpty {
                        return strip ? stripHtml(val) : val
                    }
                }
                if let spanKey {
                    let spanVal = stringValue(row[spanKey]).trimmingCharacters(in: .whitespacesAndNewlines)
                    if !spanVal.isEmpty {
                        return stripHtml(spanVal)
                    }
                }
                return ""
            }

            let idRaw = fieldText(rawKey: "id", columnTitle: "数据ID")
            let id = idRaw.isEmpty ? "row-\(index)" : idRaw

            let titleRaw = fieldText(rawKey: "bt", columnTitle: "问题标题", spanKey: "btspan")
            let title = titleRaw.isEmpty ? "未命名问题" : titleRaw

            let ticketNumber = fieldText(rawKey: "gdbh", columnTitle: "工单编号", spanKey: "gdbhspan")
            let submittedDate = fieldText(rawKey: "sqsj", columnTitle: "提交时间", spanKey: "sqsjspan")

            let statusCodeRaw = fieldText(rawKey: "gdzt", columnTitle: "工单状态")
            let statusSpan = stripHtml(stringValue(row["gdztspan"]))
            let status = OneStopQuestionStatus.fromCode(statusCodeRaw) ?? OneStopQuestionStatus.fromLabel(statusSpan)
            let statusText: String
            if let status {
                statusText = status.label
            } else if !statusSpan.isEmpty {
                statusText = statusSpan
            } else {
                statusText = "未知状态"
            }

            let department = fieldText(rawKey: "wtclrszbm", columnTitle: "问题处理部门", spanKey: "wtclrszbmspan")
            let handler = fieldText(rawKey: "clr", columnTitle: "处理人", spanKey: "clrspan")
            let handledDate = fieldText(rawKey: "qwjjrq", columnTitle: "处理时间", spanKey: "qwjjrqspan")

            let sfjjRaw = fieldText(rawKey: "sfjj", columnTitle: "是否解决")
            let sfjjSpan = stripHtml(stringValue(row["sfjjspan"]))
            let resolvedFlag: String
            if !sfjjSpan.isEmpty {
                resolvedFlag = sfjjSpan
            } else if sfjjRaw == "1" {
                resolvedFlag = "已解决"
            } else {
                resolvedFlag = ""
            }

            let handlingSummary = fieldText(rawKey: "clqk", columnTitle: "处理情况", spanKey: "clqkspan", strip: true)

            return OneStopSummaryRow(
                id: id,
                title: title,
                ticketNumber: ticketNumber,
                submittedDate: submittedDate,
                status: status,
                statusText: statusText,
                department: department,
                handler: handler,
                handledDate: handledDate,
                resolvedFlag: resolvedFlag,
                handlingSummary: handlingSummary
            )
        }
    }

    // MARK: - Question Detail (Privacy Allowlist)

    static func parseQuestionDetail(
        billId: String,
        hasEditRight: Bool,
        hasDeleteRight: Bool,
        mainFieldsJson: [String: Any]
    ) -> OneStopQuestionDetail {
        var collected: [String: (raw: String, display: String, attachmentCount: Int)] = [:]

        func processFieldObject(_ obj: [String: Any], outerKey: String? = nil) {
            let fieldId = stringValue(obj["fieldid"]).lowercased().trimmingCharacters(in: .whitespacesAndNewlines)
            let fieldName = stringValue(obj["fieldname"]).lowercased().trimmingCharacters(in: .whitespacesAndNewlines)
            let outerLower = outerKey?.lowercased().trimmingCharacters(in: .whitespacesAndNewlines) ?? ""

            // 显式屏蔽隐藏个人字段
            if blockedPersonalFieldIds.contains(fieldId)
                || blockedPersonalFieldIds.contains(outerLower)
                || blockedPersonalFieldNames.contains(fieldName)
                || blockedPersonalFieldNames.contains(outerLower)
            {
                return
            }

            let canonicalName: String?
            if allowedDetailFieldNames.contains(fieldName) {
                canonicalName = fieldName
            } else if let mapped = detailFieldIdToName[fieldId] {
                canonicalName = mapped
            } else if let mapped = detailFieldIdToName[outerLower] {
                canonicalName = mapped
            } else if allowedDetailFieldNames.contains(outerLower) {
                canonicalName = outerLower
            } else {
                canonicalName = nil
            }

            guard let canonicalName else { return }

            let rawVal = stringValue(obj["value"]).trimmingCharacters(in: .whitespacesAndNewlines)
            let displayVal = extractDetailDisplayValue(obj, rawValue: rawVal)
            let attachCount = extractAttachmentCount(obj, rawValue: rawVal)
            collected[canonicalName] = (rawVal, displayVal, attachCount)
        }

        let fieldsContainer: Any? = mainFieldsJson["fields"]
            ?? (mainFieldsJson["data"] as? [String: Any])?["fields"]

        if let dict = fieldsContainer as? [String: Any] {
            for (k, v) in dict {
                if let obj = v as? [String: Any] {
                    processFieldObject(obj, outerKey: k)
                }
            }
        } else if let array = fieldsContainer as? [[String: Any]] {
            for obj in array {
                processFieldObject(obj, outerKey: nil)
            }
        }

        func text(for name: String, strip: Bool = false) -> String {
            guard let item = collected[name] else { return "" }
            let chosen = item.display.isEmpty ? item.raw : item.display
            return strip ? stripHtml(chosen) : chosen
        }

        let titleRaw = text(for: "bt")
        let statusItem = collected["gdzt"]
        let status = OneStopQuestionStatus.fromCode(statusItem?.raw)
            ?? OneStopQuestionStatus.fromLabel(statusItem?.display)
        let statusText: String
        if let status {
            statusText = status.label
        } else if let d = statusItem?.display, !d.isEmpty {
            statusText = d
        } else {
            statusText = "未知状态"
        }

        let resolvedItem = collected["sfjj"]
        let resolvedText: String
        if let d = resolvedItem?.display, !d.isEmpty {
            resolvedText = d
        } else if resolvedItem?.raw == "1" {
            resolvedText = "已解决"
        } else {
            resolvedText = ""
        }

        return OneStopQuestionDetail(
            billId: billId,
            ticketNumber: text(for: "gdbh"),
            title: titleRaw.isEmpty ? "未命名问题" : titleRaw,
            occurredDate: text(for: "wtfsrq"),
            description: text(for: "wtms", strip: true),
            attachmentCount: collected["fj"]?.attachmentCount ?? 0,
            handler: text(for: "clr"),
            department: text(for: "wtclrszbm"),
            status: status,
            statusText: statusText,
            resolvedText: resolvedText,
            handlingSummary: text(for: "clqk", strip: true),
            replyAttachmentCount: collected["xgfj"]?.attachmentCount ?? 0,
            hasEditRight: hasEditRight,
            hasDeleteRight: hasDeleteRight
        )
    }

    private static func extractDetailDisplayValue(_ obj: [String: Any], rawValue: String) -> String {
        for key in ["showname", "showName", "displayValue", "span"] {
            let candidate = stripHtml(stringValue(obj[key]))
            if !candidate.isEmpty {
                return candidate
            }
        }
        if let special = obj["specialobj"] as? [String: Any],
           let replaceDatas = special["replaceDatas"] as? [[String: Any]], !replaceDatas.isEmpty
        {
            let names = replaceDatas.compactMap { item -> String? in
                let n = stripHtml(stringValue(item["name"]))
                if !n.isEmpty { return n }
                let s = stripHtml(stringValue(item["showname"]))
                return s.isEmpty ? nil : s
            }
            if !names.isEmpty {
                return names.joined(separator: "、")
            }
        }
        if !rawValue.isEmpty {
            let selectList: [[String: Any]]? =
                (obj["selectattr"] as? [String: Any])?["selectitemlist"] as? [[String: Any]]
                ?? obj["options"] as? [[String: Any]]
            if let selectList {
                for opt in selectList {
                    let optVal = stringValue(opt["selectvalue"]).isEmpty
                        ? stringValue(opt["key"])
                        : stringValue(opt["selectvalue"])
                    if optVal == rawValue {
                        let label = stringValue(opt["selectname"]).isEmpty
                            ? stringValue(opt["showname"])
                            : stringValue(opt["selectname"])
                        if !label.isEmpty {
                            return stripHtml(label)
                        }
                    }
                }
            }
        }
        return ""
    }

    private static func extractAttachmentCount(_ obj: [String: Any], rawValue: String) -> Int {
        if let special = obj["specialobj"] as? [String: Any],
           let filedatas = special["filedatas"] as? [[String: Any]]
        {
            return filedatas.count
        }
        guard !rawValue.isEmpty else { return 0 }
        return rawValue
            .split(separator: ",")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
            .count
    }

    // MARK: - Form Session & Linkage

    static func parseFormSession(
        rawFormJson: String,
        linkageChanges: [String: Any]? = nil,
        sessionKey: String? = nil
    ) throws -> OneStopFormSession {
        let root = try decodeJsonObject(rawFormJson, errorMessage: "表单数据解析失败")
        guard let params = root["params"] as? [String: Any] else {
            throw ServiceError.parseError("表单响应缺少 params 参数")
        }
        guard let submitParams = root["submitParams"] as? [String: Any], !submitParams.isEmpty else {
            throw ServiceError.parseError("表单响应缺少 submitParams 提交参数")
        }

        let internalWorkflowId = firstNonEmpty(
            stringValue(params["workflowid"]),
            stringValue(submitParams["workflowid"])
        )
        guard !internalWorkflowId.isEmpty else {
            throw ServiceError.parseError("表单响应缺少内部流程编号")
        }

        let workflowName = firstNonEmpty(stringValue(params["workflowname"]), "一站式服务大厅")
        let requestId = firstNonEmpty(
            stringValue(params["requestid"]),
            stringValue(submitParams["requestid"]),
            "-1"
        )
        let nodeId = firstNonEmpty(
            stringValue(params["nodeid"]),
            stringValue(submitParams["nodeid"])
        )
        let formId = firstNonEmpty(
            stringValue(params["formid"]),
            stringValue(submitParams["formid"]),
            "-38"
        )
        let userId = stringValue(params["f_weaver_belongto_userid"])
        let userType = firstNonEmpty(stringValue(params["f_weaver_belongto_usertype"]), "0")

        let fieldInfoMap = ((root["tableInfo"] as? [String: Any])?["main"] as? [String: Any])?["fieldinfomap"] as? [String: Any]
        let attachFieldInfo = fieldInfoMap?[attachmentFieldId] as? [String: Any]
        let fileAttr = attachFieldInfo?["fileattr"] as? [String: Any]

        let docCategory = firstNonEmpty(
            stringValue(params["docCategory"]),
            stringValue(fileAttr?["docCategory"]),
            defaultDocCategory
        )
        let maxUploadSizeRaw = intValue(fileAttr?["maxUploadSize"]) ?? defaultMaxUploadMb
        let maxUploadSizeMb = maxUploadSizeRaw > 0 ? maxUploadSizeRaw : defaultMaxUploadMb

        var mergedMain = root["maindata"] as? [String: Any] ?? [:]
        if let linkageChanges {
            for (k, v) in linkageChanges {
                mergedMain[k] = v
            }
        }

        func mainFieldValue(_ key: String) -> String {
            guard let fieldObj = mergedMain[key] as? [String: Any] else { return "" }
            return stringValue(fieldObj["value"])
        }

        let initialContact = mainFieldValue(fieldContact)
        let initialTitle = mainFieldValue(fieldTitle)
        let initialDescription = mainFieldValue(fieldDescription)
        let initialAttachments = parseExistingAttachments(mergedMain[fieldAttachment] as? [String: Any])

        let linkageJsonString: String?
        if let linkageChanges,
           let data = try? JSONSerialization.data(withJSONObject: linkageChanges, options: []),
           let str = String(data: data, encoding: .utf8)
        {
            linkageJsonString = str
        } else {
            linkageJsonString = nil
        }

        return OneStopFormSession(
            workflowName: workflowName,
            requestId: requestId,
            internalWorkflowId: internalWorkflowId,
            nodeId: nodeId,
            formId: formId,
            docCategory: docCategory,
            maxUploadSizeMb: maxUploadSizeMb,
            userId: userId,
            userType: userType,
            initialContact: initialContact,
            initialTitle: initialTitle,
            initialDescription: initialDescription,
            initialAttachments: initialAttachments,
            rawFormJson: rawFormJson,
            linkageChangesJson: linkageJsonString,
            sessionKey: sessionKey?.trimmingCharacters(in: .whitespacesAndNewlines).nilIfEmpty
        )
    }

    private static func parseExistingAttachments(_ fieldObj: [String: Any]?) -> [OneStopUploadedFile] {
        guard let fieldObj else { return [] }
        if let special = fieldObj["specialobj"] as? [String: Any],
           let filedatas = special["filedatas"] as? [[String: Any]], !filedatas.isEmpty
        {
            var files: [OneStopUploadedFile] = []
            for (idx, item) in filedatas.enumerated() {
                let fileId = stringValue(item["fileid"]).trimmingCharacters(in: .whitespacesAndNewlines)
                guard !fileId.isEmpty else { continue }
                let imageFileId = stringValue(item["imagefileid"]).trimmingCharacters(in: .whitespacesAndNewlines).nilIfEmpty
                let fileName = firstNonEmpty(
                    stringValue(item["filename"]).trimmingCharacters(in: .whitespacesAndNewlines),
                    "已保存附件 \(idx + 1)"
                )
                let sizeText = stringValue(item["filesize"]).trimmingCharacters(in: .whitespacesAndNewlines)
                files.append(OneStopUploadedFile(
                    fileId: fileId,
                    imageFileId: imageFileId,
                    fileName: fileName,
                    fileSizeText: sizeText
                ))
            }
            if !files.isEmpty { return files }
        }

        let rawIds = stringValue(fieldObj["value"])
            .split(separator: ",")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
        return rawIds.enumerated().map { idx, fileId in
            OneStopUploadedFile(
                fileId: fileId,
                imageFileId: nil,
                fileName: "已保存附件 \(idx + 1)",
                fileSizeText: ""
            )
        }
    }

    static func buildLinkageBody(rawFormJson: String) throws -> [String: String] {
        let root = try decodeJsonObject(rawFormJson, errorMessage: "表单数据解析失败")
        guard let params = root["params"] as? [String: Any] else {
            throw ServiceError.parseError("表单响应缺少 params 参数")
        }
        let maindata = root["maindata"] as? [String: Any] ?? [:]
        let dateVal = stringValue((maindata[fieldDate] as? [String: Any])?["value"]).trimmingCharacters(in: .whitespacesAndNewlines)
        let creatorVal = stringValue((maindata[fieldCreator] as? [String: Any])?["value"]).trimmingCharacters(in: .whitespacesAndNewlines)
        let linkageUUID = stringValue(params["linkageUUID"]).trimmingCharacters(in: .whitespacesAndNewlines)

        guard !dateVal.isEmpty, !creatorVal.isEmpty, !linkageUUID.isEmpty else {
            throw ServiceError.parseError("表单缺少联动触发字段，请重新打开页面后再试")
        }

        var body: [String: String] = [
            "triSource": "2",
            "showAI": "1",
            "linkageid": "114544,114545",
            "triFieldid_114544": "12967",
            "rowIndexStr_114544": "-1",
            "triTableMark_114544": "main",
            "triFieldid_114545": "12966",
            "rowIndexStr_114545": "-1",
            "triTableMark_114545": "main",
            fieldDate: dateVal,
            fieldCreator: creatorVal,
        ]

        let copyKeys = [
            "requestid", "workflowid", "nodeid", "formid", "isbill",
            "linkageUUID", "wfTestStr", "f_weaver_belongto_userid", "f_weaver_belongto_usertype",
        ]
        for key in copyKeys {
            if let val = params[key], !(val is NSNull) {
                body[key] = stringValue(val)
            }
        }
        return body
    }

    static func extractLinkageChanges(_ json: [String: Any]) throws -> [String: Any] {
        let change114544 = (json["assignInfo_114544"] as? [String: Any])?["changeValue"] as? [String: Any] ?? [:]
        let change114545 = (json["assignInfo_114545"] as? [String: Any])?["changeValue"] as? [String: Any] ?? [:]

        let dutyStaff = stringValue((change114544[fieldDutyStaff] as? [String: Any])?["value"]).trimmingCharacters(in: .whitespacesAndNewlines)
        let studentNo = stringValue((change114545[fieldStudentNo] as? [String: Any])?["value"]).trimmingCharacters(in: .whitespacesAndNewlines)

        guard !dutyStaff.isEmpty, !studentNo.isEmpty else {
            throw ServiceError.parseError("学校未返回学工号或值班人员，请重新打开页面后再试")
        }

        var merged: [String: Any] = [:]
        for (k, v) in change114544 { merged[k] = v }
        for (k, v) in change114545 { merged[k] = v }
        return merged
    }

    // MARK: - Attachment Upload Response

    static func parseUploadResponse(_ json: [String: Any], fallbackFileName: String) throws -> OneStopUploadedFile {
        guard let data = json["data"] as? [String: Any] else {
            let msg = firstNonEmpty(
                stripHtml(stringValue(json["msg"])),
                stripHtml(stringValue(json["error"])),
                "图片上传失败，请稍后重试"
            )
            throw ServiceError.parseError(msg)
        }
        let fileId = stringValue(data["fileid"]).trimmingCharacters(in: .whitespacesAndNewlines)
        guard !fileId.isEmpty else {
            throw ServiceError.parseError("学校文档服务未返回附件编号")
        }
        let imageFileId = stringValue(data["imagefileid"]).trimmingCharacters(in: .whitespacesAndNewlines).nilIfEmpty
        let fileName = firstNonEmpty(
            stringValue(data["filename"]).trimmingCharacters(in: .whitespacesAndNewlines),
            fallbackFileName
        )
        let fileSizeText = stringValue(data["filesize"]).trimmingCharacters(in: .whitespacesAndNewlines)
        // 严格丢弃 username、filelink、loadlink 等含个人或令牌字段
        return OneStopUploadedFile(
            fileId: fileId,
            imageFileId: imageFileId,
            fileName: fileName,
            fileSizeText: fileSizeText
        )
    }

    // MARK: - Request Operation (SUBMIT / SAVE / DELETE)

    static func buildRequestOperationBody(
        session: OneStopFormSession,
        mode: OneStopOperationMode,
        contact: String = "",
        title: String = "",
        description: String = "",
        attachmentIds: [String] = []
    ) throws -> [String: String] {
        let root = try decodeJsonObject(session.rawFormJson, errorMessage: "表单上下文异常，请刷新表单")
        guard let params = root["params"] as? [String: Any],
              let submitParams = root["submitParams"] as? [String: Any],
              !submitParams.isEmpty
        else {
            throw ServiceError.parseError("表单上下文缺少提交参数，请刷新表单")
        }

        if mode == .delete {
            guard session.isEditMode else {
                throw ServiceError.parseError("只有已保存的草稿或流程才支持删除")
            }
            var body = stringifyDictionary(submitParams)
            for key in commonSubmitKeys {
                if let val = params[key], !(val is NSNull) {
                    body[key] = stringValue(val)
                }
            }
            body["requestid"] = session.requestId
            body["workflowid"] = session.internalWorkflowId
            body["nodeid"] = session.nodeId
            body["formid"] = session.formId
            body["actiontype"] = "requestOperation"
            body["src"] = "delete"
            return body
        }

        // 安全门控：与 Android & PR #39 对齐
        let validRequestId = session.requestId == "-1" || session.isEditMode
        let openDataVerify = intValue(params["openDataVerify"]) ?? 0
        let selectNextFlow = intValue(params["selectNextFlow"]) ?? 0
        let needconfirm = intValue(params["needconfirm"]) ?? 0
        let isFree = intValue(params["isFree"]) ?? 0
        let detailNum = intValue(root["detailNum"]) ?? 0

        guard validRequestId,
              openDataVerify == 0,
              selectNextFlow == 0,
              needconfirm == 0,
              isFree == 0,
              detailNum == 0
        else {
            throw ServiceError.parseError("当前上报流程需要在学校网页中完成")
        }

        let trimmedContact = contact.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedTitle = title.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedDesc = description.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanAttachIds = attachmentIds
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
        let attachmentValue = cleanAttachIds.joined(separator: ",")

        switch mode {
        case .submit:
            guard !trimmedContact.isEmpty else { throw ServiceError.parseError("请填写联系方式") }
            guard !trimmedTitle.isEmpty else { throw ServiceError.parseError("请填写问题标题") }
            guard !trimmedDesc.isEmpty else { throw ServiceError.parseError("请填写问题描述") }
        case .save:
            guard !trimmedTitle.isEmpty || !trimmedDesc.isEmpty || !cleanAttachIds.isEmpty else {
                throw ServiceError.parseError("请至少填写问题标题、问题描述或上传附件后再保存草稿")
            }
        case .delete:
            break
        }

        // 合并基线字段：maindata + linkageChangesJson
        var baselineFields = root["maindata"] as? [String: Any] ?? [:]
        if let linkageStr = session.linkageChangesJson,
           let linkageObj = try? decodeJsonObject(linkageStr, errorMessage: "")
        {
            for (k, v) in linkageObj {
                baselineFields[k] = v
            }
        }

        var fieldValues: [String: String] = [:]
        for (k, v) in baselineFields {
            if let fieldObj = v as? [String: Any], let raw = fieldObj["value"], !(raw is NSNull) {
                fieldValues[k] = stringValue(raw)
            }
        }

        func baselineValue(_ key: String) -> String {
            guard let fieldObj = baselineFields[key] as? [String: Any],
                  let raw = fieldObj["value"], !(raw is NSNull)
            else { return "" }
            return stringValue(raw)
        }

        // 覆盖用户输入
        fieldValues[fieldContact] = trimmedContact
        fieldValues[fieldTitle] = trimmedTitle
        fieldValues[fieldDescription] = trimmedDesc
        fieldValues[fieldAttachment] = attachmentValue

        // 组装请求体：先放 submitParams，再放主表字段（含系统字段映射），再放公共 params
        var body = stringifyDictionary(submitParams)
        for (k, v) in fieldValues {
            let mappedKey = systemFieldRemap[k] ?? k
            body[mappedKey] = v
        }
        for key in commonSubmitKeys {
            if let val = params[key], !(val is NSNull) {
                body[key] = stringValue(val)
            }
        }

        body["requestid"] = session.requestId
        body["workflowid"] = session.internalWorkflowId
        body["nodeid"] = session.nodeId
        body["formid"] = session.formId
        body["iscreate"] = session.isEditMode ? "0" : "1"
        body["actiontype"] = "requestOperation"
        body["needwfback"] = "1"
        let remarkVal = body["remark"] ?? ""
        body["remark"] = remarkVal
        body["remarkquote"] = remarkVal

        if mode == .submit {
            body["src"] = "submit"
            body["verifyRequiredRange"] = "field-9999,field12978,field12974,field12976,"
        } else {
            body["src"] = "save"
            body["type"] = "save"
            body["closePage"] = "false"
        }

        // 变更字段与非空主表字段计数
        let trackedInputs: [(String, String)] = [
            (fieldContact, trimmedContact),
            (fieldTitle, trimmedTitle),
            (fieldDescription, trimmedDesc),
            (fieldAttachment, attachmentValue),
        ]
        let changedKeys = trackedInputs.compactMap { key, newVal -> String? in
            newVal != baselineValue(key) ? key : nil
        }
        body["existChangeRange"] = changedKeys.joined(separator: ",")
        body["field-10"] = ""
        body["field306578groupnum"] = "0"
        body["field12975groupnum"] = "0"

        var nonEmptyMainCount = 0
        for (k, v) in fieldValues {
            guard k.hasPrefix("field"), !v.isEmpty else { continue }
            let suffix = String(k.dropFirst("field".count))
            if let num = Int(suffix), num > 0 {
                nonEmptyMainCount += 1
            }
        }
        body["mainFieldUnEmptyCount"] = String(nonEmptyMainCount)
        body["detailFieldUnEmptyCount"] = "0"
        return body
    }

    static func parseOperationResult(
        rawBody: String,
        expectedDelete: Bool = false,
        fallbackRequestId: String = ""
    ) -> OneStopOperationResult {
        let trimmed = rawBody.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty,
              let root = try? decodeJsonObject(trimmed, errorMessage: ""),
              let data = root["data"] as? [String: Any]
        else {
            return .unconfirmed
        }

        let opType = stringValue(data["type"]).trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        let resultInfo = data["resultInfo"] as? [String: Any]
        let submitParams = data["submitParams"] as? [String: Any]

        if expectedDelete && (opType == "DELETE" || opType == "SUCCESS") {
            let reqId = firstNonEmpty(
                stringValue(resultInfo?["requestid"]),
                fallbackRequestId
            )
            return .success(requestId: reqId, sessionKey: nil)
        }

        if opType == "SUCCESS" {
            let id = intValue(resultInfo?["requestid"]) ?? intValue(submitParams?["requestid"]) ?? 0
            if id > 0 {
                let sessionKey = stringValue(resultInfo?["sessionkey"]).trimmingCharacters(in: .whitespacesAndNewlines).nilIfEmpty
                return .success(requestId: String(id), sessionKey: sessionKey)
            }
            return .unconfirmed
        }

        if opType == "FAILD" || opType == "FAILED" || opType == "ERROR" {
            let messageInfo = data["messageInfo"] as? [String: Any]
            let rawMsg = firstNonEmpty(
                stringValue(messageInfo?["title"]),
                stringValue(messageInfo?["content"]),
                stringValue(data["msg"]),
                stringValue(root["errorInfo"]),
                "学校未受理该操作，请检查填写内容"
            )
            return .rejected(message: stripHtml(rawMsg))
        }

        return .unconfirmed
    }

    // MARK: - Withdraw

    static func parseWithdrawSettings(_ json: [String: Any], currentNodeId: String) -> OneStopWithdrawSettings {
        let allowType = intValue(json["allowWithdrawalType"]) ?? 0
        let remarkRequired = (intValue(json["remarkRequired"]) ?? 1) == 1
        let recallNodeName = firstNonEmpty(
            stringValue(json["recallNodeName"]).trimmingCharacters(in: .whitespacesAndNewlines),
            "提交人"
        )
        let recallNodeId = stringValue(json["recallNodeId"]).trimmingCharacters(in: .whitespacesAndNewlines)
        let allowNodeIds = stringValue(json["allowWithdrawalNodeids"])
            .split(separator: ",")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }

        let trimmedCurrentNode = currentNodeId.trimmingCharacters(in: .whitespacesAndNewlines)
        let nodeAllowed = allowNodeIds.isEmpty || trimmedCurrentNode.isEmpty || allowNodeIds.contains(trimmedCurrentNode)
        let allowed = (allowType == 1) && nodeAllowed

        let reason: String?
        if allowType != 1 {
            reason = "当前工单状态不支持撤回重填（可能已处理或已回到提交人节点）"
        } else if !nodeAllowed {
            reason = "当前处理节点已不支持撤回"
        } else {
            reason = nil
        }

        return OneStopWithdrawSettings(
            allowed: allowed,
            remarkRequired: remarkRequired,
            recallNodeName: recallNodeName,
            recallNodeId: recallNodeId,
            allowWithdrawalNodeIds: allowNodeIds,
            reasonIfNotAllowed: reason
        )
    }

    static func buildWithdrawHtmlRemark(_ plainRemark: String) -> String {
        let normalized = plainRemark
            .replacingOccurrences(of: "\r\n", with: "\n")
            .replacingOccurrences(of: "\r", with: "\n")
        let lines = normalized.components(separatedBy: "\n")
        return lines.map { line -> String in
            if line.isEmpty {
                return "<p>&nbsp;</p>"
            }
            let escaped = line
                .replacingOccurrences(of: "&", with: "&amp;")
                .replacingOccurrences(of: "<", with: "&lt;")
                .replacingOccurrences(of: ">", with: "&gt;")
                .replacingOccurrences(of: "\"", with: "&quot;")
                .replacingOccurrences(of: "'", with: "&#39;")
            return "<p>\(escaped)</p>"
        }.joined()
    }

    // MARK: - HTML & JSON Helpers

    static func stripHtml(_ raw: String) -> String {
        guard !raw.isEmpty else { return "" }
        var text = raw
        text = text.replacingOccurrences(of: #"(?i)<br\s*/?>"#, with: "\n", options: .regularExpression)
        text = text.replacingOccurrences(of: #"(?i)</p\s*>"#, with: "\n", options: .regularExpression)
        text = text.replacingOccurrences(of: #"<[^>]+>"#, with: "", options: .regularExpression)
        text = text
            .replacingOccurrences(of: "&nbsp;", with: " ")
            .replacingOccurrences(of: "&amp;", with: "&")
            .replacingOccurrences(of: "&lt;", with: "<")
            .replacingOccurrences(of: "&gt;", with: ">")
            .replacingOccurrences(of: "&quot;", with: "\"")
            .replacingOccurrences(of: "&#39;", with: "'")
        text = text.replacingOccurrences(of: #"\n{3,}"#, with: "\n\n", options: .regularExpression)
        return text.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private static func decodeJsonObject(_ raw: String, errorMessage: String) throws -> [String: Any] {
        guard let data = raw.data(using: .utf8),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any]
        else {
            throw ServiceError.parseError(errorMessage.isEmpty ? "门户响应格式异常" : errorMessage)
        }
        return obj
    }

    private static func stringValue(_ raw: Any?) -> String {
        switch raw {
        case let s as String:
            return s
        case let n as NSNumber:
            if CFGetTypeID(n) == CFBooleanGetTypeID() {
                return n.boolValue ? "true" : "false"
            }
            return n.stringValue
        default:
            return ""
        }
    }

    private static func intValue(_ raw: Any?) -> Int? {
        switch raw {
        case let n as NSNumber:
            return n.intValue
        case let s as String:
            return Int(s.trimmingCharacters(in: .whitespacesAndNewlines))
        default:
            return nil
        }
    }

    private static func stringifyDictionary(_ dict: [String: Any]) -> [String: String] {
        var out: [String: String] = [:]
        for (k, v) in dict {
            guard !(v is NSNull) else { continue }
            out[k] = stringValue(v)
        }
        return out
    }

    private static func firstNonEmpty(_ values: String...) -> String {
        for v in values where !v.isEmpty {
            return v
        }
        return ""
    }
}

private extension String {
    nonisolated var nilIfEmpty: String? {
        isEmpty ? nil : self
    }
}
