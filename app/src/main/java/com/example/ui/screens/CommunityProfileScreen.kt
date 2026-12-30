package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.gyroMetallicSheen
import com.example.ui.components.liquidSpringScale
import com.example.ui.components.rememberLuxuryHaptics
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.HivaPalette
import com.example.ui.theme.HivaTheme
import com.example.ui.theme.HivaThemeStore
import com.example.ui.theme.RubikaAppleGreen
import com.example.ui.theme.RubikaAppleRuby
import com.example.ui.theme.TelegramAppleBlue
import kotlinx.coroutines.delay

/**
 * Pure Apple iOS Settings / Profile Aesthetic (2027 Edition)
 * - Clean Large Title "پروفایل"
 * - Centered NEW Hiva Config squircle emblem with Gyroscope metallic parallax sheen
 * - Official animated Telegram & interlocking green+ruby Rubika icons
 * - Minimal OLED Luxury Palette Switcher (Sapphire / Emerald / Titanium) with haptics
 */
@Composable
fun CommunityProfileScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = rememberLuxuryHaptics()
    val paletteColors = HivaTheme.colors
    val selectedPalette by HivaThemeStore.palette.collectAsState()
    var copiedKey by remember { mutableStateOf<String?>(null) }
    var showHero by remember { mutableStateOf(false) }
    var showCard by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showHero = true
        delay(100)
        showCard = true
    }

    LaunchedEffect(copiedKey) {
        if (copiedKey != null) {
            delay(1800)
            copiedKey = null
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "iosProfileMotion")
    val breath by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iosBreath"
    )
    val floatBob by infiniteTransition.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iosBob"
    )
    val planeTilt by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iosPlaneTilt"
    )
    val rubikaTilt by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iosRubikaTilt"
    )
    val shimmerX by infiniteTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "iosShimmer"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 116.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "پروفایل",
                color = AppleTextPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp
            )
        }

        Spacer(modifier = Modifier.height(30.dp))

        // 1. Centered Hiva Config Squircle Emblem with Gyroscope Metallic Sheen
        AnimatedVisibility(
            visible = showHero,
            enter = fadeIn(tween(380)) + scaleIn(
                initialScale = 0.86f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)
            )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(144.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    paletteColors.accent.copy(alpha = 0.25f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = (size.minDimension / 2f) * breath
                            ),
                            radius = (size.minDimension / 2f) * breath,
                            center = Offset(size.width / 2f, size.height / 2f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .graphicsLayer {
                                translationY = floatBob * 1.4f
                            }
                            .clip(RoundedCornerShape(28.dp))
                            .gyroMetallicSheen(
                                sheenColor = paletteColors.sheenColor,
                                cornerRadius = 28.dp,
                                intensity = 0.28f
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

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Hiva Config",
                    color = AppleTextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "نسخه ۱.۱ • ۲۰۲۷",
                    color = AppleTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        // 2. Inset Grouped Card: Official Animated Telegram, Rubika, Admin
        AnimatedVisibility(
            visible = showCard,
            enter = fadeIn(tween(340)) + slideInVertically(
                initialOffsetY = { it / 6 },
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column {
                    Text(
                        text = "راه‌های ارتباطی رسمی",
                        color = AppleTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = paletteColors.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            IosContactRow(
                                title = "کانال تلگرام",
                                handle = "@By_Hiva",
                                handleColor = TelegramAppleBlue,
                                isCopied = copiedKey == "tg_channel",
                                testTag = "profile_telegram_channel_row",
                                iconContent = {
                                    AnimatedTelegramSquircle(
                                        topColor = Color(0xFF37AEE2),
                                        bottomColor = Color(0xFF1E96C8),
                                        tiltDeg = planeTilt,
                                        bobPx = floatBob
                                    )
                                },
                                onCopy = {
                                    haptics.confirm()
                                    copyHandle(context, "@By_Hiva")
                                    copiedKey = "tg_channel"
                                },
                                onClick = {
                                    haptics.tap()
                                    openDeepLink(context, "tg://resolve?domain=By_Hiva", "https://t.me/By_Hiva")
                                }
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(start = 74.dp),
                                thickness = 0.5.dp,
                                color = paletteColors.separator
                            )

                            IosContactRow(
                                title = "کانال روبیکا",
                                handle = "@By_Hiva",
                                handleColor = RubikaAppleGreen,
                                isCopied = copiedKey == "rubika_channel",
                                testTag = "profile_rubika_channel_row",
                                iconContent = {
                                    AnimatedRubikaSquircle(
                                        breath = breath,
                                        tiltDeg = rubikaTilt,
                                        bobPx = -floatBob * 0.85f,
                                        shimmerX = shimmerX
                                    )
                                },
                                onCopy = {
                                    haptics.confirm()
                                    copyHandle(context, "@By_Hiva")
                                    copiedKey = "rubika_channel"
                                },
                                onClick = {
                                    haptics.tap()
                                    openDeepLink(context, "rubika://c/By_Hiva", "https://rubika.ir/By_Hiva")
                                }
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(start = 74.dp),
                                thickness = 0.5.dp,
                                color = paletteColors.separator
                            )

                            IosContactRow(
                                title = "ادمین و پشتیبانی",
                                handle = "@HKuRmAnJ",
                                handleColor = paletteColors.accent,
                                isCopied = copiedKey == "tg_admin",
                                testTag = "profile_telegram_admin_row",
                                iconContent = {
                                    AnimatedTelegramSquircle(
                                        topColor = Color(0xFF0A84FF),
                                        bottomColor = Color(0xFF30D158),
                                        tiltDeg = -planeTilt * 0.8f,
                                        bobPx = floatBob * 0.7f,
                                        showOnlineDot = true,
                                        dotScale = breath
                                    )
                                },
                                onCopy = {
                                    haptics.confirm()
                                    copyHandle(context, "@HKuRmAnJ")
                                    copiedKey = "tg_admin"
                                },
                                onClick = {
                                    haptics.tap()
                                    openDeepLink(context, "tg://resolve?domain=HKuRmAnJ", "https://t.me/HKuRmAnJ")
                                }
                            )
                        }
                    }
                }

                // 3. Minimal OLED Luxury Palette Switcher
                Column {
                    Text(
                        text = "پالت ظاهری OLED",
                        color = AppleTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = paletteColors.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, paletteColors.separator, RoundedCornerShape(20.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HivaPalette.entries.forEach { pal ->
                                val active = selectedPalette == pal
                                val palInteraction = remember { MutableInteractionSource() }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .liquidSpringScale(palInteraction, pressedScale = 0.94f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (active) paletteColors.surfaceElevated else Color.Transparent
                                        )
                                        .border(
                                            width = if (active) 1.dp else 0.5.dp,
                                            color = if (active) pal.swatchPrimary.copy(alpha = 0.7f) else paletteColors.separator.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable(
                                            interactionSource = palInteraction,
                                            indication = null,
                                            onClick = {
                                                if (selectedPalette != pal) {
                                                    haptics.confirm()
                                                    HivaThemeStore.select(context, pal)
                                                }
                                            }
                                        )
                                        .padding(vertical = 10.dp, horizontal = 6.dp)
                                        .testTag("palette_${pal.id}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(pal.swatchBg)
                                            .border(2.dp, pal.swatchPrimary, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (active) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "فعال",
                                                tint = pal.swatchPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = pal.title,
                                        color = if (active) AppleTextPrimary else AppleTextSecondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = pal.subtitle,
                                        color = AppleTextTertiary,
                                        fontSize = 9.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        Text(
            text = "Hiva Config • v1.1",
            color = AppleTextTertiary,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun IosContactRow(
    title: String,
    handle: String,
    handleColor: Color,
    isCopied: Boolean,
    testTag: String,
    iconContent: @Composable () -> Unit,
    onCopy: () -> Unit,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidSpringScale(interactionSource, pressedScale = 0.98f)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = handleColor.copy(alpha = 0.14f)),
                onClick = onClick
            )
            .padding(start = 16.dp, end = 6.dp, top = 11.dp, bottom = 11.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        iconContent()

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = AppleTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Text(
                text = handle,
                color = handleColor,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }

        IconButton(
            onClick = onCopy,
            modifier = Modifier
                .size(48.dp)
                .testTag("${testTag}_copy")
        ) {
            AnimatedContent(
                targetState = isCopied,
                transitionSpec = {
                    (fadeIn(tween(160)) + scaleIn(initialScale = 0.72f))
                        .togetherWith(fadeOut(tween(120)))
                },
                label = "iosCopyTick"
            ) { copied ->
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = if (copied) "کپی شد" else "کپی آیدی",
                    tint = if (copied) AppleGreen else AppleTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Icon(
            imageVector = Icons.Rounded.ArrowBackIosNew,
            contentDescription = null,
            tint = AppleTextTertiary,
            modifier = Modifier
                .padding(end = 10.dp)
                .size(13.dp)
        )
    }
}

@Composable
private fun AnimatedTelegramSquircle(
    topColor: Color,
    bottomColor: Color,
    tiltDeg: Float,
    bobPx: Float,
    showOnlineDot: Boolean = false,
    dotScale: Float = 1f
) {
    val surfaceColor = HivaTheme.colors.surface
    Box(modifier = Modifier.size(44.dp)) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(topColor, bottomColor))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_telegram_plane),
                contentDescription = "Telegram",
                tint = Color.White,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        translationY = bobPx
                        rotationZ = tiltDeg
                    }
            )
        }
        if (showOnlineDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .scale(dotScale)
                    .clip(CircleShape)
                    .background(surfaceColor)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(AppleGreen)
            )
        }
    }
}

@Composable
private fun AnimatedRubikaSquircle(
    breath: Float,
    tiltDeg: Float,
    bobPx: Float,
    shimmerX: Float
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .graphicsLayer {
                translationY = bobPx * 0.6f
                rotationZ = tiltDeg * 0.65f
                scaleX = 0.96f + (breath - 0.96f) * 0.7f
                scaleY = 0.96f + (breath - 0.96f) * 0.7f
            }
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(
                0.7.dp,
                Brush.linearGradient(listOf(RubikaAppleGreen.copy(alpha = 0.45f), RubikaAppleRuby.copy(alpha = 0.45f))),
                RoundedCornerShape(12.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_rubika_badge_ios),
            contentDescription = "Rubika",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .clip(RoundedCornerShape(10.dp))
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width * shimmerX
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.42f), Color.Transparent),
                    start = Offset(sx - size.width * 0.3f, 0f),
                    end = Offset(sx + size.width * 0.1f, size.height)
                ),
                start = Offset(sx - size.width * 0.3f, 0f),
                end = Offset(sx + size.width * 0.1f, size.height),
                strokeWidth = size.width * 0.28f
            )
        }
    }
}

private fun copyHandle(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Hiva Config", text))
    Toast.makeText(context, "کپی شد: $text", Toast.LENGTH_SHORT).show()
}

private fun openDeepLink(context: Context, primaryUri: String, fallbackUri: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(primaryUri)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUri)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        } catch (_: Exception) {
            Toast.makeText(context, "برنامه یا مرورگر برای باز کردن لینک یافت نشد.", Toast.LENGTH_SHORT).show()
        }
    }
}
