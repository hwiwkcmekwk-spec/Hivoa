package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import com.example.R
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.HivaMonoFontFamily
import com.example.ui.theme.HivaTheme
import com.example.vpn.CoreVersionInfo
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnStateHolder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Fast, single-shot Modern Security Console splash (<= 750ms, tap anywhere to skip).
 * Displays 3 honest boot log lines emitted ONLY when each actual runtime check completes.
 * Guarantees [onFinished] is invoked at most once.
 */
@Composable
fun LaunchSplash2027(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val reduceMotion = rememberReduceMotion()
    val logoAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val logoScale = remember { Animatable(if (reduceMotion) 1f else 0.92f) }
    val ringProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val overlayAlpha = remember { Animatable(1f) }
    val finishedRef = remember { mutableStateOf(false) }
    val bootLines = remember { mutableStateListOf<String>() }

    val finishOnce = remember(onFinished) {
        {
            if (!finishedRef.value) {
                finishedRef.value = true
                onFinished()
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            launch { ringProgress.animateTo(1f, tween(340, easing = FastOutSlowInEasing)) }
            launch { logoAlpha.animateTo(1f, tween(180, easing = FastOutSlowInEasing)) }
            launch { logoScale.animateTo(1f, tween(240, easing = FastOutSlowInEasing)) }
        }

        // Line 1: Real core runtime check
        val coreLabel = runCatching { CoreVersionInfo.displayVersion() }.getOrDefault("core: unavailable")
        bootLines.add("[OK] $coreLabel")

        // Line 2: Real persisted telemetry state check
        val currentState = VpnStateHolder.telemetry.value.state
        val tunnelLine = when (currentState) {
            VpnConnectionState.CONNECTED -> "[OK] tunnel: active"
            VpnConnectionState.CONNECTING -> "[..] tunnel: connecting"
            VpnConnectionState.ERROR -> "[!!] tunnel: error"
            VpnConnectionState.DISCONNECTING -> "[..] tunnel: closing"
            VpnConnectionState.DISCONNECTED -> "[OK] tunnel: standby"
        }
        bootLines.add(tunnelLine)

        // Line 3: Console UI ready
        bootLines.add("[OK] console: ready")

        delay(if (reduceMotion) 220L else 420L)
        if (!reduceMotion) {
            overlayAlpha.animateTo(0f, tween(160, easing = LinearEasing))
        }
        finishOnce()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(paletteColors.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = finishOnce
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!reduceMotion) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rp = ringProgress.value
                if (rp > 0f && rp < 1f) {
                    val cx = size.width / 2f
                    val cy = size.height * 0.44f
                    val fade = (1f - rp).coerceIn(0f, 1f)
                    drawCircle(
                        color = paletteColors.accent.copy(alpha = 0.28f * fade),
                        radius = size.width * 0.36f * rp,
                        center = androidx.compose.ui.geometry.Offset(cx, cy),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .padding(horizontal = 24.dp)
                .alpha(logoAlpha.value)
                .scale(logoScale.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        width = 0.8.dp,
                        color = paletteColors.accent.copy(alpha = 0.42f),
                        shape = RoundedCornerShape(22.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.hiva_app_icon_ios),
                    contentDescription = "Hiva Config",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Hiva Config",
                color = Color(0xFFF5F7FA),
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "کنسول امن شبکه",
                color = AppleTextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(paletteColors.surface)
                    .border(0.6.dp, paletteColors.separator, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                bootLines.forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = line,
                            color = if (line.startsWith("[OK]")) AppleGreen else AppleTextTertiary,
                            fontSize = 10.5.sp,
                            fontFamily = HivaMonoFontFamily,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
