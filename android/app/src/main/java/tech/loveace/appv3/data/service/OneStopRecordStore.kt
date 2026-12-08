package tech.loveace.appv3.data.service

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import tech.loveace.appv3.data.model.OneStopLocalRecord
import tech.loveace.appv3.data.model.OneStopLocalRecordStatus

/**
 * 按学号隔离的本地「我发起的」工单最小索引：
 * 仅持久化 requestId、截断标题摘要（≤40字）、本地状态、附件数与更新时间；
 * 不落盘联系方式、问题描述或附件下载 token，支持用户随时一键清空。
 */
class OneStopRecordStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(userId: String): List<OneStopLocalRecord> {
        if (userId.isBlank()) return emptyList()
        val raw = prefs.getString(keyFor(userId), null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val result = mutableListOf<OneStopLocalRecord>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val reqId = obj.optString("requestId").trim()
            if (reqId.isEmpty()) continue
            val status = runCatching {
                OneStopLocalRecordStatus.valueOf(obj.optString("status"))
            }.getOrDefault(OneStopLocalRecordStatus.DRAFT)
            result += OneStopLocalRecord(
                requestId = reqId,
                titlePreview = obj.optString("titlePreview"),
                status = status,
                attachmentCount = obj.optInt("attachmentCount", 0),
                updatedAtMillis = obj.optLong("updatedAtMillis", 0L),
                sessionKey = obj.optString("sessionKey").takeIf { it.isNotBlank() },
            )
        }
        return result.sortedByDescending { it.updatedAtMillis }
    }

    fun upsert(userId: String, record: OneStopLocalRecord): List<OneStopLocalRecord> {
        if (userId.isBlank()) return emptyList()
        val sanitized = record.copy(
            titlePreview = record.titlePreview.trim().take(MAX_TITLE_PREVIEW_CHARS).ifBlank { "未命名草稿" },
        )
        val merged = (listOf(sanitized) + load(userId).filterNot { it.requestId == sanitized.requestId })
            .sortedByDescending { it.updatedAtMillis }
            .take(MAX_RECORDS)
        save(userId, merged)
        return merged
    }

    fun remove(userId: String, requestId: String): List<OneStopLocalRecord> {
        if (userId.isBlank()) return emptyList()
        val remaining = load(userId).filterNot { it.requestId == requestId }
        save(userId, remaining)
        return remaining
    }

    fun clear(userId: String) {
        if (userId.isBlank()) return
        prefs.edit().remove(keyFor(userId)).apply()
    }

    private fun save(userId: String, list: List<OneStopLocalRecord>) {
        val arr = JSONArray()
        list.forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("requestId", rec.requestId)
                    put("titlePreview", rec.titlePreview)
                    put("status", rec.status.name)
                    put("attachmentCount", rec.attachmentCount)
                    put("updatedAtMillis", rec.updatedAtMillis)
                    if (!rec.sessionKey.isNullOrBlank()) put("sessionKey", rec.sessionKey)
                },
            )
        }
        prefs.edit().putString(keyFor(userId), arr.toString()).apply()
    }

    private fun keyFor(userId: String): String = "records_$userId"

    companion object {
        private const val PREFS_NAME = "one_stop_records"
        private const val MAX_RECORDS = 50
        private const val MAX_TITLE_PREVIEW_CHARS = 40
    }
}
