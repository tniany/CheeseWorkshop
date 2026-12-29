package com.tniany.cheese

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import android.net.Uri
import java.io.File
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import com.tniany.cheese.liquid.LiquidGlassBottomBar
import top.yukonga.miuix.kmp.blur.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Contacts
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.ListView
import top.yukonga.miuix.kmp.icon.extended.Lock
import top.yukonga.miuix.kmp.icon.extended.Layers
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils
import kotlin.math.roundToInt

private val LocalGlassEnabled = staticCompositionLocalOf { true }

data class FullInfoDetail(val title: String, val value: String, val extra: String = "")

data class BrowserSession(
    val siteUrl: String,
    val siteTitle: String,
    val initialUrl: String,
    val sessionKey: Long,
)

val LocalShowFullInfo = staticCompositionLocalOf<(FullInfoDetail) -> Unit> { {} }

private val DAILY_QUOTES = listOf(
    "小老鼠今天也要攒够属于自己的奶酪。",
    "代码写顺了，奶酪自然就有了。",
    "把复杂交给模型，把生活还给自己。",
    "慢慢来，好事会像奶酪一样越攒越香。",
    "每一次认真调用，都算数。",
    "愿你今天的 Token 都花在刀刃上。",
    "奶酪会有的，灵感也会有的。",
    "保持热爱，奔赴下一场山海。",
    "少即是多，好用的工具最懂分寸。",
    "今天也要元气满满地开门营业。",
    "专注当下，剩下的交给时间。",
    "小小的工坊，也能做出大大的奶酪。",
)

