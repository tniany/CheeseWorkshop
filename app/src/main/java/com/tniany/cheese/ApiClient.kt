package com.tniany.cheese

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ApiException(message: String) : Exception(message)

data class SiteInfo(
    val systemName: String = "小老鼠公益站",
    val quotaPerUnit: Double = 500000.0,
    val quotaDisplayType: String = "CUSTOM",
    val customSymbol: String = "🐟",
    val customRate: Double = 1.0,
    val usdRate: Double = 1.0,
    val logoUrl: String = "",
    val announcements: List<String> = emptyList(),
    val announcementDates: List<String> = emptyList(),
    val lines: List<Triple<String, String, String>> = emptyList(),
) {
    fun formatQuota(q: Long): String = when (quotaDisplayType) {
        "TOKENS" -> String.format(Locale.US, "%,d", q)
        "CUSTOM" -> customSymbol + fmtAmount(q / quotaPerUnit * customRate)
        "CNY" -> "¥" + fmtAmount(q / quotaPerUnit * usdRate)
        else -> "$" + fmtAmount(q / quotaPerUnit)
    }

    private fun fmtAmount(v: Double): String {
        val digits = if (kotlin.math.abs(v) >= 1.0) 2 else 4
        return String.format(Locale.US, "%,.${digits}f", v)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("systemName", systemName)
        put("quotaPerUnit", quotaPerUnit)
        put("quotaDisplayType", quotaDisplayType)
        put("customSymbol", customSymbol)
        put("customRate", customRate)
        put("usdRate", usdRate)
        put("logoUrl", logoUrl)
        put("announcements", JSONArray(announcements))
        put("announcementDates", JSONArray(announcementDates))
        put("lines", JSONArray(lines.map { JSONArray(listOf(it.first, it.second, it.third)) }))
    }

    companion object {
        fun fromJson(o: JSONObject) = SiteInfo(
            systemName = o.optString("systemName", "小老鼠公益站"),
            quotaPerUnit = o.optDouble("quotaPerUnit", 500000.0).takeIf { it > 0 } ?: 500000.0,
            quotaDisplayType = o.optString("quotaDisplayType", "CUSTOM"),
            customSymbol = o.optString("customSymbol", "🐟"),
            customRate = o.optDouble("customRate", 1.0),
            usdRate = o.optDouble("usdRate", 1.0),
            logoUrl = o.optString("logoUrl", ""),
            announcements = o.optJSONArray("announcements")?.let { arr ->
                List(arr.length()) { arr.optString(it) }
            } ?: emptyList(),
            announcementDates = o.optJSONArray("announcementDates")?.let { arr ->
                List(arr.length()) { arr.optString(it) }
            } ?: emptyList(),
            lines = o.optJSONArray("lines")?.let { arr ->
                List(arr.length()) { i ->
                    val a = arr.optJSONArray(i)
                    Triple(a?.optString(0) ?: "", a?.optString(1) ?: "", a?.optString(2) ?: "")
                }
            } ?: emptyList(),
        )
    }
}

data class TokenUsage(
    val name: String,
    val totalGranted: Long,
    val totalUsed: Long,
    val totalAvailable: Long,
    val unlimitedQuota: Boolean,
    val expiresAt: Long,
    val modelLimitsEnabled: Boolean,
    val modelLimits: List<String>,
    val userQuotaAvailable: Long?,
    val userQuotaUsed: Long?,
)

data class UserSelf(
    val id: Int,
    val username: String,
    val displayName: String,
    val group: String,
    val quota: Long,
    val usedQuota: Long,
    val requestCount: Long,
    val email: String = "",
    val avatarRaw: String = "",
) {
    fun avatarUrl(baseUrl: String): String {
        if (avatarRaw.isNotBlank()) {
            return if (avatarRaw.startsWith("http")) avatarRaw else baseUrl.trimEnd('/') + "/" + avatarRaw.trimStart('/')
        }
        val qq = Regex("^([1-9]\\d{4,11})@qq\\.com$", RegexOption.IGNORE_CASE)
            .find(email.trim())?.groupValues?.get(1)
        if (qq != null) return "https://q1.qlogo.cn/g?b=qq&nk=$qq&s=100"
        return baseUrl.trim().trimEnd('/') + "/avatars/default.png"
    }
}

data class UsageStat(val quota: Long, val rpm: Int, val tpm: Int)

