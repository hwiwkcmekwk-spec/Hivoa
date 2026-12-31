package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SourceFetchState
import com.example.ui.ConfigHubViewModel
import com.example.ui.components.BreathingStatusDot
import com.example.ui.components.ExtractingSkeletonStrip
import com.example.ui.components.LivePayloadScannerBar
import com.example.ui.components.LuxuryButton
import com.example.ui.components.LuxuryOutlinedButton
import com.example.ui.components.MatrixGlyphRainBackdrop
import com.example.ui.components.NeuralHarvesterTopologyCard
import com.example.ui.components.drawHudCorners
import com.example.ui.components.rememberLuxuryHaptics
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.GeminiPurple
import com.example.ui.theme.HivaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Dream-grade Neural OSINT Harvester & Multi-Mirror Ingestion Console (`استخراج` v3.3).
 *
 * Features 100% real extraction pipeline:
 * - Atmospheric Matrix/Grid backdrop cohesive with Profile Vault & SOC Radar
 * - Centerpiece Neural Harvester Node Constellation with traveling fiber-optic packets
 * - Upgraded mirror repository matrix with live status beacons & CDN badges
 * - HUD-framed Custom Subscription Uplink deck
 * - Manual Deep Payload Parser with real-time protocol detector chips
 */
@Composable
fun ExtractorScreen(
    viewModel: ConfigHubViewModel,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isExtracting by viewModel.isExtracting.collectAsState()
    val sourceResults by viewModel.sourceResults.collectAsState()
    val sources by viewModel.allSources.collectAsState()
    val savedConfigs by viewModel.configs.collectAsState()
    val lastSyncAtMs by viewModel.lastSyncAtMs.collectAsState()
    val customSources by viewModel.customSources.collectAsState()

    var customUrlInput by remember { mutableStateOf("") }
    var directTextInput by remember { mutableStateOf("") }
    var isPastedFeedback by remember { mutableStateOf(false) }

    fun pasteFromClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).text?.toString().orEmpty()
            if (text.isNotBlank()) {
                directTextInput = text
                haptics.confirm()
                isPastedFeedback = true
                Toast.makeText(context, "متن با موفقیت جای‌گذاری شد", Toast.LENGTH_SHORT).show()
                coroutineScope.launch {
                    delay(2000)
                    isPastedFeedback = false
                }
            } else {
                Toast.makeText(context, "کلیپ‌بورد خالی است", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun pasteToCustomUrl() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).text?.toString().orEmpty()
            if (text.isNotBlank()) {
                customUrlInput = text.trim()
                haptics.confirm()
                Toast.makeText(context, "لینک سابسکریپشن درج شد", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        MatrixGlyphRainBackdrop(
            accentColor = if (isExtracting) AppleTeal else paletteColors.accent,
            secondaryColor = AppleGreen,
            modifier = Modifier.alpha(0.48f)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 114.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "استخراج",
                            color = AppleTextPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.6).sp
                        )
                        Text(
                            text = "دریافت هوشمند از مخازن زنده، آینه‌ها و پارسر عمیق",
                            color = AppleTextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = (if (isExtracting) AppleTeal else AppleGreen).copy(alpha = 0.14f),
                        modifier = Modifier.border(
                            0.7.dp,
                            (if (isExtracting) AppleTeal else AppleGreen).copy(alpha = 0.45f),
                            CircleShape
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            BreathingStatusDot(
                                color = if (isExtracting) AppleTeal else AppleGreen,
                                size = 6.dp
                            )
                            Icon(
                                imageVector = Icons.Rounded.Hub,
                                contentDescription = null,
                                tint = if (isExtracting) AppleTeal else AppleGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isExtracting) "INGEST" else "${sources.size} NODE",
                                color = if (isExtracting) AppleTeal else AppleGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // Section 0: Permanent Vault Status Banner
            item {
                val syncLabel = remember(lastSyncAtMs) {
                    if (lastSyncAtMs <= 0L) {
                        "ذخیره دائمی روی دستگاه فعال است"
                    } else {
                        val diffMin = ((System.currentTimeMillis() - lastSyncAtMs) / 60_000L).coerceAtLeast(0L)
                        when {
                            diffMin < 1L -> "آخرین به‌روزرسانی: هم‌اکنون (ذخیره دائمی)"
                            diffMin < 60L -> "آخرین به‌روزرسانی: $diffMin دقیقه پیش"
                            diffMin < 1440L -> "آخرین به‌روزرسانی: ${diffMin / 60L} ساعت پیش"
                            else -> "آخرین به‌روزرسانی: ${diffMin / 1440L} روز پیش"
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF050C12).copy(alpha = 0.94f))
                        .border(0.8.dp, AppleGreen.copy(alpha = 0.42f), RoundedCornerShape(20.dp))
                        .testTag("extractor_permanent_vault_card")
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawHudCorners(
                            color = AppleGreen.copy(alpha = 0.68f),
                            cornerLength = 11.dp,
                            strokeWidth = 1.4.dp
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppleGreen.copy(alpha = 0.16f))
                                .border(0.7.dp, AppleGreen.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = "مخزن دائمی",
                                tint = AppleGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BreathingStatusDot(color = AppleGreen, size = 6.dp)
                                Text(
                                    text = "VAULT // PERSISTENT",
                                    color = AppleGreen,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 0.7.sp
                                )
                            }
                            Text(
                                text = "مخزن دائمی: ${savedConfigs.size} سرور • ${customSources.size} مخزن شخصی",
                                color = AppleTextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = syncLabel,
                                color = AppleTextSecondary,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Section 0.5: Real HTTP subscription-userinfo Quota & Expiry Ring (only shown when real header exists)
            val quotaEntry = sourceResults.values.firstOrNull { it.meta?.hasValidQuota == true }
            val quotaMeta = quotaEntry?.meta
            if (quotaMeta != null) {
                item {
                    val usedGb = quotaMeta.usedBytes / (1024.0 * 1024.0 * 1024.0)
                    val totalGb = quotaMeta.totalBytes / (1024.0 * 1024.0 * 1024.0)
                    val ratio = quotaMeta.usageRatio
                    val ringColor = when {
                        ratio >= 0.90f -> AppleRed
                        ratio >= 0.72f -> AppleOrange
                        else -> AppleTeal
                    }
                    val daysLeft = remember(quotaMeta.expireUnixSec) {
                        if (quotaMeta.expireUnixSec <= 0L) null
                        else ((quotaMeta.expireUnixSec * 1000L - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF050B13).copy(alpha = 0.95f))
                            .border(0.8.dp, ringColor.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                            .testTag("extractor_sub_quota_card")
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawHudCorners(
                                color = ringColor.copy(alpha = 0.65f),
                                cornerLength = 10.dp,
                                strokeWidth = 1.4.dp
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(62.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeW = 6.dp.toPx()
                                    val pad = strokeW / 2f
                                    drawArc(
                                        color = Color.White.copy(alpha = 0.10f),
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = Offset(pad, pad),
                                        size = Size(size.width - strokeW, size.height - strokeW),
                                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                    )
                                    val sweep = if (quotaMeta.totalBytes > 0L) (360f * ratio).coerceIn(8f, 360f) else 360f
                                    drawArc(
                                        color = ringColor,
                                        startAngle = -90f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = Offset(pad, pad),
                                        size = Size(size.width - strokeW, size.height - strokeW),
                                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                    )
                                }
                                Text(
                                    text = if (quotaMeta.totalBytes > 0L) "${(ratio * 100).toInt()}%" else "∞",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "SUBSCRIPTION // QUOTA",
                                    color = ringColor,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 0.7.sp
                                )
                                Text(
                                    text = quotaMeta.sourceTitle.ifBlank { quotaEntry.sourceName },
                                    color = AppleTextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        if (quotaMeta.totalBytes > 0L) {
                                            append("مصرف: %.2f / %.2f GB".format(usedGb, totalGb))
                                        } else {
                                            append("مصرف: %.2f GB".format(usedGb))
                                        }
                                        if (daysLeft != null) {
                                            append(" • ")
                                            append(if (daysLeft == 0L) "منقضی‌شده" else "$daysLeft روز باقیمانده")
                                        }
                                    },
                                    color = AppleTextSecondary,
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Section 1: Neural Harvester Node Constellation
            item {
                NeuralHarvesterTopologyCard(
                    sources = sources,
                    sourceResults = sourceResults,
                    isExtracting = isExtracting,
                    onSmartSync = { viewModel.extractAllSourcesSmart() }
                )
            }

            // Shimmer Skeleton while fetching
            item {
                AnimatedVisibility(
                    visible = isExtracting,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    ExtractingSkeletonStrip()
                }
            }

            // Section 2: Cyber Mirror Repository Matrix
            item {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "MIRROR MATRIX • مخازن ابری ضدتحریم",
                        color = AppleTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(paletteColors.surface.copy(alpha = 0.92f))
                            .border(0.7.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawHudCorners(
                                color = paletteColors.accent.copy(alpha = 0.42f),
                                cornerLength = 12.dp,
                                strokeWidth = 1.4.dp
                            )
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            sources.forEachIndexed { index, source ->
                                val sr = sourceResults[source.id]
                                val stateColor = when (sr?.state) {
                                    SourceFetchState.LOADING -> AppleTeal
                                    SourceFetchState.SUCCESS -> AppleGreen
                                    SourceFetchState.FAILED -> AppleRed
                                    else -> paletteColors.accent
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        SourceIconBadge(index = index, overrideColor = if (sr != null && sr.state != SourceFetchState.IDLE) stateColor else null)
                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = source.name,
                                                    color = AppleTextPrimary,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(stateColor.copy(alpha = 0.14f))
                                                        .border(0.5.dp, stateColor.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = source.badge,
                                                        color = stateColor,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Monospace
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = source.description,
                                                color = AppleTextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (sr != null && sr.state != SourceFetchState.IDLE) {
                                                Spacer(modifier = Modifier.height(3.dp))
                                                when (sr.state) {
                                                    SourceFetchState.LOADING -> Text(
                                                        text = "در حال اتصال و عبور از آینه‌های CDN...",
                                                        color = AppleTeal,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    SourceFetchState.SUCCESS -> Text(
                                                        text = "✓ ${sr.count} کانفیگ استخراج شد${if (sr.usedMirror) " • CDN MIRROR" else ""}",
                                                        color = AppleGreen,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    SourceFetchState.FAILED -> Text(
                                                        text = "✕ ${sr.error ?: "در دسترس نبود"}",
                                                        color = AppleRed,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    SourceFetchState.IDLE -> {}
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        if (source.id.startsWith("custom_")) {
                                            IconButton(
                                                onClick = {
                                                    haptics.tick()
                                                    viewModel.removeCustomRepository(source.id)
                                                },
                                                modifier = Modifier.testTag("remove_custom_source_${source.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "حذف مخزن شخصی",
                                                    tint = AppleRed.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        Surface(
                                            onClick = {
                                                haptics.tap()
                                                viewModel.extractFromSource(source)
                                            },
                                            enabled = !isExtracting,
                                            shape = CircleShape,
                                            color = if (!isExtracting) paletteColors.accentSoft else paletteColors.surfaceElevated,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .height(36.dp)
                                                .border(
                                                    0.6.dp,
                                                    if (!isExtracting) paletteColors.accent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.08f),
                                                    CircleShape
                                                )
                                                .testTag("extract_source_${source.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (sr?.state == SourceFetchState.LOADING) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(13.dp),
                                                        strokeWidth = 1.8.dp,
                                                        color = AppleTeal
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Download,
                                                        contentDescription = null,
                                                        tint = if (!isExtracting) paletteColors.accent else AppleTextTertiary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "دریافت",
                                                    color = if (!isExtracting) paletteColors.accent else AppleTextTertiary,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 64.dp)
                                        .height(0.5.dp)
                                        .background(Color.White.copy(alpha = 0.07f))
                                )
                            }

                            Surface(
                                onClick = {
                                    haptics.confirm()
                                    viewModel.restoreDefaultConfigs()
                                },
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("restore_default_bundle_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restore,
                                        contentDescription = null,
                                        tint = AppleGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "بازگردانی مجموعه پیش‌فرض Hiva",
                                        color = AppleGreen,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Custom Subscription Uplink
            item {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "SUBSCRIPTION UPLINK • لینک اختصاصی",
                        color = AppleTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(paletteColors.surface.copy(alpha = 0.92f))
                            .border(0.7.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawHudCorners(
                                color = AppleGreen.copy(alpha = 0.45f),
                                cornerLength = 12.dp,
                                strokeWidth = 1.4.dp
                            )
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = customUrlInput,
                                onValueChange = { customUrlInput = it },
                                placeholder = {
                                    Text(
                                        "https://... لینک سابسکریپشن را وارد کنید",
                                        color = AppleTextTertiary,
                                        fontSize = 12.sp
                                    )
                                },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = AppleGreen,
                                        modifier = Modifier.size(19.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (customUrlInput.isBlank()) {
                                        IconButton(onClick = { pasteToCustomUrl() }) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentPaste,
                                                contentDescription = "پیست لینک",
                                                tint = paletteColors.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        IconButton(onClick = { customUrlInput = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "پاک کردن",
                                                tint = AppleTextTertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AppleGreen,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = paletteColors.surfaceElevated,
                                    unfocusedContainerColor = paletteColors.surfaceElevated,
                                    focusedTextColor = AppleTextPrimary,
                                    unfocusedTextColor = AppleTextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_url_input")
                            )

                            LuxuryButton(
                                text = if (isExtracting) "در حال دریافت از لینک..." else "استخراج از لینک سابسکریپشن",
                                onClick = {
                                    if (customUrlInput.isNotBlank()) {
                                        viewModel.extractFromCustomUrl(customUrlInput.trim())
                                    }
                                },
                                enabled = customUrlInput.isNotBlank() && !isExtracting,
                                isLoading = isExtracting,
                                containerColor = AppleGreen,
                                contentColor = Color.White,
                                height = 46.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("fetch_custom_url_button")
                            )

                            LuxuryOutlinedButton(
                                text = "ثبت در مخزن دائمی",
                                onClick = {
                                    val url = customUrlInput.trim()
                                    if (url.isNotBlank()) {
                                        val added = viewModel.addCustomRepository(url)
                                        if (added) {
                                            haptics.confirm()
                                            Toast.makeText(context, "در مخزن دائمی ذخیره شد", Toast.LENGTH_SHORT).show()
                                            customUrlInput = ""
                                        } else {
                                            Toast.makeText(context, "لینک نامعتبر است یا قبلاً ثبت شده", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                icon = Icons.Rounded.BookmarkAdded,
                                accentColor = AppleTeal,
                                height = 44.dp,
                                enabled = customUrlInput.isNotBlank() && !isExtracting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pin_custom_repo_button")
                            )
                        }
                    }
                }
            }

            // Section 4: Deep Payload Parser with Real-Time Protocol Detection Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "DEEP PARSER • رمزگشای دستی متن",
                        color = AppleTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(paletteColors.surface.copy(alpha = 0.92f))
                            .border(0.7.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawHudCorners(
                                color = AppleTeal.copy(alpha = 0.45f),
                                cornerLength = 12.dp,
                                strokeWidth = 1.4.dp
                            )
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "متن یا لینک‌های کانفیگ",
                                    color = AppleTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Surface(
                                    onClick = { pasteFromClipboard() },
                                    shape = CircleShape,
                                    color = if (isPastedFeedback) AppleGreen.copy(alpha = 0.16f) else paletteColors.surfaceElevated,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(36.dp)
                                        .border(
                                            0.6.dp,
                                            if (isPastedFeedback) AppleGreen.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.10f),
                                            CircleShape
                                        )
                                        .testTag("paste_clipboard_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (isPastedFeedback) Icons.Rounded.CheckCircle else Icons.Rounded.ContentPaste,
                                            contentDescription = null,
                                            tint = if (isPastedFeedback) AppleGreen else paletteColors.accent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (isPastedFeedback) "پیست شد" else "پیست سریع",
                                            color = if (isPastedFeedback) AppleGreen else paletteColors.accent,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = directTextInput,
                                onValueChange = { directTextInput = it },
                                placeholder = {
                                    Text(
                                        text = "لینک‌های vless://, vmess://, ss://, trojan://, hy2:// را اینجا جای‌گذاری کنید...",
                                        color = AppleTextTertiary,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp
                                    )
                                },
                                minLines = 4,
                                maxLines = 8,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AppleTeal,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = paletteColors.surfaceElevated,
                                    unfocusedContainerColor = paletteColors.surfaceElevated,
                                    focusedTextColor = AppleTextPrimary,
                                    unfocusedTextColor = AppleTextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("direct_text_input")
                            )

                            // Real-time live protocol detector chips
                            LivePayloadScannerBar(rawText = directTextInput)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LuxuryButton(
                                    text = "شناسایی و افزودن کانفیگ‌ها",
                                    onClick = {
                                        if (directTextInput.isNotBlank()) {
                                            viewModel.extractFromRawText(directTextInput)
                                            directTextInput = ""
                                        }
                                    },
                                    enabled = directTextInput.isNotBlank(),
                                    containerColor = paletteColors.accent,
                                    contentColor = paletteColors.onAccent,
                                    height = 46.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("import_direct_text_button")
                                )

                                if (directTextInput.isNotBlank()) {
                                    LuxuryOutlinedButton(
                                        text = "پاکسازی",
                                        onClick = { directTextInput = "" },
                                        icon = Icons.Rounded.DeleteOutline,
                                        accentColor = AppleRed,
                                        height = 46.dp,
                                        modifier = Modifier.testTag("clear_text_button")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceIconBadge(index: Int, overrideColor: Color? = null) {
    val colors = listOf(HivaTheme.colors.accent, GeminiPurple, AppleGreen, AppleOrange)
    val accent = overrideColor ?: colors[index % colors.size]
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(0.6.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Public,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(19.dp)
        )
    }
}
