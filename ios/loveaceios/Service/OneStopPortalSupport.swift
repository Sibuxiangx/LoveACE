import Foundation
import os

private let oneStopLogger = Logger(subsystem: "tech.loveace.loveaceios", category: "OneStop")

extension PortalService {
    private static let portalReferer = "/spa/portal/static/index.html"
    private static let cubeReferer = "/spa/cube/index.html"
    private static let workflowReferer = "/spa/workflow/static4form/index.html"

    // MARK: - 1. Summary List & Status Counts

    func oneStopSummary(
        filter: OneStopSummaryFilter,
        page: Int = 1,
        existingDataKey: String? = nil
    ) async throws -> OneStopSummaryPage {
        do {
            let uid = try await ensureSession()
            let client = try await portalSimpleClient()
            let headers = await apiHeaders(refererPath: Self.portalReferer, includeXRequestedWith: true)

            let targetPage = max(1, page)
            let dataKey: String
            let counts: OneStopStatusCounts?

            if targetPage <= 1 || (existingDataKey?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true) {
                let queryForm = OneStopProtocol.buildSummaryQueryForm(userId: uid, filter: filter)
                async let listCall = client.post(
                    Self.apiURL("/api/cube/search/getList"),
                    formData: queryForm,
                    headers: headers
                )
                async let countCall: (Data, HTTPURLResponse)? = try? await client.post(
                    Self.apiURL("/api/cube/search/getCountData"),
                    formData: queryForm,
                    headers: headers
                )

                let (listData, listResp) = try await listCall
                try checkHttpStatus(listResp)
                let listJson = try Self.parseObject(listData)
                guard let key = jsonText(listJson["datas"]), key.count == 32 else {
                    throw ServiceError.parseError("门户列表响应缺少有效数据键")
                }
                dataKey = key

                if let (countData, countResp) = await countCall,
                   countResp.statusCode == 200,
                   let countJson = try? Self.parseObject(countData)
                {
                    counts = OneStopProtocol.parseStatusCounts(countJson)
                } else {
                    counts = nil
                }
            } else {
                dataKey = existingDataKey!.trimmingCharacters(in: .whitespacesAndNewlines)
                counts = nil
            }

            async let rowsCall = client.post(
                Self.apiURL("/api/ec/dev/table/datas"),
                formData: [
                    "dataKey": dataKey,
                    "current": String(targetPage),
                    "sortParams": "[]",
                ],
                headers: headers
            )
            async let totalCall: (Data, HTTPURLResponse)? = try? await client.post(
                Self.apiURL("/api/ec/dev/table/counts"),
                formData: ["dataKey": dataKey],
                headers: headers
            )

            let (rowsData, rowsResp) = try await rowsCall
            try checkHttpStatus(rowsResp)
            let rowsJson = try parseObjectSanitizingNullKeys(rowsData)
            let rows = OneStopProtocol.parseSummaryRows(rowsJson)

            var total = 0
            if let (totalData, totalResp) = await totalCall,
               totalResp.statusCode == 200,
               let totalJson = try? Self.parseObject(totalData)
            {
                total = jsonInt(totalJson["count"]) ?? 0
            }
            if total <= 0 {
                total = rows.count
            }

            oneStopLogger.info("oneStop summary loaded page=\(targetPage) rows=\(rows.count) total=\(total)")
            return OneStopSummaryPage(rows: rows, total: total, dataKey: dataKey, counts: counts)
        } catch {
            if case ServiceError.sessionExpired = error { clearCachedSession() }
            throw error
        }
    }

    // MARK: - 2. Question Detail (Read-Only, Privacy Allowlisted)

    func oneStopQuestionDetail(billId: String) async throws -> OneStopQuestionDetail {
        do {
            _ = try await ensureSession()
            let client = try await portalSimpleClient()
            let headers = await apiHeaders(refererPath: Self.cubeReferer, includeXRequestedWith: true)

            // 业务 query 放前面，PortalService.apiURL(_:query:) 保证 sf_request_type=fetch 在末位
            let query: [(String, String)] = [
                ("type", "0"),
                ("modeId", OneStopProtocol.summaryModeId),
                ("formId", OneStopProtocol.summaryFormId),
                ("billid", billId),
                ("opentype", "0"),
                ("customid", OneStopProtocol.summaryCustomId),
                ("viewfrom", "fromsearchlist"),
            ]

            let (rightData, rightResp) = try await client.get(
                Self.apiURL("/api/cube/new/card/checkCardRight", query: query),
                headers: headers
            )
            try checkHttpStatus(rightResp)
            let rightJson = try Self.parseObject(rightData)
            if let hasRight = rightJson["hasRight"] as? Bool, !hasRight {
                throw ServiceError.parseError("当前账号无权查看该问题详情")
            }
            let hasEditRight = (rightJson["hasEditRight"] as? Bool) ?? false
            let hasDeleteRight = (rightJson["hasDeleteRight"] as? Bool) ?? false

            let (fieldsData, fieldsResp) = try await client.get(
                Self.apiURL("/api/cube/new/card/mainFields", query: query),
                headers: headers
            )
            try checkHttpStatus(fieldsResp)
            let fieldsJson = try Self.parseObject(fieldsData)

            return OneStopProtocol.parseQuestionDetail(
                billId: billId,
                hasEditRight: hasEditRight,
                hasDeleteRight: hasDeleteRight,
                mainFieldsJson: fieldsJson
            )
        } catch {
            if case ServiceError.sessionExpired = error { clearCachedSession() }
            throw error
        }
    }

