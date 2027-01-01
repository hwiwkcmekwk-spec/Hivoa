package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ======================================================
// HIVA CONFIG — MODERN SECURITY CONSOLE (OLED-FIRST)
// Deep near-black OLED canvas, +4% stepped surfaces,
// 7% hairline separators, single accent per palette,
// and WCAG AA (>= 4.5:1) label contrast.
// ======================================================

// OLED Dark Canvas (Sapphire base)
val AppleBackground = Color(0xFF05080D)
val AppleGroupedBackground = Color(0xFF05080D)

// Stepped Dark Surfaces (+4% luminance per layer)
val AppleSurface = Color(0xFF0E131B)
val AppleSurfaceElevated = Color(0xFF161D28)
val AppleSurfaceTertiary = Color(0xFF1F2735)
val AppleSurfaceSubtle = Color(0xFF0A0E15)

// Crisp Hairline Separators (6–8% white)
val AppleSeparator = Color(0x14FFFFFF)         // ~8% white hairline
val AppleSeparatorOpaque = Color(0xFF1F2633)
val AppleBorderSubtle = Color(0x12FFFFFF)      // ~7% white card rim

// Semantic State Colors (never decorative "always green")
val AppleBlue = Color(0xFF0A84FF)              // Sapphire primary accent
val AppleGreen = Color(0xFF30D158)             // Connected & verified
val AppleRed = Color(0xFFFF453A)               // Error / unreachable
val AppleOrange = Color(0xFFFF9F0A)            // In-progress / degraded
val AppleYellow = Color(0xFFFFD60A)            // Warning
val ApplePurple = Color(0xFFBF5AF2)            // Secondary utility
val AppleIndigo = Color(0xFF5E5CE6)
val AppleTeal = Color(0xFF64D2FF)              // Active probe / handshake

// High-Contrast Label Hierarchy (WCAG AA >= 4.5:1 on #05080D and #0E131B)
val AppleTextPrimary = Color(0xFFF5F7FA)       // > 17:1 contrast
val AppleTextSecondary = Color(0xFFA9B2C0)     // ~9.2:1 on #05080D
val AppleTextTertiary = Color(0xFF8892A2)      // ~6.2:1 on #05080D, ~5.3:1 on #0E131B
val AppleTextQuaternary = Color(0xFF6C7686)

// Single-Layer Navigation Liquid Glass Materials (dock & overlay sheets only)
val AppleFrostedGlass = Color(0xDC0E131B)
val AppleDockGlass = Color(0xDF0B1017)
val ApplePillBackground = Color(0xFF161D28)

// Brand colors (Iranian bypass list & official channels only)
val TelegramAppleBlue = Color(0xFF2AABEE)
val RubikaAppleGreen = Color(0xFF68B82E)
val RubikaAppleRuby = Color(0xFFE84A52)

// Utility Accent Tokens
val GeminiPurple = Color(0xFFBF5AF2)
val GeminiBlue = Color(0xFF0A84FF)
val GeminiCyan = Color(0xFF64D2FF)
val GeminiGradientStart = Color(0xFF7B4DFF)
val GeminiGradientEnd = Color(0xFF0A84FF)

// Restrained Specular Highlights
val GlassHighlightTop = Color(0x22FFFFFF)
val GlassHighlightBottom = Color(0x05FFFFFF)
val AuroraBlueGlow = Color(0x120A84FF)
val AuroraEmeraldGlow = Color(0x0E30D158)
val AuroraPurpleGlow = Color(0x0EBF5AF2)

// Compatibility Tokens (preserve existing imports)
val CyberBlack = AppleBackground
val CyberDarkSurface = AppleSurface
val CyberSurfaceVariant = AppleSurfaceElevated
val CyberBorder = AppleSeparatorOpaque
val GlassCardBackground = AppleSurface
val GlassWhiteBorder = AppleBorderSubtle
val NeonMint = AppleGreen
val NeonCyan = AppleTeal
val NeonGreen = AppleGreen
val NeonRed = AppleRed
val NeonViolet = ApplePurple
val TextPrimary = AppleTextPrimary
val TextSecondary = AppleTextSecondary
val TextMuted = AppleTextTertiary
val TitaniumSilver = AppleTextPrimary
val ObsidianBlack = AppleBackground
val DeepCharcoal = AppleSurface
val PureWhite = Color(0xFFFFFFFF)
val GlowAmbientCyan = AuroraBlueGlow
val GlowAmbientGreen = AuroraEmeraldGlow
val SurfaceStrokeHighlight = AppleSeparator
val GlassCardFill = AppleSurface
val TelegramBlue = TelegramAppleBlue
val RubikaPurple = Color(0xFFBF5AF2)
val RubikaPink = RubikaAppleRuby
