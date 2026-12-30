package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ======================================================
// HIVA CONFIG — AUTHENTIC iOS 26 / 2027 LIQUID GLASS SYSTEM
// Pure OLED black canvas, calm neutral grouped surfaces,
// hairline separators, and restrained Apple System accents.
// ======================================================

// Pure OLED Dark Canvas (Authentic iOS System Background)
val AppleBackground = Color(0xFF000000)        // True iOS OLED black
val AppleGroupedBackground = Color(0xFF000000) // iOS Inset Grouped canvas

// Authentic iOS Dark Grouped Materials
val AppleSurface = Color(0xFF1C1C1E)           // secondarySystemGroupedBackground
val AppleSurfaceElevated = Color(0xFF2C2C2E)   // tertiarySystemGroupedBackground
val AppleSurfaceTertiary = Color(0xFF3A3A3C)   // Elevated controls / active tracks
val AppleSurfaceSubtle = Color(0xFF121214)     // Subtle recessed fill

// Crisp iOS Hairline Separators
val AppleSeparator = Color(0xFF38383A)         // Authentic iOS dark separator
val AppleSeparatorOpaque = Color(0xFF2C2C2E)   // Subtle card hairline rim
val AppleBorderSubtle = Color(0x1FFFFFFF)      // 12% specular white glass rim

// Authentic Apple iOS Dark Mode System Accents
val AppleBlue = Color(0xFF0A84FF)              // iOS System Blue
val AppleGreen = Color(0xFF30D158)             // iOS System Green
val AppleRed = Color(0xFFFF453A)               // iOS System Red
val AppleOrange = Color(0xFFFF9F0A)            // iOS System Orange
val AppleYellow = Color(0xFFFFD60A)            // iOS System Yellow
val ApplePurple = Color(0xFFBF5AF2)            // iOS System Purple
val AppleIndigo = Color(0xFF5E5CE6)            // iOS System Indigo
val AppleTeal = Color(0xFF64D2FF)              // iOS System Cyan

// Authentic iOS Label Hierarchy
val AppleTextPrimary = Color(0xFFFFFFFF)       // label
val AppleTextSecondary = Color(0xFF98989D)     // secondaryLabel
val AppleTextTertiary = Color(0xFF636366)      // tertiaryLabel
val AppleTextQuaternary = Color(0xFF48484A)    // quaternaryLabel

// Frosted Liquid Glass Materials
val AppleFrostedGlass = Color(0xD61C1C1E)      // 84% frosted sheet
val AppleDockGlass = Color(0xDC161618)         // 86% floating liquid glass tab bar
val ApplePillBackground = Color(0xFF2C2C2E)    // Neutral iOS pill fill

// Brand colors
val TelegramAppleBlue = Color(0xFF2AABEE)
val RubikaAppleGreen = Color(0xFF68B82E)
val RubikaAppleRuby = Color(0xFFE84A52)

// Subtle Gemini AI Accent (refined Apple Intelligence purple/blue)
val GeminiPurple = Color(0xFFBF5AF2)
val GeminiBlue = Color(0xFF0A84FF)
val GeminiCyan = Color(0xFF64D2FF)
val GeminiGradientStart = Color(0xFF7B4DFF)
val GeminiGradientEnd = Color(0xFF0A84FF)

// Subtle Liquid Glass Specular Highlights (restrained — never flashy)
val GlassHighlightTop = Color(0x28FFFFFF)
val GlassHighlightBottom = Color(0x05FFFFFF)
val AuroraBlueGlow = Color(0x140A84FF)
val AuroraEmeraldGlow = Color(0x1030D158)
val AuroraPurpleGlow = Color(0x10BF5AF2)

// Compatibility Tokens (preserve all existing imports)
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