data class LogEntry(
    val id: Long,
    val createdAt: Long,
    val type: Int,
    val modelName: String,
    val tokenName: String,
    val quota: Long,
    val promptTokens: Int,
    val completionTokens: Int,
    val useTime: Int,
    val isStream: Boolean,
    val content: String = "",
    val group: String = "",
    val requestId: String = "",
) {
    val typeLabel: String
        get() = when (type) {
            1 -> "充值"
            2 -> "消费"
            3 -> "管理"
            4 -> "系统"
            5 -> "错误"
            6 -> "退款"
            else -> "日志"
        }

    companion object {
        fun fromJson(o: JSONObject) = LogEntry(
            id = o.optLong("id"),
            createdAt = o.optLong("created_at"),
            type = o.optInt("type"),
            modelName = o.optString("model_name").ifBlank { "-" },
            tokenName = o.optString("token_name").ifBlank { "-" },
            quota = o.optLong("quota"),
            promptTokens = o.optInt("prompt_tokens"),
            completionTokens = o.optInt("completion_tokens"),
            useTime = o.optInt("use_time"),
            isStream = o.optBoolean("is_stream"),
            content = o.optString("content", ""),
            group = o.optString("group", ""),
            requestId = o.optString("request_id", ""),
        )

        fun toJson(e: LogEntry) = JSONObject().apply {
            put("id", e.id)
            put("created_at", e.createdAt)
            put("type", e.type)
            put("model_name", e.modelName)
            put("token_name", e.tokenName)
            put("quota", e.quota)
            put("prompt_tokens", e.promptTokens)
            put("completion_tokens", e.completionTokens)
            put("use_time", e.useTime)
            put("is_stream", e.isStream)
            put("content", e.content)
            put("group", e.group)
            put("request_id", e.requestId)
        }
    }
}

data class ModelEntry(val id: String, val ownedBy: String)

data class DailyBucket(val label: String, val quota: Long, val count: Int)

data class ModelUsageStat(
    val modelName: String,
    val quota: Long,
    val count: Long,
    val tokens: Long,
)

data class ApiToken(
    val id: Int,
    val name: String,
    val maskedKey: String,
    val status: Int,
    val createdTime: Long,
    val accessedTime: Long,
    val expiredTime: Long,
    val remainQuota: Long,
    val unlimitedQuota: Boolean,
    val usedQuota: Long,
    val modelLimitsEnabled: Boolean,
    val modelLimitsRaw: String,
    val group: String,
    val allowUserQuotaQuery: Boolean,
) {
    val statusLabel: String
        get() = when (status) {
            1 -> "正常"
            2 -> "已禁用"
            3 -> "已过期"
            4 -> "已耗尽"
            else -> "未知"
        }

    val modelsText: String
        get() {
            if (!modelLimitsEnabled || modelLimitsRaw.isBlank()) return "全部可用模型"
            val arr = runCatching { JSONArray(modelLimitsRaw) }.getOrNull()
            if (arr != null) {
                val list = List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
                return if (list.isEmpty()) "未限制" else list.take(3).joinToString(", ") + if (list.size > 3) " 等 ${list.size} 个" else ""
            }
            return modelLimitsRaw
        }

    companion object {
        fun fromJson(o: JSONObject) = ApiToken(
            id = o.optInt("id"),
            name = o.optString("name", "未命名令牌"),
            maskedKey = o.optString("key", ""),
            status = o.optInt("status", 1),
            createdTime = o.optLong("created_time"),
            accessedTime = o.optLong("accessed_time"),
            expiredTime = o.optLong("expired_time", -1L),
            remainQuota = o.optLong("remain_quota"),
            unlimitedQuota = o.optBoolean("unlimited_quota"),
            usedQuota = o.optLong("used_quota"),
            modelLimitsEnabled = o.optBoolean("model_limits_enabled"),
            modelLimitsRaw = o.optString("model_limits", ""),
            group = o.optString("group", ""),
            allowUserQuotaQuery = o.optBoolean("allow_user_quota_query", false),
        )
    }
}


data class ChatTurnPayload(
    val role: String,
    val text: String,
    val imagePaths: List<String> = emptyList(),
)

data class ChatCompletionResult(
    val content: String,
    val promptTokens: Long,
    val completionTokens: Long,
    val totalTokens: Long,
    val durationMs: Long,
)