    // MARK: - 3. Load New & Existing Forms

    func loadOneStopNewForm() async throws -> OneStopFormSession {
        do {
            _ = try await ensureSession()
            let client = try await portalSimpleClient()
            let headers = await apiHeaders(refererPath: Self.workflowReferer, includeXRequestedWith: true)

            let (formData, formResp) = try await client.post(
                Self.apiURL("/api/workflow/reqform/loadForm"),
                formData: [
                    "iscreate": "1",
                    "workflowid": OneStopProtocol.entryWorkflowId,
                ],
                headers: headers
            )
            try checkHttpStatus(formResp)
            _ = try Self.parseObject(formData)
            let rawFormJson = String(decoding: formData, as: UTF8.self)

            let linkageBody = try OneStopProtocol.buildLinkageBody(rawFormJson: rawFormJson)
            let (linkageData, linkageResp) = try await client.post(
                Self.apiURL("/api/workflow/linkage/reqDataInputResult"),
                formData: linkageBody,
                headers: headers
            )
            try checkHttpStatus(linkageResp)
            let linkageJson = try Self.parseObject(linkageData)
            let linkageChanges = try OneStopProtocol.extractLinkageChanges(linkageJson)

            return try OneStopProtocol.parseFormSession(
                rawFormJson: rawFormJson,
                linkageChanges: linkageChanges,
                sessionKey: nil
            )
        } catch {
            if case ServiceError.sessionExpired = error { clearCachedSession() }
            throw error
        }
    }

    func loadOneStopExistingForm(
        requestId: String,
        sessionKey: String? = nil
    ) async throws -> OneStopFormSession {
        do {
            _ = try await ensureSession()
            let client = try await portalSimpleClient()
            let headers = await apiHeaders(refererPath: Self.workflowReferer, includeXRequestedWith: true)

            var form: [String: String] = ["requestid": requestId]
            if let key = sessionKey?.trimmingCharacters(in: .whitespacesAndNewlines), !key.isEmpty {
                form["sessionkey"] = key
            }

            let (formData, formResp) = try await client.post(
                Self.apiURL("/api/workflow/reqform/loadForm"),
                formData: form,
                headers: headers
            )
            try checkHttpStatus(formResp)
            _ = try Self.parseObject(formData)
            let rawFormJson = String(decoding: formData, as: UTF8.self)

            return try OneStopProtocol.parseFormSession(
                rawFormJson: rawFormJson,
                linkageChanges: nil,
                sessionKey: sessionKey
            )
        } catch {
            if case ServiceError.sessionExpired = error { clearCachedSession() }
            throw error
        }
    }

    // MARK: - 4. Attachment Upload (Single-Shot, No Auto-Retry)

