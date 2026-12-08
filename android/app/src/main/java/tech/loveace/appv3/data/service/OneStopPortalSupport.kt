package tech.loveace.appv3.data.service

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import tech.loveace.appv3.data.model.OneStopFormSession
import tech.loveace.appv3.data.model.OneStopOperationResult
import tech.loveace.appv3.data.model.OneStopQuestionDetail
import tech.loveace.appv3.data.model.OneStopStatusCounts
import tech.loveace.appv3.data.model.OneStopSummaryFilter
import tech.loveace.appv3.data.model.OneStopSummaryPage
import tech.loveace.appv3.data.model.OneStopUploadedFile
import tech.loveace.appv3.data.model.OneStopWithdrawSettings
import tech.loveace.appv3.data.model.UniResponse
import java.io.IOException

private const val ONE_STOP_TAG = "OneStopService"
private const val WORKFLOW_REFERER = "/spa/workflow/static4form/index.html"
private const val CUBE_CARD_REFERER = "/spa/cube/index.html"

private const val PATH_COUNT_DATA = "/api/cube/search/getCountData"
private const val PATH_GET_LIST = "/api/cube/search/getList"
private const val PATH_TABLE_DATAS = "/api/ec/dev/table/datas"
private const val PATH_TABLE_COUNTS = "/api/ec/dev/table/counts"
private const val PATH_CHECK_CARD_RIGHT = "/api/cube/new/card/checkCardRight"
private const val PATH_MAIN_FIELDS = "/api/cube/new/card/mainFields"

private const val PATH_LOAD_FORM = "/api/workflow/reqform/loadForm"
private const val PATH_LINKAGE = "/api/workflow/linkage/reqDataInputResult"
private const val PATH_UPLOAD_DOC = "/api/doc/upload/uploadFile2Doc"
private const val PATH_REQUEST_OP = "/api/workflow/reqform/requestOperation"
private const val PATH_REQUEST_WITHDRAW = "/api/workflow/reqform/requestWithdraw"

/**
 * 加载一站式「问题汇总」第一页（带状态统计与 dataKey）或翻页（复用 dataKey）。
 * 所有响应均不记录正文，仅记录步骤与状态码。
 */
suspend fun PortalService.oneStopSummary(
    filter: OneStopSummaryFilter,
    page: Int,
    existingDataKey: String? = null,
): UniResponse<OneStopSummaryPage> = portalCall("oneStopSummary") {
    resettingSession {
        val uid = ensureSession()
        val client = simpleClient()
        val headers = apiHeaders()

        val dataKey: String
        val counts: OneStopStatusCounts?

        if (page <= 1 || existingDataKey.isNullOrBlank()) {
            val queryForm = OneStopProtocol.buildSummaryQueryForm(userId = uid, filter = filter)
            val pair = coroutineScope {
                val listDeferred = async {
                    val reply = client.post(apiURL(PATH_GET_LIST), formData = queryForm, headers = headers).toReply()
                    Log.d(ONE_STOP_TAG, "summary getList status=${reply.code} bytes=${reply.body.size}")
                    checkHttpStatus(reply, "获取问题列表失败")
                    val json = parseObject(reply.body)
                    val key = OneStopProtocol.paramText(json.opt("datas"))
                    if (key == null || key.length != 32) {
                        throw PortalFailure.ParseError("门户列表响应缺少有效数据键")
                    }
                    key
                }
                val countDeferred = async {
                    runCatching {
                        val reply = client.post(apiURL(PATH_COUNT_DATA), formData = queryForm, headers = headers).toReply()
                        Log.d(ONE_STOP_TAG, "summary getCountData status=${reply.code} bytes=${reply.body.size}")
                        if (reply.code == 200) OneStopProtocol.parseStatusCounts(parseObject(reply.body)) else null
                    }.getOrNull()
                }
                listDeferred.await() to countDeferred.await()
            }
            dataKey = pair.first
            counts = pair.second
        } else {
            dataKey = existingDataKey
            counts = null
        }

        val (rows, total) = coroutineScope {
            val datasDeferred = async {
                val reply = client.post(
                    apiURL(PATH_TABLE_DATAS),
                    formData = mapOf(
                        "dataKey" to dataKey,
                        "current" to page.toString(),
                        "sortParams" to "[]",
                    ),
                    headers = headers,
                ).toReply()
                Log.d(ONE_STOP_TAG, "summary table/datas page=$page status=${reply.code} bytes=${reply.body.size}")
                checkHttpStatus(reply, "加载问题汇总数据失败")
                val json = parsePortalObjectSanitized(reply.body)
                OneStopProtocol.parseSummaryRows(json)
            }
            val totalDeferred = async {
                val reply = client.post(
                    apiURL(PATH_TABLE_COUNTS),
                    formData = mapOf("dataKey" to dataKey),
                    headers = headers,
                ).toReply()
                Log.d(ONE_STOP_TAG, "summary table/counts status=${reply.code} bytes=${reply.body.size}")
                if (reply.code == 200) {
                    OneStopProtocol.paramInt(parseObject(reply.body).opt("count")) ?: 0
                } else {
                    0
                }
            }
            datasDeferred.await() to totalDeferred.await()
        }

        OneStopSummaryPage(
            rows = rows,
            total = if (total > 0) total else rows.size,
            dataKey = dataKey,
            counts = counts,
        )
    }
}