data class ModelPricingInfo(
    val modelName: String,
    val vendorId: Int = 0,
    val vendorName: String = "",
    val vendorDesc: String = "",
    val grade: String = "E",
    val quotaType: Int = 0,
    val modelRatio: Double = 0.0,
    val completionRatio: Double = 1.0,
    val cacheRatio: Double = -1.0,
    val modelPrice: Double = 0.0,
    val enableGroups: List<String> = emptyList(),
    val endpointTypes: List<String> = emptyList(),
    val billingMode: String = "",
    val billingExpr: String = "",
) {
    val isPerRequest: Boolean
        get() = billingExpr.contains("fixed(") || quotaType == 1

    val isMultiTier: Boolean
        get() = billingExpr.contains("?") || billingExpr.split("tier(").size - 1 > 1

    private fun matches(regex: Regex): List<Double> =
        regex.findAll(billingExpr).mapNotNull { it.groupValues.getOrNull(1)?.toDoubleOrNull() }.toList()

    private fun groupMultiplier(groupRatios: Map<String, Double>): Double {
        val vals = enableGroups.mapNotNull { groupRatios[it] }.filter { it > 0 }
        return vals.minOrNull() ?: 1.0
    }

    private fun fmt(v: Double): String {
        val digits = if (kotlin.math.abs(v) >= 1.0) 4 else 6
        val s = String.format(Locale.US, "%.${digits}f", v)
        return s.trimEnd('0').trimEnd('.')
    }

    private fun rangeText(vals: List<Double>, mult: Double): String {
        if (vals.isEmpty()) return "-"
        val scaled = vals.map { it * mult }.distinct()
        val lo = scaled.minOrNull() ?: 0.0
        val hi = scaled.maxOrNull() ?: lo
        return if (kotlin.math.abs(hi - lo) > 1e-6) "${fmt(lo)} ~ ${fmt(hi)}" else fmt(lo)
    }

    /** 输入价格展示文本（不含货币符号） */
    fun inputPriceText(groupRatios: Map<String, Double>, site: SiteInfo): String {
        val mult = groupMultiplier(groupRatios)
        if (isPerRequest) {
            val fixed = matches(Regex("fixed\\(\\s*([0-9.]+)\\s*\\)")).ifEmpty { listOf(modelPrice) }
            return rangeText(fixed, mult * site.customRate)
        }
        if (billingExpr.contains("p *") || billingExpr.contains("p*")) {
            val pVals = matches(Regex("(?:^|[^a-zA-Z0-9_])p\\s*\\*\\s*([0-9.]+)"))
            if (pVals.isNotEmpty()) return rangeText(pVals, mult * site.customRate)
        }
        val base = 2.0 * modelRatio * mult * site.customRate
        return fmt(base)
    }

    /** 输出价格展示文本（不含货币符号），按次计费时返回空串 */
    fun outputPriceText(groupRatios: Map<String, Double>, site: SiteInfo): String {
        if (isPerRequest) return ""
        val mult = groupMultiplier(groupRatios)
        if (billingExpr.contains("p *") || billingExpr.contains("p*")) {
            val cVals = matches(Regex("(?:^|[^a-zA-Z0-9_])c\\s*\\*\\s*([0-9.]+)"))
            if (cVals.isNotEmpty()) return rangeText(cVals, mult * site.customRate)
        }
        val base = 2.0 * modelRatio * mult * site.customRate * completionRatio
        return fmt(base)
    }

    fun cacheReadPriceText(groupRatios: Map<String, Double>, site: SiteInfo): String? {
        if (isPerRequest) return null
        val mult = groupMultiplier(groupRatios)
        if (billingExpr.isNotBlank()) {
            val crVals = matches(Regex("(?:^|[^a-zA-Z0-9_])cr\\s*\\*\\s*([0-9.]+)"))
            if (crVals.isNotEmpty()) return rangeText(crVals, mult * site.customRate)
        }
        if (cacheRatio >= 0) return fmt(2.0 * modelRatio * cacheRatio * mult * site.customRate)
        return null
    }

    fun priceUnitLabel(): String = if (isPerRequest) "/ 次" else "/ 1M"

    fun toJson() = JSONObject().apply {
        put("modelName", modelName)
        put("vendorId", vendorId)
        put("vendorName", vendorName)
        put("vendorDesc", vendorDesc)
        put("grade", grade)
        put("quotaType", quotaType)
        put("modelRatio", modelRatio)
        put("completionRatio", completionRatio)
        put("cacheRatio", cacheRatio)
        put("modelPrice", modelPrice)
        put("enableGroups", JSONArray(enableGroups))
        put("endpointTypes", JSONArray(endpointTypes))
        put("billingMode", billingMode)
        put("billingExpr", billingExpr)
    }

    companion object {
        private fun jsonStringList(arr: JSONArray?): List<String> {
            if (arr == null) return emptyList()
            return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }

        fun fromJson(o: JSONObject) = ModelPricingInfo(
            modelName = o.optString("modelName"),
            vendorId = o.optInt("vendorId"),
            vendorName = o.optString("vendorName"),
            vendorDesc = o.optString("vendorDesc"),
            grade = o.optString("grade", "E"),
            quotaType = o.optInt("quotaType"),
            modelRatio = o.optDouble("modelRatio"),
            completionRatio = o.optDouble("completionRatio", 1.0),
            cacheRatio = o.optDouble("cacheRatio", -1.0),
            modelPrice = o.optDouble("modelPrice"),
            enableGroups = jsonStringList(o.optJSONArray("enableGroups")),
            endpointTypes = jsonStringList(o.optJSONArray("endpointTypes")),
            billingMode = o.optString("billingMode"),
            billingExpr = o.optString("billingExpr"),
        )
    }
}

data class ModelPerfInfo(
    val modelName: String,
    val avgLatencyMs: Double,
    val successRate: Double,
    val avgTps: Double,
    val series: List<Pair<Long, Double>>,
) {
    val statusLevel: String
        get() = when {
            !successRate.isFinite() || successRate < 0.0 || successRate > 100.0 -> "unknown"
            successRate >= 100.0 -> "excellent"
            successRate >= 90.0 -> "good"
            successRate >= 70.0 -> "warning"
            else -> "critical"
        }

    val statusLabel: String
        get() = when (statusLevel) {
            "excellent" -> "极佳"
            "good" -> "良好"
            "warning" -> "波动"
            "critical" -> "异常"
            else -> "暂无数据"
        }

    fun latencyText(): String = when {
        avgLatencyMs <= 0 -> "—"
        avgLatencyMs >= 1000 -> String.format(Locale.US, "%.2fs", avgLatencyMs / 1000.0)
        else -> "${Math.round(avgLatencyMs)}ms"
    }

    fun tpsText(): String = when {
        avgTps <= 0 -> "—"
        avgTps >= 1000 -> String.format(Locale.US, "%.1Kt/s", avgTps / 1000.0)
        else -> String.format(Locale.US, "%.1ft/s", avgTps)
    }

    fun successText(): String = String.format(Locale.US, "%.2f%%", successRate)

    fun hourlyRates(windowStart: Long): List<Double?> {
        if (windowStart <= 0) return List(24) { null }
        val map = series.associate { it.first to it.second }
        return (0 until 24).map { i -> map[windowStart + i * 3600L] }
    }
}