    func uploadOneStopAttachment(
        session: OneStopFormSession,
        fileName: String,
        mimeType: String,
        fileData: Data,
        isFirstUpload: Bool
    ) async throws -> OneStopUploadedFile {
        do {
            let uid = try await ensureSession()
            let client = try await portalSimpleClient()
            // 文档上传接口不发送 X-Requested-With，依赖同源 Cookie + workflow Referer + sdp-app-session
            let headers = await apiHeaders(refererPath: Self.workflowReferer, includeXRequestedWith: false)

            let effectiveUserId = session.userId.isEmpty ? uid : session.userId
            let effectiveUserType = session.userType.isEmpty ? "0" : session.userType

            // 业务 query 在前，PortalService.apiURL(_:query:) 保证 sf_request_type=fetch 在末位
            let query: [(String, String)] = [
                ("category", session.docCategory),
                ("workflowid", session.internalWorkflowId),
                ("listType", "list"),
                ("authStr", "undefined"),
                ("authSignatureStr", "undefined"),
                ("f_weaver_belongto_userid", effectiveUserId),
                ("f_weaver_belongto_usertype", effectiveUserType),
                ("wfTestStr", ""),
            ]
            let url = Self.apiURL("/api/doc/upload/uploadFile2Doc", query: query)

            let tsMillis = String(Int64(Date().timeIntervalSince1970 * 1000))
            let fields: [(name: String, value: String)] = [
                ("name", fileName),
                ("isFirstUploadFile", isFirstUpload ? "1" : "0"),
                ("fieldId", OneStopProtocol.attachmentFieldId),
                ("workflowId", session.internalWorkflowId),
                ("secretLevel", ""),
                ("ts", tsMillis),
            ]

            let (respData, resp) = try await client.postMultipart(
                url,
                fields: fields,
                fileFieldName: "file",
                fileName: fileName,
                mimeType: mimeType,
                fileData: fileData,
                headers: headers
            )
            try checkHttpStatus(resp)
            let json = try Self.parseObject(respData)
            let uploaded = try OneStopProtocol.parseUploadResponse(json, fallbackFileName: fileName)
            oneStopLogger.info("oneStop attachment uploaded bytes=\(fileData.count)")
            return uploaded
        } catch {
            if case ServiceError.sessionExpired = error { clearCachedSession() }
            throw error
        }
    }

    // MARK: - 5. Submit / Save Draft / Soft-Delete (Single-Shot, No Auto-Retry)

    func submitOneStopReport(
        session: OneStopFormSession,
        contact: String,
        title: String,
        description: String,
        attachmentIds: [String]
    ) async throws -> OneStopOperationResult {
        try await executeOneStopOperation(
            session: session,
            mode: .submit,
            contact: contact,
            title: title,
            description: description,
            attachmentIds: attachmentIds
        )
    }

    func saveOneStopDraft(
        session: OneStopFormSession,
        contact: String,
        title: String,
        description: String,
        attachmentIds: [String]
    ) async throws -> OneStopOperationResult {
        try await executeOneStopOperation(
            session: session,
            mode: .save,
            contact: contact,
            title: title,
            description: description,
            attachmentIds: attachmentIds
        )
    }

    func deleteOneStopDraft(session: OneStopFormSession) async throws -> OneStopOperationResult {
        try await executeOneStopOperation(
            session: session,
            mode: .delete,
            contact: "",
            title: "",
            description: "",
            attachmentIds: []
        )
    }

    private func executeOneStopOperation(
        session: OneStopFormSession,
        mode: OneStopOperationMode,
        contact: String,
        title: String,
        description: String,
        attachmentIds: [String]
    ) async throws -> OneStopOperationResult {
        // 先完成本地校验与安全门控，未发请求前发现问题直接抛出明确错误
        let body = try OneStopProtocol.buildRequestOperationBody(
            session: session,
            mode: mode,
            contact: contact,
            title: title,
            description: description,
            attachmentIds: attachmentIds
        )

        _ = try await ensureSession()
        let client = try await portalSimpleClient()
        let headers = await apiHeaders(refererPath: Self.workflowReferer, includeXRequestedWith: true)

        // 写操作严禁自动重试；任何网络中断或非 200 响应均返回 .unconfirmed，防止重复建单
        do {
            let (data, resp) = try await client.post(
                Self.apiURL("/api/workflow/reqform/requestOperation"),
                formData: body,
                headers: headers
            )
            if resp.statusCode == 401 {
                clearCachedSession()
                throw ServiceError.sessionExpired
            }
            guard resp.statusCode == 200 else {
                oneStopLogger.warning("oneStop requestOperation non-200 status=\(resp.statusCode)")
                return .unconfirmed
            }
            let text = String(decoding: data, as: UTF8.self)
            if OneStopProtocol.isHtmlOrVpnLoginPage(text) {
                clearCachedSession()
                throw ServiceError.sessionExpired
            }
            return OneStopProtocol.parseOperationResult(
                rawBody: text,
                expectedDelete: mode == .delete,
                fallbackRequestId: session.requestId
            )
        } catch let serviceError as ServiceError {
            if case .sessionExpired = serviceError { clearCachedSession() }
            throw serviceError
        } catch {
            oneStopLogger.warning("oneStop requestOperation transport failure -> unconfirmed")
            return .unconfirmed
        }
    }

    // MARK: - 6. Withdraw (Settings & Single-Shot Submit)