/**
 * 按需加载单条问题详情（`checkCardRight` + `mainFields`）。
 * 严格丢弃服务端返回的隐藏个人字段（field12950/12952/12960/12953），不写日志、不落盘。
 */
suspend fun PortalService.oneStopQuestionDetail(billId: String): UniResponse<OneStopQuestionDetail> =
    portalCall("oneStopQuestionDetail") {
        resettingSession {
            ensureSession()
            val client = simpleClient()
            val headers = apiHeaders(refererPath = CUBE_CARD_REFERER)
            val query = mapOf(
                "type" to "0",
                "modeId" to OneStopProtocol.SUMMARY_MODE_ID,
                "formId" to OneStopProtocol.SUMMARY_FORM_ID,
                "billid" to billId,
                "opentype" to "0",
                "customid" to OneStopProtocol.SUMMARY_CUSTOM_ID,
                "viewfrom" to "fromsearchlist",
            )

            val rightReply = client.get(apiURL(PATH_CHECK_CARD_RIGHT, query), headers = headers).toReply()
            Log.d(ONE_STOP_TAG, "detail checkCardRight status=${rightReply.code} bytes=${rightReply.body.size}")
            checkHttpStatus(rightReply, "检查问题详情权限失败")
            val rightJson = parseObject(rightReply.body)
            if (!rightJson.optBoolean("hasRight", true)) {
                throw PortalFailure.ParseError("当前账号无权查看该问题详情")
            }

            val fieldsReply = client.get(apiURL(PATH_MAIN_FIELDS, query), headers = headers).toReply()
            Log.d(ONE_STOP_TAG, "detail mainFields status=${fieldsReply.code} bytes=${fieldsReply.body.size}")
            checkHttpStatus(fieldsReply, "加载问题详情失败")
            val fieldsJson = parseObject(fieldsReply.body)

            OneStopProtocol.parseQuestionDetail(
                billId = billId,
                checkRightJson = rightJson,
                mainFieldsJson = fieldsJson,
            )
        }
    }

/**
 * 加载新建「问题上报」表单并自动执行初始联动（获取联系方式、学工号与值班人员字段）。
 */
