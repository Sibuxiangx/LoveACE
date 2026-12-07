package tech.loveace.appv3.data.service

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import tech.loveace.appv3.data.model.OneStopFormSession
import tech.loveace.appv3.data.model.OneStopOperationResult
import tech.loveace.appv3.data.model.OneStopQuestionDetail
import tech.loveace.appv3.data.model.OneStopQuestionStatus
import tech.loveace.appv3.data.model.OneStopStatusCounts
import tech.loveace.appv3.data.model.OneStopSummaryFilter
import tech.loveace.appv3.data.model.OneStopSummaryRow
import tech.loveace.appv3.data.model.OneStopUploadedFile
import tech.loveace.appv3.data.model.OneStopWithdrawSettings

/**
 * 一站式服务中心纯协议编解码与容错解析工具（无网络/Android 依赖，便于全覆盖单测）。
 */
internal object OneStopProtocol {

    const val ENTRY_WORKFLOW_ID = "4025"
    const val SUMMARY_CUSTOM_ID = "1501"
    const val SUMMARY_MODE_ID = "2001"
    const val SUMMARY_FORM_ID = "-37"
    const val SUMMARY_PAGE_SIZE = 10
    const val ATTACHMENT_FIELD_ID = "12977"
    const val DEFAULT_MAX_UPLOAD_MB = 200

    private const val FIELD_TITLE = "field12974"
    private const val FIELD_DESCRIPTION = "field12976"
    private const val FIELD_ATTACHMENT = "field12977"
    private const val FIELD_CONTACT = "field12978"
    private const val FIELD_DATE = "field12967"
    private const val FIELD_CREATOR = "field12966"
    private const val FIELD_DUTY_STAFF = "field306578"
    private const val FIELD_STUDENT_NO = "field12968"

    /** 详情接口允许读取的非个人展示字段白名单（隐藏个人字段 12950/12952/12960/12953 永不读取） */
    private val ALLOWED_DETAIL_FIELD_NAMES = setOf(
        "gdbh", "bt", "wtfsrq", "wtms", "fj",
        "clr", "wtclrszbm", "gdzt", "sfjj", "clqk", "xgfj",
    )

    private val SYSTEM_FIELD_NAMES = mapOf(
        "field-1" to "requestname",
        "field-2" to "requestlevel",
        "field-3" to "messageType",
        "field-5" to "chatsType",
    )

    private val COMMON_SUBMIT_KEYS = listOf(
        "signatureAttributesStr",
        "signatureSecretKey",
        "wfTestStr",
        "f_weaver_belongto_userid",
        "f_weaver_belongto_usertype",
        "selectNextFlow",
        "openDataVerify",
    )

    private val LINKAGE_COMMON_KEYS = listOf(
        "requestid",
        "workflowid",
        "nodeid",
        "formid",
        "isbill",
        "linkageUUID",
        "wfTestStr",
        "f_weaver_belongto_userid",
        "f_weaver_belongto_usertype",
    )

    /**
     * 修复 e-cology `table/datas` 响应中的非法裸键 `null:`（仅在 JSON 字符串字面量外处理）。
     * 示例：`{"sqsj":"2026-12-07",null:""}` -> `{"sqsj":"2026-12-07","null":""}`
     */
    fun sanitizeMalformedNullKeys(raw: String): String {
        if (!raw.contains("null")) return raw
        val n = raw.length
        val out = StringBuilder(n + 16)
        var i = 0
        var inString = false
        var escaped = false

        while (i < n) {
            val c = raw[i]
            if (inString) {
                out.append(c)
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
                i++
                continue
            }

            if (c == '"') {
                inString = true
                out.append(c)
                i++
                continue
            }

            if (c == '{' || c == ',') {
                out.append(c)
                i++
                val wsStart = i
                while (i < n && raw[i].isJsonWhitespace()) i++
                if (i + 4 <= n && raw.regionMatches(i, "null", 0, 4)) {
                    var afterNull = i + 4
                    while (afterNull < n && raw[afterNull].isJsonWhitespace()) afterNull++
                    if (afterNull < n && raw[afterNull] == ':') {
                        out.append(raw, wsStart, i)
                        out.append("\"null\"")
                        i += 4
                        continue
                    }
                }
                out.append(raw, wsStart, i)
                continue
            }

            out.append(c)
            i++
        }
        return out.toString()
    }

