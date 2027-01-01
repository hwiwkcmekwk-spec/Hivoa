package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.HivaMonoFontFamily
import com.example.ui.theme.HivaTheme
import com.example.vpn.CoreLogBuffer
import com.example.vpn.CoreLogLevel
import com.example.vpn.CoreVersionInfo
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * Calm OLED-first Modern Security Console backdrop with subtle low-alpha
 * blueprint grid ticks near screen edges only (zero idle animations or clutter).
 */
@Composable
fun MatrixGlyphRainBackdrop(
    accentColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val spacing = 36.dp.toPx()
                val topEdgeH = (h * 0.22f).coerceAtLeast(1f)
                val bottomEdgeStart = h * 0.80f
                val gridLineColor = Color.White.copy(alpha = 0.032f)
                val accentGlow = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.10f),
                        secondaryColor.copy(alpha = 0.02f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.06f),
                    radius = w * 0.85f
                )
                onDrawBehind {
                    drawRect(brush = accentGlow)

                    // Subtle blueprint grid strictly near top edge
                    var gx = 0f
                    while (gx <= w) {
                        drawLine(
                            color = gridLineColor,
                            start = Offset(gx, 0f),
                            end = Offset(gx, topEdgeH),
                            strokeWidth = 0.6.dp.toPx()
                        )
                        gx += spacing
                    }
                    var gy = spacing
                    while (gy <= topEdgeH) {
                        val fade = (1f - (gy / topEdgeH)).coerceIn(0f, 1f)
                        drawLine(
                            color = Color.White.copy(alpha = 0.035f * fade),
                            start = Offset(0f, gy),
                            end = Offset(w, gy),
                            strokeWidth = 0.6.dp.toPx()
                        )
                        gy += spacing
                    }

                    // Subtle blueprint grid strictly near bottom edge
                    val bottomH = (h - bottomEdgeStart).coerceAtLeast(1f)
                    var bx = 0f
                    while (bx <= w) {
                        drawLine(
                            color = gridLineColor,
                            start = Offset(bx, bottomEdgeStart),
                            end = Offset(bx, h),
                            strokeWidth = 0.6.dp.toPx()
                        )
                        bx += spacing
                    }
                    var by = bottomEdgeStart
                    while (by <= h) {
                        val fade = ((by - bottomEdgeStart) / bottomH).coerceIn(0f, 1f)
                        drawLine(
                            color = Color.White.copy(alpha = 0.028f * fade),
                            start = Offset(0f, by),
                            end = Offset(w, by),
                            strokeWidth = 0.6.dp.toPx()
                        )
                        by += spacing
                    }
                }
            }
    )
}

/**
 * Draws crisp aerospace / cybersecurity targeting corner brackets around a card.
 */
fun DrawScope.drawHudCorners(
    color: Color,
    cornerLength: Dp = 14.dp,
    strokeWidth: Dp = 1.8.dp
) {
    val len = cornerLength.toPx()
    val sw = strokeWidth.toPx()
    val w = size.width
    val h = size.height
    val inset = sw / 2f

    // Top-left
    drawLine(color, Offset(inset, inset), Offset(len, inset), sw, StrokeCap.Square)
    drawLine(color, Offset(inset, inset), Offset(inset, len), sw, StrokeCap.Square)
    // Top-right
    drawLine(color, Offset(w - len, inset), Offset(w - inset, inset), sw, StrokeCap.Square)
    drawLine(color, Offset(w - inset, inset), Offset(w - inset, len), sw, StrokeCap.Square)
    // Bottom-left
    drawLine(color, Offset(inset, h - len), Offset(inset, h - inset), sw, StrokeCap.Square)
    drawLine(color, Offset(inset, h - inset), Offset(len, h - inset), sw, StrokeCap.Square)
    // Bottom-right
    drawLine(color, Offset(w - inset, h - len), Offset(w - inset, h - inset), sw, StrokeCap.Square)
    drawLine(color, Offset(w - len, h - inset), Offset(w - inset, h - inset), sw, StrokeCap.Square)
}

