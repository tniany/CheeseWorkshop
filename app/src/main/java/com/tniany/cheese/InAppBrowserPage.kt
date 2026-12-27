package com.tniany.cheese

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

// 强制桌面布局视口：将页面 viewport 宽度固定为桌面标准 980px 并整体缩放适应屏幕，
// 使 CSS @media 媒体查询命中桌面端而非手机窄屏布局（等同浏览器「桌面版网站」）。
private const val DESKTOP_VIEWPORT_JS = """
(function() {
    try {
        var meta = document.querySelector('meta[name="viewport"]');
        if (!meta) {
            meta = document.createElement('meta');
            meta.setAttribute('name', 'viewport');
            (document.head || document.documentElement).appendChild(meta);
        }
        meta.setAttribute('content', 'width=980');
    } catch (e) {}
})();
"""

private fun applyDesktopViewport(wv: WebView?) {
    wv?.evaluateJavascript(DESKTOP_VIEWPORT_JS, null)
}

private fun applyBrowserUserAgent(context: Context, wv: WebView?, desktopMode: Boolean, onDone: () -> Unit = {}) {
    if (wv == null) return
    // 1. 内核原生桌面模式（部分新版 WebView 提供隐藏 setDesktopMode 接口，尝试开启）
    runCatching {
        val m = wv.settings.javaClass.getMethod("setDesktopMode", Boolean::class.javaPrimitiveType)
        m.isAccessible = true
        m.invoke(wv.settings, desktopMode)
    }
    // 2. 桌面 UA 标识
    wv.settings.userAgentString = if (desktopMode) {
        DESKTOP_USER_AGENT
    } else {
android.webkit.WebSettings.getDefaultUserAgent(context)
    }
    // 3. 宽视口 + 按页宽缩放铺满屏幕
    wv.settings.useWideViewPort = true
    wv.settings.loadWithOverviewMode = true
    if (desktopMode) applyDesktopViewport(wv)
    wv.reload()
    onDone()
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppBrowserPage(
    url: String,
    baseUrl: String,
    siteTitle: String,
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var progress by remember { mutableIntStateOf(0) }
    var currentUrl by remember { mutableStateOf(url) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var startupDismissed by remember { mutableStateOf(false) }
    val desktopModeState = remember { mutableStateOf(false) }
    var desktopMode by desktopModeState

    // 兜底：最多展示 4 秒启动动画，防止个别网站回调慢导致一直停在启动页
    LaunchedEffect(Unit) {
        delay(4000L)
        startupDismissed = true
    }

    // 全屏时隐藏系统状态栏与底部导航栏，退出或关闭时恢复
    LaunchedEffect(isFullscreen) {
        val activity = context.findHostActivity() ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        if (isFullscreen) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            val activity = context.findHostActivity()
            if (activity != null) {
                WindowCompat.getInsetsController(activity.window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        when {
            !startupDismissed -> onClose()
            isFullscreen -> onFullscreenChange(false)
            webViewRef?.canGoBack() == true -> webViewRef?.goBack()
            else -> onClose()
        }
    }

    val cleanBase = baseUrl.trim().trimEnd('/')
    val shortcuts = listOf(
        "签到/个人中心" to "$cleanBase/profile",
        "控制台首页" to "$cleanBase/console",
        "令牌管理" to "$cleanBase/console/token",
        "站点首页" to cleanBase,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        if (!isFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                shortcuts.forEach { (label, target) ->
                    PillButton(
                        text = label,
                        onClick = {
                            webViewRef?.loadUrl(target)
                            if (desktopMode) view.postDelayed({ applyDesktopViewport(webViewRef) }, 600)
                        },
                        primary = currentUrl.trimEnd('/') == target.trimEnd('/'),
                    )
                }
                PillButton(text = "刷新", onClick = { webViewRef?.reload() }, primary = false)
                PillButton(
                    text = if (desktopMode) "电脑 UA·已开" else "电脑 UA",
                    onClick = {
                        desktopMode = !desktopMode
                        applyBrowserUserAgent(context, webViewRef, desktopMode)
                        Toast.makeText(context, if (desktopMode) "已切换电脑桌面 UA 访问" else "已恢复手机默认 UA", Toast.LENGTH_SHORT).show()
                    },
                    primary = desktopMode,
                )
                PillButton(text = "全屏", onClick = { onFullscreenChange(true) }, primary = true)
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
            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = progress / 100f,
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(MiuixTheme.colorScheme.surface),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(AndroidColor.TRANSPARENT)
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

                            override fun onPageCommitVisible(view: WebView?, committedUrl: String?) {
                                startupDismissed = true
                            }

                            override fun onPageStarted(
                                view: WebView?,
                                startedUrl: String?,
                                favicon: android.graphics.Bitmap?,
                            ) {
                                if (!startedUrl.isNullOrBlank()) currentUrl = startedUrl
                                if (desktopModeState.value) applyDesktopViewport(view)
                            }

                            override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                                if (!finishedUrl.isNullOrBlank()) currentUrl = finishedUrl
                                if (desktopModeState.value) applyDesktopViewport(view)
                                startupDismissed = true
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
                update = { _ -> },
            )

            StartupOverlayHost(
                visible = !startupDismissed,
                siteTitle = siteTitle,
                url = url,
                modifier = Modifier.fillMaxSize(),
            )

            // 全屏模式下的轻量悬浮控制条（不挡主要内容）
            if (isFullscreen) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0x99000000))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val itemModifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            if (webViewRef?.canGoBack() == true) webViewRef?.goBack()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                    Text("后退", fontSize = 11.sp, color = Color.White, modifier = itemModifier)
                    Text(
                        if (desktopMode) "手机UA" else "电脑UA",
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                desktopMode = !desktopMode
                                applyBrowserUserAgent(context, webViewRef, desktopMode)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                    Text(
                        "退出全屏",
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onFullscreenChange(false) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                    Text(
                        "关闭",
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onClose() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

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



@Composable
private fun StartupOverlayHost(
    visible: Boolean,
    siteTitle: String,
    url: String,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        exit = fadeOut(animationSpec = tween(durationMillis = 320)),
    ) {
        StartupOverlayBody(siteTitle = siteTitle, url = url)
    }
}

@Composable
private fun StartupOverlayBody(
    siteTitle: String,
    url: String,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "startup")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(1100, easing = LinearEasing)),
        label = "angle",
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val arcColor = MiuixTheme.colorScheme.primary

    Box(
        modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(92.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.mipmap.app_icon),
                    contentDescription = null,
                    modifier = Modifier
                        .size(62.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                        .clip(RoundedCornerShape(16.dp)),
                )
                Canvas(modifier = Modifier.size(92.dp)) {
                    val stroke = 4.dp.toPx()
                    drawArc(
                        color = arcColor,
                        startAngle = rotationAngle,
                        sweepAngle = 105f,
                        useCenter = false,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "正在启动内置浏览器…",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "正在打开「$siteTitle」签到页",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                url,
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 36.dp),
            )
        }
    }
}
