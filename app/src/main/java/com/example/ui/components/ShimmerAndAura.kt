package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HivaTheme

/**
 * Smooth iOS-grade Liquid Shimmer overlay for loading placeholders.
 */
fun Modifier.liquidShimmer(
    baseAlpha: Float = 0.06f,
    highlightAlpha: Float = 0.16f
): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "liquidShimmer")
    val xShift by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1550, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )

    this.drawWithContent {
        drawContent()
        val startX = size.width * xShift
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = baseAlpha),
                    Color.White.copy(alpha = highlightAlpha),
                    Color.White.copy(alpha = baseAlpha)
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + size.width * 0.65f, size.height)
            )
        )
    }
}

/**
 * Calm pulsing status dot indicating live network / sync / online state.
 */
@Composable
fun BreathingStatusDot(
    color: Color,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier,
    isActive: Boolean = false
) {
    val scale: Float
    val alpha: Float
    if (isActive) {
        val transition = rememberInfiniteTransition(label = "breathingDot")
        val animatedScale by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 1.65f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "dotRingScale"
        )
        val animatedAlpha by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "dotRingAlpha"
        )
        scale = animatedScale
        alpha = animatedAlpha
    } else {
        scale = 1f
        alpha = 0f
    }

    Box(modifier = modifier.size(size * 2.1f), contentAlignment = Alignment.Center) {
        if (alpha > 0f) {
            Box(
                modifier = Modifier
                    .size(size)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Elegant Shimmer skeleton placeholder shown when IP telemetry or repos are loading.
 */
@Composable
fun IpStatusSkeleton(modifier: Modifier = Modifier) {
    val surface = HivaTheme.colors.surfaceElevated
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(surface)
            .liquidShimmer()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .width(118.dp)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                    )
                    Box(
                        modifier = Modifier
                            .width(86.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.White.copy(alpha = 0.06f))
        )
    }
}

/**
 * Compact Shimmer skeleton row shown while extracting config repositories.
 */
@Composable
fun ExtractingSkeletonStrip(modifier: Modifier = Modifier) {
    val surface = HivaTheme.colors.surface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(surface)
            .liquidShimmer(baseAlpha = 0.04f, highlightAlpha = 0.13f)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.08f))
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.09f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .height(9.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.06f))
            )
        }
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(24.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
        )
    }
}
