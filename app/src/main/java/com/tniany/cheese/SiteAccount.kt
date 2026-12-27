package com.tniany.cheese

import org.json.JSONObject
import java.util.Locale

/**
 * 公益站档案：每个站点独立保存自己的 PAT、选中的 sk Key 与总览指标缓存。
 * 内置的小老鼠公益站 isBuiltin = true，永久保留、不可从列表删除。
 */
data class SiteAccount(
    val id: String,
    val name: String,
    val baseUrl: String,
    val isBuiltin: Boolean = false,
    val pat: String = "",
    val skKey: String = "",
    val selectedKeyName: String = "",
    val systemName: String = "",
    val logoUrl: String = "",
    val quotaPerUnit: Double = 500000.0,
    val quotaDisplayType: String = "CUSTOM",
    val customSymbol: String = "🐟",
    val customRate: Double = 1.0,
    val usdRate: Double = 1.0,
    val userDisplayName: String = "",
    val userUsername: String = "",
    val userGroup: String = "",
    val userAvatarUrl: String = "",
    val userQuota: Long = 0L,
    val userUsedQuota: Long = 0L,
    val totalRequestCount: Long = 0L,
    val todayCalls: Long = 0L,
    val weekCalls: Long = 0L,
    val weekTokens: Long = 0L,
    val overviewUpdatedAt: Long = 0L,
    val overviewStatus: String = "",
) {
    val hasPat: Boolean get() = pat.isNotBlank()

    /** 站点展示名：优先使用备注名，其次用站点 system_name */
    val title: String
        get() = name.ifBlank { systemName }.ifBlank { if (isBuiltin) "小老鼠公益站" else hostLabel }

    val hostLabel: String
        get() = baseUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')

    fun formatBalance(quota: Long): String {
        val info = SiteInfo(
            systemName = systemName.ifBlank { title },
            quotaPerUnit = quotaPerUnit.takeIf { it > 0 } ?: 500000.0,
            quotaDisplayType = quotaDisplayType,
            customSymbol = customSymbol.ifBlank { "🐟" },
            customRate = customRate,
            usdRate = usdRate,
            logoUrl = logoUrl,
        )
        return info.formatQuota(quota)
    }

    /** 折算为美元数值（quota / quotaPerUnit 即 USD 基准），跨币种站点统一展示用 */
    fun quotaToUsd(quota: Long): Double = quota / (quotaPerUnit.takeIf { it > 0 } ?: 500000.0)

    fun formatUsdBalance(quota: Long): String {
        val v = quotaToUsd(quota)
        val digits = if (kotlin.math.abs(v) >= 1.0) 2 else 4
        return "$" + String.format(Locale.US, "%,.${digits}f", v)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("baseUrl", baseUrl)
        put("isBuiltin", isBuiltin)
        put("pat", pat)
        put("skKey", skKey)
        put("selectedKeyName", selectedKeyName)
        put("systemName", systemName)
        put("logoUrl", logoUrl)
        put("quotaPerUnit", quotaPerUnit)
        put("quotaDisplayType", quotaDisplayType)
        put("customSymbol", customSymbol)
        put("customRate", customRate)
        put("usdRate", usdRate)
        put("userDisplayName", userDisplayName)
        put("userUsername", userUsername)
        put("userGroup", userGroup)
        put("userAvatarUrl", userAvatarUrl)
        put("userQuota", userQuota)
        put("userUsedQuota", userUsedQuota)
        put("totalRequestCount", totalRequestCount)
        put("todayCalls", todayCalls)
        put("weekCalls", weekCalls)
        put("weekTokens", weekTokens)
        put("overviewUpdatedAt", overviewUpdatedAt)
        put("overviewStatus", overviewStatus)
    }

    companion object {
        const val BUILTIN_ID = "builtin_tniay"
        const val BUILTIN_URL = "https://api.tniay.top/"
        const val BUILTIN_NAME = "小老鼠公益站"

        fun builtin(): SiteAccount = SiteAccount(
            id = BUILTIN_ID,
            name = BUILTIN_NAME,
            baseUrl = BUILTIN_URL,
            isBuiltin = true,
            systemName = BUILTIN_NAME,
        )

        fun normalizeUrl(raw: String): String {
            var s = raw.trim()
            if (s.isBlank()) return BUILTIN_URL
            if (!s.startsWith("http://", ignoreCase = true) && !s.startsWith("https://", ignoreCase = true)) {
                s = "https://$s"
            }
            return s.trimEnd('/') + "/"
        }

        fun fromJson(o: JSONObject) = SiteAccount(
            id = o.optString("id"),
            name = o.optString("name"),
            baseUrl = normalizeUrl(o.optString("baseUrl", BUILTIN_URL)),
            isBuiltin = o.optBoolean("isBuiltin", false),
            pat = o.optString("pat", ""),
            skKey = o.optString("skKey", ""),
            selectedKeyName = o.optString("selectedKeyName", ""),
            systemName = o.optString("systemName", ""),
            logoUrl = o.optString("logoUrl", ""),
            quotaPerUnit = o.optDouble("quotaPerUnit", 500000.0),
            quotaDisplayType = o.optString("quotaDisplayType", "CUSTOM"),
            customSymbol = o.optString("customSymbol", "🐟"),
            customRate = o.optDouble("customRate", 1.0),
            usdRate = o.optDouble("usdRate", 1.0),
            userDisplayName = o.optString("userDisplayName", ""),
            userUsername = o.optString("userUsername", ""),
            userGroup = o.optString("userGroup", ""),
            userAvatarUrl = o.optString("userAvatarUrl", ""),
            userQuota = o.optLong("userQuota", 0L),
            userUsedQuota = o.optLong("userUsedQuota", 0L),
            totalRequestCount = o.optLong("totalRequestCount", 0L),
            todayCalls = o.optLong("todayCalls", 0L),
            weekCalls = o.optLong("weekCalls", 0L),
            weekTokens = o.optLong("weekTokens", 0L),
            overviewUpdatedAt = o.optLong("overviewUpdatedAt", 0L),
            overviewStatus = o.optString("overviewStatus", ""),
        )
    }
}