suspend fun PortalService.loadOneStopNewForm(): UniResponse<OneStopFormSession> =
    portalCall("loadOneStopNewForm") {
        resettingSession {
            ensureSession()
            val client = simpleClient()
            val headers = apiHeaders(refererPath = WORKFLOW_REFERER)

            val formReply = client.post(
                apiURL(PATH_LOAD_FORM),
                formData = mapOf("iscreate" to "1", "workflowid" to OneStopProtocol.ENTRY_WORKFLOW_ID),
                headers = headers,
            ).toReply()
            Log.d(ONE_STOP_TAG, "loadForm(new) status=${formReply.code} bytes=${formReply.body.size}")
            checkHttpStatus(formReply, "加载问题上报表单失败")
            val formJsonObj = parseObject(formReply.body)
            val rawForm = formJsonObj.toString()

            val linkageBody = try {
                OneStopProtocol.buildLinkageBody(rawForm)
            } catch (e: IllegalArgumentException) {
                throw PortalFailure.ParseError(e.message ?: "表单联动信息缺失")
            }

            val linkageReply = client.post(
                apiURL(PATH_LINKAGE),
                formData = linkageBody,
                headers = headers,
            ).toReply()
            Log.d(ONE_STOP_TAG, "linkage status=${linkageReply.code} bytes=${linkageReply.body.size}")
            checkHttpStatus(linkageReply, "读取学校表单联动信息失败")
            val linkageJson = parseObject(linkageReply.body)
            val changes = try {
                OneStopProtocol.extractLinkageChanges(linkageJson)
            } catch (e: IllegalArgumentException) {
                throw PortalFailure.ParseError(e.message ?: "表单联动结果异常")
            }

            try {
                OneStopProtocol.parseFormSession(rawFormJson = rawForm, linkageChanges = changes)
            } catch (e: IllegalArgumentException) {
                throw PortalFailure.ParseError(e.message ?: "解析上报表单失败")
            }
        }
    }

/**
 * 从学校服务端恢复已有草稿或已撤回的流程表单（`requestid > 0`）。
 */
suspend fun PortalService.loadOneStopExistingForm(
    requestId: String,
    sessionKey: String? = null,
): UniResponse<OneStopFormSession> = portalCall("loadOneStopExistingForm") {
    resettingSession {
        ensureSession()
        val client = simpleClient()
        val headers = apiHeaders(refererPath = WORKFLOW_REFERER)
        val form = linkedMapOf(
            "requestid" to requestId,
        )
        if (!sessionKey.isNullOrBlank()) {
            form["sessionkey"] = sessionKey
        }
        val reply = client.post(apiURL(PATH_LOAD_FORM), formData = form, headers = headers).toReply()
        Log.d(ONE_STOP_TAG, "loadForm(existing) status=${reply.code} bytes=${reply.body.size}")
        checkHttpStatus(reply, "从学校恢复草稿失败")
        val rawForm = parseObject(reply.body).toString()
        try {
            OneStopProtocol.parseFormSession(rawFormJson = rawForm, sessionKey = sessionKey)
        } catch (e: IllegalArgumentException) {
            throw PortalFailure.ParseError(e.message ?: "该记录当前无法在客户端继续编辑，请到学校门户查看")
        }
    }
}

/**
 * 向学校文档服务上传单个图片附件（返回 `fileid` 用于写入 `field12977`）。
 * 写操作单发不自动重试。
 */
