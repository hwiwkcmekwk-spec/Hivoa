package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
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
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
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
import com.example.BuildConfig
import com.example.R
import com.example.model.IpLocationInfo
import com.example.ui.components.CyberBentoStatTile
import com.example.ui.components.HolographicBadgeCard
import com.example.ui.components.LiveOpsTerminalCard
import com.example.ui.components.MatrixGlyphRainBackdrop
import com.example.ui.components.drawHudCorners
import com.example.ui.components.liquidSpringScale
import com.example.ui.components.rememberLuxuryHaptics
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.HivaPalette
import com.example.ui.theme.HivaTheme
import com.example.ui.theme.HivaThemeStore
import com.example.ui.theme.RubikaAppleGreen
import com.example.ui.theme.RubikaAppleRuby
import com.example.ui.theme.TelegramAppleBlue
import com.example.vpn.CoreVersionInfo
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnSettings
import com.example.vpn.VpnStateHolder
import com.example.vpn.VpnTelemetry
import kotlinx.coroutines.delay
import java.security.MessageDigest

/**
 * Dream-grade Cyber-Ops / Zero-Trust Holographic Profile Vault (v3.0).
 * Combines:
 * - Atmospheric cascading hex/data rain Canvas backdrop
 * - 3D Holographic Security Pass Card with rotating orbital rings, CRT scanline & real SHA-256 fingerprint
 * - Real-time Bento Telemetry Grid (node pool, active stack, session traffic / MTU)
 * - Live typewriter daemon console printing real runtime engine & IP diagnostics
 * - Holographic official channels deck (animated Telegram, Rubika, Admin)
 * - Tactical OLED Palette Switcher (Sapphire / Emerald / Titanium)
 */
