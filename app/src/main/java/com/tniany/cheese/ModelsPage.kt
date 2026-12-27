package com.tniany.cheese

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class ModelRowItem(
    val name: String,
    val ownerLabel: String,
    val pricing: ModelPricingInfo?,
    val perf: ModelPerfInfo?,
)

private val MODEL_SORT_LABELS = listOf("默认排序", "价格从低到高", "成功率优先", "延迟从低到高")

@Composable
fun ModelsPage(
    store: DashboardStore,
    contentPadding: PaddingValues,
    onOpenCredentials: () -> Unit,
    onSelectKey: () -> Unit = onOpenCredentials,
) {
    val clipboard = LocalClipboardManager.current
    var keyOnlyMode by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var gradeFilter by remember { mutableStateOf("全部") }
    var groupFilter by remember { mutableStateOf("全部") }
    val isBuiltinSite = store.activeSite.isBuiltin
    var sortMode by remember { mutableIntStateOf(0) }
    var selectedDetail by remember { mutableStateOf<ModelRowItem?>(null) }

    LaunchedEffect(keyOnlyMode, store.skKey) {
        if (keyOnlyMode && store.hasSk) {
            store.refreshKeyModelsSilently()
        }
    }

    val gradeOptions = remember(store.squareModels) {
        val order = listOf("S", "A", "B", "C", "D", "E", "F")
        val present = store.squareModels.map { it.grade.uppercase() }.distinct()
        listOf("全部") + present.sortedBy { order.indexOf(it).let { idx -> if (idx < 0) 99 else idx } }
    }

    LaunchedEffect(store.activeSiteId, isBuiltinSite) {
        if (!isBuiltinSite) gradeFilter = "全部"
    }

    val groupOptions = remember(store.squareModels, store.squareGroupRatios) {
        val fromModels = store.squareModels.flatMap { it.enableGroups }.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val source = if (fromModels.isNotEmpty()) fromModels else store.squareGroupRatios.keys.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val sorted = source.sortedWith(compareBy<String> { if (it == "default") 0 else 1 }.thenBy { it.lowercase() })
        listOf("全部") + sorted
    }

    LaunchedEffect(groupOptions) {
        if (groupFilter != "全部" && groupFilter !in groupOptions) groupFilter = "全部"
    }

    val displayItems = remember(
        keyOnlyMode, query, gradeFilter, groupFilter, isBuiltinSite, sortMode,
        store.models, store.squareModels, store.perfSnapshot, store.squareGroupRatios,
    ) {
        val base: List<ModelRowItem> = if (!keyOnlyMode) {
            store.squareModels.map { p ->
                ModelRowItem(
                    name = p.modelName,
                    ownerLabel = p.vendorName.ifBlank { "未标注厂商" },
                    pricing = p,
                    perf = store.perfSnapshot.byModel[p.modelName],
                )
            }
        } else {
            store.models.map { m ->
                val p = store.squareModels.firstOrNull { it.modelName == m.id }
                ModelRowItem(
                    name = m.id,
                    ownerLabel = p?.vendorName?.ifBlank { m.ownedBy } ?: m.ownedBy.ifBlank { "Key 可用模型" },
                    pricing = p,
                    perf = store.perfSnapshot.byModel[m.id],
                )
            }
        }
        val q = query.trim().lowercase()
        val filtered = base.filter { item ->
            val matchQuery = q.isEmpty() || item.name.lowercase().contains(q) || item.ownerLabel.lowercase().contains(q)
            val grade = item.pricing?.grade?.uppercase()
            val matchGrade = !isBuiltinSite || gradeFilter == "全部" || grade == gradeFilter
            val matchGroup = groupFilter == "全部" || item.pricing?.enableGroups?.contains(groupFilter) == true
            matchQuery && matchGrade && matchGroup
        }
        when (sortMode) {
            1 -> filtered.sortedBy { item ->
                val p = item.pricing
                if (p == null) Double.MAX_VALUE else p.inputPriceText(store.squareGroupRatios, store.site)
                    .substringBefore(" ~").toDoubleOrNull() ?: Double.MAX_VALUE
            }
            2 -> filtered.sortedWith(compareByDescending<ModelRowItem> { it.perf?.successRate ?: -1.0 }.thenBy { it.name })
            3 -> filtered.sortedBy { item ->
                val lat = item.perf?.avgLatencyMs ?: 0.0
                if (lat > 0) lat else Double.MAX_VALUE
            }
            else -> filtered.sortedBy { it.name.lowercase() }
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton(
                        text = "模型广场 (${store.squareModels.size})",
                        onClick = { keyOnlyMode = false },
                        primary = !keyOnlyMode,
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        text = "Key 可用 (${if (store.hasSk) store.models.size else 0})",
                        onClick = { keyOnlyMode = true },
                        primary = keyOnlyMode,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (!keyOnlyMode) {
                        "全站公开模型 · 价格单位 ${store.site.customSymbol} 鱼干 · 含近 24 小时真实调用健康度"
                    } else {
                        "只看当前 sk- 密钥实际可调用的模型（已按密钥权限与模型限制过滤）"
                    },
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )

                if (keyOnlyMode) {
                    Spacer(Modifier.height(10.dp))
                    if (!store.hasSk) {
                        Text(
                            if (store.hasPat) "尚未选择当前 Key。从站内令牌中挑一把，即可查看它能用的模型列表。"
                            else "绑定公益站访问令牌（PAT）后，即可自由挑选站内 Key。",
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                            onClick = if (store.hasPat) onSelectKey else onOpenCredentials,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) { Text(if (store.hasPat) "挑选站内 Key" else "绑定访问令牌（PAT）") }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (store.isKeyModelsLoading) "正在同步 Key 可用模型…" else "当前密钥：${store.tokenUsage?.name ?: "已配置 sk-"}",
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(8.dp))
                            PillButton(
                                text = "复制全部模型名",
                                onClick = {
                                    val names = store.models.joinToString("\n") { it.id }
                                    clipboard.setText(AnnotatedString(names))
                                    store.notifyAction("已复制 ${store.models.size} 个可用模型名")
                                },
                                primary = false,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                CompactSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "搜索模型名 / 厂商（如 gpt、claude）",
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isBuiltinSite) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        gradeOptions.forEach { g ->
                            PillButton(
                                text = if (g == "全部") "全部等级" else "等级 $g",
                                onClick = { gradeFilter = g },
                                primary = gradeFilter == g,
                                modifier = Modifier.widthIn(min = 74.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    groupOptions.forEach { g ->
                        PillButton(
                            text = if (g == "全部") "全部分组" else "分组 $g",
                            onClick = { groupFilter = g },
                            primary = groupFilter == g,
                            modifier = Modifier.widthIn(min = 74.dp),
                        )
                    }
                    PillButton(
                        text = MODEL_SORT_LABELS[sortMode] + " ⇄",
                        onClick = { sortMode = (sortMode + 1) % MODEL_SORT_LABELS.size },
                        primary = sortMode != 0,
                        modifier = Modifier.widthIn(min = 120.dp),
                    )
                }
            }
        }

        // 全站健康概览卡
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "模型广场运行概况",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (store.isSquareLoading) "同步中…" else "更新 ${store.squareUpdatedLabel}",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    ModelSummaryCell(
                        label = "全站 24h 成功率",
                        value = if (store.perfSnapshot.overallSuccessRate >= 0)
                            String.format(java.util.Locale.US, "%.2f%%", store.perfSnapshot.overallSuccessRate) else "--",
                        color = healthColorForRate(store.perfSnapshot.overallSuccessRate),
                        modifier = Modifier.weight(1f),
                    )
                    ModelSummaryCell(
                        label = "平均延迟",
                        value = if (store.perfSnapshot.overallLatencyMs > 0)
                            String.format(java.util.Locale.US, "%.2fs", store.perfSnapshot.overallLatencyMs / 1000.0) else "--",
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    ModelSummaryCell(
                        label = "有监控样本模型",
                        value = "${store.perfSnapshot.byModel.size} / ${store.squareModels.size}",
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (store.isSquareLoading) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                store.squareError?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(err, fontSize = 11.sp, color = Color(0xFFF59E0B))
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "共 ${displayItems.size} 个模型",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "点卡片看详情 · 价格单位 ${store.site.customSymbol}/1M",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
        }

        if (displayItems.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = when {
                            keyOnlyMode && !store.hasSk -> "配置 sk- 密钥后，这里只展示该 Key 能用的模型。"
                            store.isSquareLoading || store.isLoading -> "正在拉取模型列表与报价数据…"
                            query.isNotBlank() || (isBuiltinSite && gradeFilter != "全部") || groupFilter != "全部" -> "没有符合当前搜索或筛选条件的模型。"
                            keyOnlyMode -> "暂未获取到当前 Key 的可用模型，请检查 sk- 密钥是否有效。"
                            else -> "暂无模型数据，稍后自动同步。"
                        },
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        } else {
            items(displayItems, key = { it.name }) { item ->
                ModelSquareCard(
                    item = item,
                    store = store,
                    onClick = { selectedDetail = item },
                )
            }
        }
    }

    val detail = selectedDetail
    OverlayDialog(
        renderInRootScaffold = false,
        show = detail != null,
        title = detail?.name ?: "模型详情",
        summary = detail?.let {
            val extra = if (isBuiltinSite) "等级 ${it.pricing?.grade ?: "-"}"
            else "分组 " + (it.pricing?.enableGroups?.takeIf { g -> g.isNotEmpty() }?.joinToString("/") ?: "默认")
            "${it.ownerLabel} · $extra"
        } ?: "",
        onDismissRequest = { selectedDetail = null },
    ) {
        if (detail != null) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val p = detail.pricing
                Text("可用分组", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.primary)
                Text(
                    p?.enableGroups?.takeIf { it.isNotEmpty() }?.joinToString("、") ?: "未标注",
                    fontSize = 12.sp,
                )
                if (p != null && p.endpointTypes.isNotEmpty()) {
                    Text("支持接口：${p.endpointTypes.joinToString(", ")}", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("模型价格（${store.site.customSymbol} 鱼干）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.primary)
                if (p != null) {
                    if (p.isPerRequest) {
                        DetailPriceLine("单次调用价格", "${store.site.customSymbol} ${p.inputPriceText(store.squareGroupRatios, store.site)} / 次")
                    } else {
                        DetailPriceLine("输入价格", "${store.site.customSymbol} ${p.inputPriceText(store.squareGroupRatios, store.site)} / 1M tokens")
                        DetailPriceLine("输出价格", "${store.site.customSymbol} ${p.outputPriceText(store.squareGroupRatios, store.site)} / 1M tokens")
                        p.cacheReadPriceText(store.squareGroupRatios, store.site)?.let { cr ->
                            DetailPriceLine("缓存读取", "${store.site.customSymbol} $cr / 1M tokens")
                        }
                    }
                    if (p.isMultiTier) {
                        Text("该模型为分档计费（随输入长度区间变化），上方展示各档最低~最高价格。", fontSize = 11.sp, color = Color(0xFFF59E0B))
                    }
                    if (p.billingExpr.isNotBlank()) {
                        Text("计费表达式：${p.billingExpr}", fontSize = 10.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    if (p.modelRatio > 0 && p.billingExpr.isBlank()) {
                        Text("计费倍率：model_ratio=${p.modelRatio} · completion_ratio=${p.completionRatio}", fontSize = 10.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                } else {
                    Text("该模型不在公开模型广场报价中，仅按 Key 权限返回。", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("近 24 小时健康度", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.primary)
                val perf = detail.perf
                if (perf != null) {
                    DetailPriceLine("运行状态", "${perf.statusLabel} · 成功率 ${perf.successText()}")
                    DetailPriceLine("平均延迟", perf.latencyText())
                    DetailPriceLine("平均生成速度", perf.tpsText())
                    Spacer(Modifier.height(4.dp))
                    HealthSparkline(
                        rates = perf.hourlyRates(store.perfSnapshot.windowStart),
                        missingAsGreen = store.perfSnapshot.missingDataAsGreen,
                        barHeight = 34.dp,
                    )
                    Text("每根柱子代表 1 小时成功率（从左到右：24 小时前 → 当前）", fontSize = 10.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                } else {
                    Text("近 24 小时暂无足够调用样本，暂无成功率统计（不代表模型不可用）。", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }

                Spacer(Modifier.height(4.dp))
                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                    onClick = {
                        clipboard.setText(AnnotatedString(detail.name))
                        store.notifyAction("已复制模型名：${detail.name}")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) { Text("复制模型名") }
                TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "关闭", onClick = { selectedDetail = null }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ModelSquareCard(
    item: ModelRowItem,
    store: DashboardStore,
    onClick: () -> Unit,
) {
    val p = item.pricing
    val perf = item.perf
    GlassCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = item.name.firstOrNull()?.uppercase() ?: "M",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = buildString {
                        append(item.ownerLabel)
                        p?.enableGroups?.firstOrNull()?.let { append(" · ").append(it) }
                    },
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (store.activeSite.isBuiltin) {
                val grade = p?.grade ?: "?"
                GradeBadge(label = grade)
            } else {
                val groupTag = p?.enableGroups?.firstOrNull() ?: "分组"
                Box(
                    modifier = Modifier
                        .heightIn(min = 22.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        groupTag,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(Modifier.height(10.dp))

        if (p == null) {
            Text(
                "公开报价暂未收录该模型（仅展示 Key 可调用名称）",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        } else if (p.isPerRequest) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("按次计费价格", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Text(
                        "${store.site.customSymbol} ${p.inputPriceText(store.squareGroupRatios, store.site)} / 次",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (p.isMultiTier) {
                    Text("多档价格", fontSize = 10.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("输入价格", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Text(
                        "${store.site.customSymbol} ${p.inputPriceText(store.squareGroupRatios, store.site)}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("输出价格", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Text(
                        "${store.site.customSymbol} ${p.outputPriceText(store.squareGroupRatios, store.site)}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val unitHint = if (p.isMultiTier) "分档区间价 · 单位 ${store.site.customSymbol}/1M tokens" else "单位 ${store.site.customSymbol}/1M tokens"
            Spacer(Modifier.height(3.dp))
            Text(unitHint, fontSize = 10.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(Modifier.height(10.dp))

        if (perf != null) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(healthColorForLevel(perf.statusLevel)),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${perf.statusLabel} · ${perf.successText()}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = healthColorForLevel(perf.statusLevel),
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "延迟 ${perf.latencyText()} · ${perf.tpsText()}",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(8.dp))
            HealthSparkline(
                rates = perf.hourlyRates(store.perfSnapshot.windowStart),
                missingAsGreen = store.perfSnapshot.missingDataAsGreen,
                barHeight = 20.dp,
            )
        } else {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF9CA3AF)),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "健康度：近 24h 暂无调用样本",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun HealthSparkline(rates: List<Double?>, missingAsGreen: Boolean, barHeight: Dp) {
    Row(
        modifier = Modifier.fillMaxWidth().height(barHeight),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        (0 until 24).forEach { i ->
            val rate = rates.getOrNull(i)
            val color = when {
                rate == null || rate.isNaN() || rate < 0.0 || rate > 100.0 ->
                    if (missingAsGreen) Color(0xFF34D399) else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.18f)
                else -> healthColorForRate(rate)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}

@Composable
private fun GradeBadge(label: String) {
    val color = when (label.uppercase()) {
        "S" -> Color(0xFF8B5CF6)
        "A" -> Color(0xFF3B82F6)
        "B" -> Color(0xFF10B981)
        "C" -> Color(0xFFF59E0B)
        "D" -> Color(0xFFF97316)
        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    Box(
        modifier = Modifier
            .heightIn(min = 24.dp)
            .widthIn(min = 30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun ModelSummaryCell(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, fontSize = 10.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
    }
}

@Composable
private fun DetailPriceLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(label, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.width(92.dp))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}

private fun healthColorForLevel(level: String): Color = when (level) {
    "excellent" -> Color(0xFF10B981)
    "good" -> Color(0xFF34D399)
    "warning" -> Color(0xFFF59E0B)
    "critical" -> Color(0xFFEF4444)
    else -> Color(0xFF9CA3AF)
}

private fun healthColorForRate(rate: Double): Color = when {
    rate < 0.0 || rate.isNaN() || rate > 100.0 -> Color(0xFF9CA3AF)
    rate >= 100.0 -> Color(0xFF10B981)
    rate >= 90.0 -> Color(0xFF34D399)
    rate >= 70.0 -> Color(0xFFF59E0B)
    else -> Color(0xFFEF4444)
}


@Composable
fun CompactSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = MiuixIcons.Search,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = MiuixTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                ),
                cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clickable { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Text("×", fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        }
    }
}
