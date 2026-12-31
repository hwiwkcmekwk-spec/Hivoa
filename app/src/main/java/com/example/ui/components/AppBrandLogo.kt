package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Crisp branded app squircle emblems for split-tunneling chips & channel links.
 * Uses authentic vector/image drawables for Telegram & Rubika and clean custom
 * geometric icons for popular Iranian & global apps — zero generic colored emojis.
 */
@Composable
fun AppBrandLogo(
    packageName: String,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    val corner = (size * 0.28f)
    val shape = RoundedCornerShape(corner)

    when (packageName) {
        "org.telegram.messenger" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF37AEE2), Color(0xFF1E96C8))
                        )
                    )
                    .border(0.6.dp, Color.White.copy(alpha = 0.28f), shape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_telegram_plane),
                    contentDescription = "Telegram",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(size * 0.62f)
                        .padding(end = 1.dp)
                )
            }
        }

        "ir.resaneh1.iptv" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(Color.White)
                    .border(0.6.dp, Color(0xFF68B82E).copy(alpha = 0.5f), shape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_rubika_badge_ios),
                    contentDescription = "Rubika",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        "com.instagram.android" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF))
                        )
                    )
                    .border(0.6.dp, Color.White.copy(alpha = 0.25f), shape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(size * 0.62f)) {
                    val stroke = Stroke(width = size.toPx() * 0.08f)
                    drawRoundRect(
                        color = Color.White,
                        cornerRadius = CornerRadius(size.toPx() * 0.16f),
                        style = stroke
                    )
                    drawCircle(
                        color = Color.White,
                        radius = this.size.minDimension * 0.24f,
                        style = stroke
                    )
                    drawCircle(
                        color = Color.White,
                        radius = this.size.minDimension * 0.07f,
                        center = Offset(this.size.width * 0.76f, this.size.height * 0.24f)
                    )
                }
            }
        }

        "com.whatsapp" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF25D366), Color(0xFF128C7E))
                        )
                    )
                    .border(0.6.dp, Color.White.copy(alpha = 0.25f), shape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(size * 0.60f)) {
                    val w = this.size.width
                    val h = this.size.height
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.42f,
                        center = Offset(w * 0.52f, h * 0.46f),
                        style = Stroke(width = w * 0.13f)
                    )
                    val tail = Path().apply {
                        moveTo(w * 0.22f, h * 0.74f)
                        lineTo(w * 0.10f, h * 0.94f)
                        lineTo(w * 0.36f, h * 0.84f)
                        close()
                    }
                    drawPath(tail, color = Color.White)
                }
            }
        }

        "com.google.android.youtube" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFFF1A1A), Color(0xFFCC0000))
                        )
                    )
                    .border(0.6.dp, Color.White.copy(alpha = 0.25f), shape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(size * 0.46f)) {
                    val tri = Path().apply {
                        moveTo(this@Canvas.size.width * 0.24f, this@Canvas.size.height * 0.14f)
                        lineTo(this@Canvas.size.width * 0.88f, this@Canvas.size.height * 0.5f)
                        lineTo(this@Canvas.size.width * 0.24f, this@Canvas.size.height * 0.86f)
                        close()
                    }
                    drawPath(tri, color = Color.White)
                }
            }
        }

        "ir.eitaa.messenger" -> MonogramBrandTile("E", Color(0xFFFF8800), Color(0xFFE05E00), size, shape, modifier)
        "ir.nasim" -> MonogramBrandTile("ب", Color(0xFF00B894), Color(0xFF007764), size, shape, modifier)
        "cab.snapp.passenger" -> MonogramBrandTile("S", Color(0xFF00D166), Color(0xFF009B4D), size, shape, modifier)
        "com.digikala" -> MonogramBrandTile("D", Color(0xFFEF394E), Color(0xFFC81E32), size, shape, modifier)
        "com.aparat" -> MonogramBrandTile("A", Color(0xFFED145B), Color(0xFFB50D44), size, shape, modifier)
        "com.samanpr.blu" -> MonogramBrandTile("b", Color(0xFF3A7BF7), Color(0xFF1A52C8), size, shape, modifier)
        "com.sibche.aspardproject.app" -> MonogramBrandTile("آپ", Color(0xFF56CCF2), Color(0xFF2F80ED), size, shape, modifier, compact = true)
        "ir.divar" -> MonogramBrandTile("د", Color(0xFFA62626), Color(0xFF731919), size, shape, modifier)
        "com.tapsi.passenger" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFFF7A29), Color(0xFFFF5722))
                        )
                    )
                    .border(0.6.dp, Color.White.copy(alpha = 0.25f), shape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(size * 0.56f)) {
                    drawLine(
                        color = Color.White,
                        start = Offset(this.size.width * 0.1f, this.size.height * 0.30f),
                        end = Offset(this.size.width * 0.9f, this.size.height * 0.30f),
                        strokeWidth = this.size.height * 0.18f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(this.size.width * 0.1f, this.size.height * 0.72f),
                        end = Offset(this.size.width * 0.9f, this.size.height * 0.72f),
                        strokeWidth = this.size.height * 0.18f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        else -> MonogramBrandTile("•", Color(0xFF2C3E50), Color(0xFF1A252F), size, shape, modifier)
    }
}

@Composable
private fun MonogramBrandTile(
    glyph: String,
    startColor: Color,
    endColor: Color,
    size: Dp,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(startColor, endColor)))
            .border(0.6.dp, Color.White.copy(alpha = 0.25f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = glyph,
            color = Color.White,
            fontSize = if (compact) (size.value * 0.40f).sp else (size.value * 0.52f).sp,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
    }
}