data class ModelPerfSnapshot(
    val overallSuccessRate: Double = -1.0,
    val overallLatencyMs: Double = 0.0,
    val overallTps: Double = 0.0,
    val windowStart: Long = 0L,
    val windowEnd: Long = 0L,
    val missingDataAsGreen: Boolean = false,
    val byModel: Map<String, ModelPerfInfo> = emptyMap(),
) {
    fun toJson() = JSONObject().apply {
        put("overallSuccessRate", overallSuccessRate)
        put("overallLatencyMs", overallLatencyMs)
        put("overallTps", overallTps)
        put("windowStart", windowStart)
        put("windowEnd", windowEnd)
        put("missingDataAsGreen", missingDataAsGreen)
        put("byModel", JSONObject().apply {
            byModel.forEach { (k, v) ->
                put(k, JSONObject().apply {
                    put("m", v.modelName)
                    put("lat", v.avgLatencyMs)
                    put("sr", v.successRate)
                    put("tps", v.avgTps)
                    put("series", JSONArray(v.series.map { JSONArray(listOf(it.first, it.second)) }))
                })
            }
        })
    }

    companion object {
        fun fromJson(o: JSONObject): ModelPerfSnapshot {
            val map = mutableMapOf<String, ModelPerfInfo>()
            val obj = o.optJSONObject("byModel")
            if (obj != null) {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optJSONObject(k) ?: continue
                    val sArr = v.optJSONArray("series")
                    val series = mutableListOf<Pair<Long, Double>>()
                    if (sArr != null) {
                        for (i in 0 until sArr.length()) {
                            val p = sArr.optJSONArray(i)
                            if (p != null) series.add(Pair(p.optLong(0), p.optDouble(1)))
                        }
                    }
                    map[k] = ModelPerfInfo(
                        modelName = v.optString("m", k),
                        avgLatencyMs = v.optDouble("lat", 0.0),
                        successRate = v.optDouble("sr", 0.0),
                        avgTps = v.optDouble("tps", 0.0),
                        series = series,
                    )
                }
            }
            return ModelPerfSnapshot(
                overallSuccessRate = o.optDouble("overallSuccessRate", -1.0),
                overallLatencyMs = o.optDouble("overallLatencyMs", 0.0),
                overallTps = o.optDouble("overallTps", 0.0),
                windowStart = o.optLong("windowStart", 0L),
                windowEnd = o.optLong("windowEnd", 0L),
                missingDataAsGreen = o.optBoolean("missingDataAsGreen", false),
                byModel = map,
            )
        }
    }
}

object ApiClient {

