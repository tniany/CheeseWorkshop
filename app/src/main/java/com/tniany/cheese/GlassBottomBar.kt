package com.tniany.cheese

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.blur.highlight.BloomStroke
import top.yukonga.miuix.kmp.blur.highlight.Highlight
import top.yukonga.miuix.kmp.blur.highlight.LightPosition
import top.yukonga.miuix.kmp.blur.highlight.LightSource
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/**
 * Pure-Compose liquid glass bottom bar.
 * No miuix-blur / RuntimeShader dependency -> safe on Android 7.0+ (minSdk 24).
 */
@Composable
fun GlassBottomBar(
    items: List<NavigationItem>,
    selectedIndex: Int,
    pagePosition: Float,
    isDark: Boolean,
    glassEnabled: Boolean,
    onItemClick: (Int) -> Unit,
    onLiveDrag: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
) {
    val count = items.size.coerceAtLeast(1)
    val scope = rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current

    val pillShape = remember { RoundedCornerShape(34.dp) }
    val indicatorShape = remember { RoundedCornerShape(27.dp) }

    val animPos = remember { Animatable(pagePosition.coerceIn(0f, (count - 1).toFloat())) }
    val pressAnim = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isSnapping by remember { mutableStateOf(false) }
    var dragJob by remember { mutableStateOf<Job?>(null) }
    var lastLiveIndex by remember { mutableStateOf(selectedIndex) }

    var barWidthPx by remember { mutableFloatStateOf(0f) }

    val padHPx = with(density) { 6.dp.toPx() }
    val gapPx = with(density) { 3.dp.toPx() }
    val tabWidthPx = ((barWidthPx - padHPx * 2) / count).coerceAtLeast(1f)
    val tabWidthDp = with(density) { tabWidthPx.toDp() }

    val accent = MiuixTheme.colorScheme.primary
    val surface = MiuixTheme.colorScheme.surface
    val onSurface = MiuixTheme.colorScheme.onSurface
    val summaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary

    // Sync indicator with HorizontalPager swipe position when not dragging/snapping.
    LaunchedEffect(pagePosition, isDragging, isSnapping) {
        if (!isDragging && !isSnapping) {
            animPos.snapTo(pagePosition.coerceIn(0f, (count - 1).toFloat()))
        }
    }

    fun finishDrag() {
        if (!isDragging) return
        isDragging = false
        isSnapping = true
        val target = animPos.value.roundToInt().coerceIn(0, count - 1)
        dragJob?.cancel()
        scope.launch {
            onItemClick(target)
            pressAnim.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 420f))
        }
        scope.launch {
            animPos.animateTo(
                target.toFloat(),
                spring(dampingRatio = 0.72f, stiffness = 460f, visibilityThreshold = 0.001f),
            )
            isSnapping = false
        }
    }

    val realGlass = glassEnabled && backdrop != null && isRuntimeShaderSupported()

    // 真·毛玻璃渲染参数：背景模糊 + 高饱和混色 + 3D 光源玻璃边缘高光
    val blurColors = BlurDefaults.blurColors(
        blendColors = listOf(
            BlendColorEntry(
                color = surface.copy(alpha = if (isDark) 0.28f else 0.36f),
                mode = BlurBlendMode.SrcOver,
            ),
        ),
        saturation = 1.45f,
        contrast = 1.06f,
        brightness = if (isDark) 0.02f else 0.03f,
    )
    val glassHighlight = remember(isDark) {
        Highlight(
            width = 1.2.dp,
            alpha = 0.95f,
            style = BloomStroke(
                color = Color.White.copy(alpha = if (isDark) 0.14f else 0.22f),
                innerBlurRadius = 4.dp,
                primaryLight = LightSource(
                    position = LightPosition(0.2f, -0.1f, -0.5f),
                    intensity = 0.9f,
                ),
                secondaryLight = LightSource(
                    position = LightPosition(0.85f, 1.15f, -0.45f),
                    intensity = 0.5f,
                ),
            ),
        )
    }

    val barBg = if (glassEnabled) {
        surface.copy(alpha = if (isDark) 0.58f else 0.64f)
    } else {
        surface.copy(alpha = 0.96f)
    }

    val barBorderBrush = if (glassEnabled) {
        Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.26f),
                    Color.White.copy(alpha = 0.07f),
                    accent.copy(alpha = 0.10f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color.White.copy(alpha = 0.35f),
                    accent.copy(alpha = 0.16f),
                )
            },
        )
    } else {
        Brush.verticalGradient(listOf(summaryColor.copy(alpha = 0.2f), summaryColor.copy(alpha = 0.2f)))
    }

    val sheenBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = if (glassEnabled) 0.10f else 0f),
                Color.Transparent,
            )
        } else {
            listOf(
                Color.White.copy(alpha = if (glassEnabled) 0.55f else 0f),
                Color.White.copy(alpha = if (glassEnabled) 0.05f else 0f),
            )
        },
        start = Offset(0f, 0f),
        end = Offset(600f, 600f),
    )

    val indicatorBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(accent.copy(alpha = 0.32f), accent.copy(alpha = 0.20f))
        } else {
            listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.14f))
        },
    )
    val indicatorBorder = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.45f else 0.90f),
            Color.White.copy(alpha = if (isDark) 0.12f else 0.30f),
        ),
    )

    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp)
            .padding(bottom = bottomInset + 12.dp),
    ) {
        val pillModifier: Modifier = if (realGlass && backdrop != null) {
            Modifier
                .textureBlur(
                    backdrop = backdrop,
                    shape = pillShape,
                    blurRadius = 28f,
                    colors = blurColors,
                    highlight = glassHighlight,
                    enabled = true,
                )
                .background(sheenBrush, pillShape)
        } else {
            Modifier
                .clip(pillShape)
                .background(barBg)
                .background(sheenBrush)
                .border(1.dp, barBorderBrush, pillShape)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat() }
                .then(pillModifier)
                .pointerInput(count) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragJob?.cancel()
                            isSnapping = false
                            isDragging = true
                            lastLiveIndex = animPos.value.roundToInt().coerceIn(0, count - 1)
                            dragJob = scope.launch {
                                pressAnim.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 520f))
                            }
                        },
                        onDragEnd = { finishDrag() },
                        onDragCancel = { finishDrag() },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val newPos = (animPos.value + dragAmount / tabWidthPx)
                                .coerceIn(0f, (count - 1).toFloat())
                            val liveIndex = newPos.roundToInt().coerceIn(0, count - 1)
                            dragJob = scope.launch {
                                animPos.snapTo(newPos)
                            }
                            if (liveIndex != lastLiveIndex) {
                                lastLiveIndex = liveIndex
                                onLiveDrag(liveIndex)
                            }
                        },
                    )
                },
        ) {
            // Floating liquid indicator capsule
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset {
                        val x = padHPx + animPos.value * tabWidthPx + gapPx
                        IntOffset(x = x.roundToInt(), y = 0)
                    }
                    .width((tabWidthDp - with(density) { (gapPx * 2).toDp() }).coerceAtLeast(24.dp))
                    .height(54.dp)
                    .graphicsLayer {
                        val p = pressAnim.value
                        scaleX = 1f + 0.06f * p
                        scaleY = 1f + 0.05f * p
                    }
                    .clip(indicatorShape)
                    .background(indicatorBrush)
                    .border(1.dp, indicatorBorder, indicatorShape),
            )

            // Tab items
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val itemColor = if (selected) accent else summaryColor
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                if (!isDragging) {
                                    onItemClick(index)
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            modifier = Modifier.size(22.dp),
                            tint = itemColor,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = itemColor,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
            }
        }
    }
}
