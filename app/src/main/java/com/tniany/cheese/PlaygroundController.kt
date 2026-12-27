package com.tniany.cheese

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ChatMessageItem(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "user" or "assistant"
    val text: String,
    val imagePaths: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val meta: String = "",
    val isError: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("role", role)
        put("text", text)
        put("imagePaths", JSONArray(imagePaths))
        put("createdAt", createdAt)
        put("meta", meta)
        put("isError", isError)
    }

    companion object {
        fun fromJson(o: JSONObject) = ChatMessageItem(
            id = o.optString("id", UUID.randomUUID().toString()),
            role = o.optString("role", "user"),
            text = o.optString("text", ""),
            imagePaths = o.optJSONArray("imagePaths")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            } ?: emptyList(),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            meta = o.optString("meta", ""),
            isError = o.optBoolean("isError", false),
        )
    }
}

data class ChatSessionData(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "新对话",
    val tokenLabel: String = "",
    val model: String = "",
    val systemPrompt: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<ChatMessageItem> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("tokenLabel", tokenLabel)
        put("model", model)
        put("systemPrompt", systemPrompt)
        put("updatedAt", updatedAt)
        put("messages", JSONArray().apply { messages.forEach { put(it.toJson()) } })
    }

    companion object {
        fun fromJson(o: JSONObject) = ChatSessionData(
            id = o.optString("id"),
            title = o.optString("title", "新对话"),
            tokenLabel = o.optString("tokenLabel", ""),
            model = o.optString("model", ""),
            systemPrompt = o.optString("systemPrompt", ""),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
            messages = o.optJSONArray("messages")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { ChatMessageItem.fromJson(it) }
            } ?: emptyList(),
        )
    }
}

data class SessionSummary(
    val id: String,
    val title: String,
    val model: String,
    val updatedAt: Long,
    val messageCount: Int,
)