    func getOneStopWithdrawSettings(
        requestId: String,
        sessionKey: String? = nil
    ) async throws -> (session: OneStopFormSession, settings: OneStopWithdrawSettings) {
        do {
            let uid = try await ensureSession()
            let session = try await loadOneStopExistingForm(requestId: requestId, sessionKey: sessionKey)
            let client = try await portalSimpleClient()
            let headers = await apiHeaders(refererPath: Self.workflowReferer, includeXRequestedWith: true)

            let form: [String: String] = [
                "requestid": session.requestId,
                "workflowid": session.internalWorkflowId,
                "nodeid": session.nodeId,
                "formid": session.formId,
                "isbill": "1",
                "f_weaver_belongto_userid": session.userId.isEmpty ? uid : session.userId,
                "f_weaver_belongto_usertype": session.userType.isEmpty ? "0" : session.userType,
                "languageid": "7",
                "actionType": "getSettings",
                "wfTestStr": "",
            ]

            let (data, resp) = try await client.post(
                Self.apiURL("/api/workflow/reqform/requestWithdraw"),
                formData: form,
                headers: headers
            )
            try checkHttpStatus(resp)
            let json = try Self.parseObject(data)
            let settings = OneStopProtocol.parseWithdrawSettings(json, currentNodeId: session.nodeId)
            return (session, settings)
        } catch {
            if case ServiceError.sessionExpired = error { clearCachedSession() }
            throw error
        }
    }

    func withdrawOneStopRequest(
        session: OneStopFormSession,
        plainRemark: String,
        remarkRequired: Bool
    ) async throws {
        let trimmed = plainRemark.trimmingCharacters(in: .whitespacesAndNewlines)
        if remarkRequired && trimmed.isEmpty {
            throw ServiceError.parseError("请填写撤回意见")
        }

        do {
            let uid = try await ensureSession()
            let client = try await portalSimpleClient()
            let headers = await apiHeaders(refererPath: Self.workflowReferer, includeXRequestedWith: true)

            let htmlRemark = OneStopProtocol.buildWithdrawHtmlRemark(trimmed.isEmpty ? "撤回" : trimmed)
            let form: [String: String] = [
                "requestid": session.requestId,
                "workflowid": session.internalWorkflowId,
                "nodeid": session.nodeId,
                "formid": session.formId,
                "isbill": "1",
                "f_weaver_belongto_userid": session.userId.isEmpty ? uid : session.userId,
                "f_weaver_belongto_usertype": session.userType.isEmpty ? "0" : session.userType,
                "languageid": "7",
                "actionType": "submit",
                "wfTestStr": "",
                "remark": htmlRemark,
            ]

            let (data, resp) = try await client.post(
                Self.apiURL("/api/workflow/reqform/requestWithdraw"),
                formData: form,
                headers: headers
            )
            try checkHttpStatus(resp)

            let text = String(decoding: data, as: UTF8.self).trimmingCharacters(in: .whitespacesAndNewlines)
            guard !text.isEmpty else { return }
            if OneStopProtocol.isHtmlOrVpnLoginPage(text) {
                throw ServiceError.sessionExpired
            }
            if let json = try? JSONSerialization.jsonObject(with: Data(text.utf8)) as? [String: Any] {
                let dataObj = json["data"] as? [String: Any]
                let opType = (jsonText(dataObj?["type"]) ?? jsonText(json["type"]) ?? "").uppercased()
                let statusStr = (jsonText(json["status"]) ?? "").lowercased()
                let isFailed = opType == "FAILD" || opType == "FAILED" || opType == "ERROR"
                    || statusStr == "0" || statusStr == "false"
                if isFailed {
                    let msgInfo = dataObj?["messageInfo"] as? [String: Any]
                    let msg = jsonText(msgInfo?["title"])
                        ?? jsonText(msgInfo?["content"])
                        ?? jsonText(json["message"])
                        ?? jsonText(json["msg"])
                        ?? jsonText(json["errorInfo"])
                        ?? "学校拒绝了撤回操作，请前往门户确认当前工单节点"
                    throw ServiceError.parseError(OneStopProtocol.stripHtml(msg))
                }
            }
        } catch {
            if case ServiceError.sessionExpired = error { clearCachedSession() }
            throw error
        }
    }

    // MARK: - Private Helpers

    private func checkHttpStatus(_ response: HTTPURLResponse) throws {
        if response.statusCode == 401 {
            throw ServiceError.sessionExpired
        }
        guard (200...299).contains(response.statusCode) else {
            throw ServiceError.parseError("门户请求失败（HTTP \(response.statusCode)）")
        }
    }

    private func parseObjectSanitizingNullKeys(_ data: Data) throws -> [String: Any] {
        let raw = String(decoding: data, as: UTF8.self)
        let sanitized = OneStopProtocol.sanitizeMalformedNullKeys(raw)
        return try Self.parseObject(Data(sanitized.utf8))
    }
}
