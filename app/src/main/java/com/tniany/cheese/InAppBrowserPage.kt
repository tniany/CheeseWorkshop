package com.tniany.cheese

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.MutableContextWrapper
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.net.http.SslError
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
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

// 桌面视口仅在页面加载完成后设置一次，避免在加载过程中反复改写 meta 导致页面重排错乱
private fun desktopViewportJs(width: Int = 1200) = """
(function() {
    try {
        var meta = document.querySelector('meta[name="viewport"]');
        if (!meta) {
            meta = document.createElement('meta');
            meta.setAttribute('name', 'viewport');
            (document.head || document.documentElement).appendChild(meta);
        }
        meta.setAttribute('content', 'width=$width');
    } catch (e) {}
})();
"""

private fun applyDesktopViewport(wv: WebView?) {
    wv?.evaluateJavascript(desktopViewportJs(1200), null)
}

private fun applyBrowserUserAgent(context: Context, wv: WebView?, desktopMode: Boolean) {
    if (wv == null) return
    runCatching {
        val m = wv.settings.javaClass.getMethod("setDesktopMode", Boolean::class.javaPrimitiveType)
        m.isAccessible = true
        m.invoke(wv.settings, desktopMode)
    }
    wv.settings.userAgentString = if (desktopMode) {
        DESKTOP_USER_AGENT
    } else {
        WebSettings.getDefaultUserAgent(context)
    }
    // 手机模式恢复标准移动视口，避免被宽视口缩放到极小；桌面模式启用宽视口整体缩放
    wv.settings.useWideViewPort = desktopMode
    wv.settings.loadWithOverviewMode = desktopMode
    wv.reload()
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
    var loadError by remember { mutableStateOf<String?>(null) }
    var httpWarning by remember { mutableStateOf<String?>(null) }
    var desktopMode by remember { mutableStateOf(false) }
    val desktopModeState = remember { mutableStateOf(false) }
    LaunchedEffect(desktopMode) { desktopModeState.value = desktopMode }

    val filePathCallbackRef = remember { arrayOf<ValueCallback<Array<Uri>>?>(null) }
    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val cb = filePathCallbackRef[0]
        filePathCallbackRef[0] = null
        if (cb == null) return@rememberLauncherForActivityResult
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            cb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, data))
        } else {
            cb.onReceiveValue(null)
        }
    }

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

    fun openExternal(target: String) {
        runCatching {
            val uri = Uri.parse(target)
            val intent = if (target.startsWith("intent://")) {
                Intent.parseUri(target, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
            } else {
                Intent(Intent.ACTION_VIEW, uri)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "未找到可打开该链接的应用", Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleDesktopMode() {
        val next = !desktopMode
        desktopMode = next
        applyBrowserUserAgent(context, webViewRef, next)
        Toast.makeText(
            context,
            if (next) "已开启电脑桌面模式（宽屏布局）" else "已恢复手机网页模式",
            Toast.LENGTH_SHORT,
        ).show()
    }

    fun retryLoad() {
        loadError = null
        httpWarning = null
        startupDismissed = true
        val target = currentUrl.ifBlank { url }
        webViewRef?.loadUrl(target)
    }

    BackHandler {
        when {
            isFullscreen -> onFullscreenChange(false)
            loadError != null -> retryLoad()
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
                            loadError = null
                            httpWarning = null
                            webViewRef?.loadUrl(target)
                        },
                        primary = currentUrl.trimEnd('/') == target.trimEnd('/'),
                    )
                }
                PillButton(
                    text = "刷新",
                    onClick = { retryLoad() },
                    primary = false,
                )
                PillButton(
                    text = if (desktopMode) "电脑 UA·已开" else "电脑 UA",
                    onClick = { toggleDesktopMode() },
                    primary = desktopMode,
                )
                PillButton(text = "全屏", onClick = { onFullscreenChange(true) }, primary = true)
                PillButton(
                    text = "外部浏览器",
                    onClick = { openExternal(currentUrl) },
                    primary = false,
                )
            }
            if (progress in 1..99 && loadError == null) {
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
                    // 使用 MutableContextWrapper 包装 Activity 上下文，避免部分 ROM WebView 弹窗/渲染异常
                    val activityOrBase = ctx.findHostActivity() ?: ctx
                    val mutableContext = MutableContextWrapper(activityOrBase)
                    val wv = WebView(mutableContext)
                    // 必须使用不透明背景！透明背景在 Compose 图层与部分 MIUI/HyperOS 下会导致黑屏或内容不合成
                    wv.setBackgroundColor(AndroidColor.WHITE)
                    wv.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        builtInZoomControls = true
                        displayZoomControls = false
                        setSupportZoom(true)
                        // 默认手机模式：严格按网页 viewport（device-width）1:1 渲染，不强制宽屏缩放
                        useWideViewPort = false
                        loadWithOverviewMode = false
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    }
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(wv, true)

                    wv.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean {
                            val u = request.url.toString()
                            if (u.startsWith("http://") || u.startsWith("https://")) {
                                // 已设置 WebViewClient，返回 false 即由当前 WebView 内部继续加载并正常跟随 302 重定向
                                return false
                            }
                            openExternal(u)
                            return true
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
                            loadError = null
                            httpWarning = null
                        }

                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                            if (!finishedUrl.isNullOrBlank()) currentUrl = finishedUrl
                            if (desktopModeState.value) applyDesktopViewport(view)
                            startupDismissed = true
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true || request == null) {
                                val desc = error?.description?.toString()?.takeIf { it.isNotBlank() } ?: "网络连接失败"
                                loadError = "$desc（错误码 ${error?.errorCode ?: -1}）"
                                startupDismissed = true
                            }
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?,
                        ) {
                            if (request?.isForMainFrame == true) {
                                val code = errorResponse?.statusCode ?: 0
                                if (code >= 400) httpWarning = "服务器返回 HTTP $code（页面内容可能不完整）"
                            }
                        }

                        override fun onReceivedSslError(
                            view: WebView?,
                            handler: SslErrorHandler?,
                            error: SslError?,
                        ) {
                            handler?.cancel()
                            loadError = "站点 HTTPS 证书校验失败（${error?.primaryError ?: -1}），为保障账号安全已停止加载"
                            startupDismissed = true
                        }
                    }
                    wv.webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                        }

                        override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message?,
                        ): Boolean {
                            // 将网页 target="_blank" 新窗口链接接回当前内置浏览器，避免点了没反应
                            val parent = view ?: return false
                            val temp = WebView(parent.context)
                            temp.webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    v: WebView,
                                    request: WebResourceRequest,
                                ): Boolean {
                                    val target = request.url.toString()
                                    parent.loadUrl(target)
                                    runCatching { temp.destroy() }
                                    return true
                                }
                            }
                            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                            transport.webView = temp
                            resultMsg.sendToTarget()
                            return true
                        }

                        override fun onShowFileChooser(
                            view: WebView?,
                            callback: ValueCallback<Array<Uri>>?,
                            fileChooserParams: FileChooserParams?,
                        ): Boolean {
                            filePathCallbackRef[0]?.onReceiveValue(null)
                            filePathCallbackRef[0] = callback
                            return try {
                                val intent = fileChooserParams?.createIntent()
                                    ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                                        addCategory(Intent.CATEGORY_OPENABLE)
                                        type = "*/*"
                                    }
                                fileChooserLauncher.launch(intent)
                                true
                            } catch (_: Exception) {
                                filePathCallbackRef[0] = null
                                Toast.makeText(context, "无法打开文件选择器", Toast.LENGTH_SHORT).show()
                                false
                            }
                        }
                    }
                    wv.loadUrl(url)
                    webViewRef = wv
                    wv
                },
                update = { _ -> },
            )

            StartupOverlayHost(
                visible = !startupDismissed && loadError == null,
                siteTitle = siteTitle,
                url = url,
                modifier = Modifier.fillMaxSize(),
            )

            // 主文档加载失败时展示明确错误与恢复入口，不再静默停留在空白/黑屏
            val currentLoadError = loadError
            if (currentLoadError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MiuixTheme.colorScheme.surface)
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "网页暂时无法显示",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            currentLoadError,
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            currentUrl,
                            fontSize = 11.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PillButton(text = "重试加载", onClick = { retryLoad() }, primary = true)
                            PillButton(
                                text = if (desktopMode) "切回手机模式" else "试试电脑 UA",
                                onClick = { toggleDesktopMode() },
                                primary = false,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        TextButton(
                            text = "在外部浏览器打开",
                            onClick = { openExternal(currentUrl) },
                            minHeight = 34.dp,
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
            } else if (httpWarning != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        httpWarning.orEmpty(),
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "关闭",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { httpWarning = null }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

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
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                    Text("后退", fontSize = 11.sp, color = Color.White, modifier = itemModifier)
                    Text(
                        "刷新",
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { retryLoad() }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                    )
                    Text(
                        if (desktopMode) "手机UA" else "电脑UA",
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { toggleDesktopMode() }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                    )
                    Text(
                        "退出全屏",
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onFullscreenChange(false) }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                    )
                    Text(
                        "关闭",
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onClose() }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                    )
                }
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                webViewRef?.let { wv ->
                    runCatching {
                        wv.stopLoading()
                        (wv.parent as? ViewGroup)?.removeView(wv)
                        wv.webViewClient = WebViewClient()
                        wv.destroy()
                    }
                }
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