    /** 获取真实每日一言：主接口一言网，失败回退备用一言接口；返回 句子 to 出处 */
    suspend fun getDailyQuote(): Pair<String, String> = withContext(Dispatchers.IO) {
        val ua = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36"
        val endpoints = listOf(
            "https://v1.hitokoto.cn/?encode=json",
            "https://v.api.aa1.cn/api/yiyan/index.php?type=json",
        )
        for (url in endpoints) {
            val conn = runCatching { URL(url).openConnection() as HttpURLConnection }.getOrNull() ?: continue
            try {
                conn.connectTimeout = 8000
                conn.readTimeout = 10000
                conn.setRequestProperty("Accept", "application/json")
                conn.setRequestProperty("User-Agent", ua)
                val code = conn.responseCode
                if (code in 200..299) {
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = runCatching { JSONObject(text) }.getOrNull()
                    if (json != null) {
                        val sentence = json.optString("hitokoto").takeIf { it.isNotBlank() }
                            ?: json.optString("yiyan").takeIf { it.isNotBlank() }
                        if (sentence != null) {
                            val who = json.optString("from_who").takeIf { it.isNotBlank() && it != "null" }
                            val from = (who ?: json.optString("from")).takeIf { it.isNotBlank() && it != "null" } ?: ""
                            return@withContext Pair(sentence.trim(), from.trim())
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                conn.disconnect()
            }
        }
        throw ApiException("每日一言接口暂不可用")
    }

    suspend fun getSiteInfo(baseUrl: String): SiteInfo = withContext(Dispatchers.IO) {
        val root = request(baseUrl, "/api/status", authToken = null)
        val data = root.optJSONObject("data") ?: throw ApiException("站点状态返回异常")
        val rawAnnouncements = mutableListOf<Triple<String, String, String>>() // publishDate, dateLabel, content
        val arr = data.optJSONArray("announcements")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val clean = cleanHtml(o.optString("content"))
                val pub = o.optString("publishDate", "")
                if (clean.isNotBlank()) rawAnnouncements.add(Triple(pub, formatIsoDateLabel(pub), clean))
            }
        }
        // 按发布时间从新到旧排序，确保展示的是最近两条
        rawAnnouncements.sortWith(compareByDescending<Triple<String, String, String>> { it.first })
        val announcements = rawAnnouncements.map { it.third }
        val announcementDates = rawAnnouncements.map { it.second }
        val lines = mutableListOf<Triple<String, String, String>>()
        val apiArr = data.optJSONArray("api_info")
        if (apiArr != null) {
            for (i in 0 until apiArr.length()) {
                val o = apiArr.optJSONObject(i) ?: continue
                lines.add(Triple(o.optString("route"), o.optString("url"), o.optString("description")))
            }
        }
        SiteInfo(
            systemName = data.optString("system_name", "小老鼠公益站"),
            quotaPerUnit = data.optDouble("quota_per_unit", 500000.0).takeIf { it > 0 } ?: 500000.0,
            quotaDisplayType = data.optString("quota_display_type", "CUSTOM"),
            customSymbol = data.optString("custom_currency_symbol", "🐟").ifBlank { "🐟" },
            customRate = data.optDouble("custom_currency_exchange_rate", 1.0),
            usdRate = data.optDouble("usd_exchange_rate", 1.0),
            logoUrl = resolveUrl(baseUrl, data.optString("logo", "")),
            announcements = announcements,
            announcementDates = announcementDates,
            lines = lines,
        )
    }

    suspend fun getTokenUsage(baseUrl: String, skKey: String): TokenUsage = withContext(Dispatchers.IO) {
        val root = request(baseUrl, "/api/usage/token/", authToken = skKey)
        if (!root.optBoolean("code", root.optBoolean("success", false))) {
            throw ApiException(root.optString("message").ifBlank { "API 密钥校验失败" })
        }
        val d = root.optJSONObject("data") ?: throw ApiException("密钥数据为空")
        val limits = mutableListOf<String>()
        val limitsObj = d.optJSONObject("model_limits")
        if (limitsObj != null) {
            val keys = limitsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (limitsObj.optBoolean(k, false)) limits.add(k)
            }
        }
        val uq = d.optJSONObject("user_quota")
        TokenUsage(
            name = d.optString("name", "默认密钥"),
            totalGranted = d.optLong("total_granted"),
            totalUsed = d.optLong("total_used"),
            totalAvailable = d.optLong("total_available"),
            unlimitedQuota = d.optBoolean("unlimited_quota"),
            expiresAt = d.optLong("expires_at"),
            modelLimitsEnabled = d.optBoolean("model_limits_enabled"),
            modelLimits = limits.sorted(),
            userQuotaAvailable = if (uq != null) uq.optLong("total_available") else null,
            userQuotaUsed = if (uq != null) uq.optLong("total_used") else null,
        )
    }

    private fun resolveUrl(baseUrl: String, raw: String): String {
        val r = raw.trim()
        if (r.isEmpty()) return ""
        if (r.startsWith("http://") || r.startsWith("https://")) return r
        val clean = baseUrl.trim().trimEnd('/')
        return if (r.startsWith("/")) "$clean$r" else "$clean/$r"
    }

