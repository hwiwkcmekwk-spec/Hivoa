package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restore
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.ui.components.LuxuryButton
import com.example.ui.components.LuxuryOutlinedButton
import com.example.ui.components.gyroMetallicSheen
import com.example.ui.components.rememberLuxuryHaptics
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.GeminiPurple
import com.example.ui.theme.HivaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * iOS 26 / Liquid Glass Extractor Screen upgraded with:
 * - Gyroscope metallic sheen on hero sync card
 * - Breathing status dot + Liquid Shimmer skeleton strip during extraction
 * - Micro-haptics & dynamic OLED palette tokens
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
    val sources = viewModel.sources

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
            if (text.startsWith("http://") || text.startsWith("https://")) {
                customUrlInput = text.trim()
                haptics.confirm()
                Toast.makeText(context, "لینک سابسکریپشن درج شد", Toast.LENGTH_SHORT).show()
            } else if (text.isNotBlank()) {
                customUrlInput = text.trim()
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 112.dp)
    ) {
        // Authentic iOS Large Title Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "استخراج",
                        color = AppleTextPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    )
                    Text(
                        text = "دریافت هوشمند از مخازن زنده، لینک یا متن",
                        color = AppleTextSecondary,
                        fontSize = 13.sp
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = paletteColors.surface,
                    modifier = Modifier.border(0.5.dp, paletteColors.separator, CircleShape)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        BreathingStatusDot(
                            color = if (isExtracting) paletteColors.accent else AppleGreen,
                            size = 6.dp
                        )
                        Text(
                            text = if (isExtracting) "در حال دریافت" else "${sources.size} منبع زنده",
                            color = AppleTextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Section 1: Calm iOS Smart Sync Card with Gyro Sheen
        item {
            SmartExtractorHeroCard(
                isExtracting = isExtracting,
                sourcesCount = sources.size,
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

        // Section 2: iOS Inset Grouped Repository List
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "مخازن ابری و کانال‌های بروز",
                    color = AppleTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .border(0.5.dp, paletteColors.separator, RoundedCornerShape(22.dp)),
                    color = paletteColors.surface
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        sources.forEachIndexed { index, source ->
                            val sr = sourceResults[source.id]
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
                                    SourceIconBadge(index = index)
                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = source.name,
                                                color = AppleTextPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(paletteColors.surfaceElevated)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = source.badge,
                                                    color = AppleTextSecondary,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = source.description,
                                            color = AppleTextSecondary,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (sr != null && sr.state != SourceFetchState.IDLE) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            when (sr.state) {
                                                SourceFetchState.LOADING -> Text(
                                                    text = "در حال اتصال و بررسی آینه‌ها...",
                                                    color = paletteColors.accent,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                SourceFetchState.SUCCESS -> Text(
                                                    text = "✓ ${sr.count} کانفیگ${if (sr.usedMirror) " • آینه CDN" else ""}",
                                                    color = AppleGreen,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                SourceFetchState.FAILED -> Text(
                                                    text = "✕ ${sr.error ?: "در دسترس نبود"}",
                                                    color = AppleRed,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                SourceFetchState.IDLE -> {}
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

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
                                                color = paletteColors.accent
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
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 64.dp)
                                    .height(0.5.dp)
                                    .background(paletteColors.separator)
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
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 3: Custom Subscription URL
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "لینک اختصاصی سابسکریپشن",
                    color = AppleTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .border(0.5.dp, paletteColors.separator, RoundedCornerShape(22.dp)),
                    color = paletteColors.surface
                ) {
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
                                    tint = paletteColors.accent,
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
                                focusedBorderColor = paletteColors.accent,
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
                    }
                }
            }
        }

        // Section 4: Manual Deep Parser
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "ورود دستی و پارسر هوشمند متن",
                    color = AppleTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .border(0.5.dp, paletteColors.separator, RoundedCornerShape(22.dp)),
                    color = paletteColors.surface
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                fontWeight = FontWeight.Medium
                            )

                            Surface(
                                onClick = { pasteFromClipboard() },
                                shape = CircleShape,
                                color = if (isPastedFeedback) AppleGreen.copy(alpha = 0.16f) else paletteColors.surfaceElevated,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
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
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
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
                                focusedBorderColor = paletteColors.accent,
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

@Composable
private fun SmartExtractorHeroCard(
    isExtracting: Boolean,
    sourcesCount: Int,
    onSmartSync: () -> Unit
) {
    val paletteColors = HivaTheme.colors
    val transition = rememberInfiniteTransition(label = "extractorSyncPulse")
    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isExtracting) 700 else 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iconBreath"
    )
    val accent = if (isExtracting) AppleGreen else paletteColors.accent

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .gyroMetallicSheen(
                sheenColor = paletteColors.sheenColor,
                cornerRadius = 22.dp,
                intensity = 0.15f
            ),
        color = paletteColors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isExtracting) Icons.Rounded.CloudSync else Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer {
                                scaleX = pulse
                                scaleY = pulse
                            }
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "همگام‌سازی خودکار منابع",
                        color = AppleTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isExtracting) "در حال اتصال و رمزگشایی Base64..." else "آینه ضدتحریم + حذف تکراری + استعلام IP",
                        color = if (isExtracting) AppleGreen else AppleTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniCapabilityChip("Base64 خودکار", paletteColors.accent, Modifier.weight(1f))
                MiniCapabilityChip("فیلتر Gemini", GeminiPurple, Modifier.weight(1f))
                MiniCapabilityChip("استعلام IP واقعی", AppleGreen, Modifier.weight(1f))
            }

            LuxuryButton(
                text = if (isExtracting) "در حال دریافت هوشمند..." else "دریافت هوشمند از همه $sourcesCount منبع زنده",
                onClick = onSmartSync,
                icon = Icons.Rounded.CloudSync,
                isLoading = isExtracting,
                enabled = !isExtracting,
                containerColor = paletteColors.accent,
                contentColor = paletteColors.onAccent,
                height = 48.dp,
                fontSize = 13.5.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("extractor_smart_sync_all_button")
            )
        }
    }
}

@Composable
private fun SourceIconBadge(index: Int) {
    val colors = listOf(HivaTheme.colors.accent, GeminiPurple, AppleGreen, AppleOrange)
    val accent = colors[index % colors.size]
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.14f)),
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

@Composable
private fun MiniCapabilityChip(
    title: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(HivaTheme.colors.surfaceElevated)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = color,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
