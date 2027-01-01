package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import com.example.ui.theme.HivaFontFamily
import com.example.ui.theme.HivaMonoFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ProxyConfig
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.HivaTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Pure UI-side in-memory recorder of REAL ping readings per config ID.
 * Observes already-fetched ProxyConfig state without altering any repository or storage logic.
 */
object PingHistoryTracker {
    private const val MAX_SAMPLES = 12
    private val _history = MutableStateFlow<Map<String, List<Long>>>(emptyMap())
    val history: StateFlow<Map<String, List<Long>>> = _history.asStateFlow()

    fun observe(configs: List<ProxyConfig>) {
        if (configs.isEmpty()) {
            if (_history.value.isNotEmpty()) _history.value = emptyMap()
            return
        }
        val activeIds = configs.mapTo(HashSet(configs.size)) { it.id }
        var changed = false
        val updated = _history.value.toMutableMap()
        val iterator = updated.keys.iterator()
        while (iterator.hasNext()) {
            if (iterator.next() !in activeIds) {
                iterator.remove()
                changed = true
            }
        }
        configs.forEach { cfg ->
            if (cfg.isAlive && cfg.pingMs > 0) {
                val existing = updated[cfg.id].orEmpty()
                if (existing.isEmpty() || existing.last() != cfg.pingMs) {
                    val next = (existing + cfg.pingMs).takeLast(MAX_SAMPLES)
                    updated[cfg.id] = next
                    changed = true
                }
            }
        }
        if (changed) _history.value = updated
    }

    fun prune(activeIds: Set<String>) {
        val current = _history.value
        if (current.isEmpty()) return
        val filtered = current.filterKeys { it in activeIds }
        if (filtered.size != current.size) {
            _history.value = filtered
        }
    }
}

/**
 * Ultra-thin inline sparkline rendered cleanly inside each ConfigCard when alive.
 * Shows honest real ping history (or steady horizontal baseline for a single ping sample).
 */
@Composable
fun InlinePingSparkline(
    samples: List<Long>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (samples.isEmpty()) return

    val progress = remember(samples.size, samples.lastOrNull()) { Animatable(0f) }
    LaunchedEffect(samples.size, samples.lastOrNull()) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
    }

    Canvas(modifier = modifier.height(16.dp)) {
        val w = size.width
        val h = size.height
        val padY = 2.5.dp.toPx()
        val usableH = (h - padY * 2f).coerceAtLeast(1f)

        val points = if (samples.size == 1) {
            listOf(
                Offset(0f, h * 0.58f),
                Offset(w * 0.5f, h * 0.52f),
                Offset(w, h * 0.48f)
            )
        } else {
            val minV = samples.minOrNull()!!.toFloat()
            val maxV = samples.maxOrNull()!!.toFloat()
            val span = (maxV - minV).coerceAtLeast(15f)
            samples.mapIndexed { i, v ->
                val x = (i.toFloat() / (samples.size - 1).coerceAtLeast(1)) * w
                // Lower ping = higher visual quality line!
                val norm = 1f - ((v.toFloat() - minV) / span)
                val y = padY + (1f - norm) * usableH
                Offset(x, y)
            }
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }

        clipRect(right = w * progress.value) {
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        val last = points.last()
        if (progress.value > 0.85f) {
            drawCircle(color = accentColor, radius = 2.2.dp.toPx(), center = last)
        }
    }
}

data class SparklineServerPoint(
    val id: String,
    val label: String,
    val flag: String,
    val pingMs: Long
)

/**
 * Interactive scrubbable latency sparkline chart for NetworkDiagnosticScreen.
 * Drag across the chart to snap a floating Liquid Glass pill showing exact ping + server
 * with crisp mechanical haptic ticks on every data point.
 */
