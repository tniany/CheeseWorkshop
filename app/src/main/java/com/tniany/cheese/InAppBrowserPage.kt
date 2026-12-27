package com.tniany.cheese

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppBrowserPage(
    url: String,
    baseUrl: String,
    onNavigate: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var currentUrl by remember(url) { mutableStateOf(url) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    val cleanBase = baseUrl.trim().trimEnd('/')
    val shortcuts = listOf(
        "签到页" to "$cleanBase/billing/checkin",
        "个人中心" to "$cleanBase/console/personal",
        "控制台首页" to "$cleanBase/console",
        "令牌管理" to "$cleanBase/console/token",
        "站点首页" to cleanBase,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                shortcuts.forEach { (label, target) ->
                    PillButton(
                        text = label,
                        onClick = {
                            currentUrl = target
                            webViewRef?.loadUrl(target)
                        },
                        primary = currentUrl.trimEnd('/') == target.trimEnd('/'),
                    )
                }
                PillButton(
                    text = "刷新",
                    onClick = { webViewRef?.reload() },
                    primary = false,
                )
                PillButton(
                    text = "外部浏览器",
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "未找到可用浏览器", Toast.LENGTH_SHORT).show()
                        }
                    },
                    primary = false,
                )
            }
            Text(
                currentUrl,
                fontSize = 10.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                "首次打开需在网页内登录站点账号，登录状态会保存在内置浏览器中；网页内点「签到」即可领取额度",
                fontSize = 10.sp,
                color = MiuixTheme.colorScheme.primary,
                maxLines = 2,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = progress / 100f,
                modifier = Modifier.fillMaxWidth().height(3.dp),
            )
        }

        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean {
                            val u = request.url.toString()
                            return if (u.startsWith("http://") || u.startsWith("https://")) {
                                false
                            } else {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, request.url))
                                }
                                true
                            }
                        }

                        override fun onPageStarted(
                            view: WebView?,
                            startedUrl: String?,
                            favicon: android.graphics.Bitmap?,
                        ) {
                            if (!startedUrl.isNullOrBlank()) {
                                currentUrl = startedUrl
                                onNavigate(startedUrl)
                            }
                        }

                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                            if (!finishedUrl.isNullOrBlank()) {
                                currentUrl = finishedUrl
                                onNavigate(finishedUrl)
                            }
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                        }
                    }
                    loadUrl(url)
                    webViewRef = this
                }
            },
            update = { _ ->
                // URL 切换统一通过快捷入口 loadUrl，避免重组时重复加载打断用户操作
            },
        )

        DisposableEffect(Unit) {
            onDispose {
                webViewRef?.let { wv ->
                    runCatching {
                        wv.stopLoading()
                        wv.destroy()
                    }
                }
                webViewRef = null
            }
        }
    }
}