    suspend fun getModels(baseUrl: String, skKey: String): List<ModelEntry> = withContext(Dispatchers.IO) {
        val root = request(baseUrl, "/v1/models", authToken = skKey)
        val arr = root.optJSONArray("data") ?: run {
            val errMsg = root.optJSONObject("error")?.optString("message") ?: "模型列表获取失败"
            throw ApiException(errMsg)
        }
        val list = mutableListOf<ModelEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isNotBlank()) list.add(ModelEntry(id, o.optString("owned_by", "")))
        }
        list.sortedBy { it.id.lowercase() }
    }

    suspend fun getUserSelf(baseUrl: String, pat: String): UserSelf = withContext(Dispatchers.IO) {
        val root = requestPat(baseUrl, "/api/user/self", pat)
        val d = root.optJSONObject("data") ?: throw ApiException("用户数据为空")
        UserSelf(
            id = d.optInt("id"),
            username = d.optString("username"),
            displayName = d.optString("display_name").ifBlank { d.optString("username") },
            group = d.optString("group").ifBlank { "default" },
            quota = d.optLong("quota"),
            usedQuota = d.optLong("used_quota"),
            requestCount = d.optLong("request_count"),
            email = d.optString("email", ""),
            avatarRaw = d.optString("avatar_url", ""),
        )
    }

    suspend fun getLogs(
        baseUrl: String,
        pat: String,
        page: Int,
        pageSize: Int = 20,
        type: Int = 2,
        startTimestamp: Long,
        endTimestamp: Long,
    ): Pair<List<LogEntry>, Int> = withContext(Dispatchers.IO) {
        val path = "/api/log/self?p=$page&page_size=$pageSize&type=$type" +
            "&start_timestamp=$startTimestamp&end_timestamp=$endTimestamp"
        val root = requestPat(baseUrl, path, pat)
        val d = root.optJSONObject("data") ?: return@withContext Pair(emptyList(), 0)
        val itemsArr: JSONArray? = d.optJSONArray("items")
        val list = mutableListOf<LogEntry>()
        if (itemsArr != null) {
            for (i in 0 until itemsArr.length()) {
                val o = itemsArr.optJSONObject(i) ?: continue
                list.add(LogEntry.fromJson(o))
            }
        }
        Pair(list, d.optInt("total", list.size))
    }

    suspend fun getStat(baseUrl: String, pat: String, startTimestamp: Long, endTimestamp: Long): UsageStat =
        withContext(Dispatchers.IO) {
            val root = requestPat(baseUrl, "/api/log/self/stat?start_timestamp=$startTimestamp&end_timestamp=$endTimestamp", pat)
            val d = root.optJSONObject("data")
            UsageStat(d?.optLong("quota", 0) ?: 0, d?.optInt("rpm", 0) ?: 0, d?.optInt("tpm", 0) ?: 0)
        }

    suspend fun getDailyUsage(
        baseUrl: String,
        pat: String,
        startTimestamp: Long,
        endTimestamp: Long,
    ): List<DailyBucket> = fetchQuotaData(baseUrl, pat, startTimestamp, endTimestamp).first

    suspend fun getModelUsage(
        baseUrl: String,
        pat: String,
        startTimestamp: Long,
        endTimestamp: Long,
    ): List<ModelUsageStat> = fetchQuotaData(baseUrl, pat, startTimestamp, endTimestamp).second

    suspend fun getQuotaSummary(
        baseUrl: String,
        pat: String,
        startTimestamp: Long,
        endTimestamp: Long,
    ): Pair<List<DailyBucket>, List<ModelUsageStat>> = fetchQuotaData(baseUrl, pat, startTimestamp, endTimestamp)

    private suspend fun fetchQuotaData(
        baseUrl: String,
        pat: String,
        startTimestamp: Long,
        endTimestamp: Long,
    ): Pair<List<DailyBucket>, List<ModelUsageStat>> = withContext(Dispatchers.IO) {
        val root = requestPat(baseUrl, "/api/data/self?start_timestamp=$startTimestamp&end_timestamp=$endTimestamp", pat)
        val arr = root.optJSONArray("data") ?: JSONArray()
        val byDay = mutableMapOf<String, Pair<Long, Int>>()
        val byModel = mutableMapOf<String, Triple<Long, Long, Long>>()
        val sdf = SimpleDateFormat("MM-dd", Locale.getDefault())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val ts = o.optLong("created_at")
            if (ts <= 0) continue
            val q = o.optLong("quota")
            val cnt = o.optInt("count").toLong()
            val tok = o.optLong("token_used")
            val day = sdf.format(Date(ts * 1000))
            val prev = byDay[day] ?: Pair(0L, 0)
            byDay[day] = Pair(prev.first + q, prev.second + cnt.toInt())
            val m = o.optString("model_name", "未知模型").ifBlank { "未知模型" }
            val mp = byModel[m] ?: Triple(0L, 0L, 0L)
            byModel[m] = Triple(mp.first + q, mp.second + cnt, mp.third + tok)
        }
        val result = mutableListOf<DailyBucket>()
        val dayMs = 86400_000L
        val endMs = endTimestamp * 1000
        for (offset in 6 downTo 0) {
            val label = sdf.format(Date(endMs - offset * dayMs))
            val v = byDay[label] ?: Pair(0L, 0)
            result.add(DailyBucket(label, v.first, v.second))
        }
        val modelStats = byModel.map { (name, t) -> ModelUsageStat(name, t.first, t.second, t.third) }
            .sortedByDescending { it.quota }
        Pair(result, modelStats)
    }

    // ==================== Token (Key) Management (PAT required) ====================

    suspend fun getTokens(baseUrl: String, pat: String): List<ApiToken> = withContext(Dispatchers.IO) {
        val root = requestPat(baseUrl, "/api/token/?p=1&page_size=100", pat)
        val d = root.optJSONObject("data")
        val arr = d?.optJSONArray("items") ?: (if (root.optJSONArray("data") != null) root.optJSONArray("data") else null)
        val list = mutableListOf<ApiToken>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { list.add(ApiToken.fromJson(it)) }
            }
        }
        list
    }

    suspend fun createToken(
        baseUrl: String,
        pat: String,
        name: String,
        remainQuota: Long,
        unlimitedQuota: Boolean,
        expiredTime: Long,
        allowUserQuotaQuery: Boolean,
    ): Unit = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("name", name)
            put("remain_quota", remainQuota)
            put("unlimited_quota", unlimitedQuota)
            put("expired_time", expiredTime)
            put("model_limits_enabled", false)
            put("model_limits", "")
            put("allow_user_quota_query", allowUserQuotaQuery)
        }
        requestPat(baseUrl, "/api/token/", pat, method = "POST", body = body)
    }

    suspend fun getTokenKey(baseUrl: String, pat: String, id: Int): String = withContext(Dispatchers.IO) {
        val root = requestPat(baseUrl, "/api/token/$id/key", pat, method = "POST")
        val raw = root.optJSONObject("data")?.optString("key") ?: throw ApiException("未返回完整密钥")
        if (raw.startsWith("sk-")) raw else "sk-$raw"
    }

    suspend fun updateTokenStatus(baseUrl: String, pat: String, token: ApiToken, enable: Boolean): Unit =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put("id", token.id)
                put("name", token.name)
                put("status", if (enable) 1 else 2)
                put("remain_quota", token.remainQuota)
                put("unlimited_quota", token.unlimitedQuota)
                put("expired_time", token.expiredTime)
                put("model_limits_enabled", token.modelLimitsEnabled)
                put("model_limits", token.modelLimitsRaw)
                put("group", token.group)
            }
            requestPat(baseUrl, "/api/token/?status_only=true", pat, method = "PUT", body = body)
        }

    suspend fun deleteToken(baseUrl: String, pat: String, id: Int): Unit = withContext(Dispatchers.IO) {
        requestPat(baseUrl, "/api/token/$id", pat, method = "DELETE")
    }


    suspend fun getModelSquarePricing(baseUrl: String): Pair<List<ModelPricingInfo>, Map<String, Double>> =
        withContext(Dispatchers.IO) {
            val root = request(baseUrl, "/api/pricing", authToken = null)
            val arr = root.optJSONArray("data") ?: throw ApiException("模型广场返回为空")
            val vendors = mutableMapOf<Int, Pair<String, String>>()
            val vArr = root.optJSONArray("vendors")
            if (vArr != null) {
                for (i in 0 until vArr.length()) {
                    val v = vArr.optJSONObject(i) ?: continue
                    vendors[v.optInt("id")] = Pair(v.optString("name", ""), v.optString("description", ""))
                }
            }
            val groupRatios = mutableMapOf<String, Double>()
            val grObj = root.optJSONObject("group_ratio")
            if (grObj != null) {
                val keys = grObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    groupRatios[k] = grObj.optDouble(k, 1.0)
                }
            }
            val list = mutableListOf<ModelPricingInfo>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("model_name", "").trim()
                if (name.isEmpty()) continue
                val vid = o.optInt("vendor_id", 0)
                val vendor = vendors[vid]
                list.add(
                    ModelPricingInfo(
                        modelName = name,
                        vendorId = vid,
                        vendorName = vendor?.first.orEmpty(),
                        vendorDesc = vendor?.second.orEmpty(),
                        grade = o.optString("grade", "E").ifBlank { "E" }.uppercase(),
                        quotaType = o.optInt("quota_type", 0),
                        modelRatio = o.optDouble("model_ratio", 0.0),
                        completionRatio = o.optDouble("completion_ratio", 1.0),
                        cacheRatio = if (o.has("cache_ratio") && !o.isNull("cache_ratio")) o.optDouble("cache_ratio") else -1.0,
                        modelPrice = o.optDouble("model_price", 0.0),
                        enableGroups = jsonStringList(o.optJSONArray("enable_groups")),
                        endpointTypes = jsonStringList(o.optJSONArray("supported_endpoint_types")),
                        billingMode = o.optString("billing_mode", ""),
                        billingExpr = o.optString("billing_expr", ""),
                    )
                )
            }
            Pair(list.sortedBy { it.modelName.lowercase() }, groupRatios)
        }

    suspend fun getModelPerfSummary(baseUrl: String, hours: Int = 24): ModelPerfSnapshot =
        withContext(Dispatchers.IO) {
            val root = request(baseUrl, "/api/perf-metrics/summary?hours=$hours", authToken = null)
            val d = root.optJSONObject("data") ?: throw ApiException("健康度返回为空")
            val summary = d.optJSONObject("summary")
            val map = mutableMapOf<String, ModelPerfInfo>()
            val arr = d.optJSONArray("models")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("model_name", "")
                    if (name.isBlank()) continue
                    val seriesArr = o.optJSONArray("recent_success_series")
                    val series = mutableListOf<Pair<Long, Double>>()
                    if (seriesArr != null) {
                        for (j in 0 until seriesArr.length()) {
                            val s = seriesArr.optJSONObject(j) ?: continue
                            series.add(Pair(s.optLong("ts"), s.optDouble("success_rate", 0.0)))
                        }
                    }
                    map[name] = ModelPerfInfo(
                        modelName = name,
                        avgLatencyMs = o.optDouble("avg_latency_ms", 0.0),
                        successRate = o.optDouble("success_rate", 0.0),
                        avgTps = o.optDouble("avg_tps", 0.0),
                        series = series,
                    )
                }
            }
            ModelPerfSnapshot(
                overallSuccessRate = summary?.optDouble("success_rate", -1.0) ?: -1.0,
                overallLatencyMs = summary?.optDouble("avg_latency_ms", 0.0) ?: 0.0,
                overallTps = summary?.optDouble("avg_tps", 0.0) ?: 0.0,
                windowStart = d.optLong("window_start", 0L),
                windowEnd = d.optLong("window_end", 0L),
                missingDataAsGreen = d.optBoolean("missing_data_as_green", false),
                byModel = map,
            )
        }

    private fun jsonStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
    }

    private fun formatIsoDateLabel(iso: String): String {
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }
            val dt = parser.parse(iso.take(19)) ?: return iso.take(10)
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(dt.time))
        }.getOrElse { iso.take(10) }
    }

    private suspend fun requestPat(
        baseUrl: String,
        path: String,
        pat: String,
        method: String = "GET",
        body: JSONObject? = null,
    ): JSONObject {
        val root = request(baseUrl, path, authToken = pat.trim(), method = method, body = body)
        if (!root.optBoolean("success", false)) {
            val msg = root.optString("message").ifBlank { "请求失败" }
            val hint = if (msg.contains("权限") || msg.contains("privilege", true)) {
                "（当前 PAT 权限不足：请在站点「个人设置-访问令牌」重新生成并勾选所需接口权限）"
            } else ""
            throw ApiException("访问令牌接口报错：$msg$hint")
        }
        return root
    }

    suspend fun chatCompletion(
        baseUrl: String,
        skKey: String,
        model: String,
        turns: List<ChatTurnPayload>,
    ): ChatCompletionResult = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val msgsArr = JSONArray()
        turns.forEach { turn ->
            val m = JSONObject().put("role", turn.role)
            if (turn.imagePaths.isEmpty()) {
                m.put("content", turn.text)
            } else {
                val parts = JSONArray()
                if (turn.text.isNotBlank()) {
                    parts.put(JSONObject().put("type", "text").put("text", turn.text))
                }
                turn.imagePaths.forEach { path ->
                    val file = java.io.File(path)
                    if (file.exists()) {
                        val b64 = android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
                        parts.put(
                            JSONObject().put("type", "image_url").put(
                                "image_url",
                                JSONObject().put("url", "data:image/jpeg;base64,$b64"),
                            ),
                        )
                    }
                }
                m.put("content", parts)
            }
            msgsArr.put(m)
        }
        val body = JSONObject()
            .put("model", model)
            .put("stream", false)
            .put("messages", msgsArr)

        val startAt = System.currentTimeMillis()
        val conn = (URL("$cleanBase/v1/chat/completions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 180000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            val token = skKey.trim()
            setRequestProperty("Authorization", if (token.startsWith("Bearer ")) token else "Bearer $token")
            doOutput = true
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = stream.bufferedReader().use { it.readText() }
            val dur = System.currentTimeMillis() - startAt
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (code !in 200..299) {
                val msg = json?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: json?.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: text.take(200).ifBlank { "HTTP $code" }
                throw ApiException("HTTP $code：$msg")
            }
            if (json == null) throw ApiException("响应解析失败（HTTP $code）：${text.take(200)}")
            val choice = json.optJSONArray("choices")?.optJSONObject(0)
                ?: throw ApiException("响应中缺少 choices：${text.take(200)}")
            val msgObj = choice.optJSONObject("message") ?: JSONObject()
            val contentRaw = msgObj.opt("content")
            val content = when (contentRaw) {
                is String -> contentRaw
                is JSONArray -> (0 until contentRaw.length()).mapNotNull { i ->
                    val p = contentRaw.optJSONObject(i)
                    p?.optString("text")?.takeIf { it.isNotEmpty() }
                }.joinToString("\n")
                else -> ""
            }.ifBlank {
                msgObj.optString("reasoning_content", "").ifBlank { "（模型返回了空内容）" }
            }
            val usage = json.optJSONObject("usage")
            ChatCompletionResult(
                content = content,
                promptTokens = usage?.optLong("prompt_tokens", 0L) ?: 0L,
                completionTokens = usage?.optLong("completion_tokens", 0L) ?: 0L,
                totalTokens = usage?.optLong("total_tokens", 0L) ?: 0L,
                durationMs = dur,
            )
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun request(
        baseUrl: String,
        path: String,
        authToken: String?,
        method: String = "GET",
        body: JSONObject? = null,
    ): JSONObject = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val conn = (URL("$cleanBase$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12000
            readTimeout = 18000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")
            setRequestProperty("Cache-Control", "no-cache")
            if (!authToken.isNullOrBlank()) {
                val token = authToken.trim()
                setRequestProperty("Authorization", if (token.startsWith("Bearer ")) token else "Bearer $token")
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = stream.bufferedReader().use { it.readText() }
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                throw ApiException("接口返回非 JSON（HTTP $code）")
            }
            if (code !in 200..299) {
                val msg = json.optString("message").ifBlank {
                    json.optJSONObject("error")?.optString("message") ?: "HTTP $code"
                }
                val hint = if (code == 401 || code == 403) "（未授权，请检查密钥或访问令牌权限）" else ""
                throw ApiException("$msg$hint")
            }
            json
        } finally {
            conn.disconnect()
        }
    }

    private fun cleanHtml(raw: String): String {
        return raw.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
