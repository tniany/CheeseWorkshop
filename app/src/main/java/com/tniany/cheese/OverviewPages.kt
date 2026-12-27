package com.tniany.cheese

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

private fun openExternalUrl(context: android.content.Context, url: String) {
    val clean = SiteAccount.normalizeUrl(url)
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(clean)))
    }
}

@Composable
private fun SiteAvatar(site: SiteAccount, size: Dp = 48.dp) {
    val isBuiltin = site.isBuiltin || site.baseUrl.equals(SiteAccount.BUILTIN_URL, ignoreCase = true)
    AvatarBadge(
        url = if (isBuiltin) "" else site.logoUrl.ifBlank { site.baseUrl.trimEnd('/') + "/site-icon.png" },
        fallbackChar = site.title.take(1),
        size = size,
        roundedSquare = true,
        localRes = if (isBuiltin) R.drawable.builtin_site_avatar else null,
    )
}

private fun fmtInt(n: Long): String = String.format(Locale.US, "%,d", n)

private fun fmtCompact(n: Long): String = DashboardStore.formatTokens(n)

private fun fmtUsdTotal(v: Double): String {
    val digits = if (kotlin.math.abs(v) >= 1.0) 2 else 4
    return "$" + String.format(Locale.US, "%,.${digits}f", v)
}

private fun updatedLabelOf(ts: Long): String {
    if (ts <= 0L) return "尚未同步"
    return SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(ts))
}

@Composable
private fun OvInfoRow(label: String, value: String, valueColor: Color? = null) {
    val showFullInfo = LocalShowFullInfo.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { showFullInfo(FullInfoDetail(label, value)) }
            .padding(vertical = 3.dp, horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = valueColor ?: MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1f).padding(start = 12.dp),
        )
    }
}