    /** 构造问题汇总查询（getCountData / getList）表单体 */
    fun buildSummaryQueryForm(
        userId: String,
        filter: OneStopSummaryFilter,
        windowWidth: String = "390",
    ): Map<String, String> {
        val trimmedTitle = filter.title.trim()
        val hasQuickFilter = trimmedTitle.isNotEmpty() || filter.status != null || filter.time != tech.loveace.appv3.data.model.OneStopTimeFilter.ALL
        val base = linkedMapOf(
            "12951" to filter.time.code,
            "customid" to SUMMARY_CUSTOM_ID,
            "hrmResourceID" to userId,
            "menuIds" to "-40,-14",
            "menuPathIds" to "-40,-1007,-12,-14",
            "guid" to "search",
            "displayType" to "",
            "isTempSearch" to "",
            "windowWidth" to windowWidth,
            "isTreeType" to "",
        )
        if (hasQuickFilter) {
            base["12961"] = trimmedTitle
            base["12964"] = filter.status?.code.orEmpty()
            base["306076"] = ""
            base["isQuickSearch"] = "1"
            base["groupValue"] = "all"
            base["isOnlyQuick"] = "1"
        } else {
            base["canIsQuickSearch"] = "1"
            base["isNewTableSearch"] = "1"
        }
        return base
    }

    /** 解析 `getCountData` 状态统计（按名称匹配，避免混淆统计 id 与检索值） */
    fun parseStatusCounts(json: JSONObject): OneStopStatusCounts {
        val arr = json.optJSONArray("countData") ?: return OneStopStatusCounts()
        var pending = 0
        var processing = 0
        var resolved = 0
        for (idx in 0 until arr.length()) {
            val item = arr.optJSONObject(idx) ?: continue
            val name = paramText(item.opt("name")).orEmpty().trim()
            val id = paramText(item.opt("id")).orEmpty().trim()
            val count = paramInt(item.opt("countnum")) ?: 0
            when {
                name.contains("待处理") || (name.isEmpty() && id == "1") -> pending = count
                name.contains("处理中") || (name.isEmpty() && id == "2") -> processing = count
                name.contains("已解决") || (name.isEmpty() && id == "3") -> resolved = count
            }
        }
        return OneStopStatusCounts(pending = pending, processing = processing, resolved = resolved)
    }

    /** 解析 `table/datas` 列表行（优先使用原始 dbField，不解析 *span HTML） */
    fun parseSummaryRows(json: JSONObject): List<OneStopSummaryRow> {
        val columns = json.optJSONArray("columns")
        val titleToDbField = mutableMapOf<String, String>()
        if (columns != null) {
            for (i in 0 until columns.length()) {
                val col = columns.optJSONObject(i) ?: continue
                val title = paramText(col.opt("title"))?.trim()
                val dbField = paramText(col.opt("dbField"))?.trim()
                if (!title.isNullOrEmpty() && !dbField.isNullOrEmpty()) {
                    titleToDbField[title] = dbField
                }
            }
        }

        val datas = json.optJSONArray("datas") ?: return emptyList()
        val rows = ArrayList<OneStopSummaryRow>(datas.length())
        for (i in 0 until datas.length()) {
            val row = datas.optJSONObject(i) ?: continue
            fun readField(primaryDbField: String, columnTitle: String, fallbackSpanKey: String? = null): String {
                val mapped = titleToDbField[columnTitle]
                val raw = paramText(row.opt(primaryDbField))?.takeIf { it.isNotBlank() }
                    ?: mapped?.let { paramText(row.opt(it)) }?.takeIf { it.isNotBlank() }
                    ?: fallbackSpanKey?.let { stripHtml(paramText(row.opt(it)).orEmpty()) }?.takeIf { it.isNotBlank() }
                return raw?.trim().orEmpty()
            }

            val id = paramText(row.opt("id"))?.takeIf { it.isNotBlank() }
                ?: readField("id", "数据ID").takeIf { it.isNotBlank() }
                ?: "row-$i"
            val title = readField("bt", "问题标题", "btspan")
            val ticketNumber = readField("gdbh", "工单编号", "gdbhspan")
            val submittedDate = readField("sqsj", "提交时间", "sqsjspan")
            val gdztRaw = readField("gdzt", "工单状态")
            val gdztSpan = stripHtml(paramText(row.opt("gdztspan")).orEmpty())
            val status = OneStopQuestionStatus.fromCode(gdztRaw)
                ?: OneStopQuestionStatus.fromLabel(gdztSpan)
            val statusText = status?.label ?: gdztSpan.ifBlank { gdztRaw.ifBlank { "未知状态" } }
            val department = readField("wtclrszbm", "问题处理部门", "wtclrszbmspan")
            val handler = readField("clr", "处理人", "clrspan")
            val handledDate = readField("qwjjrq", "处理时间", "qwjjrqspan")
            val resolvedRaw = readField("sfjj", "是否解决")
            val resolvedSpan = stripHtml(paramText(row.opt("sfjjspan")).orEmpty())
            val resolvedFlag = when {
                resolvedRaw == "1" -> "已解决"
                resolvedSpan.isNotBlank() -> resolvedSpan
                else -> ""
            }
            val handlingSummary = stripHtml(readField("clqk", "处理情况", "clqkspan"))

            rows += OneStopSummaryRow(
                id = id,
                title = title.ifBlank { "未命名问题" },
                ticketNumber = ticketNumber,
                submittedDate = submittedDate,
                status = status,
                statusText = statusText,
                department = department,
                handler = handler,
                handledDate = handledDate,
                resolvedFlag = resolvedFlag,
                handlingSummary = handlingSummary,
            )
        }
        return rows
    }