@Composable
fun InteractiveLatencySparkline(
    points: List<SparklineServerPoint>,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    var selectedIdx by remember { mutableIntStateOf(-1) }
    var chartWidthPx by remember { mutableStateOf(1f) }

    val lineProgress = remember(points.size) { Animatable(0f) }
    LaunchedEffect(points.size) {
        lineProgress.snapTo(0f)
        lineProgress.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
    }

    val safePoints = remember(points) {
        points.sortedBy { it.pingMs }.take(18)
    }

    if (safePoints.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(paletteColors.surfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "برای نمایش نمودار زنده حداقل ۲ سرور سالم تست کنید",
                color = AppleTextSecondary,
                fontSize = 11.5.sp
            )
        }
        return
    }

    val activePoint = safePoints.getOrNull(selectedIdx)
    val accent = when {
        activePoint == null -> paletteColors.accent
        activePoint.pingMs in 1..180 -> AppleGreen
        activePoint.pingMs in 181..380 -> AppleTeal
        else -> AppleOrange
    }

    fun updateSelection(xPos: Float) {
        val ratio = (xPos / chartWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val idx = (ratio * (safePoints.size - 1)).roundToInt().coerceIn(0, safePoints.lastIndex)
        if (idx != selectedIdx) {
            selectedIdx = idx
            haptics.tick()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(paletteColors.surfaceElevated)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "نمودار زنده تاخیر سرورها",
                color = AppleTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (activePoint != null) "${activePoint.flag} ${activePoint.pingMs} ms" else "لمس و اسکرول کنید",
                color = if (activePoint != null) accent else AppleTextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (activePoint != null) HivaMonoFontFamily else HivaFontFamily
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .onSizeChanged { sz ->
                        if (sz.width > 0) chartWidthPx = sz.width.toFloat()
                    }
                    .pointerInput(safePoints) {
                        detectTapGestures { offset ->
                            updateSelection(offset.x)
                        }
                    }
                    .pointerInput(safePoints) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                updateSelection(offset.x)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                updateSelection(change.position.x)
                            },
                            onDragEnd = { },
                            onDragCancel = { }
                        )
                    }
            ) {
                val w = size.width
                val h = size.height
                val topPad = 14.dp.toPx()
                val bottomPad = 12.dp.toPx()
                val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)

                val minPing = safePoints.minOf { it.pingMs }.toFloat()
                val maxPing = safePoints.maxOf { it.pingMs }.toFloat()
                val span = (maxPing - minPing).coerceAtLeast(25f)

                // Subtle horizontal guide hairlines
                for (i in 0..2) {
                    val gy = topPad + (usableH * i / 2f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.06f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 0.6.dp.toPx()
                    )
                }

                val coords = safePoints.mapIndexed { i, pt ->
                    val x = (i.toFloat() / (safePoints.size - 1)) * w
                    // Faster ping = higher peak
                    val norm = 1f - ((pt.pingMs.toFloat() - minPing) / span)
                    val y = topPad + (1f - norm) * usableH
                    Offset(x, y)
                }

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val mid = (prev.x + curr.x) / 2f
                        cubicTo(mid, prev.y, mid, curr.y, curr.x, curr.y)
                    }
                }
                val areaPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, h)
                    lineTo(coords.first().x, h)
                    close()
                }

                clipRect(right = w * lineProgress.value) {
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                paletteColors.accent.copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            startY = topPad,
                            endY = h
                        )
                    )
                    drawPath(
                        path = linePath,
                        brush = Brush.horizontalGradient(
                            listOf(AppleGreen, paletteColors.accent, AppleOrange)
                        ),
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Active scrubbing reticle & glowing node
                if (selectedIdx in coords.indices) {
                    val p = coords[selectedIdx]
                    drawLine(
                        color = accent.copy(alpha = 0.35f),
                        start = Offset(p.x, topPad - 6.dp.toPx()),
                        end = Offset(p.x, h),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawCircle(color = accent.copy(alpha = 0.24f), radius = 11.dp.toPx(), center = p)
                    drawCircle(color = accent, radius = 4.8.dp.toPx(), center = p)
                    drawCircle(color = Color.White, radius = 2.dp.toPx(), center = p)
                }
            }

            // Floating Liquid Glass Tooltip Pill
            if (activePoint != null) {
                val xFraction = (selectedIdx.toFloat() / (safePoints.size - 1)).coerceIn(0.12f, 0.88f)
                val offsetX = ((xFraction - 0.5f) * chartWidthPx * 0.45f).roundToInt()
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(offsetX, (-6).dp.roundToPx()) }
                        .clip(CircleShape)
                        .background(paletteColors.surface.copy(alpha = 0.92f))
                        .border(0.6.dp, accent.copy(alpha = 0.55f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = activePoint.flag, fontSize = 11.sp)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = activePoint.label.take(14),
                            color = AppleTextPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "${activePoint.pingMs}ms",
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = HivaMonoFontFamily
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "سریع‌ترین: ${safePoints.first().pingMs} ms",
                color = AppleGreen,
                fontSize = 10.sp,
                fontFamily = HivaMonoFontFamily
            )
            Text(
                text = "${safePoints.size} نود سالم",
                color = AppleTextSecondary,
                fontSize = 10.sp
            )
            Text(
                text = "کندترین: ${safePoints.last().pingMs} ms",
                color = AppleOrange,
                fontSize = 10.sp,
                fontFamily = HivaMonoFontFamily
            )
        }
    }
}