@Composable
private fun OvBigMetric(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    val showFullInfo = LocalShowFullInfo.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { showFullInfo(FullInfoDetail(label, value, sub)) }
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Text(label, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sub.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(sub, fontSize = 10.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ==================== 总览页 ====================

@Composable
fun OverviewPage(
    store: DashboardStore,
    contentPadding: PaddingValues,
    onSwitchWorkspace: (String) -> Unit,
    onAddSite: () -> Unit,
    onManageSites: () -> Unit,
    onBindSite: (SiteAccount) -> Unit,
    onOpenSiteCheckin: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var selectedScope by remember { mutableStateOf("ALL") }

    LaunchedEffect(Unit) {
        store.refreshAllSitesOverview(force = false)
    }
    LaunchedEffect(store.sites) {
        if (selectedScope != "ALL" && store.sites.none { it.id == selectedScope && it.hasPat }) {
            selectedScope = "ALL"
        }
    }

    val boundSites = store.sites.filter { it.hasPat }
    val scopedSites = if (selectedScope == "ALL") boundSites else boundSites.filter { it.id == selectedScope }
    val sumTotalCalls = scopedSites.sumOf { it.totalRequestCount }
    val sumTodayCalls = scopedSites.sumOf { it.todayCalls }
    val sumWeekCalls = scopedSites.sumOf { it.weekCalls }
    val sumWeekTokens = scopedSites.sumOf { it.weekTokens }
    val unboundSites = store.sites.filter { !it.hasPat }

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("多站总览", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "已保留中转站 ${store.sites.size} 个 · 已绑定 ${boundSites.size} 个",
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = if (store.isOverviewLoading) "同步中…" else "刷新", onClick = {
                        scope.launch { store.refreshAllSitesOverview(force = true) }
                    })
                    TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "管理", onClick = onManageSites)
                }
                if (store.isOverviewLoading) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "切换查看范围（全部总览 / 单个中转站）",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PillButton(
                        text = "全部总览 (${boundSites.size})",
                        onClick = { selectedScope = "ALL" },
                        primary = selectedScope == "ALL",
                    )
                    boundSites.forEach { s ->
                        PillButton(
                            text = s.title,
                            onClick = { selectedScope = s.id },
                            primary = selectedScope == s.id,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "总览最近同步：${store.overviewLastSyncLabel}（当前站约每 10 秒自动同步，其余站进总览时同步）",
                    fontSize = 10.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("签到中心", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "内置浏览器打开",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "选择要签到的中转站，登录站点账号后点击签到领额度",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    store.sites.forEach { s ->
                        Button(
                            minHeight = 34.dp, minWidth = 52.dp,
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                            onClick = { onOpenSiteCheckin(s.baseUrl) },
                        ) {
                            Text("签到 · ${s.title}", fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        if (boundSites.isEmpty()) {
            item {
                GlassCard {
                    Text("还没有已绑定访问令牌（PAT）的中转站", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "添加中转站并填入它的 PAT 后，这里会汇总所有站的调用次数、Token 消耗与余额明细。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                        onClick = onAddSite,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) { Text("添加中转站并绑定 PAT") }
                }
            }
        } else {
            item {
                GlassCard {
                    Text(
                        if (selectedScope == "ALL") "全部中转站 · 汇总数据" else "${scopedSites.firstOrNull()?.title ?: "中转站"} · 单站数据",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        OvBigMetric("累计调用次数", fmtInt(sumTotalCalls), "全部请求总计", Modifier.weight(1f))
                        OvBigMetric("今日调用次数", fmtInt(sumTodayCalls), "今日消耗请求", Modifier.weight(1f))
                        OvBigMetric("近 7 天调用", fmtInt(sumWeekCalls), "近一周请求", Modifier.weight(1f))
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        OvBigMetric("7 天 Token 量", fmtCompact(sumWeekTokens), "按 tokens 汇总", Modifier.weight(1f))
                        OvBigMetric("纳入站点", "${scopedSites.size}", "个已绑定中转站", Modifier.weight(1f))
                        OvBigMetric("账户总余额", fmtUsdTotal(scopedSites.sumOf { it.quotaToUsd(it.userQuota) }), "已统一按 $ 折算", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "说明：「累计调用」取自各站账户总请求数；今日/近 7 天取自用量统计。不同币种余额与消耗已统一按美元符号 $ 折算显示。",
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        items(count = scopedSites.size, key = { idx -> scopedSites[idx].id }) { idx ->
            val s = scopedSites[idx]
            SiteOverviewCard(
                site = s,
                isActive = s.id == store.activeSiteId,
                onSwitchWorkspace = { onSwitchWorkspace(s.id) },
                onFocusDetail = { selectedScope = s.id },
                onShowAll = { selectedScope = "ALL" },
            )
        }

        if (selectedScope == "ALL" && unboundSites.isNotEmpty()) {
            item {
                GlassCard {
                    Text("尚未绑定 PAT 的中转站（站点保留在列表中）", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    unboundSites.forEachIndexed { i, s ->
                        if (i > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SiteAvatar(s, size = 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.title, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    s.hostLabel + if (s.isBuiltin) " · 内置保留" else "",
                                    fontSize = 11.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "绑定 PAT", onClick = { onBindSite(s) })
                        }
                    }
                }
            }
        }

        item {
            Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                onClick = onAddSite,
                modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) { Text("+ 添加更多中转站（同样用 PAT 绑定）") }
        }
    }
}

@Composable
private fun SiteOverviewCard(
    site: SiteAccount,
    isActive: Boolean,
    onSwitchWorkspace: () -> Unit,
    onFocusDetail: () -> Unit,
    onShowAll: () -> Unit,
) {
    GlassCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SiteAvatar(site, size = 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(site.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (site.isBuiltin) {
                        Spacer(Modifier.width(6.dp))
                        SiteTag("内置", MiuixTheme.colorScheme.primary)
                    }
                    if (isActive) {
                        Spacer(Modifier.width(6.dp))
                        SiteTag("当前站", Color(0xFF10B981))
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    "${site.userDisplayName.ifBlank { "已绑定" }} (@${site.userUsername.ifBlank { "-" }}) · ${site.hostLabel}",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            SiteSwitchIconButton(onClick = onSwitchWorkspace, enabled = !isActive)
        }

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            OvBigMetric("累计调用", fmtInt(site.totalRequestCount), "", Modifier.weight(1f))
            OvBigMetric("今日调用", fmtInt(site.todayCalls), "", Modifier.weight(1f))
            OvBigMetric("近 7 天调用", fmtInt(site.weekCalls), "", Modifier.weight(1f))
        }
        OvInfoRow("账户余额", site.formatUsdBalance(site.userQuota))
        OvInfoRow("累计消耗", site.formatUsdBalance(site.userUsedQuota))
        OvInfoRow("近 7 天 Token", fmtCompact(site.weekTokens))
        OvInfoRow("数据更新", updatedLabelOf(site.overviewUpdatedAt))
        if (site.overviewStatus.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("同步提示：${site.overviewStatus}", fontSize = 11.sp, lineHeight = 16.sp, color = Color(0xFFEF4444))
        }

        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                text = "只看此站",
                onClick = onFocusDetail,
                primary = false,
                modifier = Modifier.weight(1f),
            )
        }
        if (onShowAll != null) {
            // 单站聚焦时也可从顶部胶囊切回全部
        }
    }
}

@Composable
private fun SiteTag(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(text, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

// ==================== 中转站管理页（二级页面） ====================

@Composable
fun SiteManagerPage(
    store: DashboardStore,
    contentPadding: PaddingValues,
    onAddSite: () -> Unit,
    onBindSite: (SiteAccount) -> Unit,
    onSwitchSite: (String) -> Unit,
) {
    var unbindTarget by remember { mutableStateOf<SiteAccount?>(null) }
    var deleteTarget by remember { mutableStateOf<SiteAccount?>(null) }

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
                Text("中转站管理", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "支持添加多个中转站并随时切换，绑定方式统一为「系统访问令牌 PAT」。小老鼠中转站是内置站，永久保留不可删除；解绑也只会清除本机凭证，不会删掉站点入口。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(12.dp))
                Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                    onClick = onAddSite,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) { Text("+ 添加中转站（PAT 绑定）") }
            }
        }

        items(count = store.sites.size, key = { idx -> store.sites[idx].id }) { idx ->
            val s = store.sites[idx]
            val isActive = s.id == store.activeSiteId
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SiteAvatar(s, size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (s.isBuiltin) {
                                Spacer(Modifier.width(6.dp))
                                SiteTag("内置·不可删", MiuixTheme.colorScheme.primary)
                            }
                            if (isActive) {
                                Spacer(Modifier.width(6.dp))
                                SiteTag("当前使用", Color(0xFF10B981))
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(s.baseUrl, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(8.dp))
                    SiteSwitchIconButton(onClick = { onSwitchSite(s.id) }, enabled = !isActive)
                }

                Spacer(Modifier.height(8.dp))
                if (s.hasPat) {
                    OvInfoRow("账户昵称", "${s.userDisplayName.ifBlank { "已绑定" }} (@${s.userUsername.ifBlank { "-" }})")
                    OvInfoRow("账户余额", s.formatUsdBalance(s.userQuota))
                    OvInfoRow("当前 Key", s.selectedKeyName.ifBlank { "未选 Key（切换后可挑）" })
                } else {
                    Text("未绑定 PAT · 可点此切换到此站并绑定", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }

                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        text = if (s.hasPat) "换绑 PAT" else "绑定 PAT",
                        onClick = { onBindSite(s) },
                        primary = !s.hasPat,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(8.dp))
                if (s.isBuiltin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (s.hasPat) {
                            TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "解绑凭证", onClick = { unbindTarget = s })
                        } else {
                            Text("小老鼠数据永久保留", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                        Text("内置站点不可删除", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PillButton(
                            text = "解绑 PAT",
                            onClick = { unbindTarget = s },
                            primary = false,
                            enabled = s.hasPat,
                            modifier = Modifier.weight(1f),
                        )
                        PillButton(
                            text = "删除站点",
                            onClick = { deleteTarget = s },
                            primary = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    OverlayDialog(
        renderInRootScaffold = false,
        show = unbindTarget != null,
        title = "解绑「${unbindTarget?.title ?: ""}」的 PAT？",
        summary = "只清除该站在本机的令牌和 Key 凭证，中转站本身继续保留在列表中。",
        onDismissRequest = { unbindTarget = null },
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), onClick = { unbindTarget = null }, modifier = Modifier.weight(1f)) { Text("取消") }
            Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                onClick = {
                    unbindTarget?.let { store.unbindSite(it.id) }
                    unbindTarget = null
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) { Text("确认解绑") }
        }
    }

    OverlayDialog(
        renderInRootScaffold = false,
        show = deleteTarget != null,
        title = "删除中转站「${deleteTarget?.title ?: ""}」？",
        summary = "将从 App 列表移除该中转站并清除其本机缓存凭证，不影响中转站服务器上的账户。",
        onDismissRequest = { deleteTarget = null },
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), onClick = { deleteTarget = null }, modifier = Modifier.weight(1f)) { Text("取消") }
            Button(minHeight = 36.dp, minWidth = 52.dp, insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp), 
                onClick = {
                    deleteTarget?.let { store.deleteCustomSite(it.id) }
                    deleteTarget = null
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) { Text("确认删除") }
        }
    }
}

// ==================== 快速切换弹窗 ====================

@Composable
fun SiteSwitchDialog(
    show: Boolean,
    store: DashboardStore,
    onDismiss: () -> Unit,
    onSwitchSite: (String) -> Unit,
    onAddSite: () -> Unit,
    onManageSites: () -> Unit,
) {
    OverlayDialog(
        renderInRootScaffold = false,
        show = show,
        title = "切换中转站",
        summary = "点击任一中转站立即切换工作区（PAT、Key、余额、模型与日志同步切换）",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            store.sites.forEach { s ->
                val isActive = s.id == store.activeSiteId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isActive) MiuixTheme.colorScheme.primary.copy(alpha = 0.13f)
                            else MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f),
                        )
                        .clickable { onSwitchSite(s.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SiteAvatar(s, size = 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            when {
                                isActive -> "当前正在使用"
                                s.hasPat -> "已绑定 · ${s.userDisplayName.ifBlank { "已验证账户" }}"
                                s.isBuiltin -> "未绑定 · 内置小老鼠中转站"
                                else -> "未绑定 PAT · 点击后去绑定"
                            },
                            fontSize = 11.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isActive) {
                        Text("✓", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(text = "+ 添加中转站", onClick = onAddSite, modifier = Modifier.weight(1f))
                PillButton(text = "站点管理", onClick = onManageSites, primary = false, modifier = Modifier.weight(1f))
            }
            TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), text = "取消", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}

// ==================== 添加新站 / 给指定站绑定或换绑 PAT 弹窗 ====================

@Composable
fun SitePatBindDialog(
    show: Boolean,
    store: DashboardStore,
    targetSite: SiteAccount?, // null = 添加全新中转站；非 null = 给指定站绑定/换绑
    onDismiss: () -> Unit,
    onBoundSuccess: (SiteAccount?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember(show, targetSite?.id) { mutableStateOf(targetSite?.name.orEmpty()) }
    var url by remember(show, targetSite?.id) { mutableStateOf(targetSite?.baseUrl ?: "https://") }
    var pat by remember(show, targetSite?.id) { mutableStateOf(targetSite?.pat.orEmpty()) }
    var verifying by remember(show) { mutableStateOf(false) }
    var errorMsg by remember(show) { mutableStateOf<String?>(null) }

    val title = when {
        targetSite == null -> "添加中转站并绑定 PAT"
        targetSite.isBuiltin -> "绑定小老鼠中转站"
        targetSite.hasPat -> "换绑「${targetSite.title}」PAT"
        else -> "绑定「${targetSite.title}」"
    }

    OverlayDialog(
        renderInRootScaffold = false,
        show = show,
        title = title,
        summary = "绑定方式与中转站一致：只需系统访问令牌 PAT，验证真实用户通过后才保存",
        onDismissRequest = { if (!verifying) onDismiss() },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (targetSite == null) {
                TextField(
                    value = url,
                    onValueChange = { url = it; errorMsg = null },
                    label = "中转站地址（如 https://api.example.top）",
                    singleLine = true,
                    enabled = !verifying,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "站点备注名（可选，留空自动读取站名）",
                    singleLine = true,
                    enabled = !verifying,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(minHeight = 28.dp, insideMargin = PaddingValues(horizontal = 8.dp, vertical = 3.dp), 
                        text = "打开该站网页获取 PAT ›",
                        onClick = { openExternalUrl(context, url) },
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SiteAvatar(targetSite, size = 38.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(targetSite.title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(targetSite.baseUrl, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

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
                    "验证未通过：$errorMsg\n未保存该凭证，请检查 PAT 是否有效且已勾选用户资料权限。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFEF4444),
                )
            }
            Text(
                if (verifying) "正在连接站点验证 PAT 并拉取账户资料与 Key…"
                else "提示：PAT 需在站点「个人设置 → 访问令牌」中生成，并勾选用户 / 日志 / 令牌相关权限。",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (verifying) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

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
                            val err = store.bindOrAddSite(
                                siteId = targetSite?.id,
                                nameInput = name,
                                urlInput = url,
                                accessToken = pat,
                            )
                            verifying = false
                            if (err != null) {
                                errorMsg = err
                            } else {
                                onBoundSuccess(targetSite)
                            }
                        }
                    },
                    enabled = pat.isNotBlank() && !verifying && (targetSite != null || url.trim().length > 8),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) { Text(if (verifying) "验证中…" else "验证并绑定") }
            }
        }
    }
}


private val SwapSwitchVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "SwapSwitch",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.White)) {
            moveTo(6.99f, 11f)
            lineTo(3f, 15f)
            lineTo(6.99f, 19f)
            lineTo(6.99f, 16f)
            lineTo(14f, 16f)
            lineTo(14f, 14f)
            lineTo(6.99f, 14f)
            close()
            moveTo(21f, 9f)
            lineTo(17.01f, 5f)
            lineTo(17.01f, 8f)
            lineTo(10f, 8f)
            lineTo(10f, 10f)
            lineTo(17.01f, 10f)
            lineTo(17.01f, 13f)
            close()
        }
    }.build()
}

@Composable
fun SiteSwitchIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (enabled) MiuixTheme.colorScheme.primary.copy(alpha = 0.11f)
                else MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f),
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = SwapSwitchVector,
            contentDescription = "切换中转站",
            tint = if (enabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.size(size * 0.56f),
        )
    }
}