    /**
     * 解析工单详情：严格只提取白名单非个人字段，
     * 服务端隐藏个人字段（field12950/12952/12960/12953）不读取、不映射。
     */
    fun parseQuestionDetail(
        billId: String,
        checkRightJson: JSONObject,
        mainFieldsJson: JSONObject,
    ): OneStopQuestionDetail {
        val hasEditRight = checkRightJson.optBoolean("hasEditRight", false)
        val hasDeleteRight = checkRightJson.optBoolean("hasDeleteRight", false)

        val byName = mutableMapOf<String, FieldEntry>()
        val fieldsRaw = mainFieldsJson.opt("fields")
            ?: mainFieldsJson.optJSONObject("data")?.opt("fields")

        fun ingest(keyHint: String?, obj: JSONObject) {
            val fieldName = (paramText(obj.opt("fieldname"))
                ?: paramText(obj.opt("fieldName"))
                ?: paramText(obj.opt("dbField"))
                ?: "").trim().lowercase()
            val fieldId = (paramText(obj.opt("fieldid")) ?: keyHint.orEmpty()).trim().lowercase()
            // 显式屏蔽隐藏个人字段
            if (fieldId in setOf("12950", "field12950", "12952", "field12952", "12960", "field12960", "12953", "field12953")) {
                return
            }
            val canonicalName = fieldName.ifEmpty {
                when (fieldId) {
                    "12962", "field12962" -> "gdbh"
                    "12961", "field12961" -> "bt"
                    "12955", "field12955" -> "wtfsrq"
                    "12958", "field12958" -> "wtms"
                    "12959", "field12959" -> "fj"
                    "306084", "field306084" -> "clr"
                    "306076", "field306076" -> "wtclrszbm"
                    "12964", "field12964" -> "gdzt"
                    "31506", "field31506" -> "sfjj"
                    "31507", "field31507" -> "clqk"
                    "31508", "field31508" -> "xgfj"
                    else -> ""
                }
            }
            if (canonicalName !in ALLOWED_DETAIL_FIELD_NAMES) return

            val value = paramText(obj.opt("value")).orEmpty().trim()
            val showName = extractDisplayValue(obj)
            val attachmentCount = extractAttachmentCount(obj, value)
            byName[canonicalName] = FieldEntry(
                rawValue = value,
                displayValue = showName,
                attachmentCount = attachmentCount,
            )
        }

        when (fieldsRaw) {
            is JSONObject -> {
                val keys = fieldsRaw.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = fieldsRaw.optJSONObject(k) ?: continue
                    ingest(k, v)
                }
            }
            is JSONArray -> {
                for (i in 0 until fieldsRaw.length()) {
                    val v = fieldsRaw.optJSONObject(i) ?: continue
                    ingest(null, v)
                }
            }
        }

        val statusEntry = byName["gdzt"]
        val status = OneStopQuestionStatus.fromCode(statusEntry?.rawValue)
            ?: OneStopQuestionStatus.fromLabel(statusEntry?.displayValue)
        val statusText = status?.label
            ?: statusEntry?.displayValue?.takeIf { it.isNotBlank() }
            ?: statusEntry?.rawValue?.takeIf { it.isNotBlank() }
            ?: "未知状态"

        val resolvedEntry = byName["sfjj"]
        val resolvedText = when {
            resolvedEntry == null -> ""
            resolvedEntry.displayValue.isNotBlank() -> resolvedEntry.displayValue
            resolvedEntry.rawValue == "1" -> "已解决"
            else -> ""
        }