class PlaygroundController(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val rootDir = File(context.filesDir, "playground").apply { mkdirs() }
    private val imgDir = File(rootDir, "images").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("playground_prefs", Context.MODE_PRIVATE)

    var sessions by mutableStateOf<List<SessionSummary>>(emptyList())
        private set
    var currentSession by mutableStateOf(ChatSessionData())
        private set
    var tokenLabel by mutableStateOf(prefs.getString("token_label", "") ?: "")
        private set
    var selectedSk by mutableStateOf(prefs.getString("sk", "") ?: "")
        private set
    var selectedModel by mutableStateOf(prefs.getString("model", "") ?: "")
        private set
    var keyModels by mutableStateOf<List<String>>(emptyList())
        private set
    var isLoadingModels by mutableStateOf(false)
        private set
    var isFetchingTokenKey by mutableStateOf(false)
        private set
    var isSending by mutableStateOf(false)
        private set
    var sendingElapsedSec by mutableStateOf(0)
        private set
    var inputText by mutableStateOf("")
    var pendingImages by mutableStateOf<List<String>>(emptyList())
        private set
    var toastMessage by mutableStateOf<String?>(null)

    init {
        refreshSessionList()
        val lastId = prefs.getString("last_session_id", "") ?: ""
        val loaded = if (lastId.isNotBlank()) loadSessionFile(lastId) else null
        if (loaded != null) {
            currentSession = loaded
        } else if (selectedModel.isNotBlank() || tokenLabel.isNotBlank()) {
            currentSession = ChatSessionData(tokenLabel = tokenLabel, model = selectedModel)
        }
    }

    /** 切换公益站时隔离演练场 Key 与上下文，避免拿 A 站的 sk- 请求 B 站 */
    fun syncSiteContext(siteId: String, mainSk: String, keyLabel: String, baseUrl: String, fallbackModels: List<String>) {
        val prevSiteId = prefs.getString("site_id", "") ?: ""
        if (prevSiteId == siteId) return
        val firstLaunch = prevSiteId.isBlank()
        prefs.edit().putString("site_id", siteId).apply()
        keyModels = emptyList()
        if (!firstLaunch || selectedSk.isBlank()) {
            selectedSk = mainSk
            tokenLabel = if (mainSk.isNotBlank()) keyLabel.ifBlank { "当前站 Key" } else ""
            prefs.edit().putString("sk", selectedSk).putString("token_label", tokenLabel).apply()
            newSession()
            if (mainSk.isNotBlank()) {
                loadModelsForCurrentKey(baseUrl, fallbackModels)
            }
        }
    }

    fun notify(msg: String) {
        toastMessage = msg
    }

    fun consumeToast() {
        toastMessage = null
    }

    private fun sessionFile(id: String) = File(rootDir, "sess_$id.json")

    private fun refreshSessionList() {
        val list = rootDir.listFiles { f -> f.name.startsWith("sess_") && f.name.endsWith(".json") }
            .orEmpty()
            .mapNotNull { f ->
                runCatching {
                    val o = JSONObject(f.readText())
                    SessionSummary(
                        id = o.optString("id"),
                        title = o.optString("title", "新对话"),
                        model = o.optString("model", ""),
                        updatedAt = o.optLong("updatedAt", f.lastModified()),
                        messageCount = o.optJSONArray("messages")?.length() ?: 0,
                    )
                }.getOrNull()
            }
            .sortedByDescending { it.updatedAt }
        sessions = list
    }

    private fun loadSessionFile(id: String): ChatSessionData? {
        val f = sessionFile(id)
        if (!f.exists()) return null
        return runCatching { ChatSessionData.fromJson(JSONObject(f.readText())) }.getOrNull()
    }

    private fun persistSession(session: ChatSessionData) {
        runCatching {
            val f = sessionFile(session.id)
            val tmp = File(rootDir, "sess_${session.id}.tmp")
            tmp.writeText(session.toJson().toString())
            if (!tmp.renameTo(f)) {
                f.writeText(tmp.readText())
                tmp.delete()
            }
            prefs.edit().putString("last_session_id", session.id).apply()
            refreshSessionList()
        }
    }

    fun newSession() {
        currentSession = ChatSessionData(tokenLabel = tokenLabel, model = selectedModel)
        prefs.edit().remove("last_session_id").apply()
    }

    fun openSession(id: String) {
        val loaded = loadSessionFile(id) ?: return
        currentSession = loaded
        prefs.edit().putString("last_session_id", id).apply()
        if (loaded.tokenLabel.isNotBlank()) tokenLabel = loaded.tokenLabel
        if (loaded.model.isNotBlank()) {
            selectedModel = loaded.model
            prefs.edit().putString("model", loaded.model).apply()
        }
    }

    fun deleteSession(id: String) {
        sessionFile(id).delete()
        refreshSessionList()
        if (currentSession.id == id) {
            newSession()
        }
    }

    fun setSystemPrompt(prompt: String) {
        val updated = currentSession.copy(systemPrompt = prompt.trim(), updatedAt = System.currentTimeMillis())
        currentSession = updated
        if (updated.messages.isNotEmpty()) persistSession(updated)
    }

    fun selectManualKey(skRaw: String, label: String, baseUrl: String, fallbackModels: List<String>) {
        val sk = skRaw.trim()
        if (sk.isBlank()) {
            notify("请输入或选择一个有效的 sk- 密钥")
            return
        }
        selectedSk = sk
        tokenLabel = label.ifBlank { "自定义密钥" }
        prefs.edit().putString("sk", sk).putString("token_label", tokenLabel).apply()
        loadModelsForCurrentKey(baseUrl, fallbackModels)
    }

    fun pickTokenFromSite(token: ApiToken, baseUrl: String, fallbackModels: List<String>, keyFetcher: suspend (Int) -> String?) {
        if (token.status != 1) {
            notify("注意：该令牌当前状态为「${token.statusLabel}」，可能无法正常对话")
        }
        if (isFetchingTokenKey) return
        isFetchingTokenKey = true
        scope.launch {
            try {
                val full = withContext(Dispatchers.IO) { keyFetcher(token.id) }
                if (full.isNullOrBlank()) {
                    notify("获取完整 Key 失败（需要有效的 PAT，或在下方手动粘贴 sk-）")
                } else {
                    selectedSk = full
                    tokenLabel = token.name.ifBlank { "令牌 #${token.id}" }
                    prefs.edit().putString("sk", full).putString("token_label", tokenLabel).apply()
                    loadModelsForCurrentKey(baseUrl, fallbackModels)
                    notify("已选择令牌「$tokenLabel」")
                }
            } finally {
                isFetchingTokenKey = false
            }
        }
    }

    fun useMainKey(mainSk: String, baseUrl: String, fallbackModels: List<String>) {
        selectManualKey(mainSk, "主密钥（我的配置）", baseUrl, fallbackModels)
    }

    fun selectModel(model: String) {
        selectedModel = model
        prefs.edit().putString("model", model).apply()
        currentSession = currentSession.copy(model = model)
        if (currentSession.messages.isNotEmpty()) {
            persistSession(currentSession)
        }
    }

    fun loadModelsForCurrentKey(baseUrl: String, fallbackModels: List<String>) {
        val sk = selectedSk
        if (sk.isBlank() || isLoadingModels) return
        isLoadingModels = true
        scope.launch {
            try {
                val list = runCatching { ApiClient.getModels(baseUrl, sk) }.getOrNull()
                if (!list.isNullOrEmpty()) {
                    keyModels = list.map { it.id }
                } else {
                    keyModels = fallbackModels
                    if (list == null) notify("该 Key 拉取模型列表失败，已展示站点公开模型供选择")
                }
                if (selectedModel.isBlank() && keyModels.isNotEmpty()) {
                    selectModel(keyModels.first())
                }
            } finally {
                isLoadingModels = false
            }
        }
    }

    // ==================== Image Handling ====================

    fun addImageUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val added = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    if (pendingImages.size >= 4) return@mapNotNull null
                    runCatching { saveCompressedUri(uri) }.getOrNull()
                }
            }
            // Respect max 4 count accurately
            val combined = (pendingImages + added).distinct().take(4)
            if (pendingImages.size + added.size > 4) notify("单次最多携带 4 张图片")
            pendingImages = combined
        }
    }

    fun addCameraBitmap(bitmap: Bitmap?) {
        if (bitmap == null) return
        if (pendingImages.size >= 4) {
            notify("单次最多携带 4 张图片")
            return
        }
        scope.launch {
            val path = withContext(Dispatchers.IO) {
                runCatching { writeBitmapToFile(bitmap) }.getOrNull()
            }
            if (path != null) pendingImages = (pendingImages + path).take(4)
        }
    }

    private fun saveCompressedUri(uri: Uri): String {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val srcW = bounds.outWidth.coerceAtLeast(1)
        val srcH = bounds.outHeight.coerceAtLeast(1)
        var sample = 1
        while (maxOf(srcW, srcH) / sample > 1280) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: throw IllegalStateException("无法读取图片")
        return writeBitmapToFile(bmp)
    }

    private fun writeBitmapToFile(bitmap: Bitmap): String {
        val scaled = if (maxOf(bitmap.width, bitmap.height) > 1280) {
            val ratio = 1280f / maxOf(bitmap.width, bitmap.height)
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt(), true)
        } else bitmap
        val out = File(imgDir, "img_${UUID.randomUUID().toString().take(12)}.jpg")
        out.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        return out.absolutePath
    }

    fun removePendingImage(path: String) {
        pendingImages = pendingImages.filter { it != path }
    }

    fun clearSessionMessages() {
        currentSession = currentSession.copy(messages = emptyList(), title = "新对话", updatedAt = System.currentTimeMillis())
        sessionFile(currentSession.id).delete()
        refreshSessionList()
    }

    // ==================== Sending ====================

    fun sendCurrent(baseUrl: String) {
        val text = inputText.trim()
        val imgs = pendingImages
        if (isSending) return
        if (selectedSk.isBlank()) {
            notify("请先选择或填写一个 sk- 令牌")
            return
        }
        if (selectedModel.isBlank()) {
            notify("请先选择要对话的模型")
            return
        }
        if (text.isBlank() && imgs.isEmpty()) {
            notify("请输入消息或添加图片")
            return
        }
        inputText = ""
        pendingImages = emptyList()

        val userMsg = ChatMessageItem(role = "user", text = text, imagePaths = imgs)
        val newTitle = if (currentSession.title == "新对话" || currentSession.messages.isEmpty()) {
            val base = text.ifBlank { "图片对话" }.replace("\n", " ")
            if (base.length > 22) base.take(22) + "…" else base
        } else currentSession.title

        val updated = currentSession.copy(
            title = newTitle,
            tokenLabel = tokenLabel,
            model = selectedModel,
            updatedAt = System.currentTimeMillis(),
            messages = currentSession.messages + userMsg,
        )
        currentSession = updated
        persistSession(updated)
        executeRequest(baseUrl, updated)
    }

    fun retryLastUserMessage(baseUrl: String) {
        if (isSending) return
        val msgs = currentSession.messages.toMutableList()
        while (msgs.isNotEmpty() && msgs.last().isError) msgs.removeAt(msgs.lastIndex)
        if (msgs.isLastOrNull()?.role != "user") {
            notify("没有可重试的用户消息")
            return
        }
        val updated = currentSession.copy(messages = msgs, updatedAt = System.currentTimeMillis())
        currentSession = updated
        persistSession(updated)
        executeRequest(baseUrl, updated)
    }

    private fun executeRequest(baseUrl: String, sessionSnapshot: ChatSessionData) {
        isSending = true
        sendingElapsedSec = 0
        val startedAt = System.currentTimeMillis()
        scope.launch {
            try {
                // ticker
                val tickerJob = launch {
                    while (isSending) {
                        kotlinx.coroutines.delay(1000)
                        sendingElapsedSec = ((System.currentTimeMillis() - startedAt) / 1000L).toInt()
                    }
                }
                try {
                    val sys = sessionSnapshot.systemPrompt
                    val history = sessionSnapshot.messages.filter { !it.isError }.takeLast(30)
                    val turns = buildList {
                        if (sys.isNotBlank()) add(ChatTurnPayload(role = "system", text = sys))
                        history.forEach { m ->
                            add(ChatTurnPayload(role = m.role, text = m.text, imagePaths = m.imagePaths))
                        }
                    }
                    val result = withContext(Dispatchers.IO) {
                        ApiClient.chatCompletion(baseUrl, selectedSk, sessionSnapshot.model, turns)
                    }
                    val sec = result.durationMs / 1000.0
                    val tps = if (result.durationMs > 0) result.completionTokens * 1000.0 / result.durationMs else 0.0
                    val meta = buildString {
                        append(String.format(Locale.US, "%.1fs", sec))
                        if (result.totalTokens > 0) {
                            append(" · ↑${result.promptTokens} / ↓${result.completionTokens} tokens")
                            if (tps > 0) append(String.format(Locale.US, " · %.1f t/s", tps))
                        }
                    }
                    val assistantMsg = ChatMessageItem(role = "assistant", text = result.content, meta = meta)
                    currentSession = sessionSnapshot.copy(
                        updatedAt = System.currentTimeMillis(),
                        messages = sessionSnapshot.messages + assistantMsg,
                    )
                    persistSession(currentSession)
                } catch (e: Exception) {
                    val errMsg = e.message ?: "网络请求异常"
                    val errItem = ChatMessageItem(
                        role = "assistant",
                        text = "调用失败：$errMsg",
                        isError = true,
                        meta = String.format(Locale.US, "耗时 %.1fs", (System.currentTimeMillis() - startedAt) / 1000.0),
                    )
                    currentSession = sessionSnapshot.copy(
                        updatedAt = System.currentTimeMillis(),
                        messages = sessionSnapshot.messages + errItem,
                    )
                    persistSession(currentSession)
                } finally {
                    tickerJob.cancel()
                }
            } finally {
                isSending = false
            }
        }
    }

    private fun List<ChatMessageItem>.isLastOrNull(): ChatMessageItem? = lastOrNull()
}
