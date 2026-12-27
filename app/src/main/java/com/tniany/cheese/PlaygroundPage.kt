package com.tniany.cheese

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Image
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.Send
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlaygroundPage(
    store: DashboardStore,
    controller: PlaygroundController,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    val scope = rememberCoroutineScope()
    var showTokenDialog by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showSystemDialog by remember { mutableStateOf(false) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }

    var modelSearch by remember { mutableStateOf("") }
    var manualModel by remember { mutableStateOf("") }
    var systemInput by remember { mutableStateOf(controller.currentSession.systemPrompt) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        controller.addImageUris(uris)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        controller.addCameraBitmap(bmp)
    }

    LaunchedEffect(controller.toastMessage) {
        controller.toastMessage?.let { msg ->
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
            controller.consumeToast()
        }
    }

    LaunchedEffect(store.activeSiteId) {
        controller.syncSiteContext(
            siteId = store.activeSiteId,
            mainSk = store.skKey,
            keyLabel = store.selectedKeyName,
            baseUrl = store.baseUrl,
            fallbackModels = store.squareModels.map { it.modelName },
        )
    }

    LaunchedEffect(showTokenDialog) {
        if (showTokenDialog && store.hasPat) {
            store.refreshTokensSilently()
        }
    }

    LaunchedEffect(controller.currentSession.id, controller.currentSession.messages.size, controller.isSending) {
        val total = controller.currentSession.messages.size + (if (controller.isSending) 1 else 0)
        if (total > 0) {
            runCatching { listState.animateScrollToItem(total - 1) }
        }
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding(),
    ) {
        // Top token/model selector bar
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectorChip(
                    label = "对话令牌",
                    value = controller.tokenLabel.ifBlank { "点击选择令牌" },
                    onClick = { showTokenDialog = true },
                    modifier = Modifier.weight(1f),
                )
                SelectorChip(
                    label = "对话模型",
                    value = controller.selectedModel.ifBlank { "选择模型" },
                    onClick = {
                        if (controller.selectedSk.isNotBlank() && controller.keyModels.isEmpty()) {
                            controller.loadModelsForCurrentKey(store.baseUrl, store.squareModels.map { it.modelName })
                        }
                        modelSearch = ""
                        showModelDialog = true
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            if (controller.isLoadingModels || controller.isFetchingTokenKey) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PillButton(
                    text = "历史记录 (${controller.sessions.size})",
                    onClick = { showHistoryDialog = true },
                    modifier = Modifier.weight(1.25f),
                    primary = false,
                )
                PillButton(
                    text = "新对话",
                    onClick = {
                        controller.newSession()
                        controller.notify("已开启新对话，历史记录已自动保存")
                    },
                    modifier = Modifier.weight(0.9f),
                    primary = false,
                )
                PillButton(
                    text = "系统提示词",
                    onClick = {
                        systemInput = controller.currentSession.systemPrompt
                        showSystemDialog = true
                    },
                    modifier = Modifier.weight(1.15f),
                    primary = controller.currentSession.systemPrompt.isNotBlank(),
                )
            }
        }

        // Messages list
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (controller.currentSession.messages.isEmpty() && !controller.isSending) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "欢迎使用演练场",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "1. 点击上方「对话令牌」从站内令牌中自由挑选一把（自动读取完整 Key）。\n\n" +
                                "2. 点击「对话模型」选择该 Key 可调用的模型，模型列表按这把 Key 的实际权限拉取。\n\n" +
                                "3. 在下方输入问题，或点图片图标从相册多选、相机图标拍照上传（支持视觉理解模型识图）。\n\n" +
                                "4. 所有对话自动保存在本机「历史记录」中，下次打开随时接着聊。",
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(controller.currentSession.messages, key = { it.id }) { msg ->
                        ChatBubble(
                            msg = msg,
                            timeFormat = timeFormat,
                            onImageClick = { previewImagePath = it },
                            onCopy = {
                                clipboard.setText(AnnotatedString(msg.text))
                                controller.notify("已复制消息内容")
                            },
                            onRetry = if (msg.isError) ({ controller.retryLastUserMessage(store.baseUrl) }) else null,
                        )
                    }
                    if (controller.isSending) {
                        item(key = "typing_indicator") {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.82f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.75f))
                                        .padding(14.dp),
                                ) {
                                    Column {
                                        Text(
                                            text = "${controller.selectedModel} 正在思考与生成…",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MiuixTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "已等待 ${controller.sendingElapsedSec} 秒（长推理模型可能需要 1~3 分钟，请稍候）",
                                            fontSize = 11.sp,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Input bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.92f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            if (controller.pendingImages.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    controller.pendingImages.forEach { path ->
                        Box(modifier = Modifier.size(64.dp)) {
                            LocalImageThumb(path = path, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)))
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(22.dp)
                                    .background(Color(0x99000000), CircleShape)
                                    .clickable { controller.removePendingImage(path) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("×", fontSize = 14.sp, color = Color.White)
                            }
                        }
                    }
                    Text(
                        text = "${controller.pendingImages.size}/4",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.align(Alignment.Bottom),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconActionButton(
                    icon = { Icon(imageVector = MiuixIcons.Image, contentDescription = "相册选图", tint = MiuixTheme.colorScheme.primary) },
                    onClick = { galleryLauncher.launch("image/*") },
                )
                IconActionButton(
                    icon = { Text("拍照", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.primary) },
                    onClick = { runCatching { cameraLauncher.launch(null) } },
                )
                Spacer(Modifier.width(6.dp))
                CompactChatInput(
                    value = controller.inputText,
                    onValueChange = { controller.inputText = it },
                    placeholder = if (controller.selectedModel.isBlank()) "先选择模型，再输入消息…" else "输入消息…",
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (controller.isSending) MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.4f)
                            else MiuixTheme.colorScheme.primary,
                        )
                        .clickable(enabled = !controller.isSending) { controller.sendCurrent(store.baseUrl) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Send,
                        contentDescription = "发送",
                        tint = Color.White,
                    )
                }
            }
        }
    }

    // ==================== Token Picker Dialog ====================
    OverlayDialog(
        renderInRootScaffold = false,
        show = showTokenDialog,
        title = "选择对话令牌",
        summary = if (controller.selectedSk.isNotBlank())
            "当前已选：${controller.tokenLabel}（${maskKey(controller.selectedSk)}）"
        else "从站内令牌中任选一把，点击自动读取完整 Key",
        onDismissRequest = { showTokenDialog = false },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "站内令牌（爱选哪把选哪把）",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (store.hasPat) {
                    TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = if (store.isTokensLoading) "同步中…" else "刷新", onClick = { scope.launch { store.refreshTokensSilently() } })
                }
            }
            if (!store.hasPat) {
                Text("未绑定系统访问令牌 PAT。请先在「我的 → 账户绑定（PAT）」中绑定，即可在此自由挑选站内 Key。", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            } else if (store.apiTokens.isEmpty()) {
                Text(if (store.isTokensLoading) "正在加载令牌…" else "暂无令牌，可前往「令牌」页新建。", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            } else {
                store.apiTokens.forEach { token ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f))
                            .clickable(enabled = token.status == 1 && !controller.isFetchingTokenKey) {
                                controller.pickTokenFromSite(
                                    token = token,
                                    baseUrl = store.baseUrl,
                                    fallbackModels = store.squareModels.map { it.modelName },
                                    keyFetcher = { id -> store.fetchFullTokenKey(id) },
                                )
                                showTokenDialog = false
                            }
                            .padding(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(token.name.ifBlank { "令牌 #${token.id}" }, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(token.statusLabel, fontSize = 11.sp, color = if (token.status == 1) Color(0xFF10B981) else Color(0xFFF59E0B))
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "分组：${token.group.ifBlank { "default" }} · 模型限制：${token.modelsText.take(40)}",
                            fontSize = 11.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "关闭", onClick = { showTokenDialog = false }, modifier = Modifier.fillMaxWidth())
        }
    }

    // ==================== Model Picker Dialog ====================
    val candidateModels = remember(controller.keyModels, store.squareModels, store.models) {
        if (controller.keyModels.isNotEmpty()) controller.keyModels
        else store.squareModels.map { it.modelName }.ifEmpty { store.models.map { it.id } }
    }
    val filteredModels = remember(candidateModels, modelSearch) {
        val q = modelSearch.trim().lowercase()
        candidateModels.filter { q.isEmpty() || it.lowercase().contains(q) }
    }

    OverlayDialog(
        renderInRootScaffold = false,
        show = showModelDialog,
        title = "选择模型",
        summary = if (controller.keyModels.isNotEmpty())
            "已加载当前 Key 可用的 ${candidateModels.size} 个模型"
        else "模型列表来源：模型广场公开模型（选择 Key 后自动按 Key 权限刷新）",
        onDismissRequest = { showModelDialog = false },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CompactSearchField(
                value = modelSearch,
                onValueChange = { modelSearch = it },
                placeholder = "搜索模型名（输入关键字过滤）",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (filteredModels.isEmpty()) {
                    Text("没有匹配的模型，可在下方手动输入模型名。", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                } else {
                    filteredModels.take(100).forEach { m ->
                        val pricing = store.squareModels.firstOrNull { it.modelName == m }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (m == controller.selectedModel) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.35f),
                                )
                                .clickable {
                                    controller.selectModel(m)
                                    showModelDialog = false
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m, fontSize = 13.sp, fontWeight = if (m == controller.selectedModel) FontWeight.Bold else FontWeight.Normal, color = if (m == controller.selectedModel) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (pricing != null) {
                                    Text(
                                        "输入 ${store.site.customSymbol}${pricing.inputPriceText(store.squareGroupRatios, store.site)} · 输出 ${store.site.customSymbol}${pricing.outputPriceText(store.squareGroupRatios, store.site)} /1M",
                                        fontSize = 10.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (filteredModels.size > 100) {
                        Text("结果较多，仅显示前 100 条，请用搜索精确查找。", fontSize = 10.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text("手动指定模型名", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.primary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    CompactSearchField(
                        value = manualModel,
                        onValueChange = { manualModel = it },
                        placeholder = "手动输入模型名，如 gpt-4o-mini",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.width(8.dp))
                PillButton(
                    text = "确定",
                    onClick = {
                        if (manualModel.trim().isNotBlank()) {
                            controller.selectModel(manualModel.trim())
                            manualModel = ""
                            showModelDialog = false
                        }
                    },
                )
            }
            TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "关闭", onClick = { showModelDialog = false }, modifier = Modifier.fillMaxWidth())
        }
    }

    // ==================== History Sessions Dialog ====================
    OverlayDialog(
        renderInRootScaffold = false,
        show = showHistoryDialog,
        title = "历史对话记录",
        summary = "共 ${controller.sessions.size} 个会话 · 仅保存在本机",
        onDismissRequest = { showHistoryDialog = false },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                onClick = {
                    controller.newSession()
                    showHistoryDialog = false
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) { Text("+ 新建空白对话") }

            if (controller.sessions.isEmpty()) {
                Text("暂无历史对话，发送第一条消息后会自动保存。", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            } else {
                controller.sessions.take(50).forEach { s ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (s.id == controller.currentSession.id) MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
                                else MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f),
                            )
                            .clickable {
                                controller.openSession(s.id)
                                showHistoryDialog = false
                            }
                            .padding(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "删除",
                                fontSize = 12.sp,
                                color = Color(0xFFEF4444),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        controller.deleteSession(s.id)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${s.model.ifBlank { "未指定模型" }} · ${s.messageCount} 条 · ${dateFormat.format(Date(s.updatedAt))}",
                            fontSize = 11.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "关闭", onClick = { showHistoryDialog = false }, modifier = Modifier.fillMaxWidth())
        }
    }

    // ==================== System Prompt Dialog ====================
    OverlayDialog(
        renderInRootScaffold = false,
        show = showSystemDialog,
        title = "系统提示词（System Prompt）",
        summary = "设定模型的角色与回复风格，仅对当前会话生效",
        onDismissRequest = { showSystemDialog = false },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TextField(
                value = systemInput,
                onValueChange = { systemInput = it },
                label = "例如：你是一只爱吃奶酪的小老鼠，回答简短幽默",
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), onClick = { showSystemDialog = false }, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                    onClick = {
                        controller.setSystemPrompt(systemInput)
                        showSystemDialog = false
                        controller.notify("已更新当前会话的系统提示词")
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) { Text("保存") }
            }
        }
    }

    // ==================== Full Image Preview Dialog ====================
    OverlayDialog(
        renderInRootScaffold = false,
        show = previewImagePath != null,
        title = "图片预览",
        summary = "双指缩放请保存后查看",
        onDismissRequest = { previewImagePath = null },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val path = previewImagePath
            if (path != null) {
                Box(modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 380.dp), contentAlignment = Alignment.Center) {
                    val bmp = remember(path) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "预览图",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                        )
                    } else {
                        Text("图片文件已不存在或无法解码", fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), onClick = { previewImagePath = null }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColorsPrimary()) { Text("关闭预览") }
        }
    }
}

@Composable
private fun SelectorChip(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(label, fontSize = 10.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun IconActionButton(icon: @Composable () -> Unit, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { icon() }
}

@Composable
private fun ChatBubble(
    msg: ChatMessageItem,
    timeFormat: SimpleDateFormat,
    onImageClick: (String) -> Unit,
    onCopy: () -> Unit,
    onRetry: (() -> Unit)?,
) {
    val isUser = msg.role == "user"
    val bgColor = when {
        msg.isError -> Color(0xFFEF4444).copy(alpha = 0.12f)
        isUser -> MiuixTheme.colorScheme.primary.copy(alpha = 0.17f)
        else -> MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.68f)
    }
    val bubbleShape = if (isUser) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .clip(bubbleShape)
                .background(bgColor)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isUser) "我" else "模型助手",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isUser) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = timeFormat.format(Date(msg.createdAt)),
                    fontSize = 10.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (msg.imagePaths.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                msg.imagePaths.chunked(2).forEach { rowPaths ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowPaths.forEach { path ->
                            LocalImageThumb(
                                path = path,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(130.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onImageClick(path) },
                            )
                        }
                        if (rowPaths.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
            if (msg.text.isNotBlank()) {
                SelectionContainer {
                    Text(
                        text = msg.text,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = if (msg.isError) Color(0xFFDC2626) else MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = msg.meta,
                    fontSize = 10.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (onRetry != null) {
                    Text(
                        text = "重试",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEF4444),
                        modifier = Modifier
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = "复制",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun LocalImageThumb(path: String, modifier: Modifier = Modifier) {
    val bmp = remember(path) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "图片",
            contentScale = ContentScale.Crop,
            modifier = modifier.background(Color(0x14000000)),
        )
    } else {
        Box(modifier = modifier.background(MiuixTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
            Text("图片已失效", fontSize = 10.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        }
    }
}

private fun maskKey(sk: String): String {
    if (sk.length <= 10) return sk
    return "${sk.take(6)}…${sk.takeLast(4)}"
}


@Composable
private fun CompactChatInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 40.dp, max = 104.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = false,
            maxLines = 4,
            textStyle = TextStyle(
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            ),
            cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
        )
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