        return OneStopQuestionDetail(
            billId = billId,
            ticketNumber = byName["gdbh"]?.bestText().orEmpty(),
            title = byName["bt"]?.bestText().orEmpty().ifBlank { "未命名问题" },
            occurredDate = byName["wtfsrq"]?.bestText().orEmpty(),
            description = stripHtml(byName["wtms"]?.bestText().orEmpty()),
            attachmentCount = byName["fj"]?.attachmentCount ?: 0,
            handler = byName["clr"]?.bestText().orEmpty(),
            department = byName["wtclrszbm"]?.bestText().orEmpty(),
            status = status,
            statusText = statusText,
            resolvedText = resolvedText,
            handlingSummary = stripHtml(byName["clqk"]?.bestText().orEmpty()),
            replyAttachmentCount = byName["xgfj"]?.attachmentCount ?: 0,
            hasEditRight = hasEditRight,
            hasDeleteRight = hasDeleteRight,
        )
    }

    /** 解析 `loadForm`（+ 可选联动结果）为表单会话对象 */
    fun parseFormSession(
        rawFormJson: String,
        linkageChanges: JSONObject? = null,
        sessionKey: String? = null,
    ): OneStopFormSession {
        val root = JSONObject(rawFormJson)
        val params = root.optJSONObject("params")
            ?: throw IllegalArgumentException("门户响应缺少表单参数")
        val submitParams = root.optJSONObject("submitParams")
        if (submitParams == null || submitParams.length() == 0) {
            throw IllegalArgumentException("门户响应缺少提交参数，请重新打开表单")
        }

        val workflowName = paramText(params.opt("workflowname"))?.takeIf { it.isNotBlank() }
            ?: "一站式服务大厅"
        val requestId = paramText(params.opt("requestid"))
            ?: paramText(submitParams.opt("requestid"))
            ?: "-1"
        val internalWorkflowId = paramText(params.opt("workflowid"))
            ?: paramText(submitParams.opt("workflowid"))
            ?: throw IllegalArgumentException("门户响应缺少内部流程编号")
        val nodeId = paramText(params.opt("nodeid"))
            ?: paramText(submitParams.opt("nodeid"))
            ?: ""
        val formId = paramText(params.opt("formid"))
            ?: paramText(submitParams.opt("formid"))
            ?: "-38"
        val userId = paramText(params.opt("f_weaver_belongto_userid")).orEmpty()
        val userType = paramText(params.opt("f_weaver_belongto_usertype")) ?: "0"

        val field12977Meta = root.optJSONObject("tableInfo")
            ?.optJSONObject("main")
            ?.optJSONObject("fieldinfomap")
            ?.optJSONObject(ATTACHMENT_FIELD_ID)
        val fileAttr = field12977Meta?.optJSONObject("fileattr")
        val docCategory = paramText(params.opt("docCategory"))?.takeIf { it.isNotBlank() }
            ?: paramText(fileAttr?.opt("docCategory"))?.takeIf { it.isNotBlank() }
            ?: ",,3041"
        val maxUploadSizeMb = paramInt(fileAttr?.opt("maxUploadSize"))?.takeIf { it > 0 }
            ?: DEFAULT_MAX_UPLOAD_MB

        val mainData = root.optJSONObject("maindata") ?: JSONObject()
        fun fieldVal(fieldKey: String): String {
            val fromLinkage = linkageChanges?.optJSONObject(fieldKey)?.let { paramText(it.opt("value")) }
            if (!fromLinkage.isNullOrBlank()) return fromLinkage
            return mainData.optJSONObject(fieldKey)?.let { paramText(it.opt("value")) }.orEmpty()
        }

        val initialAttachments = parseExistingAttachments(mainData.optJSONObject(FIELD_ATTACHMENT))

        return OneStopFormSession(
            workflowName = workflowName,
            requestId = requestId,
            internalWorkflowId = internalWorkflowId,
            nodeId = nodeId,
            formId = formId,
            docCategory = docCategory,
            maxUploadSizeMb = maxUploadSizeMb,
            userId = userId,
            userType = userType,
            initialContact = fieldVal(FIELD_CONTACT),
            initialTitle = fieldVal(FIELD_TITLE),
            initialDescription = fieldVal(FIELD_DESCRIPTION),
            initialAttachments = initialAttachments,
            rawFormJson = rawFormJson,
            linkageChangesJson = linkageChanges?.toString(),
            sessionKey = sessionKey,
        )
    }

    /** 构造 `reqDataInputResult` 联动请求表单体 */
    fun buildLinkageBody(rawFormJson: String): Map<String, String> {
        val root = JSONObject(rawFormJson)
        val common = root.optJSONObject("params")
            ?: throw IllegalArgumentException("学校表单缺少参数，请重新打开页面")
        val initial = root.optJSONObject("maindata")
            ?: throw IllegalArgumentException("学校表单缺少初始数据，请重新打开页面")

        val date = paramText(initial.optJSONObject(FIELD_DATE)?.opt("value"))
        val creator = paramText(initial.optJSONObject(FIELD_CREATOR)?.opt("value"))
        val linkageUUID = paramText(common.opt("linkageUUID"))
        if (date.isNullOrBlank() || creator.isNullOrBlank() || linkageUUID.isNullOrBlank()) {
            throw IllegalArgumentException("学校表单缺少联动信息，请重新打开页面")
        }

        val body = linkedMapOf(
            "triSource" to "2",
            "showAI" to "1",
            "linkageid" to "114544,114545",
            "triFieldid_114544" to "12967",
            "triFieldid_114545" to "12966",
            "rowIndexStr_114544" to "-1",
            "rowIndexStr_114545" to "-1",
            "triTableMark_114544" to "main",
            "triTableMark_114545" to "main",
        )
        for (key in LINKAGE_COMMON_KEYS) {
            paramText(common.opt(key))?.let { body[key] = it }
        }
        body[FIELD_DATE] = date
        body[FIELD_CREATOR] = creator
        return body
    }

    /** 校验并合并 `reqDataInputResult` 响应中的两组 changeValue */
    fun extractLinkageChanges(linkageJson: JSONObject): JSONObject {
        val firstChanges = linkageJson.optJSONObject("assignInfo_114544")?.optJSONObject("changeValue")
        val secondChanges = linkageJson.optJSONObject("assignInfo_114545")?.optJSONObject("changeValue")
        val dutyStaff = firstChanges?.optJSONObject(FIELD_DUTY_STAFF)?.let { paramText(it.opt("value")) }
        val studentNo = secondChanges?.optJSONObject(FIELD_STUDENT_NO)?.let { paramText(it.opt("value")) }
        if (firstChanges == null || secondChanges == null || dutyStaff.isNullOrBlank() || studentNo.isNullOrBlank()) {
            throw IllegalArgumentException("学校未返回学工号或值班人员，请重新打开页面后再试")
        }
        val merged = JSONObject()
        copyObjectEntries(firstChanges, merged)
        copyObjectEntries(secondChanges, merged)
        return merged
    }

    enum class OperationMode { SUBMIT, SAVE, DELETE }

    /**
     * 构造 `requestOperation` 表单体（支持提交、保存服务端草稿、软删除流程）。
     * 保留 PR #39 的流程安全门控检查，并补齐 `field12977` 附件 ID 与变更字段追踪。
     */
    fun buildRequestOperationBody(
        session: OneStopFormSession,
        mode: OperationMode,
        contact: String = "",
        title: String = "",
        description: String = "",
        attachmentIds: List<String> = emptyList(),
    ): Map<String, String> {
        val root = JSONObject(session.rawFormJson)
        val common = root.optJSONObject("params")
            ?: throw IllegalArgumentException("当前上报流程参数不完整，请重新加载")
        val submit = root.optJSONObject("submitParams")
            ?: throw IllegalArgumentException("当前上报流程缺少提交参数，请重新加载")
        val initial = root.optJSONObject("maindata") ?: JSONObject()

        if (mode == OperationMode.DELETE) {
            if (!session.isEditMode) {
                throw IllegalArgumentException("该草稿尚未在学校服务端保存，无需删除")
            }
            val body = linkedMapOf<String, String>()
            putAllParams(submit, body)
            for (key in COMMON_SUBMIT_KEYS) {
                paramText(common.opt(key))?.let { body[key] = it }
            }
            body["requestid"] = session.requestId
            body["workflowid"] = session.internalWorkflowId
            body["nodeid"] = session.nodeId
            body["formid"] = session.formId
            body["actiontype"] = "requestOperation"
            body["src"] = "delete"
            return body
        }

        // 流程安全门控：沿用 PR #39 规则，防止绕过二次确认/自由流/明细表
        val validRequestId = session.requestId == "-1" || session.isEditMode
        val gateOk = validRequestId &&
            (paramInt(common.opt("openDataVerify")) ?: 0) == 0 &&
            (paramInt(common.opt("selectNextFlow")) ?: 0) == 0 &&
            (paramInt(common.opt("needconfirm")) ?: 0) == 0 &&
            (paramInt(common.opt("isFree")) ?: 0) == 0 &&
            (paramInt(root.opt("detailNum")) ?: 0) == 0
        if (!gateOk) {
            throw IllegalArgumentException("当前上报流程需要在学校网页中完成")
        }

        val trimmedContact = contact.trim()
        val trimmedTitle = title.trim()
        val trimmedDesc = description.trim()
        val normalizedAttachmentValue = attachmentIds
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(",")

        if (mode == OperationMode.SUBMIT) {
            if (trimmedContact.isEmpty() || trimmedTitle.isEmpty() || trimmedDesc.isEmpty()) {
                throw IllegalArgumentException("请填写联系方式、问题标题和问题描述")
            }
        } else {
            // 保存草稿允许描述为空，但至少需要标题或内容之一，避免创建空壳草稿
            if (trimmedTitle.isEmpty() && trimmedDesc.isEmpty() && normalizedAttachmentValue.isEmpty()) {
                throw IllegalArgumentException("请先填写问题标题或问题描述后再保存草稿")
            }
        }

        // 合并 maindata 与 linkageChanges
        val baselineFields = JSONObject()
        copyObjectEntries(initial, baselineFields)
        session.linkageChangesJson?.let { rawLinkage ->
            runCatching { JSONObject(rawLinkage) }.getOrNull()?.let { copyObjectEntries(it, baselineFields) }
        }

        val fieldValues = linkedMapOf<String, String>()
        val baseKeys = baselineFields.keys()
        while (baseKeys.hasNext()) {
            val k = baseKeys.next()
            val v = baselineFields.optJSONObject(k)?.let { paramText(it.opt("value")) }
            if (v != null) fieldValues[k] = v
        }

        val input = linkedMapOf(
            FIELD_CONTACT to trimmedContact,
            FIELD_TITLE to trimmedTitle,
            FIELD_DESCRIPTION to trimmedDesc,
            FIELD_ATTACHMENT to normalizedAttachmentValue,
        )
        for ((k, v) in input) {
            fieldValues[k] = v
        }

        val body = linkedMapOf<String, String>()
        putAllParams(submit, body)
        for ((field, value) in fieldValues) {
            body[SYSTEM_FIELD_NAMES[field] ?: field] = value
        }
        for (key in COMMON_SUBMIT_KEYS) {
            paramText(common.opt(key))?.let { body[key] = it }
        }

        body["requestid"] = session.requestId
        body["workflowid"] = session.internalWorkflowId
        body["nodeid"] = session.nodeId
        body["formid"] = session.formId
        body["iscreate"] = if (session.isEditMode) "0" else "1"
        body["actiontype"] = "requestOperation"
        body["needwfback"] = "1"
        body["remark"] = body["remark"] ?: ""
        body["remarkquote"] = body["remark"] ?: ""

        if (mode == OperationMode.SUBMIT) {
            body["src"] = "submit"
            body["verifyRequiredRange"] = "field-9999,field12978,field12974,field12976,"
        } else {
            body["src"] = "save"
            body["type"] = "save"
            body["closePage"] = "false"
        }

        val editedFields = listOf(FIELD_CONTACT, FIELD_TITLE, FIELD_DESCRIPTION, FIELD_ATTACHMENT).filter { key ->
            val oldVal = baselineFields.optJSONObject(key)?.let { paramText(it.opt("value")) }.orEmpty()
            (input[key] ?: "") != oldVal
        }
        body["existChangeRange"] = editedFields.joinToString(",")
        body["field-10"] = ""
        body["field306578groupnum"] = "0"
        body["field12975groupnum"] = "0"
        val nonEmptyMainFields = fieldValues.count { (key, value) ->
            key.startsWith("field") && (key.removePrefix("field").toIntOrNull() ?: 0) > 0 && value.isNotEmpty()
        }
        body["mainFieldUnEmptyCount"] = nonEmptyMainFields.toString()
        body["detailFieldUnEmptyCount"] = "0"
        return body
    }

    /** 解析 `requestOperation` 响应 */
    fun parseOperationResult(
        bytes: ByteArray,
        expectedDelete: Boolean = false,
        fallbackRequestId: String = "",
    ): OneStopOperationResult {
        if (bytes.isEmpty()) return OneStopOperationResult.Unconfirmed
        val root = try {
            JSONObject(String(bytes, Charsets.UTF_8))
        } catch (_: JSONException) {
            return OneStopOperationResult.Unconfirmed
        }
        val data = root.optJSONObject("data") ?: return OneStopOperationResult.Unconfirmed
        val type = paramText(data.opt("type")).orEmpty().uppercase()
        val resultInfo = data.optJSONObject("resultInfo")

        if (expectedDelete && (type == "DELETE" || type == "SUCCESS")) {
            val id = paramText(resultInfo?.opt("requestid"))?.takeIf { it.isNotBlank() } ?: fallbackRequestId
            return OneStopOperationResult.Success(requestId = id)
        }
        if (type == "SUCCESS") {
            val id = paramInt(resultInfo?.opt("requestid"))
                ?: paramInt(data.optJSONObject("submitParams")?.opt("requestid"))
            if (id != null && id > 0) {
                val sessionKey = paramText(resultInfo?.opt("sessionkey"))
                return OneStopOperationResult.Success(requestId = id.toString(), sessionKey = sessionKey)
            }
        }
        if (type == "FAILD" || type == "FAILED" || type == "ERROR") {
            val messageInfo = data.optJSONObject("messageInfo")
            val message = paramText(messageInfo?.opt("title"))?.takeIf { it.isNotBlank() }
                ?: paramText(messageInfo?.opt("content"))?.takeIf { it.isNotBlank() }
                ?: paramText(data.opt("msg"))?.takeIf { it.isNotBlank() }
                ?: paramText(root.opt("errorInfo"))?.takeIf { it.isNotBlank() }
                ?: "学校未受理该操作，请检查填写内容"
            return OneStopOperationResult.Rejected(stripHtml(message))
        }
        return OneStopOperationResult.Unconfirmed
    }

    /** 解析 `uploadFile2Doc` 响应（不读取 username / filelink / loadlink 等敏感字段） */
    fun parseUploadResponse(
        bytes: ByteArray,
        fallbackFileName: String,
        localUri: String? = null,
    ): OneStopUploadedFile {
        val root = JSONObject(String(bytes, Charsets.UTF_8))
        val data = root.optJSONObject("data")
            ?: throw IllegalArgumentException("附件上传失败，学校服务未返回文件信息")
        val fileId = paramText(data.opt("fileid"))?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("附件上传未返回文档编号")
        val imageFileId = paramText(data.opt("imagefileid"))?.takeIf { it.isNotBlank() }
        val fileName = paramText(data.opt("filename"))?.takeIf { it.isNotBlank() } ?: fallbackFileName
        val fileSize = paramText(data.opt("filesize")).orEmpty()
        return OneStopUploadedFile(
            fileId = fileId,
            imageFileId = imageFileId,
            fileName = fileName,
            fileSizeText = fileSize,
            localUri = localUri,
        )
    }

    /** 解析 `requestWithdraw(actionType=getSettings)` 响应 */
    fun parseWithdrawSettings(json: JSONObject, currentNodeId: String): OneStopWithdrawSettings {
        val allowType = paramInt(json.opt("allowWithdrawalType")) ?: 0
        val remarkRequired = (paramInt(json.opt("remarkRequired")) ?: 1) == 1
        val recallNodeName = paramText(json.opt("recallNodeName"))?.takeIf { it.isNotBlank() } ?: "提交人"
        val recallNodeId = paramText(json.opt("recallNodeId")).orEmpty()
        val allowNodeIds = paramText(json.opt("allowWithdrawalNodeids"))
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val nodeAllowed = allowNodeIds.isEmpty() || currentNodeId.isBlank() || currentNodeId in allowNodeIds
        val allowed = allowType == 1 && nodeAllowed
        val reason = when {
            allowType != 1 -> "当前工单状态不支持撤回重填（可能已处理或已回到提交人节点）"
            !nodeAllowed -> "当前处理节点已不支持撤回"
            else -> null
        }
        return OneStopWithdrawSettings(
            allowed = allowed,
            remarkRequired = remarkRequired,
            recallNodeName = recallNodeName,
            recallNodeId = recallNodeId,
            allowWithdrawalNodeIds = allowNodeIds,
            reasonIfNotAllowed = reason,
        )
    }

    /** 把用户输入的纯文本撤回意见转换为 e-cology 编辑器 HTML 格式 */
    fun buildWithdrawHtmlRemark(plainText: String): String {
        val trimmed = plainText.trim()
        if (trimmed.isEmpty()) return ""
        val escaped = trimmed
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
        return escaped
            .split("\n")
            .joinToString("") { line -> "<p>${line.ifEmpty { "&nbsp;" }}</p>" }
    }

    private fun parseExistingAttachments(fieldObj: JSONObject?): List<OneStopUploadedFile> {
        if (fieldObj == null) return emptyList()
        val list = mutableListOf<OneStopUploadedFile>()
        val fileDatas = fieldObj.optJSONObject("specialobj")?.optJSONArray("filedatas")
        if (fileDatas != null) {
            for (i in 0 until fileDatas.length()) {
                val item = fileDatas.optJSONObject(i) ?: continue
                val fileId = paramText(item.opt("fileid"))?.takeIf { it.isNotBlank() } ?: continue
                list += OneStopUploadedFile(
                    fileId = fileId,
                    imageFileId = paramText(item.opt("imagefileid")),
                    fileName = paramText(item.opt("filename"))?.takeIf { it.isNotBlank() } ?: "已上传附件",
                    fileSizeText = paramText(item.opt("filesize")).orEmpty(),
                )
            }
            if (list.isNotEmpty()) return list
        }
        val rawIds = paramText(fieldObj.opt("value")).orEmpty()
        if (rawIds.isBlank()) return emptyList()
        return rawIds.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, id ->
                OneStopUploadedFile(
                    fileId = id,
                    fileName = "已保存附件 ${idx + 1}",
                )
            }
    }

    private data class FieldEntry(
        val rawValue: String,
        val displayValue: String,
        val attachmentCount: Int,
    ) {
        fun bestText(): String = displayValue.ifBlank { rawValue }
    }

    private fun extractDisplayValue(obj: JSONObject): String {
        val direct = paramText(obj.opt("showname"))
            ?: paramText(obj.opt("showName"))
            ?: paramText(obj.opt("displayValue"))
            ?: paramText(obj.opt("span"))
        if (!direct.isNullOrBlank()) return stripHtml(direct)

        val special = obj.optJSONObject("specialobj")
        if (special != null) {
            val replaceDatas = special.optJSONArray("replaceDatas")
            if (replaceDatas != null && replaceDatas.length() > 0) {
                val names = (0 until replaceDatas.length()).mapNotNull { idx ->
                    val item = replaceDatas.optJSONObject(idx) ?: return@mapNotNull null
                    paramText(item.opt("name")) ?: paramText(item.opt("showname"))
                }.filter { it.isNotBlank() }
                if (names.isNotEmpty()) return names.joinToString("、")
            }
        }

        // select 选项映射（例如 gdzt / sfjj）
        val rawValue = paramText(obj.opt("value")).orEmpty()
        val selectAttr = obj.optJSONObject("selectattr")
        val options = selectAttr?.optJSONArray("selectitemlist") ?: obj.optJSONArray("options")
        if (options != null && rawValue.isNotBlank()) {
            for (i in 0 until options.length()) {
                val opt = options.optJSONObject(i) ?: continue
                val selectVal = paramText(opt.opt("selectvalue")) ?: paramText(opt.opt("key"))
                if (selectVal == rawValue) {
                    val label = paramText(opt.opt("selectname")) ?: paramText(opt.opt("showname"))
                    if (!label.isNullOrBlank()) return label
                }
            }
        }
        return ""
    }

    private fun extractAttachmentCount(obj: JSONObject, rawValue: String): Int {
        val fileDatas = obj.optJSONObject("specialobj")?.optJSONArray("filedatas")
        if (fileDatas != null) return fileDatas.length()
        if (rawValue.isBlank()) return 0
        return rawValue.split(",").count { it.trim().isNotEmpty() }
    }

    private fun copyObjectEntries(from: JSONObject, into: JSONObject) {
        val keys = from.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            into.put(k, from.opt(k))
        }
    }

    private fun putAllParams(source: JSONObject, target: MutableMap<String, String>) {
        val keys = source.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            paramText(source.opt(k))?.let { target[k] = it }
        }
    }

    fun paramText(value: Any?): String? = when (value) {
        null, JSONObject.NULL -> null
        is String -> value
        is Boolean -> if (value) "true" else "false"
        is Number -> value.toString()
        else -> null
    }

    fun paramInt(value: Any?): Int? = when (value) {
        is Number -> value.toInt()
        is String -> value.trim().toIntOrNull()
        else -> null
    }

    fun stripHtml(input: String): String {
        if (input.isEmpty()) return ""
        return input
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p\\s*>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun Char.isJsonWhitespace(): Boolean =
        this == ' ' || this == '\t' || this == '\r' || this == '\n'
}