/**
 * Centerpiece 3D Holographic Security Pass / Operator ID Card.
 * Features rotating cryptographic orbital rings around the app emblem,
 * holographic foil sweep, CRT scanline shimmer, corner HUD reticles,
 * and copyable real SHA-256 fingerprint.
 */
@Composable
fun HolographicBadgeCard(
    versionName: String,
    versionCode: Int,
    fingerprintShort: String,
    isTunnelLive: Boolean,
    isFingerprintCopied: Boolean,
    onCopyFingerprint: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val orbitAngle: Float
    val counterAngle: Float
    val foilShift: Float
    val scanY: Float
    val pulse: Float
    val floatBob: Float
    if (isTunnelLive) {
        val infiniteTransition = rememberInfiniteTransition(label = "holoPassMotion")
        val aOrbit by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
            label = "holoOrbit"
        )
        val aCounter by infiniteTransition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
            label = "holoCounterOrbit"
        )
        val aPulse by infiniteTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "holoPulse"
        )
        orbitAngle = aOrbit
        counterAngle = aCounter
        foilShift = 0.5f
        scanY = -1f
        pulse = aPulse
        floatBob = 0f
    } else {
        orbitAngle = 0f
        counterAngle = 0f
        foilShift = 0.5f
        scanY = -1f
        pulse = 1f
        floatBob = 0f
    }

    val statusColor = if (isTunnelLive) AppleGreen else paletteColors.accent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .gyroMetallicSheen(
                sheenColor = if (isTunnelLive) AppleGreen else paletteColors.sheenColor,
                cornerRadius = 26.dp,
                intensity = 0.28f
            )
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        paletteColors.surface.copy(alpha = 0.95f),
                        paletteColors.background.copy(alpha = 0.92f),
                        paletteColors.surfaceElevated.copy(alpha = 0.88f)
                    )
                )
            )
            .border(
                width = 0.9.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        statusColor.copy(alpha = 0.65f),
                        Color.White.copy(alpha = 0.14f),
                        paletteColors.secondaryAccent.copy(alpha = 0.50f)
                    )
                ),
                shape = RoundedCornerShape(26.dp)
            )
    ) {
        // Holographic foil gradient sweep + scanline + corner HUD reticles
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height

            // Iridescent holographic diagonal foil sweep
            val sx = w * foilShift
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        paletteColors.accent.copy(alpha = 0.08f),
                        paletteColors.secondaryAccent.copy(alpha = 0.11f),
                        Color(0xFFBF5AF2).copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    start = Offset(sx - w * 0.45f, 0f),
                    end = Offset(sx + w * 0.15f, h)
                )
            )

            // Subtle sweeping CRT laser scanline (active tunnel only)
            if (scanY >= 0f) {
                val ly = h * scanY
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            statusColor.copy(alpha = 0.36f),
                            Color.White.copy(alpha = 0.45f),
                            statusColor.copy(alpha = 0.36f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(0f, ly),
                    end = Offset(w, ly),
                    strokeWidth = 1.2.dp.toPx()
                )
            }

            drawHudCorners(
                color = statusColor.copy(alpha = 0.82f),
                cornerLength = 16.dp,
                strokeWidth = 2.dp
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Classified Metadata Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .graphicsLayer {
                                scaleX = pulse
                                scaleY = pulse
                            }
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = if (isTunnelLive) "تونل فعال" else "آماده اتصال",
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "v$versionName • #$versionCode",
                        color = AppleTextPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = HivaMonoFontFamily
                    )
                }
            }

            // Rotating Dual-Ring Emblem Core
            Box(
                modifier = Modifier.size(148.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val outerR = size.minDimension / 2f - 4.dp.toPx()
                    val innerR = outerR - 11.dp.toPx()

                    // Radial glow aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                statusColor.copy(alpha = 0.30f),
                                paletteColors.secondaryAccent.copy(alpha = 0.09f),
                                Color.Transparent
                            ),
                            center = c,
                            radius = outerR * pulse
                        ),
                        radius = outerR * pulse,
                        center = c
                    )

                    // Outer dashed radar ring
                    rotate(orbitAngle, pivot = c) {
                        drawCircle(
                            color = statusColor.copy(alpha = 0.45f),
                            radius = outerR,
                            center = c,
                            style = Stroke(
                                width = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                            )
                        )
                        val r = Math.toRadians(28.0)
                        drawCircle(
                            color = Color.White,
                            radius = 2.6.dp.toPx(),
                            center = Offset(c.x + cos(r).toFloat() * outerR, c.y + sin(r).toFloat() * outerR)
                        )
                    }

                    // Counter-rotating precision arc
                    rotate(counterAngle, pivot = c) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    paletteColors.secondaryAccent.copy(alpha = 0.7f),
                                    statusColor
                                ),
                                center = c
                            ),
                            startAngle = 0f,
                            sweepAngle = 115f,
                            useCenter = false,
                            topLeft = Offset(c.x - innerR, c.y - innerR),
                            size = Size(innerR * 2f, innerR * 2f),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = statusColor.copy(alpha = 0.38f),
                            startAngle = 180f,
                            sweepAngle = 55f,
                            useCenter = false,
                            topLeft = Offset(c.x - innerR, c.y - innerR),
                            size = Size(innerR * 2f, innerR * 2f),
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                // Squircle emblem floating inside orbital rings
                Box(
                    modifier = Modifier
                        .size(94.dp)
                        .graphicsLayer { translationY = floatBob }
                        .clip(RoundedCornerShape(24.dp))
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.5f), statusColor.copy(alpha = 0.5f))
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.hiva_app_icon_ios),
                        contentDescription = "Hiva Config",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Brand Name & Elite Role
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "HIVA CONFIG",
                    color = AppleTextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = HivaMonoFontFamily,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = CoreVersionInfo.displayVersion(),
                    color = paletteColors.secondaryAccent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = HivaMonoFontFamily,
                    letterSpacing = 0.8.sp
                )
            }

            // Copyable honest version / build metadata strip
            val fpInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .liquidSpringScale(fpInteraction, pressedScale = 0.97f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(paletteColors.background.copy(alpha = 0.65f))
                    .border(
                        width = 0.6.dp,
                        color = if (isFingerprintCopied) AppleGreen.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable(
                        interactionSource = fpInteraction,
                        indication = ripple(color = statusColor.copy(alpha = 0.2f)),
                        onClick = {
                            haptics.confirm()
                            onCopyFingerprint()
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("profile_fingerprint_copy"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "اطلاعات نسخه و هسته",
                        color = AppleTextTertiary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = fingerprintShort,
                        color = if (isFingerprintCopied) AppleGreen else AppleTextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = HivaMonoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AnimatedContent(
                    targetState = isFingerprintCopied,
                    transitionSpec = {
                        (fadeIn(tween(140)) + scaleIn(initialScale = 0.72f))
                            .togetherWith(fadeOut(tween(120)))
                    },
                    label = "fpCopyTick"
                ) { copied ->
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = if (copied) "کپی شد" else "کپی اطلاعات نسخه",
                        tint = if (copied) AppleGreen else AppleTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Authentic live typewriter cyber-ops console displaying 100% real runtime telemetry.
 */
@Composable
fun LiveOpsTerminalCard(
    lines: List<String>,
    isTunnelLive: Boolean,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    var showCoreLogs by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    val liveLogs by CoreLogBuffer.entries.collectAsState()
    var frozenLogs by remember { mutableStateOf(liveLogs) }
    if (!isPaused) {
        frozenLogs = liveLogs
    }
    var scanCycle by remember { mutableIntStateOf(0) }
    val fullText = remember(lines) { lines.joinToString("\n") }
    val statusTint = if (isTunnelLive) AppleGreen else paletteColors.accent

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = paletteColors.background,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 0.8.dp,
                color = statusTint.copy(alpha = 0.28f),
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.04f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = statusTint,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "کنسول هسته",
                        color = AppleTextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ConsoleTabPill(
                        label = "وضعیت",
                        selected = !showCoreLogs,
                        accent = statusTint,
                        onClick = {
                            haptics.tick()
                            showCoreLogs = false
                        },
                        testTag = "console_tab_status"
                    )
                    ConsoleTabPill(
                        label = "لاگ (${liveLogs.size})",
                        selected = showCoreLogs,
                        accent = statusTint,
                        onClick = {
                            haptics.tick()
                            showCoreLogs = true
                        },
                        testTag = "console_tab_logs"
                    )
                }
            }

            if (!showCoreLogs) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = fullText,
                        color = if (isTunnelLive) AppleGreen else AppleTextPrimary,
                        fontSize = 11.sp,
                        lineHeight = 18.sp,
                        fontFamily = HivaMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                        textAlign = TextAlign.Left,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        val rescanInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(statusTint.copy(alpha = 0.14f))
                                .clickable(
                                    interactionSource = rescanInteraction,
                                    indication = ripple(color = statusTint.copy(alpha = 0.25f)),
                                    onClick = {
                                        haptics.tick()
                                        scanCycle++
                                        onRescan()
                                    }
                                )
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .testTag("profile_terminal_rescan"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "بروزرسانی وضعیت",
                                tint = statusTint,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "بروزرسانی",
                                color = statusTint,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                val displayedLogs = frozenLogs.takeLast(60).asReversed()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPaused) "متوقف‌شده" else "دریافت زنده",
                            color = if (isPaused) AppleOrange else AppleTextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            ConsoleActionIcon(
                                icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (isPaused) "ادامه لاگ" else "توقف لاگ",
                                tint = if (isPaused) AppleGreen else AppleTextSecondary,
                                onClick = {
                                    haptics.tick()
                                    isPaused = !isPaused
                                    if (!isPaused) frozenLogs = liveLogs
                                },
                                testTag = "console_logs_pause"
                            )
                            ConsoleActionIcon(
                                icon = Icons.Rounded.ContentCopy,
                                contentDescription = "کپی لاگ هسته",
                                tint = AppleTextSecondary,
                                onClick = {
                                    val text = CoreLogBuffer.exportText()
                                    if (text.isNotEmpty()) {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Hiva Core Logs", text))
                                        Toast.makeText(context, "لاگ هسته کپی شد", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "لاگی برای کپی وجود ندارد", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                testTag = "console_logs_copy"
                            )
                            ConsoleActionIcon(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "پاک‌سازی لاگ",
                                tint = AppleRed,
                                onClick = {
                                    haptics.confirm()
                                    CoreLogBuffer.clear()
                                    frozenLogs = emptyList()
                                },
                                testTag = "console_logs_clear"
                            )
                        }
                    }

                    if (displayedLogs.isEmpty()) {
                        Text(
                            text = "هنوز رویدادی از هسته ثبت نشده است.",
                            color = AppleTextTertiary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(176.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            displayedLogs.forEach { entry ->
                                val levelColor = when (entry.level) {
                                    CoreLogLevel.OK -> AppleGreen
                                    CoreLogLevel.WARN -> AppleOrange
                                    CoreLogLevel.ERROR -> AppleRed
                                    CoreLogLevel.INFO -> AppleTeal
                                }
                                Text(
                                    text = "${entry.formattedTime} [${entry.tag}] ${entry.message}",
                                    color = levelColor,
                                    fontSize = 10.sp,
                                    lineHeight = 15.sp,
                                    fontFamily = HivaMonoFontFamily,
                                    style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                                    textAlign = TextAlign.Left,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleTabPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(if (selected) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f))
            .border(
                width = 0.6.dp,
                color = if (selected) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = accent.copy(alpha = 0.25f)),
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) accent else AppleTextSecondary,
            fontSize = 9.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun ConsoleActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = tint.copy(alpha = 0.25f)),
                onClick = onClick
            )
            .padding(6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
    }
}

/**
 * Compact glass bento telemetry tile showing real live numbers.
 */
@Composable
fun CyberBentoStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(paletteColors.surface.copy(alpha = 0.88f))
            .border(0.7.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value,
            color = accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            fontFamily = HivaMonoFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            color = AppleTextSecondary,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
