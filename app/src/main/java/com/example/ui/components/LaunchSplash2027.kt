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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
 * Refined Apple Keynote-grade Launch Splash (~1.35s, tap anywhere to skip).
 * Smooth light-beam launch blooms into the NEW titanium-and-sapphire Hiva Config squircle icon.
 */
@Composable
fun LaunchSplash2027(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val beamProgress = remember { Animatable(0f) }
    val rippleProgress = remember { Animatable(0f) }
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.76f) }
    val overlayAlpha = remember { Animatable(1f) }
    val overlayScale = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        launch {
            beamProgress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
        delay(380)
        launch {
            rippleProgress.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        }
        launch {
            logoAlpha.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
        }
        delay(620)
        launch {
            overlayScale.animateTo(1.04f, tween(280, easing = FastOutSlowInEasing))
        }
        overlayAlpha.animateTo(0f, tween(280, easing = LinearEasing))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha.value
                scaleX = overlayScale.value
                scaleY = overlayScale.value
            }
            .background(AppleBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.46f

            // Subtle sapphire ascent beam
            val bp = beamProgress.value
            if (bp < 0.99f) {
                val headY = size.height * 0.94f + (cy - size.height * 0.94f) * bp
                val tailY = (headY + size.height * 0.24f).coerceAtMost(size.height)
                val fade = (1f - bp * 0.55f).coerceIn(0f, 1f)
                drawLine(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.85f * fade), AppleBlue.copy(alpha = 0.5f * fade), Color.Transparent),
                        startY = headY,
                        endY = tailY
                    ),
                    start = Offset(cx, headY),
                    end = Offset(cx, tailY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Whisper-thin expanding crystal ring
            val rp = rippleProgress.value
            if (rp > 0f && rp < 1f) {
                val alpha = (1f - rp).coerceIn(0f, 1f)
                drawCircle(
                    color = AppleBlue.copy(alpha = 0.35f * alpha),
                    radius = size.width * 0.42f * rp,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4.dp.toPx())
                )
                drawCircle(
                    color = AppleTeal.copy(alpha = 0.22f * alpha),
                    radius = size.width * 0.30f * rp,
                    center = Offset(cx, cy),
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
                    .size(104.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .border(
                        0.8.dp,
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.06f))),
                        RoundedCornerShape(26.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.hiva_app_icon_ios),
                    contentDescription = "Hiva Config",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Hiva Config",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "iOS Edition • 2027",
                color = AppleTextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