suspend fun PortalService.uploadOneStopAttachment(
    session: OneStopFormSession,
    fileName: String,
    mimeType: String,
    fileBytes: ByteArray,
    localUri: String? = null,
    isFirstUpload: Boolean = false,
): UniResponse<OneStopUploadedFile> = portalCall("uploadOneStopAttachment") {
    resettingSession {
        val uid = ensureSession()
        val client = simpleClient()
        val effectiveUserId = session.userId.ifBlank { uid }
        val query = linkedMapOf(
            "category" to session.docCategory,
            "workflowid" to session.internalWorkflowId,
            "listType" to "list",
            "authStr" to "undefined",
            "authSignatureStr" to "undefined",
            "f_weaver_belongto_userid" to effectiveUserId,
            "f_weaver_belongto_usertype" to session.userType.ifBlank { "0" },
            "wfTestStr" to "",
        )
        val fields = linkedMapOf(
            "name" to fileName,
            "isFirstUploadFile" to if (isFirstUpload) "1" else "0",
            "fieldId" to OneStopProtocol.ATTACHMENT_FIELD_ID,
            "workflowId" to session.internalWorkflowId,
            "secretLevel" to "",
            "ts" to System.currentTimeMillis().toString(),
        )
        val headers = apiHeaders(refererPath = WORKFLOW_REFERER, includeXRequestedWith = false)
        val reply = client.postMultipart(
            url = apiURL(PATH_UPLOAD_DOC, query),
            fields = fields,
            filePartName = "file",
            fileName = fileName,
            fileBytes = fileBytes,
            fileMimeType = mimeType,
            headers = headers,
        ).toReply()
        Log.d(ONE_STOP_TAG, "uploadFile2Doc status=${reply.code} bytes=${reply.body.size}")
        checkHttpStatus(reply, "上传图片附件失败")
        try {
            OneStopProtocol.parseUploadResponse(
                bytes = reply.body,
                fallbackFileName = fileName,
                localUri = localUri,
            )
        } catch (e: Exception) {
            throw PortalFailure.ParseError(e.message ?: "解析附件上传结果失败")
        }
    }
}

/**
 * 正式提交问题工单（单发不自动重试；网络异常或非 200 返回 [OneStopOperationResult.Unconfirmed]）。
 */
suspend fun PortalService.submitOneStopReport(
    session: OneStopFormSession,
    contact: String,
    title: String,
    description: String,
    attachmentIds: List<String>,
): UniResponse<OneStopOperationResult> = executeOneStopOperation(
    step = "submitOneStopReport",
    session = session,
    mode = OneStopProtocol.OperationMode.SUBMIT,
    contact = contact,
    title = title,
    description = description,
    attachmentIds = attachmentIds,
)

/**
 * 保存为学校服务端草稿（`src=save&type=save`；首次返回新 `requestid`，再次保存更新同一条）。
 */
suspend fun PortalService.saveOneStopDraft(
    session: OneStopFormSession,
    contact: String,
    title: String,
    description: String,
    attachmentIds: List<String>,
): UniResponse<OneStopOperationResult> = executeOneStopOperation(
    step = "saveOneStopDraft",
    session = session,
    mode = OneStopProtocol.OperationMode.SAVE,
    contact = contact,
    title = title,
    description = description,
    attachmentIds = attachmentIds,
)

/**
 * 软删除服务端草稿或已撤回的流程（`src=delete`；记录进入学校「流程回收站」）。
 */
suspend fun PortalService.deleteOneStopDraft(
    session: OneStopFormSession,
): UniResponse<OneStopOperationResult> = executeOneStopOperation(
    step = "deleteOneStopDraft",
    session = session,
    mode = OneStopProtocol.OperationMode.DELETE,
)

