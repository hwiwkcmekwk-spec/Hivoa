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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppleBackground
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Fast, single-shot Launch Splash (<= 700ms total, tap anywhere to skip).
 * Guarantees [onFinished] is invoked at most once.
 */
@Composable
fun LaunchSplash2027(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rippleProgress = remember { Animatable(0f) }
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.84f) }
    val overlayAlpha = remember { Animatable(1f) }
    val finishedRef = remember { mutableStateOf(false) }

    val finishOnce = remember(onFinished) {
        {
            if (!finishedRef.value) {
                finishedRef.value = true
                onFinished()
            }
        }
    }

    LaunchedEffect(Unit) {
        launch { rippleProgress.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        launch { logoAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
        launch { logoScale.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
        delay(480L)
        overlayAlpha.animateTo(0f, tween(180, easing = LinearEasing))
        finishOnce()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(AppleBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = finishOnce
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rp = rippleProgress.value
            if (rp > 0f && rp < 1f) {
                val cx = size.width / 2f
                val cy = size.height * 0.46f
                val alpha = (1f - rp).coerceIn(0f, 1f)
                drawCircle(
                    color = AppleBlue.copy(alpha = 0.35f * alpha),
                    radius = size.width * 0.40f * rp,
                    center = androidx.compose.ui.geometry.Offset(cx, cy),
                    style = Stroke(width = 1.4.dp.toPx())
                )
                drawCircle(
                    color = AppleTeal.copy(alpha = 0.22f * alpha),
                    radius = size.width * 0.28f * rp,
                    center = androidx.compose.ui.geometry.Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        Column(
            modifier = Modifier
                .graphicsLayer { translationY = -18.dp.toPx() }
                .alpha(logoAlpha.value)
                .scale(logoScale.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        0.8.dp,
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.06f))),
                        RoundedCornerShape(24.dp)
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
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "کلاینت VPN",
                color = AppleTextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
