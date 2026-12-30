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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.theme.HivaTheme
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight 60fps atmospheric digital hex-rain backdrop for the cyber profile vault.
 * Uses pure geometric glow pulses & cascading data packets so it stays silky smooth on all devices.
 */
@Composable
fun MatrixGlyphRainBackdrop(
    accentColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "matrixRain")
    val tick by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "matrixTick"
    )

    val columns = remember {
        listOf(
            RainStream(0.06f, 0.0f, 1.0f, 0.24f, 6),
            RainStream(0.14f, 0.42f, 1.3f, 0.19f, 5),
            RainStream(0.24f, 0.18f, 0.85f, 0.28f, 7),
            RainStream(0.35f, 0.65f, 1.15f, 0.21f, 5),
            RainStream(0.48f, 0.08f, 1.5f, 0.17f, 4),
            RainStream(0.59f, 0.51f, 0.9f, 0.26f, 6),
            RainStream(0.71f, 0.29f, 1.25f, 0.22f, 5),
            RainStream(0.81f, 0.77f, 1.05f, 0.25f, 7),
            RainStream(0.92f, 0.35f, 1.4f, 0.20f, 5)
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Subtle atmospheric tactical grid lines
        val gridSpacing = 38.dp.toPx()
        val gridColor = accentColor.copy(alpha = 0.045f)
        var gx = 0f
        while (gx < w) {
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 0.7.dp.toPx())
            gx += gridSpacing
        }
        var gy = 0f
        while (gy < h) {
            drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 0.7.dp.toPx())
            gy += gridSpacing
        }

        // Top ambient holographic spotlight
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.18f),
                    secondaryColor.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.14f),
                radius = w * 0.78f
            ),
            radius = w * 0.78f,
            center = Offset(w * 0.5f, h * 0.14f)
        )

        // Cascading digital packet streams
        columns.forEachIndexed { idx, stream ->
            val x = w * stream.xFraction
            val progress = (stream.offset + tick * stream.speed) % 1f
            val headY = (progress * (1f + stream.length)) * h - (stream.length * h * 0.25f)
            val tailH = h * stream.length
            val colColor = if (idx % 2 == 0) accentColor else secondaryColor

            // Trail beam
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        colColor.copy(alpha = 0.08f),
                        colColor.copy(alpha = 0.28f)
                    ),
                    startY = headY - tailH,
                    endY = headY
                ),
                start = Offset(x, headY - tailH),
                end = Offset(x, headY),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Segmented encrypted bit ticks along trail
            for (bit in 0 until stream.bits) {
                val frac = bit.toFloat() / stream.bits
                val by = headY - frac * tailH * 0.85f
                if (by in -10f..(h + 10f)) {
                    val alpha = (1f - frac) * 0.42f
                    val bw = if ((bit + idx) % 3 == 0) 6.dp.toPx() else 3.5.dp.toPx()
                    drawLine(
                        color = colColor.copy(alpha = alpha),
                        start = Offset(x - bw / 2f, by),
                        end = Offset(x + bw / 2f, by),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Glowing packet head
            if (headY in 0f..h) {
                drawCircle(
                    color = colColor.copy(alpha = 0.30f),
                    radius = 5.5.dp.toPx(),
                    center = Offset(x, headY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = 1.6.dp.toPx(),
                    center = Offset(x, headY)
                )
            }
        }
    }
}

private data class RainStream(
    val xFraction: Float,
    val offset: Float,
    val speed: Float,
    val length: Float,
    val bits: Int
)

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
    val infiniteTransition = rememberInfiniteTransition(label = "holoPassMotion")

    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "holoOrbit"
    )
    val counterAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "holoCounterOrbit"
    )
    val foilShift by infiniteTransition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "holoFoil"
    )
    val scanY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "holoScanY"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "holoPulse"
    )
    val floatBob by infiniteTransition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "holoBob"
    )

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

            // Subtle sweeping CRT laser scanline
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
                        text = if (isTunnelLive) "TUNNEL // LIVE" else "ZERO-TRUST // PASS",
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.8.sp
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
                        fontFamily = FontFamily.Monospace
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
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "ENCRYPTED CORE • SING-BOX 1.12",
                    color = paletteColors.secondaryAccent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.1.sp
                )
            }

            // Copyable Real SHA-256 Identity Strip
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
                        text = "SHA-256 IDENTITY",
                        color = AppleTextTertiary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = fingerprintShort,
                        color = if (isFingerprintCopied) AppleGreen else AppleTextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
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
                        contentDescription = if (copied) "کپی شد" else "کپی اثر انگشت",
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
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    var scanCycle by remember { mutableIntStateOf(0) }
    var visibleChars by remember(lines, scanCycle) { mutableIntStateOf(0) }
    var cursorVisible by remember { mutableStateOf(true) }

    val fullText = remember(lines) { lines.joinToString("\n") }

    LaunchedEffect(fullText, scanCycle) {
        visibleChars = 0
        val step = 2
        while (visibleChars < fullText.length) {
            visibleChars = (visibleChars + step).coerceAtMost(fullText.length)
            delay(18L)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            cursorVisible = !cursorVisible
            delay(520L)
        }
    }

    val shown = remember(fullText, visibleChars) {
        fullText.take(visibleChars)
    }

    val statusTint = if (isTunnelLive) AppleGreen else AppleTeal

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF05080D),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 0.8.dp,
                color = statusTint.copy(alpha = 0.28f),
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Terminal window title bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.04f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(AppleRed.copy(alpha = 0.85f)))
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(AppleOrange.copy(alpha = 0.85f)))
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(AppleGreen.copy(alpha = 0.85f)))
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = statusTint,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "hiva@ops:~# status",
                        color = AppleTextSecondary,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Tappable replay / rescan chip with >=48dp interactive target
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
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                        .testTag("profile_terminal_rescan"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "اسکن مجدد",
                        tint = statusTint,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "SCAN",
                        color = statusTint,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Console body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = shown + if (cursorVisible) " █" else "  ",
                    color = AppleGreen,
                    fontSize = 11.sp,
                    lineHeight = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium
                )
            }
        }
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
            fontFamily = FontFamily.Monospace,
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