private suspend fun PortalService.executeOneStopOperation(
    step: String,
    session: OneStopFormSession,
    mode: OneStopProtocol.OperationMode,
    contact: String = "",
    title: String = "",
    description: String = "",
    attachmentIds: List<String> = emptyList(),
): UniResponse<OneStopOperationResult> = withContext(Dispatchers.IO) {
    val body = try {
        OneStopProtocol.buildRequestOperationBody(
            session = session,
            mode = mode,
            contact = contact,
            title = title,
            description = description,
            attachmentIds = attachmentIds,
        )
    } catch (e: IllegalArgumentException) {
        return@withContext UniResponse.failure(e.message ?: "表单校验未通过", retryable = false)
    }

    try {
        ensureSession()
        val client = simpleClient()
        val headers = apiHeaders(refererPath = WORKFLOW_REFERER)
        val reply = client.post(
            apiURL(PATH_REQUEST_OP),
            formData = body,
            headers = headers,
        ).toReply()
        Log.d(ONE_STOP_TAG, "$step status=${reply.code} bytes=${reply.body.size}")
        if (reply.code == 401) {
            clearCachedSession()
            return@withContext UniResponse.failure("门户会话已失效，请重新登录", retryable = false)
        }
        if (reply.code != 200) {
            return@withContext UniResponse.success(OneStopOperationResult.Unconfirmed)
        }
        val result = OneStopProtocol.parseOperationResult(
            bytes = reply.body,
            expectedDelete = mode == OneStopProtocol.OperationMode.DELETE,
            fallbackRequestId = session.requestId,
        )
        UniResponse.success(result)
    } catch (_: IOException) {
        // 写操作网络异常绝不重试：返回 Unconfirmed，提示用户核实学校记录
        Log.w(ONE_STOP_TAG, "$step network error -> unconfirmed")
        UniResponse.success(OneStopOperationResult.Unconfirmed)
    } catch (e: PortalFailure) {
        if (e is PortalFailure.SessionExpired) clearCachedSession()
        UniResponse.failure(e.message ?: "操作失败", retryable = false)
    } catch (e: Exception) {
        Log.w(ONE_STOP_TAG, "$step failed: ${e.javaClass.simpleName}")
        UniResponse.success(OneStopOperationResult.Unconfirmed)
    }
}

/**
 * 查询已提交工单的撤回设置（`requestWithdraw(actionType=getSettings)`）。
 */
suspend fun PortalService.getOneStopWithdrawSettings(
    requestId: String,
    sessionKey: String? = null,
): UniResponse<Pair<OneStopFormSession, OneStopWithdrawSettings>> = portalCall("getOneStopWithdrawSettings") {
    resettingSession {
        val uid = ensureSession()
        val client = simpleClient()
        val headers = apiHeaders(refererPath = WORKFLOW_REFERER)

        // 先加载该工单当前表单上下文以获取最新 nodeid / workflowid / formid
        val loadFormBody = linkedMapOf("requestid" to requestId)
        if (!sessionKey.isNullOrBlank()) loadFormBody["sessionkey"] = sessionKey
        val loadReply = client.post(apiURL(PATH_LOAD_FORM), formData = loadFormBody, headers = headers).toReply()
        Log.d(ONE_STOP_TAG, "withdraw loadForm status=${loadReply.code} bytes=${loadReply.body.size}")
        checkHttpStatus(loadReply, "读取工单状态失败")
        val rawForm = parseObject(loadReply.body).toString()
        val session = try {
            OneStopProtocol.parseFormSession(rawFormJson = rawForm, sessionKey = sessionKey)
        } catch (e: IllegalArgumentException) {
            throw PortalFailure.ParseError(e.message ?: "无法读取该工单上下文")
        }

        val settingsForm = linkedMapOf(
            "requestid" to requestId,
            "workflowid" to session.internalWorkflowId,
            "nodeid" to session.nodeId,
            "formid" to session.formId,
            "isbill" to "1",
            "f_weaver_belongto_userid" to session.userId.ifBlank { uid },
            "f_weaver_belongto_usertype" to session.userType.ifBlank { "0" },
            "languageid" to "7",
            "actionType" to "getSettings",
            "wfTestStr" to "",
        )
        val settingsReply = client.post(
            apiURL(PATH_REQUEST_WITHDRAW),
            formData = settingsForm,
            headers = headers,
        ).toReply()
        Log.d(ONE_STOP_TAG, "withdraw getSettings status=${settingsReply.code} bytes=${settingsReply.body.size}")
        checkHttpStatus(settingsReply, "查询撤回配置失败")
        val settings = OneStopProtocol.parseWithdrawSettings(
            json = parseObject(settingsReply.body),
            currentNodeId = session.nodeId,
        )
        session to settings
    }
}

/**
 * 执行「撤回重填」（`requestWithdraw(actionType=submit)`，将流程拉回提交人节点，不删除工单）。
 * 单发不自动重试。
 */
