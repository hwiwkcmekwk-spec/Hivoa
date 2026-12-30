package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.GlassHighlightBottom
import com.example.ui.theme.GlassHighlightTop
import com.example.ui.theme.HivaTheme

/**
 * Tactile iOS 26 primary button with physics spring press, AGSL liquid sheen, and haptic sync.
 */
@Composable
fun LuxuryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 44.dp,
    containerColor: Color = HivaTheme.colors.accent,
    contentColor: Color = HivaTheme.colors.onAccent,
    gradientColors: List<Color>? = null,
    isLoading: Boolean = false,
    fontSize: TextUnit = 13.sp
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val interactionSource = remember { MutableInteractionSource() }

    val bgBrush = if (enabled) {
        if (gradientColors != null && gradientColors.size >= 2) {
            Brush.horizontalGradient(gradientColors)
        } else {
            Brush.verticalGradient(listOf(containerColor, containerColor))
        }
    } else {
        Brush.verticalGradient(listOf(paletteColors.surfaceElevated, paletteColors.surfaceElevated))
    }

    val actualContent = if (enabled) contentColor else AppleTextTertiary

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidSpringScale(interactionSource, pressedScale = 0.955f, enabled = enabled && !isLoading)
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(bgBrush)
            .then(
                if (enabled) {
                    Modifier.agslLiquidGlass(
                        tintColor = containerColor,
                        cornerRadius = 14.dp,
                        borderWidth = 0.6.dp,
                        interactiveTouch = false
                    )
                } else Modifier
            )
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                onClick = {
                    haptics.tap()
                    onClick()
                }
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(17.dp),
                strokeWidth = 2.dp,
                color = actualContent
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = actualContent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = text,
                    color = actualContent,
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Calm iOS tinted secondary pill button with spring rebound & micro-haptic tap.
 */
@Composable
fun LuxuryOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    accentColor: Color = HivaTheme.colors.accent,
    height: Dp = 44.dp,
    fontSize: TextUnit = 12.5.sp
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidSpringScale(interactionSource, pressedScale = 0.955f, enabled = enabled)
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) paletteColors.surfaceElevated else paletteColors.surface)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = accentColor.copy(alpha = 0.2f)),
                onClick = {
                    haptics.tap()
                    onClick()
                }
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accentColor else AppleTextTertiary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = text,
                color = if (enabled) AppleTextPrimary else AppleTextTertiary,
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LuxuryGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderWidth: Dp = 0.5.dp,
    borderColor: Color = HivaTheme.colors.separator,
    backgroundColor: Color = HivaTheme.colors.surface,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .border(
                borderWidth,
                Brush.verticalGradient(listOf(GlassHighlightTop.copy(alpha = 0.14f), borderColor, GlassHighlightBottom)),
                RoundedCornerShape(cornerRadius)
            ),
        color = backgroundColor,
        shape = RoundedCornerShape(cornerRadius)
    ) {
        content()
    }
}

@Composable
fun LuxuryBadge(
    text: String,
    modifier: Modifier = Modifier,
    accentColor: Color = HivaTheme.colors.accent,
    backgroundColor: Color = accentColor.copy(alpha = 0.14f)
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = accentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun LuxuryProtocolChip(
    protocol: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = HivaTheme.colors.accent
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val interactionSource = remember { MutableInteractionSource() }

    val bg by animateColorAsState(
        targetValue = if (isSelected) accentColor else paletteColors.surface,
        label = "iosChipBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (isSelected) Color.White else AppleTextSecondary,
        label = "iosChipText"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidSpringScale(interactionSource, pressedScale = 0.94f)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.2f)),
                onClick = {
                    haptics.tick()
                    onClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = protocol,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun AppleSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onClear: () -> Unit = { onValueChange("") }
) {
    val paletteColors = HivaTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                text = placeholder,
                color = AppleTextSecondary,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "جستجو",
                tint = AppleTextSecondary,
                modifier = Modifier.size(19.dp)
            )
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "پاک کردن جستجو",
                        tint = AppleTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            focusedContainerColor = paletteColors.surfaceElevated,
            unfocusedContainerColor = paletteColors.surface,
            focusedTextColor = AppleTextPrimary,
            unfocusedTextColor = AppleTextPrimary,
            cursorColor = paletteColors.accent
        ),
        modifier = modifier.fillMaxWidth()
    )
}
