package com.tniany.cheese

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AppRelease(
    val tag: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val pageUrl: String,
    val apkUrl: String?,
    val publishedAt: String,
    val isNewer: Boolean,
)

data class RepoStats(
    val stars: Int,
    val totalDownloads: Long,
    val latestTag: String,
    val latestDownloads: Long,
)

object UpdateChecker {
    const val REPO_URL = "https://github.com/tniany/CheeseWorkshop"
    private const val API_REPO = "https://api.github.com/repos/tniany/CheeseWorkshop"
    private const val API_RELEASES = "https://api.github.com/repos/tniany/CheeseWorkshop/releases?per_page=100"
    private const val API_LATEST_RELEASE = "https://api.github.com/repos/tniany/CheeseWorkshop/releases/latest"
    private const val API_TAGS = "https://api.github.com/repos/tniany/CheeseWorkshop/tags?per_page=1"

    @Volatile private var cachedRepoStats: RepoStats? = null
    @Volatile private var cachedRepoStatsAt: Long = 0L

    /** 获取仓库 Star 数与各 Release 安装包累计下载次数（内存缓存 5 分钟，避免触发 GitHub 限流）。 */
    suspend fun fetchRepoStats(force: Boolean = false): RepoStats? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cachedRepoStats?.let { cached ->
            if (!force && now - cachedRepoStatsAt < 5 * 60 * 1000L) return@withContext cached
        }
        try {
            coroutineScope {
                val repoDeferred = async { getJson(API_REPO) }
                val releasesDeferred = async { getJsonArray(API_RELEASES) }
                val repoJson = repoDeferred.await()
                val releases = releasesDeferred.await()

                val stars = repoJson.optInt("stargazers_count", 0)
                var totalDownloads = 0L
                var latestTag = ""
                var latestDownloads = 0L
                for (i in 0 until releases.length()) {
                    val rel = releases.optJSONObject(i) ?: continue
                    if (rel.optBoolean("draft", false)) continue
                    if (latestTag.isEmpty()) {
                        latestTag = rel.optString("tag_name")
                    }
                    val assets = rel.optJSONArray("assets")
                    if (assets != null) {
                        for (j in 0 until assets.length()) {
                            val asset = assets.optJSONObject(j) ?: continue
                            val count = asset.optLong("download_count", 0L)
                            totalDownloads += count
                            if (i == 0) latestDownloads += count
                        }
                    }
                }
                RepoStats(
                    stars = stars,
                    totalDownloads = totalDownloads,
                    latestTag = latestTag,
                    latestDownloads = latestDownloads,
                ).also {
                    cachedRepoStats = it
                    cachedRepoStatsAt = System.currentTimeMillis()
                }
            }
        } catch (_: Exception) {
            cachedRepoStats
        }
    }

    private fun getJson(url: String): JSONObject {
        val conn = openConnection(url)
        try {
            val code = conn.responseCode
            val body = readBody(conn, code)
            if (code !in 200..299) throw ApiException("HTTP $code")
            return JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun getJsonArray(url: String): JSONArray {
        val conn = openConnection(url)
        try {
            val code = conn.responseCode
            val body = readBody(conn, code)
            if (code !in 200..299) throw ApiException("HTTP $code")
            return JSONArray(body)
        } finally {
            conn.disconnect()
        }
    }

    // 国内常用 GitHub 下载加速前缀
    private const val MIRROR_1 = "https://gh-proxy.com/"
    private const val MIRROR_2 = "https://ghproxy.net/"
    private const val MIRROR_3 = "https://ghproxy.cfd/"

    val DOWNLOAD_SOURCE_LABELS = listOf("自动加速", "加速 1", "加速 2", "加速 3", "官方直连")

    suspend fun checkLatest(): AppRelease = withContext(Dispatchers.IO) {
        val conn = openConnection(API_LATEST_RELEASE)
        try {
            val code = conn.responseCode
            val text = readBody(conn, code)
            when {
                code in 200..299 -> {
                    val json = JSONObject(text)
                    val tag = json.optString("tag_name").trim()
                    if (tag.isBlank()) throw ApiException("GitHub 返回的版本标签为空")
                    val version = cleanVersion(tag)
                    val assets = json.optJSONArray("assets")
                    var apkUrl: String? = null
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url").ifBlank { null }
                                if (apkUrl != null) break
                            }
                        }
                    }
                    AppRelease(
                        tag = tag,
                        versionName = version,
                        title = json.optString("name").ifBlank { "v$version" },
                        notes = json.optString("body").ifBlank { "作者未填写更新说明，可前往发布页查看详情。" },
                        pageUrl = json.optString("html_url").ifBlank { "$REPO_URL/releases/latest" },
                        apkUrl = apkUrl,
                        publishedAt = json.optString("published_at").take(10),
                        isNewer = compareVersions(version, BuildConfig.VERSION_NAME) > 0,
                    )
                }
                code == 404 -> checkTagsFallback()
                code == 403 || code == 429 -> throw ApiException("GitHub 接口访问频率受限，请稍后再试或前往仓库页查看")
                else -> throw ApiException("GitHub 接口返回 HTTP $code")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun checkTagsFallback(): AppRelease {
        val conn = openConnection(API_TAGS)
        try {
            val code = conn.responseCode
            val text = readBody(conn, code)
            if (code !in 200..299) throw ApiException("暂未发布 Release，且获取标签失败（HTTP $code）")
            val arr = org.json.JSONArray(text)
            if (arr.length() == 0) {
                return AppRelease(
                    tag = "v${BuildConfig.VERSION_NAME}",
                    versionName = BuildConfig.VERSION_NAME,
                    title = "当前版本",
                    notes = "",
                    pageUrl = "$REPO_URL/releases",
                    apkUrl = null,
                    publishedAt = "",
                    isNewer = false,
                )
            }
            val tag = arr.getJSONObject(0).optString("name").trim()
            val version = cleanVersion(tag)
            return AppRelease(
                tag = tag,
                versionName = version,
                title = "v$version",
                notes = "作者已推送版本标签 $tag，可前往仓库发布页查看并下载安装包。",
                pageUrl = "$REPO_URL/releases/tag/$tag",
                apkUrl = null,
                publishedAt = "",
                isNewer = compareVersions(version, BuildConfig.VERSION_NAME) > 0,
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: AppRelease,
        sourceIndex: Int = 0,
        onStatus: (String) -> Unit = {},
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val apkUrl = release.apkUrl ?: throw ApiException("该版本未附带 APK 安装包，请前往发布页下载")
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val outFile = File(dir, "CheeseWorkshop-${release.versionName}.apk")
        if (outFile.exists() && outFile.length() > 1024 * 1024 && isZipFile(outFile)) {
            onProgress(1f)
            return@withContext outFile
        }

        val candidates: List<Pair<String, String>> = when (sourceIndex) {
            1 -> listOf("加速源 1 (gh-proxy)" to MIRROR_1 + apkUrl, "官方直连" to apkUrl)
            2 -> listOf("加速源 2 (ghproxy.net)" to MIRROR_2 + apkUrl, "官方直连" to apkUrl)
            3 -> listOf("加速源 3 (ghproxy.cfd)" to MIRROR_3 + apkUrl, "官方直连" to apkUrl)
            4 -> listOf("官方直连" to apkUrl)
            else -> listOf(
                "加速源 1 (gh-proxy)" to MIRROR_1 + apkUrl,
                "加速源 2 (ghproxy.net)" to MIRROR_2 + apkUrl,
                "加速源 3 (ghproxy.cfd)" to MIRROR_3 + apkUrl,
                "官方直连" to apkUrl,
            )
        }

        val tmpFile = File(dir, "${outFile.name}.tmp")
        var lastError: Exception? = null

        for ((idx, pair) in candidates.withIndex()) {
            val (sourceName, url) = pair
            try {
                onStatus(
                    if (idx == 0) "正在通过「$sourceName」下载…"
                    else "上一源较慢或失败，自动切换「$sourceName」…"
                )
                downloadSingle(url, tmpFile, onProgress)
                if (tmpFile.length() <= 0L || !isZipFile(tmpFile)) {
                    tmpFile.delete()
                    throw ApiException("下载到的文件不是有效的 APK 安装包")
                }
                if (outFile.exists()) outFile.delete()
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }
                onProgress(1f)
                onStatus("已通过「$sourceName」下载完成")
                return@withContext outFile
            } catch (e: Exception) {
                lastError = e
                tmpFile.delete()
            }
        }
        throw ApiException("所有下载源均不可用，可切换「官方直连」或点「网页下载」 (${lastError?.message ?: "网络超时"})")
    }

    private fun isZipFile(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val a = input.read()
            val b = input.read()
            a == 0x50 && b == 0x4B // 'P', 'K'（APK 本质是 zip 包）
        }
    }.getOrDefault(false)

    private fun downloadSingle(urlStr: String, tmpFile: File, onProgress: (Float) -> Unit) {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 20_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "CheeseWorkshop-Android")
        try {
            conn.connect()
            val code = conn.responseCode
            if (code !in 200..299) throw ApiException("HTTP $code")
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                tmpFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var copied = 0L
                    var lastEmit = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        val now = System.currentTimeMillis()
                        if (total > 0 && now - lastEmit > 120) {
                            lastEmit = now
                            onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 0.99f))
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    fun installApk(context: Context, file: File): Boolean = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    private fun openConnection(urlStr: String): HttpURLConnection {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.connectTimeout = 12_000
        conn.readTimeout = 12_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "CheeseWorkshop-Android")
        return conn
    }

    private fun readBody(conn: HttpURLConnection, code: Int): String {
        val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
        return stream?.bufferedReader()?.use { it.readText() } ?: ""
    }

    fun cleanVersion(raw: String): String {
        val stripped = raw.trim().removePrefix("v").removePrefix("V")
        val match = Regex("""\d+(?:\.\d+){0,3}""").find(stripped)
        return match?.value ?: stripped
    }

    fun compareVersions(a: String, b: String): Int {
        val pa = cleanVersion(a).split('.').map { it.toIntOrNull() ?: 0 }
        val pb = cleanVersion(b).split('.').map { it.toIntOrNull() ?: 0 }
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return if (va > vb) 1 else -1
        }
        return 0
    }
}
