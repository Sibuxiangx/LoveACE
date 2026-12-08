package tech.loveace.appv3.service

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.loveace.appv3.data.model.OneStopOperationResult
import tech.loveace.appv3.data.model.OneStopQuestionStatus
import tech.loveace.appv3.data.model.OneStopSummaryFilter
import tech.loveace.appv3.data.model.OneStopTimeFilter
import tech.loveace.appv3.data.service.OneStopProtocol
import tech.loveace.appv3.data.service.PortalService

class OneStopProtocolTest {

    @Test
    fun sanitizesMalformedNullKeysOutsideStringsOnly() {
        val raw = """{"datas":[{"sqsj":"2026-12-07",null:"","bt":"示例,null:保持原样"},{null:"x","id":"101"}]}"""
        val sanitized = OneStopProtocol.sanitizeMalformedNullKeys(raw)
        val json = JSONObject(sanitized)
        val first = json.getJSONArray("datas").getJSONObject(0)
        val second = json.getJSONArray("datas").getJSONObject(1)

        assertEquals("2026-12-07", first.getString("sqsj"))
        assertEquals("", first.getString("null"))
        assertEquals("示例,null:保持原样", first.getString("bt"))
        assertEquals("x", second.getString("null"))
        assertEquals("101", second.getString("id"))
    }

    @Test
    fun parsesStatusCountsAndBuildsQueryFormWithCorrectCodes() {
        val countJson = JSONObject(
            """
            {
              "countData": [
                {"id": "1", "name": "待处理", "countnum": "2"},
                {"id": "2", "name": "处理中", "countnum": "4"},
                {"id": "3", "name": "已解决", "countnum": "493"}
              ],
              "status": "1"
            }
            """.trimIndent(),
        )
        val counts = OneStopProtocol.parseStatusCounts(countJson)
        assertEquals(2, counts.pending)
        assertEquals(4, counts.processing)
        assertEquals(493, counts.resolved)

        val defaultForm = OneStopProtocol.buildSummaryQueryForm("u1", OneStopSummaryFilter())
        assertEquals("0,,", defaultForm["12951"])
        assertEquals("1", defaultForm["canIsQuickSearch"])
        assertNull(defaultForm["12964"])

        val filteredForm = OneStopProtocol.buildSummaryQueryForm(
            "u1",
            OneStopSummaryFilter(
                title = "奖学金",
                status = OneStopQuestionStatus.PROCESSING,
                time = OneStopTimeFilter.THIS_WEEK,
            ),
        )
        assertEquals("2", filteredForm["12951"])
        assertEquals("奖学金", filteredForm["12961"])
        assertEquals("1", filteredForm["12964"])
        assertEquals("1", filteredForm["isQuickSearch"])
        assertEquals("all", filteredForm["groupValue"])
        assertEquals("1", filteredForm["isOnlyQuick"])
    }

    @Test
    fun parsesSummaryRowsPreferringRawFieldsOverSpanHtml() {
        val raw = """
            {
              "columns": [
                {"title": "问题标题", "dbField": "bt"},
                {"title": "工单编号", "dbField": "gdbh"},
                {"title": "工单状态", "dbField": "gdzt"}
              ],
              "datas": [
                {
                  "id": "555",
                  null: "",
                  "bt": "图书馆空调报修",
                  "btspan": "<a href='#'>图书馆空调报修</a>",
                  "gdbh": "20261207001",
                  "sqsj": "2026-12-07",
                  "gdzt": "1",
                  "gdztspan": "<span>处理中</span>",
                  "wtclrszbm": "后勤管理处",
                  "clr": "值班老师",
                  "qwjjrq": "2026-12-07",
                  "sfjj": "",
                  "clqk": "<p>已派单跟进</p>"
                }
              ]
            }
        """.trimIndent()
        val json = JSONObject(OneStopProtocol.sanitizeMalformedNullKeys(raw))
        val rows = OneStopProtocol.parseSummaryRows(json)
        assertEquals(1, rows.size)
        val row = rows.single()
        assertEquals("555", row.id)
        assertEquals("图书馆空调报修", row.title)
        assertEquals("20261207001", row.ticketNumber)
        assertEquals(OneStopQuestionStatus.PROCESSING, row.status)
        assertEquals("处理中", row.statusText)
        assertEquals("后勤管理处", row.department)
        assertEquals("已派单跟进", row.handlingSummary)
    }

