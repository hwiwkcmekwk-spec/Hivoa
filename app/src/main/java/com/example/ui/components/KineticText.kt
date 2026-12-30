package com.example.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.random.Random

private const val HEX_GLYPHS = "0123456789ABCDEF#*"
private const val NUM_GLYPHS = "0123456789"

/**
 * Cryptographic decryption kinetic text inspired by Warp / Linear / terminal HUDs.
 * Rapidly cycles glyphs before locking cleanly onto [text] whenever [text] changes.
 */
@Composable
fun ScrambleText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Medium,
    fontFamily: FontFamily = FontFamily.Monospace,
    maxLines: Int = 1,
    durationMs: Int = 340,
    glyphPool: String = HEX_GLYPHS
) {
    var displayed by remember { mutableStateOf(text) }

    LaunchedEffect(text) {
        if (text.isBlank()) {
            displayed = text
            return@LaunchedEffect
        }
        val frames = 9
        val frameDelay = (durationMs / frames).toLong().coerceAtLeast(20L)
        for (step in 1 until frames) {
            val lockedCount = (text.length * step) / frames
            val builder = StringBuilder(text.length)
            text.forEachIndexed { idx, ch ->
                val keepAsIs = idx < lockedCount || ch == '.' || ch == ':' || ch == ' ' || ch == '-' || ch == '/' || ch == '%'
                if (keepAsIs) {
                    builder.append(ch)
                } else {
                    builder.append(glyphPool[Random.nextInt(glyphPool.length)])
                }
            }
            displayed = builder.toString()
            delay(frameDelay)
        }
        displayed = text
    }

    Text(
        text = displayed,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Numeric cryptographic scramble/lock-in for pings (e.g. "74ms"), health ("82%"), and KPI counts.
 */
@Composable
fun ScrambleNumberText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Bold,
    fontFamily: FontFamily = FontFamily.Monospace,
    maxLines: Int = 1
) {
    var displayed by remember { mutableStateOf(text) }

    LaunchedEffect(text) {
        if (text == "--" || text.none { it.isDigit() }) {
            displayed = text
            return@LaunchedEffect
        }
        val frames = 7
        for (step in 1 until frames) {
            val lockedDigits = (text.length * step) / frames
            val sb = StringBuilder(text.length)
            text.forEachIndexed { idx, ch ->
                if (ch.isDigit() && idx >= lockedDigits) {
                    sb.append(NUM_GLYPHS[Random.nextInt(NUM_GLYPHS.length)])
                } else {
                    sb.append(ch)
                }
            }
            displayed = sb.toString()
            delay(32L)
        }
        displayed = text
    }

    Text(
        text = displayed,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