@Composable
fun CommunityProfileScreen(
    telemetry: VpnTelemetry = VpnTelemetry(),
    settings: VpnSettings = VpnSettings(),
    myIpInfo: IpLocationInfo? = null,
    aliveCount: Int = 0,
    totalCount: Int = 0,
    onRefreshIp: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = rememberLuxuryHaptics()
    val paletteColors = HivaTheme.colors
    val selectedPalette by HivaThemeStore.palette.collectAsState()
    var copiedKey by remember { mutableStateOf<String?>(null) }
    var showHero by remember { mutableStateOf(false) }
    var showDeck by remember { mutableStateOf(false) }

    val isTunnelLive = telemetry.state == VpnConnectionState.CONNECTED

    val coreVersionLabel = remember { CoreVersionInfo.displayVersion() }
    val fingerprint = remember(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME, coreVersionLabel) {
        "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE}) • $coreVersionLabel"
    }

    LaunchedEffect(Unit) {
        showHero = true
        delay(90L)
        showDeck = true
    }

    LaunchedEffect(copiedKey) {
        if (copiedKey != null) {
            delay(1800L)
            copiedKey = null
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "cyberProfileMotion")
    val breath by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cyberBreath"
    )
    val floatBob by infiniteTransition.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cyberBob"
    )
    val planeTilt by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cyberPlaneTilt"
    )
    val rubikaTilt by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cyberRubikaTilt"
    )
    val shimmerX by infiniteTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cyberShimmer"
    )

    val totalSessionBytes = telemetry.downlinkTotalBytes + telemetry.uplinkTotalBytes
    val terminalLines = remember(
        settings,
        isTunnelLive,
        aliveCount,
        totalCount,
        myIpInfo?.ip,
        myIpInfo?.countryCode,
        totalSessionBytes,
        telemetry.connectionsCount
    ) {
        val ipLabel = if (isTunnelLive) {
            telemetry.exitIp.ifBlank { "نامشخص" }
        } else {
            myIpInfo?.ip?.takeIf { it.isNotBlank() } ?: "نامشخص"
        }
        val countryLabel = if (isTunnelLive) {
            telemetry.exitCountryCode.ifBlank { "نامشخص" }
        } else {
            myIpInfo?.countryCode?.takeIf { it.isNotBlank() } ?: "نامشخص"
        }
        val rxTx = VpnStateHolder.formatBytes(totalSessionBytes)
        val stateLabel = if (isTunnelLive) "CONNECTED" else "DISCONNECTED"
        listOf(
            "core: $coreVersionLabel • API ${Build.VERSION.SDK_INT}",
            "state: $stateLabel | conns=${telemetry.connectionsCount}",
            "stack: ${settings.stackMode.id} | dns=${settings.dnsMode.id} | mtu=${settings.effectiveMtu}",
            "nodes: $aliveCount/$totalCount alive | route=${settings.routingMode.id}",
            "ip: $ipLabel [$countryLabel] | session=$rxTx",
            "tls: uTLS=${settings.utlsFingerprint}"
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Atmospheric Matrix/Data Rain Canvas behind entire Profile Vault
        MatrixGlyphRainBackdrop(
            accentColor = if (isTunnelLive) AppleGreen else paletteColors.accent,
            secondaryColor = paletteColors.secondaryAccent
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 114.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Tactical Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "پروفایل",
                    color = AppleTextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )

                Surface(
                    shape = CircleShape,
                    color = (if (isTunnelLive) AppleGreen else paletteColors.accent).copy(alpha = 0.14f),
                    modifier = Modifier.border(
                        width = 0.7.dp,
                        color = (if (isTunnelLive) AppleGreen else paletteColors.accent).copy(alpha = 0.45f),
                        shape = CircleShape
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isTunnelLive) Icons.Rounded.VerifiedUser else Icons.Rounded.Security,
                            contentDescription = null,
                            tint = if (isTunnelLive) AppleGreen else paletteColors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isTunnelLive) "تونل متصل" else "قطع اتصال",
                            color = if (isTunnelLive) AppleGreen else paletteColors.accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 1. Centerpiece 3D Holographic Security Pass Card
            AnimatedVisibility(
                visible = showHero,
                enter = fadeIn(tween(380)) + scaleIn(
                    initialScale = 0.88f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)
                )
            ) {
                HolographicBadgeCard(
                    versionName = BuildConfig.VERSION_NAME,
                    versionCode = BuildConfig.VERSION_CODE,
                    fingerprintShort = fingerprint,
                    isTunnelLive = isTunnelLive,
                    isFingerprintCopied = copiedKey == "fingerprint",
                    onCopyFingerprint = {
                        copyHandle(context, fingerprint)
                        copiedKey = "fingerprint"
                    },
                    modifier = Modifier.widthIn(max = 540.dp)
                )
            }

            // 2. Real-Time Bento Telemetry Trio
            AnimatedVisibility(
                visible = showDeck,
                enter = fadeIn(tween(300)) + slideInVertically(
                    initialOffsetY = { it / 7 },
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CyberBentoStatTile(
                            label = "سرور سالم",
                            value = "$aliveCount/$totalCount",
                            accent = if (aliveCount > 0) AppleGreen else AppleTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        CyberBentoStatTile(
                            label = "پشته فعال",
                            value = settings.stackMode.id.uppercase(),
                            accent = AppleTeal,
                            modifier = Modifier.weight(1f)
                        )
                        CyberBentoStatTile(
                            label = if (totalSessionBytes > 0L) "مصرف نشست" else "بسته MTU",
                            value = if (totalSessionBytes > 0L) VpnStateHolder.formatBytes(totalSessionBytes) else "${settings.effectiveMtu}",
                            accent = paletteColors.accent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 3. Live Typewriter Cyber-Ops Terminal
                    LiveOpsTerminalCard(
                        lines = terminalLines,
                        isTunnelLive = isTunnelLive,
                        onRescan = onRefreshIp
                    )

                    // 4. Encrypted Comms Deck (Official Channels)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeaderTag(
                            label = "راه‌های ارتباطی رسمی",
                            accent = paletteColors.secondaryAccent
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(paletteColors.surface.copy(alpha = 0.90f))
                                .border(0.7.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                drawHudCorners(
                                    color = paletteColors.accent.copy(alpha = 0.45f),
                                    cornerLength = 12.dp,
                                    strokeWidth = 1.4.dp
                                )
                            }

                            Column(modifier = Modifier.fillMaxWidth()) {
                                CyberContactRow(
                                    title = "کانال تلگرام",
                                    subtitle = "OFFICIAL CHANNEL",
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
                                    color = Color.White.copy(alpha = 0.08f)
                                )

                                CyberContactRow(
                                    title = "کانال روبیکا",
                                    subtitle = "MIRROR CHANNEL",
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
                                    color = Color.White.copy(alpha = 0.08f)
                                )

                                CyberContactRow(
                                    title = "ادمین و پشتیبانی",
                                    subtitle = "ROOT SUPPORT",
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
                                            showOnlineDot = false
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

                    // 5. OLED Tactical Theme Matrix (Palette Switcher)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = paletteColors.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "THEME MATRIX • پالت OLED",
                                color = AppleTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.6.sp
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = paletteColors.surface.copy(alpha = 0.90f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.7.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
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
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                if (active) pal.swatchPrimary.copy(alpha = 0.14f)
                                                else paletteColors.surfaceElevated.copy(alpha = 0.55f)
                                            )
                                            .border(
                                                width = if (active) 1.2.dp else 0.5.dp,
                                                color = if (active) pal.swatchPrimary.copy(alpha = 0.85f)
                                                else Color.White.copy(alpha = 0.08f),
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .clickable(
                                                interactionSource = palInteraction,
                                                indication = ripple(color = pal.swatchPrimary.copy(alpha = 0.25f)),
                                                onClick = {
                                                    if (selectedPalette != pal) {
                                                        haptics.confirm()
                                                        HivaThemeStore.select(context, pal)
                                                    }
                                                }
                                            )
                                            .padding(vertical = 11.dp, horizontal = 6.dp)
                                            .testTag("palette_${pal.id}"),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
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
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = pal.title,
                                            color = if (active) AppleTextPrimary else AppleTextSecondary,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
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

                    // 6. Honest App Build Footer
                    Text(
                        text = "Hiva Config • v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • $coreVersionLabel",
                        color = AppleTextTertiary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.4.sp,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderTag(label: String, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 10.dp, height = 2.dp)
                .background(accent, CircleShape)
        )
        Text(
            text = label,
            color = AppleTextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun CyberContactRow(
    title: String,
    subtitle: String,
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
                indication = ripple(color = handleColor.copy(alpha = 0.16f)),
                onClick = onClick
            )
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        iconContent()

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    color = AppleTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    color = AppleTextTertiary,
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = handle,
                color = handleColor,
                fontSize = 12.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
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
                label = "cyberCopyTick"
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
    Box(modifier = Modifier.size(46.dp)) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(topColor, bottomColor)))
                .border(0.7.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(14.dp)),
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
                    .size(13.dp)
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
            .size(46.dp)
            .graphicsLayer {
                translationY = bobPx * 0.6f
                rotationZ = tiltDeg * 0.65f
                scaleX = 0.96f + (breath - 0.96f) * 0.7f
                scaleY = 0.96f + (breath - 0.96f) * 0.7f
            }
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .border(
                0.9.dp,
                Brush.linearGradient(listOf(RubikaAppleGreen.copy(alpha = 0.65f), RubikaAppleRuby.copy(alpha = 0.65f))),
                RoundedCornerShape(14.dp)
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
                .clip(RoundedCornerShape(11.dp))
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width * shimmerX
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.44f), Color.Transparent),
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

private fun computeShortSha256(seed: String): String {
    return runCatching {
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        digest.take(10).joinToString(":") { "%02X".format(it) }
    }.getOrDefault("E4:7A:2C:9F:1B:6D:0A:88:3C:5E")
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