    @Test
    fun parsesQuestionDetailAndExcludesHiddenPersonalFields() {
        val right = JSONObject("""{"hasRight": true, "hasEditRight": false, "hasDeleteRight": false}""")
        val fields = JSONObject(
            """
            {
              "fields": {
                "field12950": {"fieldid": "12950", "fieldname": "sqr", "value": "张三"},
                "field12952": {"fieldid": "12952", "fieldname": "xgh", "value": "20240001"},
                "field12960": {"fieldid": "12960", "fieldname": "lxfs", "value": "13800000000"},
                "field12953": {"fieldid": "12953", "fieldname": "szxy", "value": "金融学院"},
                "field12962": {"fieldid": "12962", "fieldname": "gdbh", "value": "20261207009"},
                "field12961": {"fieldid": "12961", "fieldname": "bt", "value": "自习室照明故障"},
                "field12958": {"fieldid": "12958", "fieldname": "wtms", "value": "三楼东侧灯管闪烁<br/>请检修"},
                "field12959": {"fieldid": "12959", "fieldname": "fj", "value": "101,102"},
                "field12964": {"fieldid": "12964", "fieldname": "gdzt", "value": "2", "showname": "已解决"},
                "field31507": {"fieldid": "31507", "fieldname": "clqk", "value": "已更换灯管"}
              }
            }
            """.trimIndent(),
        )
        val detail = OneStopProtocol.parseQuestionDetail("901", right, fields)
        assertEquals("20261207009", detail.ticketNumber)
        assertEquals("自习室照明故障", detail.title)
        assertEquals("三楼东侧灯管闪烁\n请检修", detail.description)
        assertEquals(2, detail.attachmentCount)
        assertEquals(OneStopQuestionStatus.RESOLVED, detail.status)
        assertEquals("已更换灯管", detail.handlingSummary)
        assertFalse(detail.hasEditRight)
        assertFalse(detail.hasDeleteRight)
        val serialized = detail.toString()
        assertFalse(serialized.contains("张三"))
        assertFalse(serialized.contains("20240001"))
        assertFalse(serialized.contains("13800000000"))
        assertFalse(serialized.contains("金融学院"))
    }