suspend fun PortalService.withdrawOneStopRequest(
    session: OneStopFormSession,
    plainRemark: String,
    remarkRequired: Boolean,
): UniResponse<Unit> = portalCall("withdrawOneStopRequest") {
    resettingSession {
        val uid = ensureSession()
        val trimmed = plainRemark.trim()
        if (remarkRequired && trimmed.isEmpty()) {
            throw PortalFailure.ParseError("请填写撤回意见")
        }
        val htmlRemark = OneStopProtocol.buildWithdrawHtmlRemark(trimmed.ifEmpty { "撤回" })
        val client = simpleClient()
        val headers = apiHeaders(refererPath = WORKFLOW_REFERER)
        val form = linkedMapOf(
            "requestid" to session.requestId,
            "workflowid" to session.internalWorkflowId,
            "nodeid" to session.nodeId,
            "formid" to session.formId,
            "isbill" to "1",
            "f_weaver_belongto_userid" to session.userId.ifBlank { uid },
            "f_weaver_belongto_usertype" to session.userType.ifBlank { "0" },
            "languageid" to "7",
            "actionType" to "submit",
            "remark" to htmlRemark,
            "wfTestStr" to "",
        )
        val reply = client.post(apiURL(PATH_REQUEST_WITHDRAW), formData = form, headers = headers).toReply()
        Log.d(ONE_STOP_TAG, "withdraw submit status=${reply.code} bytes=${reply.body.size}")
        checkHttpStatus(reply, "撤回请求失败")
        // 若响应包含显式失败标记则抛出，否则视为撤回已受理
        if (reply.body.isNotEmpty()) {
            val text = String(reply.body, Charsets.UTF_8)
            val head = text.take(512).lowercase()
            if (head.contains("<html") || head.contains("login_auth.csp") || head.contains("svpn_name")) {
                throw PortalFailure.SessionExpired
            }
            runCatching { JSONObject(text) }.getOrNull()?.let { json ->
                val data = json.optJSONObject("data")
                val type = OneStopProtocol.paramText(data?.opt("type"))
                    ?: OneStopProtocol.paramText(json.opt("type"))
                val status = OneStopProtocol.paramText(json.opt("status"))
                if (type.equals("FAILD", ignoreCase = true) ||
                    type.equals("FAILED", ignoreCase = true) ||
                    type.equals("ERROR", ignoreCase = true) ||
                    status == "0" || status.equals("false", ignoreCase = true)
                ) {
                    val msg = OneStopProtocol.paramText(data?.optJSONObject("messageInfo")?.opt("title"))
                        ?: OneStopProtocol.paramText(json.opt("message"))
                        ?: OneStopProtocol.paramText(json.opt("errorInfo"))
                        ?: "学校拒绝了撤回操作，请前往门户确认当前工单节点"
                    throw PortalFailure.ParseError(OneStopProtocol.stripHtml(msg))
                }
            }
        }
    }
}

private fun checkHttpStatus(reply: Reply, fallbackMessage: String) {
    if (reply.code == 401) throw PortalFailure.SessionExpired
    if (reply.code != 200) {
        throw PortalFailure.ParseError("$fallbackMessage（HTTP ${reply.code}）")
    }
}

private fun parsePortalObjectSanitized(bytes: ByteArray): JSONObject {
    if (bytes.isEmpty()) throw PortalFailure.EmptyResponse
    val raw = String(bytes, Charsets.UTF_8)
    val sanitized = OneStopProtocol.sanitizeMalformedNullKeys(raw)
    try {
        return JSONObject(sanitized)
    } catch (_: JSONException) {
    }
    val head = raw.take(512).lowercase()
    if (head.contains("<html") || head.contains("login_auth.csp") || head.contains("svpn_name")) {
        throw PortalFailure.SessionExpired
    }
    throw PortalFailure.ParseError("门户汇总数据格式异常")
}
