package com.tniany.cheese

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

class DashboardStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = context.getSharedPreferences("newapi_dashboard_prefs", Context.MODE_PRIVATE)

    init {
        runCatching {
            val launches = prefs.getInt("app_launch_count", 0) + 1
            prefs.edit().putInt("app_launch_count", launches).apply()
        }
    }

    val appLaunchCount: Int
        get() = prefs.getInt("app_launch_count", 1)

    var starPromptNeverShow by mutableStateOf(prefs.getBoolean("star_prompt_never", false))
        private set

    var starPromptClicked by mutableStateOf(prefs.getLong("star_prompt_clicked_at", 0L) > 0L)
        private set

    val starPromptLastDismissAt: Long
        get() = prefs.getLong("star_prompt_last_dismiss_at", 0L)

    fun markStarClicked() {
        prefs.edit().putLong("star_prompt_clicked_at", System.currentTimeMillis()).apply()
        starPromptClicked = true
    }

    fun dismissStarPrompt() {
        prefs.edit().putLong("star_prompt_last_dismiss_at", System.currentTimeMillis()).apply()
    }

    fun neverShowStarPrompt() {
        prefs.edit().putBoolean("star_prompt_never", true).apply()
        starPromptNeverShow = true
    }

    var customAvatarPath by mutableStateOf(prefs.getString("custom_avatar_path", "") ?: "")
        private set

    suspend fun saveCustomAvatar(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val cr = appContext.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) throw IllegalArgumentException("无法解析图片")

            var sample = 1
            while (maxOf(boundsOpts.outWidth, boundsOpts.outHeight) / (sample * 2) >= 512) sample *= 2
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: throw IllegalArgumentException("读取图片失败")

            val side = minOf(raw.width, raw.height)
            val square = Bitmap.createBitmap(raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side)
            val scaled = Bitmap.createScaledBitmap(square, 384, 384, true)

            val dir = appContext.filesDir
            dir.listFiles()?.filter { it.name.startsWith("custom_avatar_") }?.forEach { it.delete() }
            val outFile = File(dir, "custom_avatar_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, 90, out) }

            if (square !== raw && !square.isRecycled) square.recycle()
            if (!scaled.isRecycled) scaled.recycle()
            if (!raw.isRecycled) raw.recycle()

            prefs.edit().putString("custom_avatar_path", outFile.absolutePath).apply()
            withContext(Dispatchers.Main) { customAvatarPath = outFile.absolutePath }
            true
        }.getOrDefault(false)
    }

    fun clearCustomAvatar() {
        appContext.filesDir.listFiles()?.filter { it.name.startsWith("custom_avatar_") }?.forEach { it.delete() }
        prefs.edit().remove("custom_avatar_path").apply()
        customAvatarPath = ""
    }

    var baseUrl by mutableStateOf(prefs.getString("baseUrl", DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL)
        private set
    var skKey by mutableStateOf(prefs.getString("skKey", "") ?: "")
        private set
    var selectedKeyName by mutableStateOf(prefs.getString("selectedKeyName", "") ?: "")
        private set
    var pat by mutableStateOf(prefs.getString("pat", "") ?: "")
        private set

    var sites by mutableStateOf<List<SiteAccount>>(emptyList())
        private set
    var activeSiteId by mutableStateOf(prefs.getString("active_site_id", SiteAccount.BUILTIN_ID) ?: SiteAccount.BUILTIN_ID)
        private set
    var isOverviewLoading by mutableStateOf(false)
        private set
    var overviewLastSyncLabel by mutableStateOf("尚未同步")
        private set

    val activeSite: SiteAccount
        get() = sites.firstOrNull { it.id == activeSiteId }
            ?: sites.firstOrNull { it.isBuiltin }
            ?: SiteAccount.builtin()
    val activeSiteTitle: String get() = activeSite.title
    val boundSitesCount: Int get() = sites.count { it.hasPat }

    var colorMode by mutableIntStateOf(prefs.getInt("colorMode", 3))
        private set
    var liquidGlassEnabled by mutableStateOf(prefs.getBoolean("liquidGlassEnabled", true))
        private set
    var multiSiteEnabled by mutableStateOf(prefs.getBoolean("multi_site_enabled", false))
        private set
    var dailyQuote by mutableStateOf(prefs.getString("daily_quote_text", "") ?: "")
        private set
    var dailyQuoteFrom by mutableStateOf(prefs.getString("daily_quote_from", "") ?: "")
        private set
    var isDailyQuoteLoading by mutableStateOf(false)
        private set

    var site by mutableStateOf(SiteInfo())
        private set
    var tokenUsage by mutableStateOf<TokenUsage?>(null)
        private set
    var user by mutableStateOf<UserSelf?>(null)
        private set
    var stat by mutableStateOf<UsageStat?>(null)
        private set
    var models by mutableStateOf<List<ModelEntry>>(emptyList())
        private set
    var squareModels by mutableStateOf<List<ModelPricingInfo>>(emptyList())
        private set
    var squareGroupRatios by mutableStateOf<Map<String, Double>>(emptyMap())
        private set
    var perfSnapshot by mutableStateOf(ModelPerfSnapshot())
        private set
    var isSquareLoading by mutableStateOf(false)
        private set
    var squareError by mutableStateOf<String?>(null)
        private set
    var squareUpdatedLabel by mutableStateOf("尚未同步")
        private set
    var isKeyModelsLoading by mutableStateOf(false)
        private set
    var daily by mutableStateOf<List<DailyBucket>>(emptyList())
        private set
    var modelStats by mutableStateOf<List<ModelUsageStat>>(emptyList())
        private set
    var recentLogs by mutableStateOf<List<LogEntry>>(emptyList())
        private set

    var logs by mutableStateOf<List<LogEntry>>(emptyList())
        private set
    var logsTotal by mutableIntStateOf(0)
        private set
    var logsPage by mutableIntStateOf(1)
        private set
    var lastSyncLabel by mutableStateOf("尚未同步")
        private set

    val logsTotalPages: Int
        get() = ((logsTotal + LOG_PAGE_SIZE - 1) / LOG_PAGE_SIZE).coerceAtLeast(1)
    var logTypeFilter by mutableIntStateOf(2)
        private set

    var apiTokens by mutableStateOf<List<ApiToken>>(emptyList())
        private set
    var isTokensLoading by mutableStateOf(false)
        private set
    var isTokenMutating by mutableStateOf(false)
        private set

    var isLoading by mutableStateOf(false)
        private set
    var isLogsLoading by mutableStateOf(false)
        private set
    var statusText by mutableStateOf("尚未同步数据")
        private set
    var errorText by mutableStateOf<String?>(null)
        private set
    var patAuthInvalid by mutableStateOf(false)
        private set
    var actionMessage by mutableStateOf<String?>(null)
        private set

    val hasSk: Boolean get() = skKey.isNotBlank()
    val hasPat: Boolean get() = pat.isNotBlank()
    val hasAnyCredential: Boolean get() = hasSk || hasPat

    val mainBalanceQuota: Long?
        get() = when {
            user != null -> user!!.quota
            tokenUsage?.userQuotaAvailable != null -> tokenUsage!!.userQuotaAvailable
            tokenUsage != null && !tokenUsage!!.unlimitedQuota -> tokenUsage!!.totalAvailable
            else -> null
        }

    val mainBalanceLabel: String
        get() = when {
            isLoading && mainBalanceQuota == null -> "同步中…"
            mainBalanceQuota != null -> site.formatQuota(mainBalanceQuota!!)
            tokenUsage?.unlimitedQuota == true -> "无限额度"
            !hasAnyCredential -> "未配置密钥"
            else -> "--"
        }

    init {
        initSites()
        loadCache()
        loadSquareCache()
    }


    private fun defaultSiteInfoForAccount(a: SiteAccount): SiteInfo = SiteInfo(
        systemName = a.systemName.ifBlank { a.title },
        quotaPerUnit = a.quotaPerUnit.takeIf { it > 0 } ?: 500000.0,
        quotaDisplayType = a.quotaDisplayType.ifBlank { "CUSTOM" },
        customSymbol = a.customSymbol.ifBlank { "🐟" },
        customRate = a.customRate,
        usdRate = a.usdRate,
        logoUrl = a.logoUrl,
    )

    private fun dashCacheKey(siteId: String) = "site_dash_cache_$siteId"
    private fun squareCacheKey(siteId: String) = "model_square_cache_$siteId"

    private fun initSites() {
        val saved = prefs.getString("sites_v1_json", null)
        val parsed = mutableListOf<SiteAccount>()
        if (!saved.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(saved)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val item = SiteAccount.fromJson(o)
                    if (item.id.isNotBlank() && parsed.none { it.id == item.id || it.baseUrl.equals(item.baseUrl, true) }) {
                        parsed.add(item)
                    }
                }
            }
        }
        // 首次升级迁移：把旧的单站点凭证归入对应公益站档案
        if (saved == null) {
            val legacyUrl = SiteAccount.normalizeUrl(prefs.getString("baseUrl", DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL)
            val legacyPat = prefs.getString("pat", "") ?: ""
            val legacySk = prefs.getString("skKey", "") ?: ""
            val legacyName = prefs.getString("selectedKeyName", "") ?: ""
            if (legacyPat.isNotBlank() || legacySk.isNotBlank()) {
                if (legacyUrl.equals(SiteAccount.BUILTIN_URL, ignoreCase = true)) {
                    parsed.add(SiteAccount.builtin().copy(pat = legacyPat, skKey = legacySk, selectedKeyName = legacyName))
                } else {
                    val host = legacyUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')
                    parsed.add(SiteAccount(id = "site_legacy", name = host, baseUrl = legacyUrl, pat = legacyPat, skKey = legacySk, selectedKeyName = legacyName))
                    activeSiteId = "site_legacy"
                }
            }
        }
        // 小老鼠公益站必须永久保留且位于首位，且地址固定
        val existingBuiltinIdx = parsed.indexOfFirst { it.isBuiltin || it.baseUrl.equals(SiteAccount.BUILTIN_URL, ignoreCase = true) }
        if (existingBuiltinIdx >= 0) {
            val b = parsed.removeAt(existingBuiltinIdx)
            parsed.add(0, b.copy(id = SiteAccount.BUILTIN_ID, isBuiltin = true, name = SiteAccount.BUILTIN_NAME, baseUrl = SiteAccount.BUILTIN_URL))
        } else {
            parsed.add(0, SiteAccount.builtin())
        }
        if (parsed.none { it.id == activeSiteId }) activeSiteId = SiteAccount.BUILTIN_ID
        sites = parsed
        applyActiveProfileToState()
        persistSites()
    }

    private fun applyActiveProfileToState() {
        val a = activeSite
        baseUrl = a.baseUrl
        pat = a.pat
        skKey = a.skKey
        selectedKeyName = a.selectedKeyName
    }

    private fun persistSites() {
        val arr = JSONArray()
        sites.forEach { arr.put(it.toJson()) }
        val a = activeSite
        prefs.edit()
            .putString("sites_v1_json", arr.toString())
            .putString("active_site_id", activeSiteId)
            .putString("baseUrl", baseUrl)
            .putString("pat", pat)
            .putString("skKey", skKey)
            .putString("selectedKeyName", selectedKeyName)
            .apply()
    }

    private fun replaceSiteInList(updated: SiteAccount) {
        val idx = sites.indexOfFirst { it.id == updated.id }
        sites = if (idx >= 0) sites.mapIndexed { i, s -> if (i == idx) updated else s } else sites + updated
    }

    private fun resetDashboardState() {
        site = defaultSiteInfoForAccount(activeSite)
        tokenUsage = null
        user = null
        stat = null
        models = emptyList()
        daily = emptyList()
        modelStats = emptyList()
        recentLogs = emptyList()
        logs = emptyList()
        apiTokens = emptyList()
        logsTotal = 0
        logsPage = 1
        logTypeFilter = 2
        errorText = null
        patAuthInvalid = false
        statusText = "尚未同步数据"
    }

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    /** 拉取每日一言：默认当天缓存命中不重复请求；force=true 时强制换一句新文案 */
    suspend fun refreshDailyQuote(force: Boolean = false) {
        val today = todayDateKey()
        if (!force) {
            val cachedDate = prefs.getString("daily_quote_date", "") ?: ""
            if (cachedDate == today && dailyQuote.isNotBlank()) return
        }
        if (isDailyQuoteLoading) return
        isDailyQuoteLoading = true
        try {
            val (sentence, from) = ApiClient.getDailyQuote()
            dailyQuote = sentence
            dailyQuoteFrom = from
            prefs.edit()
                .putString("daily_quote_date", today)
                .putString("daily_quote_text", sentence)
                .putString("daily_quote_from", from)
                .apply()
        } catch (_: Exception) {
            // 接口异常时保留当前展示内容，由界面本地兜底
        } finally {
            isDailyQuoteLoading = false
        }
    }

    fun consumeActionMessage() {
        actionMessage = null
    }

    fun notifyAction(message: String) {
        actionMessage = message
    }

    /**
     * 联网验证 PAT 并获取真实用户资料：只有拿到有效 UserSelf 才落盘保存。
     * 返回 null 表示成功；非 null 为失败原因（不落盘、不改动原有凭证）。
     */
    suspend fun validateAndSaveCredentials(url: String, accessToken: String): String? {
        val cleanUrl = if (activeSite.isBuiltin) SiteAccount.BUILTIN_URL else SiteAccount.normalizeUrl(url)
        val cleanPat = accessToken.trim().removePrefix("Bearer ").trim()
        if (cleanPat.isBlank()) return "请填写系统访问令牌（PAT）"
        val verified = try {
            ApiClient.getUserSelf(cleanUrl, cleanPat)
        } catch (e: Exception) {
            val raw = e.message?.trim().orEmpty()
            return if (raw.isBlank()) "验证请求失败：请检查网络连接或访问令牌是否有效" else raw
        }
        if (verified.id <= 0 && verified.username.isBlank()) {
            return "接口未返回真实用户资料，已拒绝绑定"
        }
        val targetUrl = if (activeSite.isBuiltin) SiteAccount.BUILTIN_URL else SiteAccount.normalizeUrl(url)
        val nextSk = if (cleanPat != pat) "" else skKey
        saveCredentials(targetUrl, nextSk, cleanPat)
        user = verified
        patAuthInvalid = false
        // 自动同步站点名称/货币与首把可用 Key（失败不阻塞绑定）
        val siteInfo = runCatching { ApiClient.getSiteInfo(cleanUrl) }.getOrNull()
        if (siteInfo != null) site = siteInfo
        runCatching {
            val tokens = ApiClient.getTokens(cleanUrl, cleanPat)
            val firstOk = tokens.firstOrNull { it.status == 1 }
            if (firstOk != null) {
                ApiClient.getTokenKey(cleanUrl, cleanPat, firstOk.id)?.let { full ->
                    setPrimarySk(full, firstOk.name)
                }
            }
        }
        saveCache()
        return null
    }

    fun saveCredentials(url: String, sk: String, accessToken: String) {
        val cleanUrl = if (activeSite.isBuiltin) SiteAccount.BUILTIN_URL else SiteAccount.normalizeUrl(url.ifBlank { DEFAULT_BASE_URL })
        val cleanSk = sk.trim().removePrefix("Bearer ").trim()
        val cleanPat = accessToken.trim().removePrefix("Bearer ").trim()
        val skChanged = cleanSk != skKey
        baseUrl = cleanUrl
        skKey = cleanSk
        pat = cleanPat
        if (skChanged) selectedKeyName = ""
        val updated = activeSite.copy(
            baseUrl = cleanUrl,
            skKey = cleanSk,
            pat = cleanPat,
            selectedKeyName = if (skChanged) "" else selectedKeyName,
        )
        replaceSiteInList(updated)
        persistSites()
    }

    fun setPrimarySk(fullKey: String, label: String? = null) {
        val clean = fullKey.trim()
        skKey = clean
        if (!label.isNullOrBlank()) selectedKeyName = label
        prefs.edit().putString("skKey", clean).apply {
            if (!label.isNullOrBlank()) putString("selectedKeyName", label)
        }.apply()
        replaceSiteInList(activeSite.copy(skKey = clean, selectedKeyName = selectedKeyName))
        persistSites()
        tokenUsage = null
        models = emptyList()
        saveCache()
    }

    /** 仅解绑当前公益站的凭证：站点档案本身（含内置小老鼠公益站）保留在列表中 */
    fun clearCredentials() {
        unbindSite(activeSite.id)
    }

    fun unbindSite(siteId: String) {
        val target = sites.firstOrNull { it.id == siteId } ?: return
        val cleared = target.copy(
            pat = "",
            skKey = "",
            selectedKeyName = "",
            userDisplayName = "",
            userUsername = "",
            userGroup = "",
            userAvatarUrl = "",
            userQuota = 0L,
            userUsedQuota = 0L,
            totalRequestCount = 0L,
            todayCalls = 0L,
            weekCalls = 0L,
            weekTokens = 0L,
            overviewUpdatedAt = 0L,
            overviewStatus = "",
        )
        if (siteId == activeSite.id) {
            skKey = ""
            selectedKeyName = ""
            pat = ""
            resetDashboardState()
            prefs.edit()
                .remove("skKey").remove("pat").remove("selectedKeyName")
                .remove(dashCacheKey(siteId))
                .apply()
            replaceSiteInList(cleared)
            persistSites()
            statusText = "当前公益站已解绑"
        } else {
            replaceSiteInList(cleared)
            prefs.edit().remove(dashCacheKey(siteId)).apply()
            persistSites()
        }
    }

    /** 切换当前公益站：完整切换 URL / PAT / 当前 Key 与该站自己的缓存 */
    fun switchActiveSite(siteId: String): Boolean {
        val target = sites.firstOrNull { it.id == siteId } ?: return false
        if (!multiSiteEnabled && !target.isBuiltin) return false
        if (target.id == activeSiteId) return true
        saveCache()
        activeSiteId = target.id
        applyActiveProfileToState()
        resetDashboardState()
        loadCache()
        loadSquareCache()
        persistSites()
        return true
    }

    suspend fun switchActiveSiteAndRefresh(siteId: String): Boolean {
        if (!switchActiveSite(siteId)) return false
        if (hasAnyCredential) {
            refreshAll(silent = false, includeHeavy = true)
        } else {
            refreshSiteOnly()
        }
        refreshModelSquare()
        return true
    }

    /** 添加新公益站（URL + PAT），或对已有公益站换绑 PAT。成功后自动切为该站当前工作区。 */
    suspend fun bindOrAddSite(siteId: String? = null, nameInput: String = "", urlInput: String, accessToken: String): String? {
        val targetExisting = siteId?.let { id -> sites.firstOrNull { it.id == id } }
        val cleanUrl = when {
            targetExisting?.isBuiltin == true -> SiteAccount.BUILTIN_URL
            targetExisting != null -> targetExisting.baseUrl
            else -> SiteAccount.normalizeUrl(urlInput)
        }
        val cleanPat = accessToken.trim().removePrefix("Bearer ").trim()
        if (cleanPat.isBlank()) return "请填写系统访问令牌（PAT）"
        val host = cleanUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')
        if (host.isBlank() || host.contains(' ') || !host.contains('.')) {
            return "请填写有效的站点地址，例如 https://api.example.top"
        }
        val verified = try {
            ApiClient.getUserSelf(cleanUrl, cleanPat)
        } catch (e: Exception) {
            val raw = e.message?.trim().orEmpty()
            return if (raw.isBlank()) "验证请求失败：请检查网络连接或访问令牌是否有效" else raw
        }
        if (verified.id <= 0 && verified.username.isBlank()) {
            return "接口未返回真实用户资料，已拒绝绑定"
        }
        val siteInfo = runCatching { ApiClient.getSiteInfo(cleanUrl) }.getOrNull()
        val existing = targetExisting ?: sites.firstOrNull { it.baseUrl.equals(cleanUrl, ignoreCase = true) }
        val resolvedName = when {
            existing?.isBuiltin == true -> SiteAccount.BUILTIN_NAME
            nameInput.trim().isNotBlank() -> nameInput.trim()
            existing != null && existing.name.isNotBlank() -> existing.name
            siteInfo != null && siteInfo.systemName.isNotBlank() && siteInfo.systemName != "小老鼠公益站" -> siteInfo.systemName
            else -> host
        }
        val baseProfile = existing ?: SiteAccount(
            id = "site_" + java.util.UUID.randomUUID().toString().replace("-", "").take(10),
            name = resolvedName,
            baseUrl = cleanUrl,
            isBuiltin = false,
        )
        val updated = baseProfile.copy(
            name = resolvedName,
            baseUrl = if (baseProfile.isBuiltin) SiteAccount.BUILTIN_URL else cleanUrl,
            systemName = siteInfo?.systemName ?: baseProfile.systemName,
            logoUrl = siteInfo?.logoUrl ?: baseProfile.logoUrl,
            quotaPerUnit = siteInfo?.quotaPerUnit ?: baseProfile.quotaPerUnit,
            quotaDisplayType = siteInfo?.quotaDisplayType ?: baseProfile.quotaDisplayType,
            customSymbol = siteInfo?.customSymbol ?: baseProfile.customSymbol,
            customRate = siteInfo?.customRate ?: baseProfile.customRate,
            usdRate = siteInfo?.usdRate ?: baseProfile.usdRate,
            pat = cleanPat,
            userDisplayName = verified.displayName,
            userUsername = verified.username,
            userGroup = verified.group,
            userAvatarUrl = verified.avatarUrl(cleanUrl),
            userQuota = verified.quota,
            userUsedQuota = verified.usedQuota,
            totalRequestCount = verified.requestCount,
            overviewUpdatedAt = System.currentTimeMillis(),
            overviewStatus = "",
        )
        if (existing == null) {
            sites = sites + updated
        } else {
            replaceSiteInList(updated)
        }
        if (activeSiteId != updated.id) {
            switchActiveSite(updated.id)
        } else {
            resetDashboardState()
        }
        // 重新确认资料与档案（switchActiveSite 会用列表里最新的 updated）
        user = verified
        if (siteInfo != null) site = siteInfo
        patAuthInvalid = false
        persistSites()
        // 自动选第一把正常令牌，减少手动步骤；确认页仍可自由改选
        runCatching {
            val tokens = ApiClient.getTokens(cleanUrl, updated.pat)
            apiTokens = tokens
            val firstOk = tokens.firstOrNull { it.status == 1 }
            if (firstOk != null) {
                ApiClient.getTokenKey(cleanUrl, updated.pat, firstOk.id)?.let { full ->
                    setPrimarySk(full, firstOk.name)
                }
            }
        }
        saveCache()
        return null
    }

    /** 删除自定义公益站；内置小老鼠公益站一律拒绝删除 */
    fun deleteCustomSite(siteId: String): Boolean {
        val target = sites.firstOrNull { it.id == siteId } ?: return false
        if (target.isBuiltin) {
            notifyAction("小老鼠公益站是内置公益站，必须保留，不可删除")
            return false
        }
        sites = sites.filter { it.id != siteId }
        prefs.edit().remove(dashCacheKey(siteId)).remove(squareCacheKey(siteId)).apply()
        if (activeSiteId == siteId) {
            activeSiteId = SiteAccount.BUILTIN_ID
            applyActiveProfileToState()
            resetDashboardState()
            loadCache()
            loadSquareCache()
        }
        persistSites()
        return true
    }

    /** 拉取所有已绑定公益站的总览数据（余额、累计/今日/7天调用次数、7天 Token） */
    suspend fun refreshAllSitesOverview(force: Boolean = false) {
        if (isOverviewLoading) return
        val now = System.currentTimeMillis()
        val targets = sites.filter { it.hasPat && (force || now - it.overviewUpdatedAt > 45_000L) }
        if (targets.isEmpty()) return
        isOverviewLoading = true
        try {
            val updated = coroutineScope {
                targets.map { s -> async { fetchOverviewForSite(s) } }.awaitAll()
            }
            val byId = updated.associateBy { it.id }
            sites = sites.map { byId[it.id] ?: it }
            overviewLastSyncLabel = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            persistSites()
        } finally {
            isOverviewLoading = false
        }
    }

    private suspend fun fetchOverviewForSite(s: SiteAccount): SiteAccount {
        val nowSec = System.currentTimeMillis() / 1000
        val weekAgo = nowSec - 7L * 86400L
        return try {
            val info = runCatching { ApiClient.getSiteInfo(s.baseUrl) }.getOrNull()
            val u = ApiClient.getUserSelf(s.baseUrl, s.pat)
            val summary = runCatching { ApiClient.getQuotaSummary(s.baseUrl, s.pat, weekAgo, nowSec) }.getOrNull()
            val weekCalls = summary?.first?.sumOf { it.count.toLong() }
                ?: runCatching { ApiClient.getLogs(s.baseUrl, s.pat, 1, 1, 2, weekAgo, nowSec).second.toLong() }.getOrDefault(0L)
            val todayCalls = summary?.first?.lastOrNull()?.count?.toLong()
                ?: runCatching { ApiClient.getLogs(s.baseUrl, s.pat, 1, 1, 2, todayStartSec(), nowSec).second.toLong() }.getOrDefault(0L)
            val weekTokens = summary?.second?.sumOf { it.tokens } ?: 0L
            s.copy(
                systemName = info?.systemName?.takeIf { it.isNotBlank() } ?: s.systemName,
                logoUrl = info?.logoUrl ?: s.logoUrl,
                quotaPerUnit = info?.quotaPerUnit ?: s.quotaPerUnit,
                quotaDisplayType = info?.quotaDisplayType ?: s.quotaDisplayType,
                customSymbol = info?.customSymbol ?: s.customSymbol,
                customRate = info?.customRate ?: s.customRate,
                usdRate = info?.usdRate ?: s.usdRate,
                userDisplayName = u.displayName,
                userUsername = u.username,
                userGroup = u.group,
                userAvatarUrl = u.avatarUrl(s.baseUrl),
                userQuota = u.quota,
                userUsedQuota = u.usedQuota,
                totalRequestCount = u.requestCount,
                todayCalls = todayCalls,
                weekCalls = weekCalls,
                weekTokens = weekTokens,
                overviewUpdatedAt = System.currentTimeMillis(),
                overviewStatus = "",
            )
        } catch (e: Exception) {
            s.copy(overviewStatus = e.message?.take(80) ?: "同步失败")
        }
    }

    fun updateColorMode(value: Int) {
        colorMode = value.coerceIn(0, 5)
        prefs.edit().putInt("colorMode", colorMode).apply()
    }

    fun updateMultiSiteEnabled(enabled: Boolean) {
        multiSiteEnabled = enabled
        prefs.edit().putBoolean("multi_site_enabled", enabled).apply()
        if (!enabled && activeSite.id != SiteAccount.BUILTIN_ID) {
            // 关闭多中转站时切回小老鼠工作区；所有站的凭证与缓存保留在本地不删除
            switchActiveSite(SiteAccount.BUILTIN_ID)
        }
    }

    fun updateLiquidGlass(enabled: Boolean) {
        liquidGlassEnabled = enabled
        prefs.edit().putBoolean("liquidGlassEnabled", enabled).apply()
    }

    fun updateLogFilter(type: Int) {
        if (logTypeFilter == type) return
        logTypeFilter = type
        logs = emptyList()
        logsTotal = 0
        logsPage = 1
    }

    private fun timeBounds(): Pair<Long, Long> {
        val nowSec = System.currentTimeMillis() / 1000
        return Pair(nowSec - 7L * 86400L, nowSec)
    }

    private fun todayStartSec(): Long {
        val now = java.util.Calendar.getInstance()
        now.set(java.util.Calendar.HOUR_OF_DAY, 0)
        now.set(java.util.Calendar.MINUTE, 0)
        now.set(java.util.Calendar.SECOND, 0)
        return now.timeInMillis / 1000
    }

    /** 全量/静默刷新：silent=true 时不改变 isLoading，避免界面闪烁 */
    suspend fun refreshAll(silent: Boolean = false, includeHeavy: Boolean = true) {
        if (!silent && isLoading) return
        if (!silent) isLoading = true
        errorText = null
        val errors = mutableListOf<String>()
        val userAuthError = java.util.concurrent.atomic.AtomicBoolean(false)
        try {
            coroutineScope {
                val siteDef = if (includeHeavy) async {
                    runCatching { ApiClient.getSiteInfo(baseUrl) }.onFailure { errors.add("站点状态: ${it.msg()}") }.getOrNull()
                } else null
                val tokenDef = if (hasSk) async {
                    runCatching { ApiClient.getTokenUsage(baseUrl, skKey) }.onFailure { errors.add("密钥额度: ${it.msg()}") }.getOrNull()
                } else null
                val modelsDef = if (hasSk && includeHeavy) async {
                    runCatching { ApiClient.getModels(baseUrl, skKey) }.onFailure { errors.add("模型列表: ${it.msg()}") }.getOrNull()
                } else null
                val userDef = if (hasPat) async {
                    runCatching { ApiClient.getUserSelf(baseUrl, pat) }.onFailure {
                        errors.add("账户信息: ${it.msg()}")
                        if (it is ApiException) userAuthError.set(true)
                    }.getOrNull()
                } else null
                val statDef = if (hasPat) async {
                    val nowSec = System.currentTimeMillis() / 1000
                    runCatching { ApiClient.getStat(baseUrl, pat, todayStartSec(), nowSec) }
                        .onFailure { errors.add("今日统计: ${it.msg()}") }.getOrNull()
                } else null
                val quotaDef = if (hasPat && includeHeavy) async {
                    val (s, e) = timeBounds()
                    runCatching { ApiClient.getQuotaSummary(baseUrl, pat, s, e) }
                        .onFailure { errors.add("使用趋势: ${it.msg()}") }.getOrNull()
                } else null
                val recentDef = if (hasPat) async {
                    val nowSec = System.currentTimeMillis() / 1000
                    runCatching { ApiClient.getLogs(baseUrl, pat, 1, 10, 2, nowSec - 7L * 86400L, nowSec) }
                        .onFailure { errors.add("最近记录: ${it.msg()}") }.getOrNull()
                } else null
                val targetLogPage = logsPage.coerceIn(1, logsTotalPages)
                val logsDef = if (hasPat) async {
                    val (s, e) = timeBounds()
                    runCatching { ApiClient.getLogs(baseUrl, pat, targetLogPage, LOG_PAGE_SIZE, logTypeFilter, s, e) }
                        .onFailure { errors.add("调用日志: ${it.msg()}") }.getOrNull()
                } else null
                val tokensDef = if (hasPat && includeHeavy) async {
                    runCatching { ApiClient.getTokens(baseUrl, pat) }
                        .onFailure { errors.add("令牌列表: ${it.msg()}") }.getOrNull()
                } else null

                siteDef?.await()?.let { site = it }
                tokenDef?.await()?.let { tokenUsage = it }
                modelsDef?.await()?.let { models = it }
                val fetchedUser = userDef?.await()
                if (fetchedUser != null) {
                    user = fetchedUser
                    patAuthInvalid = false
                } else if (userDef != null && userAuthError.get()) {
                    patAuthInvalid = true
                }
                statDef?.await()?.let { stat = it }
                quotaDef?.await()?.let { daily = it.first; modelStats = it.second }
                recentDef?.await()?.let { recentLogs = it.first }
                logsDef?.await()?.let {
                    logs = it.first
                    logsTotal = it.second
                    logsPage = targetLogPage.coerceAtMost(logsTotalPages)
                }
                tokensDef?.await()?.let { apiTokens = it }
            }
            val nowStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            lastSyncLabel = nowStr
            statusText = if (errors.isEmpty()) "已自动同步 · $nowStr" else "部分同步 · $nowStr"
            errorText = if (errors.isEmpty()) null else errors.joinToString("\n")
            saveCache()
        } finally {
            if (!silent) isLoading = false
        }
    }

    suspend fun goToLogsPage(page: Int) {
        if (!hasPat || isLogsLoading) return
        val target = page.coerceIn(1, logsTotalPages)
        isLogsLoading = true
        try {
            val (s, e) = timeBounds()
            val (items, total) = ApiClient.getLogs(baseUrl, pat, target, LOG_PAGE_SIZE, logTypeFilter, s, e)
            logs = items
            logsTotal = total
            logsPage = target
        } catch (e: Exception) {
            notifyAction("翻页失败：${e.msg()}")
        } finally {
            isLogsLoading = false
        }
    }

    suspend fun refreshSiteOnly() {
        runCatching {
            site = ApiClient.getSiteInfo(baseUrl)
            lastSyncLabel = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            statusText = "已同步站点信息 · $lastSyncLabel"
        }
    }

    suspend fun refreshCurrentLogsSilent() {
        if (!hasPat) return
        try {
            val (s, e) = timeBounds()
            val (items, total) = ApiClient.getLogs(baseUrl, pat, logsPage.coerceIn(1, logsTotalPages), LOG_PAGE_SIZE, logTypeFilter, s, e)
            logs = items
            logsTotal = total
        } catch (_: Exception) {
        }
    }

    suspend fun refreshTokensSilently() {
        if (!hasPat || isTokensLoading || isTokenMutating) return
        isTokensLoading = true
        try {
            apiTokens = ApiClient.getTokens(baseUrl, pat)
        } catch (_: Exception) {
        } finally {
            isTokensLoading = false
        }
    }

    suspend fun refreshModelSquare() {
        if (isSquareLoading) return
        isSquareLoading = true
        try {
            coroutineScope {
                val pricingDef = async {
                    runCatching { ApiClient.getModelSquarePricing(baseUrl) }.getOrNull()
                }
                val perfDef = async {
                    runCatching { ApiClient.getModelPerfSummary(baseUrl, 24) }.getOrNull()
                }
                val pr = pricingDef.await()
                val pf = perfDef.await()
                if (pr != null) {
                    squareModels = pr.first
                    squareGroupRatios = pr.second
                }
                if (pf != null) {
                    perfSnapshot = pf
                }
                squareError = when {
                    pr == null && pf == null -> "模型广场数据拉取失败，稍后自动重试"
                    pr == null -> "模型报价拉取失败，健康度已更新"
                    pf == null -> null
                    else -> null
                }
                val nowStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                squareUpdatedLabel = nowStr
                saveSquareCache()
            }
        } finally {
            isSquareLoading = false
        }
    }

    suspend fun refreshKeyModelsSilently() {
        if (!hasSk || isKeyModelsLoading) return
        isKeyModelsLoading = true
        try {
            models = ApiClient.getModels(baseUrl, skKey)
            saveCache()
        } catch (_: Exception) {
        } finally {
            isKeyModelsLoading = false
        }
    }

    private fun saveSquareCache() {
        try {
            val root = JSONObject()
            root.put("models", JSONArray(squareModels.map { it.toJson() }))
            root.put("groupRatios", JSONObject().apply { squareGroupRatios.forEach { (k, v) -> put(k, v) } })
            root.put("perf", perfSnapshot.toJson())
            root.put("updated", squareUpdatedLabel)
            prefs.edit().putString(squareCacheKey(activeSite.id), root.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadSquareCache() {
        squareModels = emptyList()
        squareGroupRatios = emptyMap()
        perfSnapshot = ModelPerfSnapshot()
        squareError = null
        squareUpdatedLabel = "尚未同步"
        val raw = prefs.getString(squareCacheKey(activeSite.id), null)
            ?: (if (activeSite.isBuiltin) prefs.getString("model_square_cache", null) else null)
            ?: return
        try {
            val root = JSONObject(raw)
            root.optJSONArray("models")?.let { arr ->
                squareModels = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { ModelPricingInfo.fromJson(it) }
            }
            root.optJSONObject("groupRatios")?.let { gr ->
                val m = mutableMapOf<String, Double>()
                val keys = gr.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    m[k] = gr.optDouble(k, 1.0)
                }
                squareGroupRatios = m
            }
            root.optJSONObject("perf")?.let { perfSnapshot = ModelPerfSnapshot.fromJson(it) }
            squareUpdatedLabel = root.optString("updated", "尚未同步")
        } catch (_: Exception) {
        }
    }

    // ==================== Token Management Actions ====================

    suspend fun createNewToken(name: String, fishAmount: Double, unlimited: Boolean, allowUserQuotaQuery: Boolean): Boolean {
        if (!hasPat || isTokenMutating) return false
        if (name.isBlank()) {
            actionMessage = "请填写令牌名称"
            return false
        }
        isTokenMutating = true
        return try {
            val quotaUnits = (fishAmount * site.quotaPerUnit / site.customRate.coerceAtLeast(0.000001)).toLong().coerceAtLeast(0L)
            ApiClient.createToken(
                baseUrl = baseUrl,
                pat = pat,
                name = name.trim(),
                remainQuota = quotaUnits,
                unlimitedQuota = unlimited,
                expiredTime = -1L,
                allowUserQuotaQuery = allowUserQuotaQuery,
            )
            apiTokens = ApiClient.getTokens(baseUrl, pat)
            actionMessage = "令牌已创建，可在列表中复制完整 Key"
            true
        } catch (e: Exception) {
            actionMessage = "创建失败：${e.msg()}"
            false
        } finally {
            isTokenMutating = false
        }
    }

    suspend fun toggleTokenStatus(token: ApiToken) {
        if (!hasPat || isTokenMutating) return
        isTokenMutating = true
        try {
            ApiClient.updateTokenStatus(baseUrl, pat, token, enable = token.status != 1)
            apiTokens = ApiClient.getTokens(baseUrl, pat)
            actionMessage = if (token.status == 1) "已禁用「${token.name}」" else "已启用「${token.name}」"
        } catch (e: Exception) {
            actionMessage = "操作失败：${e.msg()}"
        } finally {
            isTokenMutating = false
        }
    }

    suspend fun deleteTokenById(token: ApiToken) {
        if (!hasPat || isTokenMutating) return
        isTokenMutating = true
        try {
            ApiClient.deleteToken(baseUrl, pat, token.id)
            apiTokens = apiTokens.filter { it.id != token.id }
            actionMessage = "已删除「${token.name}」"
        } catch (e: Exception) {
            actionMessage = "删除失败：${e.msg()}"
        } finally {
            isTokenMutating = false
        }
    }

    suspend fun fetchFullTokenKey(tokenId: Int): String? {
        if (!hasPat) return null
        return try {
            ApiClient.getTokenKey(baseUrl, pat, tokenId)
        } catch (e: Exception) {
            actionMessage = "获取完整 Key 失败：${e.msg()}"
            null
        }
    }

    private fun Throwable.msg(): String = message ?: "未知错误"

    private fun saveCache() {
        try {
            val root = JSONObject()
            root.put("site", site.toJson())
            tokenUsage?.let { t ->
                root.put("token", JSONObject().apply {
                    put("name", t.name)
                    put("totalGranted", t.totalGranted)
                    put("totalUsed", t.totalUsed)
                    put("totalAvailable", t.totalAvailable)
                    put("unlimitedQuota", t.unlimitedQuota)
                    put("expiresAt", t.expiresAt)
                    put("modelLimitsEnabled", t.modelLimitsEnabled)
                    put("modelLimits", JSONArray(t.modelLimits))
                    put("userQuotaAvailable", t.userQuotaAvailable ?: JSONObject.NULL)
                    put("userQuotaUsed", t.userQuotaUsed ?: JSONObject.NULL)
                })
            }
            user?.let { u ->
                root.put("user", JSONObject().apply {
                    put("id", u.id)
                    put("username", u.username)
                    put("displayName", u.displayName)
                    put("group", u.group)
                    put("quota", u.quota)
                    put("usedQuota", u.usedQuota)
                    put("requestCount", u.requestCount)
                    put("email", u.email)
                    put("avatarRaw", u.avatarRaw)
                })
            }
            root.put("models", JSONArray(models.map { JSONObject().put("id", it.id).put("owned_by", it.ownedBy) }))
            root.put("logs", JSONArray(logs.map { LogEntry.toJson(it) }))
            root.put("recentLogs", JSONArray(recentLogs.map { LogEntry.toJson(it) }))
            root.put("logsTotal", logsTotal)
            root.put("stat", stat?.let { JSONObject().put("quota", it.quota).put("rpm", it.rpm).put("tpm", it.tpm) } ?: JSONObject.NULL)
            root.put("daily", JSONArray(daily.map { JSONObject().put("label", it.label).put("quota", it.quota).put("count", it.count) }))
            root.put("modelStats", JSONArray(modelStats.map { JSONObject().put("modelName", it.modelName).put("quota", it.quota).put("count", it.count).put("tokens", it.tokens) }))
            prefs.edit().putString(dashCacheKey(activeSite.id), root.toString()).apply()
            // 同步更新当前站档案里的总览快照，让总览页无需重拉也能拿到最新数据
            val u = user
            val a = activeSite
            val updatedAccount = a.copy(
                name = if (a.isBuiltin) SiteAccount.BUILTIN_NAME else a.name,
                systemName = site.systemName.ifBlank { a.systemName },
                logoUrl = site.logoUrl.ifBlank { a.logoUrl },
                quotaPerUnit = site.quotaPerUnit,
                quotaDisplayType = site.quotaDisplayType,
                customSymbol = site.customSymbol,
                customRate = site.customRate,
                usdRate = site.usdRate,
                userDisplayName = u?.displayName ?: a.userDisplayName,
                userUsername = u?.username ?: a.userUsername,
                userGroup = u?.group ?: a.userGroup,
                userAvatarUrl = u?.avatarUrl(baseUrl) ?: a.userAvatarUrl,
                userQuota = u?.quota ?: a.userQuota,
                userUsedQuota = u?.usedQuota ?: a.userUsedQuota,
                totalRequestCount = u?.requestCount ?: a.totalRequestCount,
                todayCalls = daily.lastOrNull()?.count?.toLong() ?: a.todayCalls,
                weekCalls = if (daily.isNotEmpty()) daily.sumOf { it.count.toLong() } else a.weekCalls,
                weekTokens = if (modelStats.isNotEmpty()) modelStats.sumOf { it.tokens } else a.weekTokens,
                overviewUpdatedAt = if (u != null) System.currentTimeMillis() else a.overviewUpdatedAt,
            )
            if (updatedAccount != a) replaceSiteInList(updatedAccount)
            persistSites()
        } catch (_: Exception) {
        }
    }

    private fun loadCache() {
        val raw = prefs.getString(dashCacheKey(activeSite.id), null)
            ?: (if (activeSite.isBuiltin) prefs.getString("last_cache", null) else null)
            ?: return
        try {
            val root = JSONObject(raw)
            root.optJSONObject("site")?.let { site = SiteInfo.fromJson(it) }
            root.optJSONObject("token")?.let { t ->
                val limitsArr = t.optJSONArray("model_limits") ?: JSONArray()
                tokenUsage = TokenUsage(
                    name = t.optString("name"),
                    totalGranted = t.optLong("totalGranted"),
                    totalUsed = t.optLong("totalUsed"),
                    totalAvailable = t.optLong("totalAvailable"),
                    unlimitedQuota = t.optBoolean("unlimitedQuota"),
                    expiresAt = t.optLong("expiresAt"),
                    modelLimitsEnabled = t.optBoolean("modelLimitsEnabled"),
                    modelLimits = List(limitsArr.length()) { limitsArr.optString(it) },
                    userQuotaAvailable = if (t.isNull("userQuotaAvailable")) null else t.optLong("userQuotaAvailable"),
                    userQuotaUsed = if (t.isNull("userQuotaUsed")) null else t.optLong("userQuotaUsed"),
                )
            }
            root.optJSONObject("user")?.let { u ->
                user = UserSelf(
                    id = u.optInt("id"),
                    username = u.optString("username"),
                    displayName = u.optString("displayName"),
                    group = u.optString("group"),
                    quota = u.optLong("quota"),
                    usedQuota = u.optLong("usedQuota"),
                    requestCount = u.optLong("requestCount"),
                    email = u.optString("email", ""),
                    avatarRaw = u.optString("avatarRaw", ""),
                )
            }
            root.optJSONArray("models")?.let { arr ->
                models = List(arr.length()) { i ->
                    val o = arr.optJSONObject(i)
                    ModelEntry(o?.optString("id") ?: "", o?.optString("owned_by") ?: "")
                }
            }
            root.optJSONArray("logs")?.let { arr ->
                logs = List(arr.length()) { i -> LogEntry.fromJson(arr.optJSONObject(i) ?: JSONObject()) }
            }
            root.optJSONArray("recentLogs")?.let { arr ->
                recentLogs = List(arr.length()) { i -> LogEntry.fromJson(arr.optJSONObject(i) ?: JSONObject()) }
            }
            logsTotal = root.optInt("logsTotal", logs.size)
            if (!root.isNull("stat")) {
                root.optJSONObject("stat")?.let { st -> stat = UsageStat(st.optLong("quota"), st.optInt("rpm"), st.optInt("tpm")) }
            }
            root.optJSONArray("daily")?.let { arr ->
                daily = List(arr.length()) { i ->
                    val d = arr.optJSONObject(i)
                    DailyBucket(d?.optString("label") ?: "", d?.optLong("quota") ?: 0L, d?.optInt("count") ?: 0)
                }
            }
            root.optJSONArray("modelStats")?.let { arr ->
                modelStats = List(arr.length()) { i ->
                    val m = arr.optJSONObject(i)
                    ModelUsageStat(m?.optString("modelName") ?: "", m?.optLong("quota") ?: 0L, m?.optLong("count") ?: 0L, m?.optLong("tokens") ?: 0L)
                }
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = SiteAccount.BUILTIN_URL
        const val LOG_PAGE_SIZE = 15

        val THEME_MODES = listOf(
            "跟随系统",
            "浅色模式",
            "深色模式",
            "奶酪黄 · 跟随系统",
            "奶酪黄 · 浅色",
            "奶酪黄 · 深色",
        )

        val LOG_TYPE_ITEMS = listOf("消费", "全部", "充值", "错误")
        val LOG_TYPE_VALUES = listOf(2, 0, 1, 5)

        fun formatTime(sec: Long): String {
            if (sec <= 0) return "-"
            return SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(sec * 1000))
        }

        fun formatFullTime(sec: Long): String {
            if (sec <= 0) return "-"
            return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(sec * 1000))
        }

        fun formatExpiry(sec: Long): String {
            if (sec <= 0) return "永不过期"
            return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(sec * 1000))
        }

        fun formatCount(n: Long): String = String.format(Locale.US, "%,d", n)

        fun formatTokens(n: Long): String = when {
            n >= 1_000_000 -> String.format(Locale.US, "%.2fM", n / 1_000_000.0)
            n >= 1_000 -> String.format(Locale.US, "%.1fK", n / 1_000.0)
            else -> n.toString()
        }
    }
}