@Composable
fun CheeseApp(store: DashboardStore) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val pagerState = rememberPagerState(pageCount = { if (store.multiSiteEnabled) 6 else 5 })
    val bottomBarBackdrop = rememberLayerBackdrop()

    var showAboutPage by remember { mutableStateOf(false) }
    var showPlaygroundPage by remember { mutableStateOf(false) }
    var showSetupConfirm by remember { mutableStateOf(false) }
    var credentialFromSetup by remember { mutableStateOf(false) }
    val playgroundController = remember { PlaygroundController(context.applicationContext, scope) }
    var showCredentialDialog by remember { mutableStateOf(false) }
    var showKeyPicker by remember { mutableStateOf(false) }
    var showPatGuide by remember { mutableStateOf(false) }
    var showSiteDialog by remember { mutableStateOf(false) }
    var browserSession by remember { mutableStateOf<BrowserSession?>(null) }
    var browserFullscreen by remember { mutableStateOf(false) }
    var lastBrowserSession by remember { mutableStateOf<BrowserSession?>(null) }
    LaunchedEffect(browserSession) {
        if (browserSession != null) lastBrowserSession = browserSession
    }
    var showSiteSwitchDialog by remember { mutableStateOf(false) }
    var showSiteManagerPage by remember { mutableStateOf(false) }
    var showSiteAddDialog by remember { mutableStateOf(false) }
    var siteToBindPat by remember { mutableStateOf<SiteAccount?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showCreateToken by remember { mutableStateOf(false) }
    var tokenToDelete by remember { mutableStateOf<ApiToken?>(null) }
    var selectedLog by remember { mutableStateOf<LogEntry?>(null) }
    var fullInfoDetail by remember { mutableStateOf<FullInfoDetail?>(null) }
    var showStarDialog by remember { mutableStateOf(false) }

    var updateRelease by remember { mutableStateOf<AppRelease?>(null) }
    var updateChecking by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf("尚未检查（启动后自动检查）") }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf(0f) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var updateDownloadedFile by remember { mutableStateOf<File?>(null) }
    var updateSourceIndex by remember { mutableStateOf(0) }
    var updateDownloadHint by remember { mutableStateOf("") }

    // Star 推荐弹窗自动触发：第 3 次启动及以后、已完成绑定、距上次关闭满 3 天，
    // 且未点过 Star、未选择「不再提醒」，并避开新版本更新弹窗。
    LaunchedEffect(Unit) {
        delay(8000L)
        val now = System.currentTimeMillis()
        val cooldownMs = 3L * 24 * 60 * 60 * 1000
        val updateBlocking = updateRelease?.isNewer == true && showUpdateDialog
        if (
            !store.starPromptNeverShow &&
            !store.starPromptClicked &&
            store.appLaunchCount >= 3 &&
            store.hasAnyCredential &&
            !showSetupConfirm &&
            !updateBlocking &&
            now - store.starPromptLastDismissAt > cooldownMs
        ) {
            showStarDialog = true
        }
    }

    fun runUpdateCheck(manual: Boolean) {
        if (updateChecking) return
        updateChecking = true
        if (manual) updateStatusText = "正在连接 GitHub 检查更新…"
        scope.launch {
            runCatching { UpdateChecker.checkLatest() }
                .onSuccess { rel ->
                    updateChecking = false
                    val timeLabel = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                    if (rel.isNewer) {
                        updateStatusText = "发现新版本 v${rel.versionName}（$timeLabel）"
                        if (updateRelease?.tag != rel.tag || !showUpdateDialog) {
                            updateDownloadedFile = null
                            updateProgress = 0f
                            updateError = null
                        }
                        updateRelease = rel
                        showUpdateDialog = true
                    } else {
                        updateStatusText = "已是最新版本 v${BuildConfig.VERSION_NAME}（$timeLabel）"
                        if (manual) {
                            Toast.makeText(context, "当前已是最新版本 v${BuildConfig.VERSION_NAME}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .onFailure { e ->
                    updateChecking = false
                    val msg = e.message ?: "网络异常"
                    updateStatusText = "检查失败：$msg"
                    if (manual) {
                        Toast.makeText(context, "检查更新失败：$msg", Toast.LENGTH_LONG).show()
                    }
                }
        }
    }

    LaunchedEffect(Unit) {
        delay(1800)
        runUpdateCheck(manual = false)
    }

    val logsListState = rememberLazyListState()

    val navItems = remember(store.multiSiteEnabled) {
        if (store.multiSiteEnabled) listOf(
            NavigationItem("首页", MiuixIcons.Home),
            NavigationItem("总览", MiuixIcons.Layers),
            NavigationItem("模型", MiuixIcons.GridView),
            NavigationItem("日志", MiuixIcons.ListView),
            NavigationItem("令牌", MiuixIcons.Lock),
            NavigationItem("我的", MiuixIcons.Contacts),
        ) else listOf(
            NavigationItem("首页", MiuixIcons.Home),
            NavigationItem("模型", MiuixIcons.GridView),
            NavigationItem("日志", MiuixIcons.ListView),
            NavigationItem("令牌", MiuixIcons.Lock),
            NavigationItem("我的", MiuixIcons.Contacts),
        )
    }
    val pageSubtitles = if (store.multiSiteEnabled) listOf(
        "当前页：首页 · 当前中转站数据",
        "当前页：总览 · 跨中转站汇总与切换",
        "当前页：模型 · 广场报价与健康度",
        "当前页：日志 · 近 7 天调用记录",
        "当前页：令牌 · API Key 管理",
        "当前页：我的 · 账户与偏好设置",
    ) else listOf(
        "当前页：首页 · 数据与最近使用",
        "当前页：模型 · 广场报价与健康度",
        "当前页：日志 · 近 7 天调用记录",
        "当前页：令牌 · API Key 管理",
        "当前页：我的 · 账户与偏好设置",
    )
    val pageRoutes = if (store.multiSiteEnabled)
        listOf("home", "overview", "models", "logs", "tokens", "mine")
    else listOf("home", "models", "logs", "tokens", "mine")

    LaunchedEffect(store.multiSiteEnabled) {
        if (!store.multiSiteEnabled) {
            showSiteManagerPage = false
            showSiteSwitchDialog = false
            if (pagerState.currentPage >= 4) pagerState.scrollToPage(4)
            if (store.hasAnyCredential) store.refreshAll(silent = true, includeHeavy = false)
            store.refreshModelSquare()
        }
    }

    LaunchedEffect(lifecycleOwner, store.activeSiteId, store.baseUrl, store.skKey, store.pat) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { store.refreshModelSquare() }
            if (store.hasAnyCredential) {
                store.refreshAll(silent = false, includeHeavy = true)
            } else {
                store.refreshSiteOnly()
            }
            var tick = 0
            while (isActive) {
                delay(10_000)
                tick++
                if (store.hasAnyCredential) {
                    store.refreshAll(silent = true, includeHeavy = tick % 3 == 0)
                } else if (tick % 6 == 0) {
                    store.refreshSiteOnly()
                }
                if (tick % 6 == 0) {
                    launch { store.refreshModelSquare() }
                }
            }
        }
    }

    LaunchedEffect(store.actionMessage) {
        store.actionMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            store.consumeActionMessage()
        }
    }

    val surfaceColor = MiuixTheme.colorScheme.surface
    val isDark = isInDarkTheme()

    var crashLog by remember { mutableStateOf(readLastCrashLog(context)) }

    LaunchedEffect(store.patAuthInvalid) {
        if (store.patAuthInvalid) {
            store.clearCredentials()
            showSetupConfirm = false
            credentialFromSetup = false
            Toast.makeText(context, "当前中转站令牌无效，已解绑该站并退回绑定页（其他中转站不受影响）", Toast.LENGTH_LONG).show()
        }
    }

    val subtitle = when {
        showPlaygroundPage -> "当前页：演练场 · 选令牌与模型对话"
        showAboutPage -> "当前页：关于作者与交流群"
        showSiteManagerPage -> "当前页：中转站管理 · 添加与切换"
        else -> pageSubtitles.getOrElse(pagerState.currentPage) { pageSubtitles[0] }
    }

    BackHandler(enabled = showAboutPage || showPlaygroundPage || showSetupConfirm || showSiteManagerPage) {
        when {
            showSetupConfirm -> {
                showSetupConfirm = false
                credentialFromSetup = false
            }
            showPlaygroundPage -> showPlaygroundPage = false
            showSiteManagerPage -> showSiteManagerPage = false
            else -> showAboutPage = false
        }
    }

    CompositionLocalProvider(
        LocalGlassEnabled provides store.liquidGlassEnabled,
        LocalShowFullInfo provides { detail -> fullInfoDetail = detail },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(surfaceColor),
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val inSetupGate = !store.hasAnyCredential || showSetupConfirm
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (store.liquidGlassEnabled && isRuntimeShaderSupported()) Modifier.layerBackdrop(bottomBarBackdrop)
                                else Modifier,
                            ),
                    ) {
                    Box(modifier = Modifier.fillMaxSize().background(surfaceColor))
                    AmbientBlobs(modifier = Modifier.fillMaxSize())

                    Column(modifier = Modifier.fillMaxSize()) {
                        if (!inSetupGate) {
                        SmallTopAppBar(
                            title = store.activeSiteTitle,
                            subtitle = subtitle,
                            color = Color.Transparent,
                            navigationIcon = {
                                if (showAboutPage || showPlaygroundPage || showSiteManagerPage) {
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 6.dp)
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                showPlaygroundPage = false
                                                showAboutPage = false
                                                showSiteManagerPage = false
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(imageVector = MiuixIcons.Back, contentDescription = "返回")
                                    }
                                }
                            },
                            actions = {
                                if (store.multiSiteEnabled) {
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 12.dp)
                                            .height(26.dp)
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.13f))
                                            .clickable { showSiteSwitchDialog = true }
                                            .padding(horizontal = 11.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "换站",
                                            fontSize = 11.sp,
                                            lineHeight = 13.sp,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp,
                                            color = MiuixTheme.colorScheme.primary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            },
                        )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            if (inSetupGate) {
                                SetupGateContent(
                                    store = store,
                                    showConfirm = showSetupConfirm,
                                    onOpenCredentials = {
                                        credentialFromSetup = true
                                        showCredentialDialog = true
                                    },
                                    onConfirmAccount = {
                                        showSetupConfirm = false
                                        credentialFromSetup = false
                                        scope.launch { pagerState.animateScrollToPage(0) }
                                        Toast.makeText(context, "欢迎回来，已进入工坊", Toast.LENGTH_SHORT).show()
                                    },
                                    onBackToStep1 = {
                                        store.clearCredentials()
                                        showSetupConfirm = false
                                        credentialFromSetup = false
                                    },
                                    onOpenSiteSwitch = { showSiteSwitchDialog = true },
                                )
                            } else if (showPlaygroundPage) {
                                PlaygroundPage(
                                    store = store,
                                    controller = playgroundController,
                                )
                            } else if (showAboutPage) {
                                AboutPage(
                                    store = store,
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 116.dp),
                                    onCopy = { text, label ->
                                        clipboard.setText(AnnotatedString(text))
                                        store.notifyAction("已复制$label：$text")
                                    },
                                    updateChecking = updateChecking,
                                    updateStatusText = updateStatusText,
                                    onCheckUpdate = { runUpdateCheck(manual = true) },
                                    onManualStarClick = { store.markStarClicked() },
                                )
                            } else if (showSiteManagerPage) {
                                SiteManagerPage(
                                    store = store,
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 116.dp),
                                    onAddSite = { showSiteAddDialog = true },
                                    onBindSite = { siteToBindPat = it },
                                    onSwitchSite = { id ->
                                        scope.launch {
                                            store.switchActiveSiteAndRefresh(id)
                                        }
                                    },
                                )
                            } else {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxSize(),
                                ) { page ->
                                    val contentPadding = PaddingValues(
                                        top = 4.dp,
                                        bottom = 116.dp,
                                    )
                                    when (pageRoutes.getOrElse(page) { "home" }) {
                                        "home" -> HomePage(
                                            store = store,
                                            contentPadding = contentPadding,
                                            onOpenCredentials = { showCredentialDialog = true },
                                            onOpenSiteSwitch = { showSiteSwitchDialog = true },
                                            onOpenOverview = {
                                                showAboutPage = false
                                                if (store.multiSiteEnabled) scope.launch { pagerState.animateScrollToPage(1) }
                                            },
                                            onOpenLogs = {
                                                showAboutPage = false
                                                scope.launch { pagerState.animateScrollToPage(if (store.multiSiteEnabled) 3 else 2) }
                                            },
                                            onOpenModels = {
                                                showAboutPage = false
                                                scope.launch { pagerState.animateScrollToPage(if (store.multiSiteEnabled) 2 else 1) }
                                            },
                                            onOpenPlayground = {
                                                showPlaygroundPage = true
                                            },
                                            onOpenSiteInfo = { showSiteDialog = true },
                                            onLogClick = { selectedLog = it },
                                        )
                                        "overview" -> OverviewPage(
                                            store = store,
                                            contentPadding = contentPadding,
                                            onSwitchWorkspace = { id ->
                                                scope.launch {
                                                    store.switchActiveSiteAndRefresh(id)
                                                    pagerState.animateScrollToPage(0)
                                                }
                                            },
                                            onAddSite = { showSiteAddDialog = true },
                                            onManageSites = { showSiteManagerPage = true },
                                            onBindSite = { siteToBindPat = it },
                                            onOpenSiteCheckin = { site ->
                                                val cleanSite = site.baseUrl.trim().trimEnd('/')
                                                browserFullscreen = false
                                                browserSession = BrowserSession(
                                                    siteUrl = cleanSite,
                                                    siteTitle = site.title,
                                                    initialUrl = "$cleanSite/profile",
                                                    sessionKey = System.currentTimeMillis(),
                                                )
                                            },
                                        )
                                        "models" -> ModelsPage(
                                            store = store,
                                            contentPadding = contentPadding,
                                            onOpenCredentials = { showCredentialDialog = true },
                                            onSelectKey = { showKeyPicker = true },
                                        )
                                        "logs" -> LogsPage(
                                            store = store,
                                            listState = logsListState,
                                            contentPadding = contentPadding,
                                            onGoPage = { p ->
                                                scope.launch {
                                                    store.goToLogsPage(p)
                                                    logsListState.animateScrollToItem(0)
                                                }
                                            },
                                            onFilterChange = { type ->
                                                store.updateLogFilter(type)
                                                scope.launch {
                                                    store.goToLogsPage(1)
                                                    logsListState.animateScrollToItem(0)
                                                }
                                            },
                                            onOpenCredentials = { showCredentialDialog = true },
                                            onLogClick = { selectedLog = it },
                                        )
                                        "tokens" -> TokensPage(
                                            store = store,
                                            contentPadding = contentPadding,
                                            onCreateClick = { showCreateToken = true },
                                            onDeleteClick = { tokenToDelete = it },
                                            onCopyKey = { token ->
                                                scope.launch {
                                                    store.fetchFullTokenKey(token.id)?.let { fullKey ->
                                                        clipboard.setText(AnnotatedString(fullKey))
                                                        store.setPrimarySk(fullKey, token.name)
                                                        store.notifyAction("已复制完整 Key，并设为当前 Key")
                                                        store.refreshAll(silent = true, includeHeavy = false)
                                                    }
                                                }
                                            },
                                            onSetPrimary = { token ->
                                                scope.launch {
                                                    store.fetchFullTokenKey(token.id)?.let { fullKey ->
                                                        store.setPrimarySk(fullKey, token.name)
                                                        Toast.makeText(context, "已将「${token.name}」设为主密钥", Toast.LENGTH_SHORT).show()
                                                        store.refreshAll(silent = true, includeHeavy = true)
                                                    }
                                                }
                                            },
                                            onToggle = { token -> scope.launch { store.toggleTokenStatus(token) } },
                                            onOpenCredentials = { showCredentialDialog = true },
                                            onOpenPlayground = { showPlaygroundPage = true },
                                        )
                                        else -> MinePage(
                                            store = store,
                                            contentPadding = contentPadding,
                                            onEditCredentials = { showCredentialDialog = true },
                                            onOpenKeyPicker = { showKeyPicker = true },
                                            onOpenAbout = { showAboutPage = true },
                                            onOpenPatGuide = { showPatGuide = true },
                                            onOpenClear = { showClearConfirm = true },
                                            onOpenSite = { openBrowser(context, store.baseUrl) },
                                            onOpenSiteSwitch = { showSiteSwitchDialog = true },
                                            onOpenSiteManager = { showSiteManagerPage = true },
                                            onAddSite = { showSiteAddDialog = true },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    }

                    if (!showPlaygroundPage && !showSiteManagerPage && !inSetupGate) {
                    LiquidGlassBottomBar(
                        items = navItems,
                        selectedIndex = pagerState.currentPage.coerceIn(0, navItems.size - 1),
                        isBlurActive = store.liquidGlassEnabled && isRuntimeShaderSupported(),
                        backdrop = bottomBarBackdrop.takeIf { store.liquidGlassEnabled && isRuntimeShaderSupported() },
                        onItemClick = { index ->
                            showAboutPage = false
                            showPlaygroundPage = false
                            showSiteManagerPage = false
                            scope.launch { pagerState.animateScrollToPage(index) }
                        },
                        onLiveDrag = { index ->
                            showAboutPage = false
                            showPlaygroundPage = false
                            showSiteManagerPage = false
                            scope.launch { pagerState.scrollToPage(index) }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    )
                    }

                    AnimatedVisibility(
                        visible = browserSession != null,
                        modifier = Modifier.fillMaxSize(),
                        enter = slideInHorizontally(
                            initialOffsetX = { fullWidth -> fullWidth },
                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                        ),
                        exit = slideOutHorizontally(
                            targetOffsetX = { fullWidth -> fullWidth },
                            animationSpec = tween(durationMillis = 260, easing = FastOutLinearInEasing),
                        ),
                    ) {
                        val session = browserSession ?: lastBrowserSession
                        if (session != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MiuixTheme.colorScheme.surface),
                            ) {
                                if (!browserFullscreen) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .statusBarsPadding()
                                            .height(50.dp)
                                            .padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .clickable { browserSession = null },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(imageVector = MiuixIcons.Back, contentDescription = "返回")
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "站点网页 · ${session.siteTitle}",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MiuixTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                session.siteUrl.removePrefix("https://").removePrefix("http://").trimEnd('/'),
                                                fontSize = 10.sp,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        TextButton(
                                            text = "全屏",
                                            onClick = { browserFullscreen = true },
                                            minHeight = 32.dp,
                                            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                        TextButton(
                                            text = "关闭",
                                            onClick = { browserSession = null },
                                            minHeight = 32.dp,
                                            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    key(session.sessionKey) {
                                        InAppBrowserPage(
                                            url = session.initialUrl,
                                            baseUrl = session.siteUrl,
                                            siteTitle = session.siteTitle,
                                            isFullscreen = browserFullscreen,
                                            onFullscreenChange = { browserFullscreen = it },
                                            onClose = { browserSession = null },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Miuix popup host renders OverlayDialog / dropdown states from Scaffold's Local lists.
                    MiuixPopupUtils.MiuixPopupHost()

                    CredentialDialog(
                        show = showCredentialDialog,
                        store = store,
                        onDismiss = {
                            showCredentialDialog = false
                            if (!store.hasAnyCredential) credentialFromSetup = false
                        },
                        onSave = { url, pat ->
                            val fromGate = credentialFromSetup || showSetupConfirm || !store.hasAnyCredential
                            val err = store.validateAndSaveCredentials(url, pat)
                            if (err == null) {
                                showCredentialDialog = false
                                if (fromGate) showSetupConfirm = true
                                scope.launch {
                                    store.refreshAll(silent = true, includeHeavy = true)
                                    if (!fromGate) {
                                        Toast.makeText(context, "验证通过，已绑定账户并同步数据", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                            err
                        },
                    )

                    SelectKeyDialog(
                        show = showKeyPicker,
                        store = store,
                        onDismiss = { showKeyPicker = false },
                        onCreateNew = {
                            showKeyPicker = false
                            showCreateToken = true
                        },
                    )

                    PatGuideDialog(
                        show = showPatGuide,
                        onDismiss = { showPatGuide = false },
                        onOpenSite = { openBrowser(context, store.baseUrl) },
                        onOpenCredentials = {
                            showPatGuide = false
                            showCredentialDialog = true
                        },
                    )

                    SiteInfoDialog(
                        show = showSiteDialog,
                        store = store,
                        onDismiss = { showSiteDialog = false },
                    )

                    SiteSwitchDialog(
                        show = showSiteSwitchDialog,
                        store = store,
                        onDismiss = { showSiteSwitchDialog = false },
                        onSwitchSite = { id ->
                            showSiteSwitchDialog = false
                            showSetupConfirm = false
                            credentialFromSetup = false
                            showPlaygroundPage = false
                            scope.launch { store.switchActiveSiteAndRefresh(id) }
                        },
                        onAddSite = {
                            showSiteSwitchDialog = false
                            showSiteAddDialog = true
                        },
                        onManageSites = {
                            showSiteSwitchDialog = false
                            showSiteManagerPage = true
                        },
                    )

                    SitePatBindDialog(
                        show = showSiteAddDialog,
                        store = store,
                        targetSite = null,
                        onDismiss = { showSiteAddDialog = false },
                        onBoundSuccess = {
                            showSiteAddDialog = false
                            credentialFromSetup = true
                            showSetupConfirm = true
                        },
                    )

                    SitePatBindDialog(
                        show = siteToBindPat != null,
                        store = store,
                        targetSite = siteToBindPat,
                        onDismiss = { siteToBindPat = null },
                        onBoundSuccess = {
                            siteToBindPat = null
                            credentialFromSetup = true
                            showSetupConfirm = true
                        },
                    )

                    CreateTokenDialog(
                        show = showCreateToken,
                        store = store,
                        onDismiss = { showCreateToken = false },
                        onCreate = { name, amount, unlimited, allowQuery ->
                            scope.launch {
                                if (store.createNewToken(name, amount, unlimited, allowQuery)) {
                                    showCreateToken = false
                                }
                            }
                        },
                    )

                    ConfirmDialog(
                        show = tokenToDelete != null,
                        title = "删除令牌「${tokenToDelete?.name ?: ""}」？",
                        summary = "删除后该 API Key 将立即失效，此操作不可恢复。",
                        confirmText = "删除",
                        onDismiss = { tokenToDelete = null },
                        onConfirm = {
                            val target = tokenToDelete
                            tokenToDelete = null
                            if (target != null) scope.launch { store.deleteTokenById(target) }
                        },
                    )

                    ConfirmDialog(
                        show = showClearConfirm,
                        title = "解绑当前中转站的凭证？",
                        summary = "仅清除当前中转站在本机保存的 PAT 与 Key，该中转站入口及其他已绑定中转站均保留不受影响。",
                        confirmText = "解绑",
                        onDismiss = { showClearConfirm = false },
                        onConfirm = {
                            store.clearCredentials()
                            showClearConfirm = false
                            Toast.makeText(context, "已清除本机凭证", Toast.LENGTH_SHORT).show()
                        },
                    )

                    LogDetailDialog(
                        entry = selectedLog,
                        site = store.site,
                        onDismiss = { selectedLog = null },
                    )

                    AppUpdateDialog(
                        show = showUpdateDialog && updateRelease != null,
                        release = updateRelease,
                        downloading = updateDownloading,
                        progress = updateProgress,
                        downloadedFile = updateDownloadedFile,
                        error = updateError,
                        sourceIndex = updateSourceIndex,
                        downloadHint = updateDownloadHint,
                        onSelectSource = { if (!updateDownloading) updateSourceIndex = it },
                        onDismiss = { if (!updateDownloading) showUpdateDialog = false },
                        onDownload = {
                            val rel = updateRelease ?: return@AppUpdateDialog
                            if (updateDownloading) return@AppUpdateDialog
                            if (updateDownloadedFile?.exists() == true) {
                                val ok = UpdateChecker.installApk(context, updateDownloadedFile!!)
                                if (!ok) openBrowser(context, rel.pageUrl)
                            } else {
                                updateDownloading = true
                                updateError = null
                                updateProgress = 0f
                                updateDownloadHint = ""
                                scope.launch {
                                    runCatching {
                                        UpdateChecker.downloadApk(
                                            context = context,
                                            release = rel,
                                            sourceIndex = updateSourceIndex,
                                            onStatus = { updateDownloadHint = it },
                                        ) { p -> updateProgress = p }
                                    }.onSuccess { file ->
                                        updateDownloadedFile = file
                                        val ok = UpdateChecker.installApk(context, file)
                                        if (!ok) {
                                            openBrowser(context, rel.pageUrl)
                                            Toast.makeText(context, "未找到可用安装器，已打开发布页", Toast.LENGTH_LONG).show()
                                        }
                                    }.onFailure { e ->
                                        updateError = e.message ?: "安装包下载失败"
                                    }
                                    updateDownloading = false
                                }
                            }
                        },
                        onOpenPage = {
                            updateRelease?.let { openBrowser(context, it.pageUrl) }
                        },
                    )

                    FullInfoDialog(
                        detail = fullInfoDetail,
                        onDismiss = { fullInfoDetail = null },
                    )

                    StarRecommendDialog(
                        show = showStarDialog,
                        onGoStar = {
                            store.markStarClicked()
                            showStarDialog = false
                            openBrowser(context, UpdateChecker.REPO_URL)
                        },
                        onLater = {
                            store.dismissStarPrompt()
                            showStarDialog = false
                        },
                        onNeverShow = {
                            store.neverShowStarPrompt()
                            showStarDialog = false
                        },
                        onDismiss = {
                            store.dismissStarPrompt()
                            showStarDialog = false
                        },
                    )

                    OverlayDialog(
                        renderInRootScaffold = false,
                        show = crashLog != null,
                        title = "检测到上次运行异常退出",
                        summary = "日志已保存在本机，复制给开发者可快速定位修复。",
                        onDismissRequest = {
                            clearLastCrashLog(context)
                            crashLog = null
                        },
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = (crashLog ?: "").take(900),
                                fontSize = 11.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                                    onClick = {
                                        clipboard.setText(AnnotatedString(crashLog ?: ""))
                                        store.notifyAction("已复制崩溃日志")
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("复制日志") }
                                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                                    onClick = {
                                        clearLastCrashLog(context)
                                        crashLog = null
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                ) { Text("知道了") }
                            }
                        }
                    }
                }
            }
        }
    }

}

@Composable
private fun isInDarkTheme(): Boolean = when (LocalColorMode.current) {
    1, 4 -> false
    2, 5, 6 -> true
    else -> isSystemInDarkTheme()
}

private fun readLastCrashLog(context: android.content.Context): String? {
    return runCatching {
        val f = File(context.filesDir, "crash_last.log")
        if (f.exists()) f.readText().take(4000).ifBlank { null } else null
    }.getOrNull()
}

private fun clearLastCrashLog(context: android.content.Context) {
    runCatching { File(context.filesDir, "crash_last.log").delete() }
}

private fun openBrowser(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

private fun maskSecret(raw: String): String {
    val s = raw.trim()
    if (s.length <= 10) return if (s.isEmpty()) "未填写" else "****"
    return "${s.take(6)}****${s.takeLast(4)}"
}

@Composable
private fun AmbientBlobs(modifier: Modifier = Modifier) {
    val isDark = isInDarkTheme()
    val glassEnabled = LocalGlassEnabled.current
    if (!glassEnabled) return
    val primary = MiuixTheme.colorScheme.primary
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.20f), Color.Transparent),
                center = Offset(w * 0.12f, h * 0.06f),
                radius = w * 0.85f,
            ),
            center = Offset(w * 0.12f, h * 0.06f),
            radius = w * 0.85f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF7EC8FF).copy(alpha = if (isDark) 0.16f else 0.20f), Color.Transparent),
                center = Offset(w * 0.92f, h * 0.28f),
                radius = w * 0.8f,
            ),
            center = Offset(w * 0.92f, h * 0.28f),
            radius = w * 0.8f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFB8C6).copy(alpha = if (isDark) 0.12f else 0.18f), Color.Transparent),
                center = Offset(w * 0.2f, h * 0.92f),
                radius = w * 0.9f,
            ),
            center = Offset(w * 0.2f, h * 0.92f),
            radius = w * 0.9f,
        )
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    insideMargin: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val glassEnabled = LocalGlassEnabled.current
    val isDark = isInDarkTheme()
    val cardBg = if (glassEnabled) {
        MiuixTheme.colorScheme.surface.copy(alpha = if (isDark) 0.76f else 0.80f)
    } else {
        MiuixTheme.colorScheme.surface
    }
    val sheenBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(Color.White.copy(alpha = if (glassEnabled) 0.07f else 0f), Color.Transparent)
        } else {
            listOf(
                Color.White.copy(alpha = if (glassEnabled) 0.42f else 0f),
                Color.White.copy(alpha = if (glassEnabled) 0.06f else 0f),
            )
        },
        start = Offset(0f, 0f),
        end = Offset(500f, 500f),
    )
    val borderBrush = if (glassEnabled) {
        Brush.verticalGradient(
            colors = if (isDark) {
                listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.04f))
            } else {
                listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.28f))
            },
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.16f),
                MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.10f),
            ),
        )
    }

    val glassMod = modifier
        .clip(shape)
        .background(cardBg)
        .background(sheenBrush)
        .border(1.dp, borderBrush, shape)

    Column(
        modifier = glassMod
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(insideMargin),
        content = content,
    )
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
) {
    val bg = if (primary) MiuixTheme.colorScheme.primary.copy(alpha = 0.13f)
    else MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)
    Box(
        modifier = modifier
            .heightIn(min = 30.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = if (primary) FontWeight.Medium else FontWeight.Normal,
            color = if (primary) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StatusBadge(label: String, active: Boolean) {
    Box(
        modifier = Modifier
            .heightIn(min = 24.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (active) MiuixTheme.colorScheme.primary.copy(alpha = 0.15f)
                else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.14f),
            )
            .padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 11.sp,
            color = if (active) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun CardTitle(
    title: String,
    trailing: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (actionText != null && onAction != null) {
            Spacer(Modifier.width(8.dp))
            PillButton(text = actionText, onClick = onAction)
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    sub: String = "",
    modifier: Modifier = Modifier,
) {
    val showFullInfo = LocalShowFullInfo.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { showFullInfo(FullInfoDetail(label, value, sub)) }
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .heightIn(min = 70.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (sub.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = sub,
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, maxValueLines: Int = 1) {
    val showFullInfo = LocalShowFullInfo.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { showFullInfo(FullInfoDetail(label, value)) }
            .heightIn(min = 32.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = maxValueLines,
            overflow = if (maxValueLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip,
            modifier = Modifier.weight(1f),
            textAlign = if (maxValueLines == 1) TextAlign.End else TextAlign.Start,
        )
    }
}

@Composable
private fun PatEmptyCard(message: String, onOpenCredentials: () -> Unit) {
    GlassCard {
        Text(message, fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        Spacer(Modifier.height(12.dp))
        Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
            onClick = onOpenCredentials,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            Text("配置密钥 / 访问令牌")
        }
    }
}

@Composable
fun AvatarBadge(
    url: String,
    fallbackChar: String,
    size: Dp,
    roundedSquare: Boolean = false,
    localRes: Int? = null,
    localPath: String? = null,
) {
    val shape = if (roundedSquare) RoundedCornerShape(12.dp) else CircleShape
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center,
    ) {
        val localBmp = remember(localPath) {
            if (localPath.isNullOrBlank()) null
            else runCatching { BitmapFactory.decodeFile(localPath)?.asImageBitmap() }.getOrNull()
        }
        if (localBmp != null) {
            Image(
                bitmap = localBmp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else if (localRes != null) {
            Image(
                painter = painterResource(id = localRes),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                fallbackChar.take(1),
                fontSize = (size.value * 0.4f).sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.primary,
            )
            RemoteImage(url = url, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

private fun siteLogoUrl(store: DashboardStore): String =
    store.site.logoUrl.ifBlank { store.baseUrl.trim().trimEnd('/') + "/site-icon.png" }

private fun currentQuote(): String {
    val day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)
    return DAILY_QUOTES[day % DAILY_QUOTES.size]
}

@Composable
private fun HomePage(
    store: DashboardStore,
    contentPadding: PaddingValues,
    onOpenCredentials: () -> Unit,
    onOpenSiteSwitch: () -> Unit,
    onOpenOverview: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenPlayground: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onLogClick: (LogEntry) -> Unit,
) {
    val quoteScope = rememberCoroutineScope()
    LaunchedEffect(Unit) { store.refreshDailyQuote() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (store.multiSiteEnabled) {
            item {
                GlassCard(insideMargin = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val isBuiltinSite = store.activeSite.isBuiltin || store.baseUrl.contains("tniay.top")
                        AvatarBadge(
                            url = if (isBuiltinSite) "" else siteLogoUrl(store),
                            fallbackChar = store.activeSiteTitle.take(1),
                            size = 34.dp,
                            roundedSquare = true,
                            localRes = if (isBuiltinSite) R.drawable.builtin_site_avatar else null,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                store.activeSiteTitle,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "当前中转站 · 已绑定 ${store.boundSitesCount}/${store.sites.size} 个",
                                fontSize = 11.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                            )
                        }
                        SiteSwitchIconButton(onClick = onOpenSiteSwitch, size = 34.dp)
                    }
                }
            }
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "欢迎回来，${store.user?.displayName?.takeIf { it.isNotBlank() } ?: "奶酪伙伴"}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = "每日一言 · ${store.dailyQuote.ifBlank { currentQuote() }}",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (store.dailyQuoteFrom.isNotBlank()) {
                                Text(
                                    "—— ${store.dailyQuoteFrom}",
                                    fontSize = 10.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (store.isDailyQuoteLoading) "获取中…" else "换一句",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = !store.isDailyQuoteLoading) {
                                        quoteScope.launch { store.refreshDailyQuote(force = true) }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    val userAvatar = store.user?.avatarUrl(store.baseUrl) ?: siteLogoUrl(store)
                    AvatarBadge(url = userAvatar, fallbackChar = store.user?.displayName ?: "鼠", size = 46.dp, localPath = store.customAvatarPath.takeIf { it.isNotBlank() })
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "账户余额（${store.site.customSymbol} 鱼干）",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                    Text(
                        if (store.lastSyncLabel != "尚未同步") "自动同步 ${store.lastSyncLabel}" else (store.user?.group?.let { "分组 $it" } ?: ""),
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(4.dp))
                val showFullInfo = LocalShowFullInfo.current
                Text(
                    text = store.mainBalanceLabel,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            showFullInfo(
                                FullInfoDetail(
                                    title = "账户余额（${store.site.customSymbol} 鱼干）",
                                    value = store.mainBalanceLabel,
                                    extra = (store.user?.let { "分组 ${it.group} · 原始额度 ${it.quota}" } ?: "") +
                                        (if (store.lastSyncLabel != "尚未同步") "\n同步时间：${store.lastSyncLabel}" else ""),
                                )
                            )
                        },
                )
                if (store.isLoading) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    MetricCell(
                        label = "今日消耗",
                        value = store.stat?.let { store.site.formatQuota(it.quota) } ?: "--",
                        sub = store.stat?.let { "RPM ${it.rpm} · TPM ${it.tpm}" } ?: "需访问令牌",
                        modifier = Modifier.weight(1f),
                    )
                    MetricCell(
                        label = "累计已用",
                        value = store.user?.let { store.site.formatQuota(it.usedQuota) }
                            ?: store.tokenUsage?.let { store.site.formatQuota(it.totalUsed) }
                            ?: "--",
                        sub = "历史累计消耗",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    MetricCell(
                        label = "累计请求",
                        value = store.user?.let { DashboardStore.formatCount(it.requestCount) } ?: "--",
                        sub = if (store.user != null) "次调用" else "需访问令牌",
                        modifier = Modifier.weight(1f),
                    )
                    MetricCell(
                        label = "密钥可用模型",
                        value = if (store.models.isNotEmpty()) "${store.models.size} 个" else "--",
                        sub = store.tokenUsage?.let {
                            if (it.unlimitedQuota) "当前密钥无限额度" else "密钥余 ${store.site.formatQuota(it.totalAvailable)}"
                        } ?: "需 sk- 密钥",
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PillButton(
                        text = "模型广场 ›",
                        onClick = onOpenModels,
                        modifier = Modifier.weight(1f),
                        primary = false,
                    )
                    PillButton(
                        text = "演练场对话 ›",
                        onClick = onOpenPlayground,
                        modifier = Modifier.weight(1f),
                        primary = true,
                    )
                }

                if (!store.hasAnyCredential) {
                    Spacer(Modifier.height(8.dp))
                    Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                        onClick = onOpenCredentials,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) { Text("填入密钥，开启数据大屏") }
                } else if (!store.hasPat) {
                    Spacer(Modifier.height(10.dp))
                    PillButton(
                        text = "补充访问令牌（PAT）解锁完整统计 ›",
                        onClick = onOpenCredentials,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            GlassCard(onClick = onOpenSiteInfo) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarBadge(url = siteLogoUrl(store), fallbackChar = "站", size = 34.dp, roundedSquare = true)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "站点公告 · ${store.site.systemName}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(label = if (store.site.announcements.size > 2) "最近2条 ›" else "详情 ›", active = true)
                }
                val recentTwo = store.site.announcements.take(2)
                if (recentTwo.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "小老鼠公益站欢迎你的使用，点击查看完整公告与加速线路。",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    recentTwo.forEachIndexed { index, content ->
                        if (index > 0) {
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider()
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "最近${if (index == 0) "①" else "②"}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MiuixTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = content,
                                    fontSize = 12.sp,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val dateLabel = store.site.announcementDates.getOrNull(index).orEmpty()
                                if (dateLabel.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = dateLabel,
                                        fontSize = 10.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                CardTitle(
                    title = "用了什么 · 近 7 天模型排行",
                    trailing = if (store.modelStats.isNotEmpty()) "${store.modelStats.size} 个模型" else null,
                )
                Spacer(Modifier.height(8.dp))
                if (store.modelStats.isNotEmpty()) {
                    val maxQuota = store.modelStats.maxOf { it.quota }.coerceAtLeast(1L)
                    store.modelStats.take(5).forEachIndexed { index, m ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${index + 1}. ${m.modelName}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.width(8.dp))
                                val rankQuotaText = store.site.formatQuota(m.quota)
                                val showRankQuotaFull = LocalShowFullInfo.current
                                Text(
                                    rankQuotaText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MiuixTheme.colorScheme.primary,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            showRankQuotaFull(
                                                FullInfoDetail("模型消耗 · ${m.modelName}", rankQuotaText)
                                            )
                                        },
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${m.count} 次 · ${DashboardStore.formatTokens(m.tokens)} Tokens",
                                    fontSize = 11.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                )
                                Spacer(Modifier.width(10.dp))
                                LinearProgressIndicator(
                                    progress = (m.quota.toFloat() / maxQuota.toFloat()).coerceIn(0.02f, 1f),
                                    modifier = Modifier.width(90.dp).height(5.dp),
                                )
                            }
                        }
                    }
                } else {
                    InfoRow("当前查询密钥", store.tokenUsage?.name ?: "未配置 sk- 密钥")
                    InfoRow(
                        "密钥剩余额度",
                        when {
                            store.tokenUsage == null -> "--"
                            store.tokenUsage!!.unlimitedQuota -> "无限额度"
                            else -> store.site.formatQuota(store.tokenUsage!!.totalAvailable)
                        },
                    )
                    InfoRow("模型限制", if (store.tokenUsage?.modelLimitsEnabled == true) "${store.tokenUsage!!.modelLimits.size} 个限定模型" else "不限定模型")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        when {
                            !store.hasPat -> "填写访问令牌后，这里展示每个模型的真实消耗排行。"
                            store.isLoading -> "正在拉取模型统计…"
                            else -> "近 7 天暂无模型消耗记录。"
                        },
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        if (store.daily.any { it.quota > 0 }) {
            item {
                GlassCard {
                    CardTitle(title = "近 7 天消耗趋势", trailing = store.site.customSymbol)
                    Spacer(Modifier.height(12.dp))
                    val maxQ = store.daily.maxOf { it.quota }.coerceAtLeast(1L)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        store.daily.forEach { d ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(80.dp),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    val barH = ((d.quota.toFloat() / maxQ) * 74f).roundToInt().dp
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.62f)
                                            .height(barH.coerceAtLeast(3.dp))
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.85f)),
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    d.label,
                                    fontSize = 10.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            CardTitle(title = "最近使用记录", actionText = "全部 ›", onAction = onOpenLogs)
        }

        if (!store.hasPat) {
            item {
                PatEmptyCard(
                    message = "每次调用的模型、消耗鱼干、Token 数和耗时明细，需要通过「系统访问令牌（PAT）」读取（sk- 密钥本身无日志权限）。",
                    onOpenCredentials = onOpenCredentials,
                )
            }
        } else if (store.recentLogs.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        if (store.isLoading) "正在同步最近使用记录…" else "近 7 天暂无消费记录",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        } else {
            items(store.recentLogs.take(6), key = { it.id }) { log ->
                LogCard(entry = log, store = store, onClick = { onLogClick(log) })
            }
        }
    }
}

@Composable
private fun LogsPage(
    store: DashboardStore,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onGoPage: (Int) -> Unit,
    onFilterChange: (Int) -> Unit,
    onOpenCredentials: () -> Unit,
    onLogClick: (LogEntry) -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassCard(insideMargin = PaddingValues(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DashboardStore.LOG_TYPE_ITEMS.forEachIndexed { idx, label ->
                        val typeVal = DashboardStore.LOG_TYPE_VALUES[idx]
                        val selected = store.logTypeFilter == typeVal
                        PillButton(
                            text = label,
                            onClick = { onFilterChange(typeVal) },
                            primary = selected,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item {
            GlassCard {
                InfoRow("统计区间", "最近 7 天 · 每页 ${DashboardStore.LOG_PAGE_SIZE} 条")
                InfoRow("总记录数", if (store.hasPat) "${store.logsTotal} 条" else "--")
                InfoRow("当前页码", "第 ${store.logsPage} / ${store.logsTotalPages} 页")
                Text(
                    "提示：点击任意一条记录可查看 Token、耗时、鱼干与请求详情。",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        if (!store.hasPat) {
            item {
                PatEmptyCard(
                    message = "New API 的调用日志需要账户「访问令牌（PAT）」鉴权，sk- 密钥无法读取历史日志。",
                    onOpenCredentials = onOpenCredentials,
                )
            }
        } else {
            if (store.isLogsLoading) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            if (store.logs.isEmpty() && !store.isLogsLoading) {
                item {
                    GlassCard {
                        Text("当前筛选条件下暂无记录", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            } else {
                items(store.logs, key = { "${store.logsPage}_${it.id}" }) { log ->
                    LogCard(entry = log, store = store, onClick = { onLogClick(log) })
                }

                item {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PillButton(
                                text = "上一页",
                                onClick = { onGoPage(store.logsPage - 1) },
                                primary = false,
                                enabled = store.logsPage > 1 && !store.isLogsLoading,
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier.weight(1.2f).heightIn(min = 38.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "第 ${store.logsPage} / ${store.logsTotalPages} 页",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                )
                            }
                            PillButton(
                                text = "下一页",
                                onClick = { onGoPage(store.logsPage + 1) },
                                enabled = store.logsPage < store.logsTotalPages && !store.isLogsLoading,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (store.logsTotalPages > 1) {
                            Spacer(Modifier.height(10.dp))
                            val startPage = (store.logsPage - 2).coerceAtLeast(1)
                            val endPage = (startPage + 4).coerceAtMost(store.logsTotalPages)
                            val realStart = (endPage - 4).coerceAtLeast(1)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (p in realStart..endPage) {
                                    val isCur = p == store.logsPage
                                    PillButton(
                                        text = p.toString(),
                                        onClick = { if (!isCur) onGoPage(p) },
                                        primary = isCur,
                                        enabled = !isCur && !store.isLogsLoading,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogCard(entry: LogEntry, store: DashboardStore, onClick: () -> Unit) {
    GlassCard(onClick = onClick, insideMargin = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                entry.modelName,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                store.site.formatQuota(entry.quota),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Key：${entry.tokenName} · ${DashboardStore.formatTime(entry.createdAt)}",
            fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.38f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val total = entry.promptTokens.toLong() + entry.completionTokens.toLong()
            Text(
                "Token ${DashboardStore.formatTokens(total)}（↑${DashboardStore.formatTokens(entry.promptTokens.toLong())} ↓${DashboardStore.formatTokens(entry.completionTokens.toLong())}）",
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f),
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "${entry.useTime}s · ${if (entry.isStream) "流式" else if (entry.type == 2) "非流式" else entry.typeLabel}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun TokensPage(
    store: DashboardStore,
    contentPadding: PaddingValues,
    onCreateClick: () -> Unit,
    onDeleteClick: (ApiToken) -> Unit,
    onCopyKey: (ApiToken) -> Unit,
    onSetPrimary: (ApiToken) -> Unit,
    onToggle: (ApiToken) -> Unit,
    onOpenCredentials: () -> Unit,
    onOpenPlayground: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassCard {
                CardTitle(title = "API 密钥（令牌）", trailing = if (store.hasPat) "共 ${store.apiTokens.size} 个" else null)
                Spacer(Modifier.height(10.dp))
                if (store.hasPat) {
                    Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                        onClick = onCreateClick,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !store.isTokenMutating,
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) { Text(if (store.isTokenMutating) "处理中…" else "+ 新建令牌 Key") }
                    Spacer(Modifier.height(8.dp))
                    Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                        onClick = onOpenPlayground,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(),
                    ) { Text("进入演练场 · 测试 Key 对话") }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "令牌列表每 30 秒自动同步；复制 Key 会自动读取完整 sk- 并同步为主密钥。",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else {
                    Text(
                        "Key 管理直接读写你站点的令牌列表（新建、启停、复制、删除），需要先用「访问令牌 PAT」授权。",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                        onClick = onOpenCredentials,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) { Text("去填写访问令牌 PAT") }
                }
            }
        }

        if (store.hasPat) {
            item {
                Text(
                    "我的令牌列表",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
            }

            if (store.apiTokens.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            if (store.isLoading) "正在同步令牌…" else "暂无令牌，点击上方「新建令牌 Key」创建一个。",
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            items(store.apiTokens, key = { it.id }) { token ->
                val skNormalized = store.skKey.removePrefix("sk-")
                val maskedNorm = token.maskedKey.removePrefix("sk-")
                val isPrimary = store.hasSk && maskedNorm.length >= 4 &&
                    skNormalized.endsWith(maskedNorm.takeLast(4))

                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            token.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusBadge(
                            label = if (isPrimary && token.status == 1) "当前主密钥" else token.statusLabel,
                            active = token.status == 1,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "sk-${token.maskedKey.removePrefix("sk-")}",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.38f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        MiniStat("剩余额度", if (token.unlimitedQuota) "无限" else store.site.formatQuota(token.remainQuota), Modifier.weight(1.2f))
                        MiniStat("已用", store.site.formatQuota(token.usedQuota), Modifier.weight(1f))
                        MiniStat("到期时间", DashboardStore.formatExpiry(token.expiredTime), Modifier.weight(1f))
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        "可用模型：${token.modelsText}",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 2,
                        modifier = Modifier.padding(vertical = 3.dp),
                    )

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PillButton(text = "复制 Key", onClick = { onCopyKey(token) }, modifier = Modifier.weight(1f))
                        PillButton(text = "设为主密钥", onClick = { onSetPrimary(token) }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PillButton(
                            text = if (token.status == 1) "禁用令牌" else "启用令牌",
                            onClick = { onToggle(token) },
                            primary = false,
                            enabled = !store.isTokenMutating,
                            modifier = Modifier.weight(1f),
                        )
                        PillButton(
                            text = "删除",
                            onClick = { onDeleteClick(token) },
                            primary = false,
                            enabled = !store.isTokenMutating,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    val showFullInfo = LocalShowFullInfo.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { showFullInfo(FullInfoDetail(label, value)) }
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            label,
            fontSize = 11.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MinePage(
    store: DashboardStore,
    contentPadding: PaddingValues,
    onEditCredentials: () -> Unit,
    onOpenKeyPicker: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenPatGuide: () -> Unit,
    onOpenClear: () -> Unit,
    onOpenSite: () -> Unit,
    onOpenSiteSwitch: () -> Unit,
    onOpenSiteManager: () -> Unit,
    onAddSite: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarBadge(
                        url = store.user?.avatarUrl(store.baseUrl) ?: siteLogoUrl(store),
                        fallbackChar = store.user?.displayName ?: "鼠",
                        size = 52.dp,
                        localPath = store.customAvatarPath.takeIf { it.isNotBlank() },
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            store.user?.displayName ?: if (store.hasPat) "已配置账户令牌" else "未登录账户",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            store.user?.let { "@${it.username} · 分组 ${it.group}" } ?: "配置凭证后自动同步头像与资料",
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    MetricCell("账户余额", store.mainBalanceLabel, "可用", Modifier.weight(1.2f))
                    MetricCell(
                        "已消耗",
                        store.user?.let { store.site.formatQuota(it.usedQuota) } ?: "--",
                        "累计",
                        Modifier.weight(1f),
                    )
                    MetricCell(
                        "总请求",
                        store.user?.let { DashboardStore.formatTokens(it.requestCount) } ?: "--",
                        "次数",
                        Modifier.weight(1f),
                    )
                }
            }
        }

        if (store.multiSiteEnabled) {
            item {
                GlassCard {
                    CardTitle(title = "中转站工作区", actionText = "管理 ›", onAction = onOpenSiteManager)
                    Spacer(Modifier.height(8.dp))
                    InfoRow("当前中转站", store.activeSiteTitle)
                    InfoRow("中转站数量", "共 ${store.sites.size} 个 · 已绑定 ${store.boundSitesCount} 个")
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("切换中转站", fontSize = 13.sp, modifier = Modifier.weight(1f), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        SiteSwitchIconButton(onClick = onOpenSiteSwitch, size = 34.dp)
                    }
                    Spacer(Modifier.height(4.dp))
                    PillButton(
                        text = "+ 添加中转站（公益 / 付费均可）",
                        onClick = onAddSite,
                        primary = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            GlassCard(onClick = onOpenKeyPicker) {
                CardTitle(title = "当前使用的 Key（${store.activeSiteTitle}）", actionText = "换一把 ›", onAction = onOpenKeyPicker)
                Spacer(Modifier.height(8.dp))
                InfoRow(
                    "Key 名称",
                    when {
                        store.selectedKeyName.isNotBlank() -> store.selectedKeyName
                        store.tokenUsage != null -> store.tokenUsage!!.name
                        store.hasSk -> maskSecret(store.skKey)
                        else -> "未选择（点这里挑一把）"
                    },
                )
                InfoRow(
                    "密钥额度",
                    when {
                        store.tokenUsage?.unlimitedQuota == true -> "无限额度"
                        store.tokenUsage != null -> store.site.formatQuota(store.tokenUsage!!.totalAvailable)
                        else -> "--"
                    },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "从站内令牌中任选一把，密钥额度与 Key 可用模型同步切换。",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        item {
            GlassCard(onClick = onEditCredentials) {
                CardTitle(title = "账户绑定（PAT）", actionText = "修改 ›", onAction = onEditCredentials)
                Spacer(Modifier.height(8.dp))
                InfoRow("访问令牌 PAT", if (store.hasPat) maskSecret(store.pat) else "未绑定")
                InfoRow("接口地址", store.baseUrl.removeSuffix("/"))
                if (store.hasPat) {
                    TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "解绑当前站凭证", onClick = onOpenClear, modifier = Modifier.align(Alignment.End))
                }
            }
        }

        item {
            GlassCard(insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                OverlayDropdownPreference(
                    items = DashboardStore.THEME_MODES,
                    selectedIndex = store.colorMode,
                    title = "外观主题",
                    insideMargin = PaddingValues(vertical = 10.dp),
                    onSelectedIndexChange = { store.updateColorMode(it) },
                )
                SwitchPreference(
                    title = "玻璃质感与光晕背景",
                    summary = "开启后底部导航真实毛玻璃模糊、玻璃边缘高光与背景光晕",
                    checked = store.liquidGlassEnabled,
                    onCheckedChange = { store.updateLiquidGlass(it) },
                    insideMargin = PaddingValues(vertical = 10.dp),
                )
                SwitchPreference(
                    title = "多中转站模式",
                    summary = "默认关闭。开启后可添加多个中转站（公益或付费均可）、随时切换并查看跨站总览；小老鼠数据始终保留",
                    checked = store.multiSiteEnabled,
                    onCheckedChange = { store.updateMultiSiteEnabled(it) },
                    insideMargin = PaddingValues(vertical = 10.dp),
                )
            }
        }

        item {
            GlassCard(insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                BasicComponent(
                    title = "访问令牌（PAT）获取教程",
                    summary = "3 步解锁日志、趋势与 Key 管理",
                    insideMargin = PaddingValues(vertical = 12.dp),
                    onClick = onOpenPatGuide,
                )
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                BasicComponent(
                    title = "外部浏览器打开${store.activeSiteTitle}",
                    summary = store.baseUrl.removeSuffix("/"),
                    insideMargin = PaddingValues(vertical = 12.dp),
                    onClick = onOpenSite,
                )
            }
        }

        item {
            GlassCard(onClick = onOpenAbout) {
                CardTitle(title = "关于", actionText = "进入 ›", onAction = onOpenAbout)
                Spacer(Modifier.height(6.dp))
                Text(
                    "作者：浅月 · tniay（QQ 3581738884）\n小老鼠交流群①群：1092522145\n小老鼠交流群②群：232235480",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        item {
            GlassCard {
                InfoRow("自动静默同步", store.statusText)
                InfoRow("频率", "轻量数据 10 秒 / 统计令牌 30 秒")
            }
        }
    }
}

@Composable
private fun AboutPage(
    store: DashboardStore,
    contentPadding: PaddingValues,
    onCopy: (String, String) -> Unit,
    updateChecking: Boolean,
    updateStatusText: String,
    onCheckUpdate: () -> Unit,
    onManualStarClick: () -> Unit = {},
) {
    val context = LocalContext.current
    var repoStats by remember { mutableStateOf<RepoStats?>(null) }
    LaunchedEffect(Unit) {
        repoStats = UpdateChecker.fetchRepoStats()
    }
    val scope = rememberCoroutineScope()
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = store.saveCustomAvatar(uri)
                store.notifyAction(if (ok) "已设为通用头像，全局生效" else "头像导入失败，请换一张图片重试")
            }
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(id = R.mipmap.app_icon),
                        contentDescription = "应用图标",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("小老鼠的奶酪工坊", fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "v${BuildConfig.VERSION_NAME} · 小老鼠中转站个人面板",
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        item {
            GlassCard {
                CardTitle(title = "作者")
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarBadge(
                        url = "https://q1.qlogo.cn/g?b=qq&nk=3581738884&s=100",
                        fallbackChar = "浅",
                        size = 54.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("浅月  tniay", fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "QQ：3581738884",
                            fontSize = 14.sp,
                            color = MiuixTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(
                        text = "复制作者 QQ",
                        onClick = { onCopy("3581738884", "作者 QQ") },
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        text = "复制作者信息",
                        onClick = { onCopy("作者：QQ3581738884 浅月 tniay", "作者信息") },
                        primary = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            GlassCard {
                CardTitle(title = "小老鼠交流群")
                Spacer(Modifier.height(12.dp))
                GroupInfoBlock(store = store, groupTitle = "小老鼠交流群①群", groupNumber = "1092522145", onCopy = onCopy)
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                GroupInfoBlock(store = store, groupTitle = "小老鼠交流群②群", groupNumber = "232235480", onCopy = onCopy)
            }
        }

        item {
            GlassCard {
                CardTitle(title = "头像同步")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        AvatarBadge(
                            url = store.user?.avatarUrl(store.baseUrl) ?: siteLogoUrl(store),
                            fallbackChar = store.user?.displayName ?: "我",
                            size = 56.dp,
                            localPath = store.customAvatarPath.takeIf { it.isNotBlank() },
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(if (store.customAvatarPath.isNotBlank()) "我的头像（本地通用）" else "我的头像（站内同步）", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        AvatarBadge(url = siteLogoUrl(store), fallbackChar = "站", size = 56.dp)
                        Spacer(Modifier.height(6.dp))
                        Text("站点头像（自动同步）", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(
                        text = "上传本地通用头像",
                        onClick = { avatarPicker.launch("image/*") },
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        text = "恢复站内头像",
                        onClick = {
                            store.clearCustomAvatar()
                            store.notifyAction("已恢复为站内同步头像")
                        },
                        primary = false,
                        enabled = store.customAvatarPath.isNotBlank(),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "通用头像在本机所有页面（首页、我的、关于、绑定确认页）统一显示，仅保存在本机，不会修改中转站账号资料。",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        item {
            GlassCard {
                CardTitle(title = "开源仓库与更新")
                Spacer(Modifier.height(10.dp))
                InfoRow("仓库名称", "tniany/CheeseWorkshop")
                InfoRow("仓库地址", UpdateChecker.REPO_URL, maxValueLines = 2)
                InfoRow("GitHub Star", repoStats?.let { "${it.stars} ★" } ?: "获取中…")
                InfoRow(
                    "累计下载次数",
                    repoStats?.let { "%,d 次".format(it.totalDownloads) } ?: "获取中…",
                )
                if (repoStats != null && repoStats!!.latestTag.isNotBlank()) {
                    InfoRow(
                        "最新版（${repoStats!!.latestTag}）下载",
                        "%,d 次".format(repoStats!!.latestDownloads),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    updateStatusText,
                    fontSize = 12.sp,
                    color = if (updateStatusText.startsWith("发现新版本")) MiuixTheme.colorScheme.primary
                    else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        text = "去 GitHub 点 Star",
                        onClick = {
                            onManualStarClick()
                            openBrowser(context, UpdateChecker.REPO_URL)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        text = if (updateChecking) "检查中…" else "检查更新",
                        onClick = onCheckUpdate,
                        enabled = !updateChecking,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        text = "打开仓库",
                        onClick = { openBrowser(context, UpdateChecker.REPO_URL) },
                        primary = false,
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        text = "查看历史版本",
                        onClick = { openBrowser(context, "${UpdateChecker.REPO_URL}/releases") },
                        primary = false,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                PillButton(
                    text = "复制仓库地址",
                    onClick = { onCopy(UpdateChecker.REPO_URL, "仓库地址") },
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item {
            GlassCard {
                CardTitle(title = "开源项目引用声明")
                Spacer(Modifier.height(8.dp))
                Text(
                    "本项目引用了以下开源项目的代码或组件，在此向原作者与社区致谢。相关源文件中均保留原始版权声明（SPDX-License-Identifier），并严格遵循对应开源许可证。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(10.dp))

                OpenSourceCreditItem(
                    name = "AndroidLiquidGlass",
                    ownerRepo = "Kyant0/AndroidLiquidGlass",
                    license = "Apache-2.0",
                    usage = "底部液态玻璃透镜折射（Lens）着色器、色散效果、弹性形变与玻璃内阴影的实现来源。",
                    url = "https://github.com/Kyant0/AndroidLiquidGlass",
                    onOpen = { openBrowser(context, it) },
                )
                Spacer(Modifier.height(8.dp))
                OpenSourceCreditItem(
                    name = "Miuix（含 miuix-blur）",
                    ownerRepo = "compose-miuix-ui/miuix",
                    license = "Apache-2.0",
                    usage = "整体 UI 组件库、图标与背景模糊着色器；liquid 液态玻璃底栏代码移植自其官方示例 component/liquid。",
                    url = "https://github.com/compose-miuix-ui/miuix",
                    onOpen = { openBrowser(context, it) },
                )
                Spacer(Modifier.height(8.dp))
                OpenSourceCreditItem(
                    name = "Compose Multiplatform / Jetpack Compose",
                    ownerRepo = "JetBrains/compose-multiplatform",
                    license = "Apache-2.0",
                    usage = "声明式 UI 框架、手势交互、弹簧动画与界面状态管理。",
                    url = "https://github.com/JetBrains/compose-multiplatform",
                    onOpen = { openBrowser(context, it) },
                )
            }
        }

        item {
            GlassCard {
                InfoRow("当前版本", "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow("站点", store.site.systemName)
                InfoRow("接口地址", store.baseUrl.removeSuffix("/"))
                InfoRow("UI 框架", "Miuix 0.9.4 + 液态玻璃组件")
                InfoRow("包名", "com.tniany.cheese")
                Spacer(Modifier.height(8.dp))
                Text(
                    "说明：个人头像与站内规则保持一致（绑定 QQ 邮箱时显示 QQ 头像，否则使用站内默认头像）；站点头像自动读取站点 logo，未配置时使用站点图标。所有密钥仅保存在本机。",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun CredentialDialog(
    show: Boolean,
    store: DashboardStore,
    onDismiss: () -> Unit,
    onSave: suspend (String, String) -> String?,
) {
    val scope = rememberCoroutineScope()
    var url by remember(show) { mutableStateOf(store.baseUrl) }
    var pat by remember(show) { mutableStateOf(store.pat) }
    var verifying by remember(show) { mutableStateOf(false) }
    var errorMsg by remember(show) { mutableStateOf<String?>(null) }

    OverlayDialog(
        renderInRootScaffold = false,
        show = show,
        title = "绑定「${store.activeSiteTitle}」",
        summary = "需联网验证真实账户资料，验证通过才会保存并允许进入",
        onDismissRequest = { if (!verifying) onDismiss() },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextField(
                value = url,
                onValueChange = { url = it; errorMsg = null },
                label = if (store.activeSite.isBuiltin) "站点地址（内置小老鼠站，固定）" else "站点地址",
                singleLine = true,
                enabled = !verifying && !store.activeSite.isBuiltin,
                modifier = Modifier.fillMaxWidth(),
            )
            TextField(
                value = pat,
                onValueChange = { pat = it; errorMsg = null },
                label = "系统访问令牌 PAT（必填）",
                singleLine = true,
                enabled = !verifying,
                modifier = Modifier.fillMaxWidth(),
            )
            if (errorMsg != null) {
                Text(
                    "验证未通过：$errorMsg\n未保存该凭证，请检查 PAT 是否正确、未过期且已勾选用户资料权限。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFEF4444),
                )
            }
            Text(
                if (verifying) "正在向站点验证访问令牌并获取用户资料…"
                else "绑定成功后即可从站内令牌列表中自由挑选任意 Key。无效令牌无法进入主页。",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (verifying) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), onClick = onDismiss, enabled = !verifying, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                    onClick = {
                        if (verifying) return@Button
                        verifying = true
                        errorMsg = null
                        scope.launch {
                            val err = onSave(url, pat)
                            verifying = false
                            if (err != null) errorMsg = err
                        }
                    },
                    enabled = pat.isNotBlank() && !verifying,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) { Text(if (verifying) "验证中…" else "验证并绑定") }
            }
        }
    }
}

@Composable
private fun TokenKeyOptionRow(
    token: ApiToken,
    site: SiteInfo,
    isCurrent: Boolean,
    enabled: Boolean,
    badgeText: String = "当前",
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isCurrent) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                else MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    token.name.ifBlank { "令牌 #${token.id}" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isCurrent) {
                    Spacer(Modifier.width(6.dp))
                    Text(badgeText, fontSize = 10.sp, color = MiuixTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                "额度：${if (token.unlimitedQuota) "无限" else site.formatQuota(token.remainQuota)} · 分组 ${token.group.ifBlank { "default" }}",
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            token.statusLabel,
            fontSize = 11.sp,
            color = if (token.status == 1) Color(0xFF10B981) else Color(0xFFF59E0B),
        )
    }
}

@Composable
private fun SelectKeyDialog(
    show: Boolean,
    store: DashboardStore,
    onDismiss: () -> Unit,
    onCreateNew: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picking by remember(show) { mutableStateOf(false) }

    LaunchedEffect(show) {
        if (show && store.hasPat) store.refreshTokensSilently()
    }

    OverlayDialog(
        renderInRootScaffold = false,
        show = show,
        title = "挑选要用的 Key",
        summary = "爱选哪把选哪把 · 点击后立即切换并同步额度",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!store.hasPat) {
                Text(
                    "需先绑定系统访问令牌（PAT）才能读取你的站内令牌列表。",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                if (store.apiTokens.isEmpty()) {
                    Text(
                        if (store.isTokensLoading) "正在读取站内令牌…" else "暂无站内令牌，可点击下方「新建令牌 Key」创建。",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else {
                    store.apiTokens.forEach { token ->
                        val isCurrent = store.selectedKeyName.isNotBlank() && store.selectedKeyName == token.name && store.hasSk
                        TokenKeyOptionRow(
                            token = token,
                            site = store.site,
                            isCurrent = isCurrent,
                            enabled = token.status == 1 && !picking,
                            onClick = {
                                if (isCurrent) {
                                    onDismiss()
                                    return@TokenKeyOptionRow
                                }
                                picking = true
                                scope.launch {
                                    val fullKey = store.fetchFullTokenKey(token.id)
                                    picking = false
                                    if (fullKey != null) {
                                        store.setPrimarySk(fullKey, token.name)
                                        store.refreshAll(silent = true, includeHeavy = true)
                                        Toast.makeText(context, "已切换到「${token.name}」", Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    } else {
                                        Toast.makeText(context, store.actionMessage ?: "获取完整 Key 失败", Toast.LENGTH_SHORT).show()
                                        store.consumeActionMessage()
                                    }
                                }
                            },
                        )
                    }
                }
                if (store.isTokensLoading && store.apiTokens.isNotEmpty()) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
                }
                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), onClick = onCreateNew, modifier = Modifier.fillMaxWidth()) { Text("新建令牌 Key") }
            }
            TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "关闭", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PatGuideDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onOpenSite: () -> Unit,
    onOpenCredentials: () -> Unit,
) {
    OverlayDialog(
        renderInRootScaffold = false,
        show = show,
        title = "获取系统访问令牌（PAT）",
        summary = "PAT 用于读取你的个人余额、调用日志与令牌管理，不会泄露账户密码。",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("1. 点击下方「打开网页版」登录小老鼠公益站。", fontSize = 13.sp)
            Text("2. 进入「个人设置 / 个人资料」→「安全 / 设置与偏好」→「访问令牌」。", fontSize = 13.sp)
            Text("3. 新建一个访问令牌（勾选用户、日志、令牌相关权限），复制生成的令牌。", fontSize = 13.sp)
            Text("4. 回到本 App 粘贴到「系统访问令牌 PAT」栏保存即可。", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Spacer(Modifier.height(6.dp))
            Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), onClick = onOpenSite, modifier = Modifier.fillMaxWidth()) { Text("打开网页版") }
            Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                onClick = onOpenCredentials,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) { Text("去填写 PAT") }
            TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "关闭", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SiteInfoDialog(show: Boolean, store: DashboardStore, onDismiss: () -> Unit) {
    OverlayDialog(
        renderInRootScaffold = false,
        show = show,
        title = "最近公告 · ${store.site.systemName}",
        summary = "仅展示最近发布的两条公告",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val recentTwo = store.site.announcements.take(2)
            if (recentTwo.isEmpty()) {
                Text("暂无公告或尚未拉取站点状态。", fontSize = 13.sp)
            } else {
                recentTwo.forEachIndexed { i, a ->
                    Column {
                        val dt = store.site.announcementDates.getOrNull(i).orEmpty()
                        if (dt.isNotBlank()) {
                            Text("第 ${i + 1} 条 · $dt", fontSize = 11.sp, color = MiuixTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(3.dp))
                        }
                        Text(a, fontSize = 13.sp)
                    }
                }
            }
            if (store.site.lines.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                Text("加速线路", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                store.site.lines.forEach { line ->
                    Text("${line.first}：${line.second}", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
            TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "知道了", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun CreateTokenDialog(
    show: Boolean,
    store: DashboardStore,
    onDismiss: () -> Unit,
    onCreate: (String, Double, Boolean, Boolean) -> Unit,
) {
    var name by remember(show) { mutableStateOf("奶酪客户端") }
    var amount by remember(show) { mutableStateOf("10") }
    var unlimited by remember(show) { mutableStateOf(false) }
    var allowQuery by remember(show) { mutableStateOf(true) }

    OverlayDialog(
        renderInRootScaffold = false,
        show = show,
        title = "新建令牌 Key",
        summary = "将在 ${store.site.systemName} 创建新 API Key",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(value = name, onValueChange = { name = it }, label = "令牌名称", singleLine = true, modifier = Modifier.fillMaxWidth())
            SwitchPreference(
                title = "无限额度",
                checked = unlimited,
                onCheckedChange = { unlimited = it },
                insideMargin = PaddingValues(vertical = 8.dp),
            )
            if (!unlimited) {
                TextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = "初始额度（${store.site.customSymbol} 鱼干，默认 10）",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            SwitchPreference(
                title = "允许查询账户余额",
                summary = "开启后单独用此 sk- 也能查到账户余额",
                checked = allowQuery,
                onCheckedChange = { allowQuery = it },
                insideMargin = PaddingValues(vertical = 8.dp),
            )
            Text("默认永不过期、不限定模型。创建后在列表点「复制 Key」获取完整 sk- 密钥。", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), onClick = onDismiss, modifier = Modifier.weight(1f), enabled = !store.isTokenMutating) { Text("取消") }
                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                    onClick = { onCreate(name, amount.toDoubleOrNull() ?: 10.0, unlimited, allowQuery) },
                    modifier = Modifier.weight(1f),
                    enabled = !store.isTokenMutating,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) { Text(if (store.isTokenMutating) "创建中…" else "创建") }
            }
        }
    }
}

@Composable
private fun ConfirmDialog(
    show: Boolean,
    title: String,
    summary: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    OverlayDialog(
        renderInRootScaffold = false,
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
            Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), onClick = onConfirm, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColorsPrimary()) { Text(confirmText) }
        }
    }
}

@Composable
private fun LogDetailDialog(entry: LogEntry?, site: SiteInfo, onDismiss: () -> Unit) {
    OverlayDialog(
        renderInRootScaffold = false,
        show = entry != null,
        title = entry?.modelName ?: "调用详情",
        summary = entry?.let { "${it.typeLabel} · ${DashboardStore.formatFullTime(it.createdAt)}" },
        onDismissRequest = onDismiss,
    ) {
        val e = entry
        if (e != null) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            ) {
                InfoRow("消耗鱼干（额度）", site.formatQuota(e.quota))
                InfoRow("输入 Token（Prompt）", DashboardStore.formatCount(e.promptTokens.toLong()))
                InfoRow("输出 Token（Completion）", DashboardStore.formatCount(e.completionTokens.toLong()))
                InfoRow("合计 Token", DashboardStore.formatCount(e.promptTokens.toLong() + e.completionTokens.toLong()))
                InfoRow("耗时", "${e.useTime} 秒")
                InfoRow("调用方式", if (e.isStream) "流式输出（Stream）" else "非流式输出")
                InfoRow("使用密钥名称", e.tokenName)
                if (e.group.isNotBlank()) InfoRow("分组", e.group)
                if (e.content.isNotBlank()) InfoRow("记录说明", e.content, maxValueLines = 6)
                if (e.requestId.isNotBlank()) InfoRow("请求 ID", e.requestId, maxValueLines = 3)
                InfoRow("日志编号", e.id.toString())
                Spacer(Modifier.height(10.dp))
                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("关闭") }
            }
        }
    }
}


@Composable
private fun SetupGateContent(
    store: DashboardStore,
    showConfirm: Boolean,
    onOpenCredentials: () -> Unit,
    onConfirmAccount: () -> Unit,
    onBackToStep1: () -> Unit,
    onOpenSiteSwitch: () -> Unit,
) {
    val isBuiltinSite = store.activeSite.isBuiltin || store.baseUrl.contains("tniay.top")
    val siteLogoRemote = if (isBuiltinSite) "" else siteLogoUrl(store)
    val siteLogoLocal = if (isBuiltinSite) R.drawable.builtin_site_avatar else null
    val u = store.user
    val remoteUserAvatar = u?.avatarUrl(store.baseUrl).orEmpty()
    val isDefaultUserAvatar = remoteUserAvatar.isBlank() || remoteUserAvatar.endsWith("/avatars/default.png")

    if (!showConfirm) {
        Box(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AvatarBadge(url = siteLogoRemote, localRes = siteLogoLocal, fallbackChar = store.activeSiteTitle.take(1), size = 96.dp, roundedSquare = true)
                Spacer(Modifier.height(20.dp))
                Text(
                    text = store.activeSiteTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "请先配置密钥",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "填入访问令牌（PAT）完成账户绑定后，\n即可从站内令牌里自由挑选任意 Key。",
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(30.dp))
                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    onClick = onOpenCredentials,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) { Text("绑定访问令牌（PAT）", fontSize = 15.sp) }
                if (store.multiSiteEnabled) {
                    Spacer(Modifier.height(12.dp))
                    SiteSwitchIconButton(onClick = onOpenSiteSwitch, size = 40.dp)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "无需手动填写 sk- 密钥 · 绑定后 Key 随便选",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        return
    }

    val scope = rememberCoroutineScope()
    var selectedKeyId by remember { mutableStateOf(-1) }
    var confirmingKey by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { store.refreshTokensSilently() }
    LaunchedEffect(store.apiTokens) {
        if (selectedKeyId !in store.apiTokens.map { it.id }) {
            val preferred = store.apiTokens.firstOrNull { it.status == 1 && it.name == store.selectedKeyName }
                ?: store.apiTokens.firstOrNull { it.status == 1 }
                ?: store.apiTokens.firstOrNull()
            selectedKeyId = preferred?.id ?: -1
        }
    }

    Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AvatarBadge(url = siteLogoRemote, localRes = siteLogoLocal, fallbackChar = store.activeSiteTitle.take(1), size = 68.dp, roundedSquare = true)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            store.activeSiteTitle,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Text(
                        text = "+",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AvatarBadge(
                            url = remoteUserAvatar,
                            localRes = if (isDefaultUserAvatar) R.drawable.builtin_default_avatar else null,
                            fallbackChar = u?.displayName?.take(1) ?: "我",
                            size = 68.dp,
                            roundedSquare = false,
                            localPath = store.customAvatarPath.takeIf { it.isNotBlank() },
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("我的头像", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    text = "是此账户吗？",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))

                val accountTitle = store.user?.displayName?.takeIf { it.isNotBlank() }
                    ?: store.user?.username?.takeIf { it.isNotBlank() }
                    ?: "未获取到有效用户信息"
                Text(
                    text = accountTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))

                val accountDesc = when {
                    store.user != null -> {
                        val u = store.user!!
                        "@${u.username} · 分组 ${u.group} · 余额 ${store.site.customSymbol} ${store.site.formatQuota(u.quota)}"
                    }
                    store.tokenUsage != null -> {
                        val t = store.tokenUsage!!
                        val quotaStr = if (t.unlimitedQuota) "无限额度" else "${store.site.customSymbol} ${store.site.formatQuota(t.totalAvailable)}"
                        "密钥可用额度：$quotaStr"
                    }
                    else -> store.baseUrl
                }
                Text(
                    text = accountDesc,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (store.isLoading) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(modifier = Modifier.widthIn(min = 120.dp, max = 160.dp))
                    Spacer(Modifier.height(4.dp))
                    Text("正在同步账户资料与头像…", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }

                Spacer(Modifier.height(16.dp))
                KeyPickInSetup(
                    store = store,
                    selectedId = selectedKeyId,
                    onSelect = { selectedKeyId = it },
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MiuixTheme.colorScheme.surface)
                    .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    minHeight = 44.dp, minWidth = 52.dp,
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    onClick = {
                        if (confirmingKey || store.user == null) return@Button
                        confirmingKey = true
                        scope.launch {
                            val chosen = store.apiTokens.firstOrNull { it.id == selectedKeyId }
                            if (chosen != null) {
                                store.fetchFullTokenKey(chosen.id)?.let { fullKey ->
                                    store.setPrimarySk(fullKey, chosen.name)
                                    store.refreshAll(silent = true, includeHeavy = false)
                                }
                            }
                            confirmingKey = false
                            onConfirmAccount()
                        }
                    },
                    enabled = store.user != null && !store.isLoading && !confirmingKey,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(
                        when {
                            store.user == null -> "无有效用户资料，不可进入"
                            store.isLoading -> "正在同步账户信息…"
                            confirmingKey -> "正在应用所选 Key…"
                            else -> "确认并进入主页"
                        },
                        fontSize = 15.sp,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        minHeight = 36.dp, minWidth = 52.dp,
                        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        onClick = onOpenCredentials,
                        enabled = !confirmingKey,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(),
                    ) { Text("换绑其他账户", fontSize = 12.sp, maxLines = 1) }
                    Button(
                        minHeight = 36.dp, minWidth = 52.dp,
                        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        onClick = onBackToStep1,
                        enabled = !confirmingKey,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(),
                    ) { Text("清空并返回上一步", fontSize = 12.sp, maxLines = 1) }
                }
            }
        }

        if (store.multiSiteEnabled) {
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 12.dp)) {
                SiteSwitchIconButton(onClick = onOpenSiteSwitch, size = 36.dp)
            }
        }
    }
}

@Composable
private fun KeyPickInSetup(
    store: DashboardStore,
    selectedId: Int,
    onSelect: (Int) -> Unit,
) {
    Text(
        text = "先挑一把 Key 使用（之后随时可换）",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MiuixTheme.colorScheme.primary,
    )
    Spacer(Modifier.height(8.dp))

    when {
        store.apiTokens.isNotEmpty() -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                store.apiTokens.forEach { token ->
                    TokenKeyOptionRow(
                        token = token,
                        site = store.site,
                        isCurrent = token.id == selectedId,
                        enabled = token.status == 1,
                        badgeText = "已选",
                        onClick = { onSelect(token.id) },
                    )
                }
            }
            if (store.isTokensLoading) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp))
            }
        }
        store.isTokensLoading -> {
            Text("正在读取站内令牌…", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        }
        else -> {
            Text(
                "暂未读取到可用令牌，可先进主页到「令牌」页新建或挑选。",
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }

    if (store.user == null) {
        Spacer(Modifier.height(10.dp))
        Text(
            text = "未获取到真实用户资料（令牌可能无效、已过期或缺少用户权限），暂不允许进入主页。",
            fontSize = 12.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFEF4444),
        )
    }
}

@Composable
private fun GroupInfoBlock(
    store: DashboardStore,
    groupTitle: String,
    groupNumber: String,
    onCopy: (String, String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarBadge(url = "", localRes = R.mipmap.app_icon, fallbackChar = "芝", size = 54.dp, roundedSquare = true)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(groupTitle, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(
                groupNumber,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PillButton(
            text = "复制群号",
            onClick = { onCopy(groupNumber, "群号") },
            modifier = Modifier.weight(1f),
        )
        PillButton(
            text = "复制加群文案",
            onClick = { onCopy("欢迎加入$groupTitle：$groupNumber，作者：QQ3581738884 浅月 tniay", "群聊文案") },
            primary = false,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun OpenSourceCreditItem(
    name: String,
    ownerRepo: String,
    license: String,
    usage: String,
    url: String,
    onOpen: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f))
            .clickable { onOpen(url) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    license,
                    fontSize = 10.sp,
                    color = MiuixTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            ownerRepo,
            fontSize = 11.sp,
            color = MiuixTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            usage,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "查看开源项目 →",
            fontSize = 11.sp,
            color = MiuixTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun StarRecommendDialog(
    show: Boolean,
    onGoStar: () -> Unit,
    onLater: () -> Unit,
    onNeverShow: () -> Unit,
    onDismiss: () -> Unit,
) {
    var stats by remember { mutableStateOf<RepoStats?>(null) }
    LaunchedEffect(show) {
        if (show) stats = UpdateChecker.fetchRepoStats()
    }

    OverlayDialog(
        renderInRootScaffold = false,
        show = show,
        title = "喜欢奶酪工坊吗？",
        summary = "开源不易，邀你点颗免费 Star 支持作者",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFB21D).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "★",
                        fontSize = 28.sp,
                        color = Color(0xFFFFB21D),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "给项目点亮一颗 Star",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (stats != null) {
                            "当前已有 ${stats!!.stars} 人 Star · 累计下载 %,d 次".format(stats!!.totalDownloads)
                        } else {
                            "让更多人看到小老鼠的奶酪工坊"
                        },
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.primary,
                    )
                }
            }

            Text(
                "如果奶酪工坊帮你省了签到、查余额和挑模型的功夫，欢迎去 GitHub 点一颗免费 Star，这是对小作坊最大的鼓励！",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = MiuixTheme.colorScheme.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    minHeight = 40.dp, minWidth = 52.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = onLater,
                    modifier = Modifier.weight(1f),
                ) { Text("稍后再说", fontSize = 13.sp, maxLines = 1) }

                Button(
                    minHeight = 40.dp, minWidth = 52.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = onGoStar,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1.3f),
                ) { Text("去 GitHub 点 Star", fontSize = 13.sp, maxLines = 1) }
            }

            TextButton(
                text = "不再提醒",
                onClick = onNeverShow,
                minHeight = 28.dp,
                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun AppUpdateDialog(
    show: Boolean,
    release: AppRelease?,
    downloading: Boolean,
    progress: Float,
    downloadedFile: File?,
    error: String?,
    sourceIndex: Int,
    downloadHint: String,
    onSelectSource: (Int) -> Unit,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onOpenPage: () -> Unit,
) {
    val rel = release ?: return
    // 防误触：不设置 onDismissRequest，点击弹窗外部或按系统返回键均不会关闭弹窗，
    // 只能通过弹窗底部「稍后再说」按钮主动关闭。
    OverlayDialog(
        renderInRootScaffold = false,
        show = show,
        title = "发现新版本 v${rel.versionName}",
        summary = "当前版本 v${BuildConfig.VERSION_NAME}" +
            (if (rel.publishedAt.isNotBlank()) " · 发布于 ${rel.publishedAt}" else ""),
        onDismissRequest = null,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "更新内容",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        "内容较长可下滑查看",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp, max = 220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(
                        rel.notes.ifBlank { "暂无更新说明" },
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }

            if (downloading || downloadedFile != null) {
                LinearProgressIndicator(
                    progress = if (downloadedFile != null) 1f else progress.coerceIn(0.02f, 1f),
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                )
                Text(
                    if (downloadedFile != null) "安装包已下载完成，点击「立即安装」完成更新"
                    else "正在下载安装包… ${(progress * 100).roundToInt()}%" + (if (downloadHint.isNotBlank()) "\n$downloadHint" else ""),
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MiuixTheme.colorScheme.primary,
                )
            }

            if (downloadedFile == null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "下载线路（默认自动依次尝试国内加速源）",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        UpdateChecker.DOWNLOAD_SOURCE_LABELS.forEachIndexed { idx, label ->
                            PillButton(
                                text = label,
                                onClick = { onSelectSource(idx) },
                                primary = sourceIndex == idx,
                                enabled = !downloading,
                            )
                        }
                    }
                }
            }

            if (error != null && downloadedFile == null) {
                Text(
                    "下载失败：$error\n可切换其他下载线路后点击「重试下载」，或点「打开发布页」手动下载。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = Color(0xFFEF4444),
                    fontWeight = FontWeight.Medium,
                )
            }

            if (rel.apkUrl == null) {
                Text(
                    "该版本未附带 APK 直链附件，请点击「打开发布页」前往 GitHub 手动下载安装包。",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    minHeight = 40.dp, minWidth = 52.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = onOpenPage,
                    enabled = !downloading,
                    modifier = Modifier.weight(1f),
                ) { Text("打开发布页", fontSize = 13.sp, maxLines = 1) }

                Button(
                    minHeight = 40.dp, minWidth = 52.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = { if (rel.apkUrl != null) onDownload() else onOpenPage() },
                    enabled = !downloading,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1.25f),
                ) {
                    Text(
                        when {
                            downloadedFile != null -> "立即安装"
                            downloading -> "下载中 ${(progress * 100).roundToInt()}%"
                            error != null -> "重试下载"
                            rel.apkUrl != null -> "立即更新"
                            else -> "去下载"
                        },
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "防误触已开启：点击空白处或返回键不会关闭",
                    fontSize = 10.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                )
                TextButton(
                    text = if (downloading) "下载中…" else "稍后再说",
                    onClick = onDismiss,
                    enabled = !downloading,
                    minHeight = 30.dp,
                    insideMargin = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun FullInfoDialog(
    detail: FullInfoDetail?,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    OverlayDialog(
        renderInRootScaffold = false,
        show = detail != null,
        title = detail?.title ?: "详情",
        summary = "完整数值与详情如下，长按文字可自由选择复制",
        onDismissRequest = onDismiss,
    ) {
        val d = detail ?: return@OverlayDialog
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.09f))
                            .padding(14.dp),
                    ) {
                        Text(
                            d.value,
                            fontSize = 20.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                    if (d.extra.isNotBlank()) {
                        Text(
                            d.extra,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    minHeight = 36.dp, minWidth = 52.dp,
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) { Text("关闭", fontSize = 13.sp) }
                Button(
                    minHeight = 36.dp, minWidth = 52.dp,
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    onClick = {
                        val fullText = if (d.extra.isNotBlank()) "${d.value}\n${d.extra}" else d.value
                        clipboard.setText(AnnotatedString(fullText))
                        Toast.makeText(context, "已复制完整内容", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) { Text("复制全部", fontSize = 13.sp) }
            }
        }
    }
}