    @Test
    fun buildsSubmitSaveAndDeleteBodiesWithDynamicParamsAndAttachments() {
        val rawForm = """
            {
              "detailNum": 0,
              "params": {
                "workflowname": "一站式服务大厅",
                "workflowid": 113530,
                "nodeid": 132609,
                "formid": -38,
                "requestid": -1,
                "isbill": 1,
                "docCategory": ",,3041",
                "linkageUUID": "uuid-123",
                "signatureSecretKey": "sec-k",
                "signatureAttributesStr": "sig-a",
                "openDataVerify": 0,
                "selectNextFlow": 0,
                "needconfirm": 0,
                "isFree": 0,
                "f_weaver_belongto_userid": "999",
                "f_weaver_belongto_usertype": "0"
              },
              "submitParams": {
                "workflowid": "113530",
                "nodeid": "132609",
                "formid": "-38",
                "requestid": "-1",
                "addrequest_submit_token": "tok-1"
              },
              "maindata": {
                "field-1": {"value": "一站式服务大厅-2026-12-07"},
                "field12967": {"value": "2026-12-07"},
                "field12966": {"value": "999"}
              },
              "tableInfo": {
                "main": {
                  "fieldinfomap": {
                    "12977": {
                      "fileattr": {
                        "docCategory": ",,3041",
                        "maxUploadSize": 200
                      }
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val linkageResp = JSONObject(
            """
            {
              "assignInfo_114544": {
                "changeValue": {
                  "field306578": {"value": "duty1,duty2"}
                }
              },
              "assignInfo_114545": {
                "changeValue": {
                  "field12968": {"value": "20249999"},
                  "field12978": {"value": "13900001111"}
                }
              }
            }
            """.trimIndent(),
        )

        val linkageBody = OneStopProtocol.buildLinkageBody(rawForm)
        assertEquals("113530", linkageBody["workflowid"])
        assertEquals("2026-12-07", linkageBody["field12967"])
        assertEquals("999", linkageBody["field12966"])

        val changes = OneStopProtocol.extractLinkageChanges(linkageResp)
        val session = OneStopProtocol.parseFormSession(rawForm, linkageChanges = changes)
        assertEquals("113530", session.internalWorkflowId)
        assertEquals(",,3041", session.docCategory)
        assertEquals("13900001111", session.initialContact)
        assertFalse(session.isEditMode)

        val submitBody = OneStopProtocol.buildRequestOperationBody(
            session = session,
            mode = OneStopProtocol.OperationMode.SUBMIT,
            contact = "13900001111",
            title = "宿舍电费查询异常",
            description = "具体描述内容",
            attachmentIds = listOf("7001", "7002"),
        )
        assertEquals("submit", submitBody["src"])
        assertEquals("requestOperation", submitBody["actiontype"])
        assertEquals("113530", submitBody["workflowid"])
        assertEquals("一站式服务大厅-2026-12-07", submitBody["requestname"])
        assertEquals("7001,7002", submitBody["field12977"])
        assertEquals("field12974,field12976,field12977", submitBody["existChangeRange"])
        assertEquals("duty1,duty2", submitBody["field306578"])
        assertEquals("20249999", submitBody["field12968"])
        assertEquals("8", submitBody["mainFieldUnEmptyCount"])

        // 保存草稿允许描述为空
        val saveBody = OneStopProtocol.buildRequestOperationBody(
            session = session,
            mode = OneStopProtocol.OperationMode.SAVE,
            contact = "13900001111",
            title = "草稿标题",
            description = "",
            attachmentIds = emptyList(),
        )
        assertEquals("save", saveBody["src"])
        assertEquals("save", saveBody["type"])
        assertEquals("false", saveBody["closePage"])

        // 编辑态软删除
        val editSession = session.copy(requestId = "8888")
        assertTrue(editSession.isEditMode)
        val deleteBody = OneStopProtocol.buildRequestOperationBody(
            session = editSession,
            mode = OneStopProtocol.OperationMode.DELETE,
        )
        assertEquals("delete", deleteBody["src"])
        assertEquals("8888", deleteBody["requestid"])
    }

    @Test
    fun parsesOperationResultsAndWithdrawSettings() {
        val okBytes = """{"data":{"type":"SUCCESS","resultInfo":{"requestid":"45678","sessionkey":"sk_1"}}}""".toByteArray()
        val ok = OneStopProtocol.parseOperationResult(okBytes)
        assertTrue(ok is OneStopOperationResult.Success)
        assertEquals("45678", (ok as OneStopOperationResult.Success).requestId)
        assertEquals("sk_1", ok.sessionKey)

        val delBytes = """{"data":{"type":"DELETE","resultInfo":{"requestid":"45678","label":"删除成功"}}}""".toByteArray()
        val del = OneStopProtocol.parseOperationResult(delBytes, expectedDelete = true)
        assertTrue(del is OneStopOperationResult.Success)

        val failBytes = """{"data":{"type":"FAILD","messageInfo":{"title":"值班人员校验不通过"}}}""".toByteArray()
        val fail = OneStopProtocol.parseOperationResult(failBytes)
        assertTrue(fail is OneStopOperationResult.Rejected)
        assertEquals("值班人员校验不通过", (fail as OneStopOperationResult.Rejected).message)

        val unconfirmed = OneStopProtocol.parseOperationResult("not-json".toByteArray())
        assertEquals(OneStopOperationResult.Unconfirmed, unconfirmed)

        val withdrawJson = JSONObject(
            """
            {
              "allowWithdrawalType": 1,
              "allowWithdrawalNodeids": "132610,132611",
              "recallNodeName": "提交人",
              "recallNodeId": "132609",
              "remarkRequired": 1
            }
            """.trimIndent(),
        )
        val allowed = OneStopProtocol.parseWithdrawSettings(withdrawJson, currentNodeId = "132610")
        assertTrue(allowed.allowed)
        assertTrue(allowed.remarkRequired)
        assertEquals("提交人", allowed.recallNodeName)

        val disallowed = OneStopProtocol.parseWithdrawSettings(withdrawJson, currentNodeId = "999999")
        assertFalse(disallowed.allowed)

        assertEquals(
            "<p>撤回&amp;修改</p><p>第二行&lt;1&gt;</p>",
            OneStopProtocol.buildWithdrawHtmlRemark("撤回&修改\n第二行<1>"),
        )
    }

    @Test
    fun portalApiUrlAlwaysAppendsSfRequestTypeFetchLastWithoutDuplicates() {
        val noQuery = PortalService.buildApiUrl("/api/workflow/reqform/loadForm")
        assertTrue(noQuery.endsWith("/api/workflow/reqform/loadForm?sf_request_type=fetch"))

        val uploadUrl = PortalService.buildApiUrl(
            "/api/doc/upload/uploadFile2Doc",
            linkedMapOf(
                "category" to ",,3041",
                "workflowid" to "113530",
                "sf_request_type" to "fetch",
                "listType" to "list",
            ),
        )
        assertTrue(uploadUrl.endsWith("&sf_request_type=fetch"))
        assertEquals(1, Regex("sf_request_type=").findAll(uploadUrl).count())
        assertTrue(uploadUrl.indexOf("category=") < uploadUrl.indexOf("sf_request_type=fetch"))
        assertTrue(uploadUrl.indexOf("listType=list") < uploadUrl.indexOf("sf_request_type=fetch"))
    }
}
