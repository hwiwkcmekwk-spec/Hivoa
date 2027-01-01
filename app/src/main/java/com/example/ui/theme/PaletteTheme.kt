package com.example.ui.theme

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Three OLED-first Modern Security Console palettes selectable in Profile.
 * Each palette maintains near-black OLED background, +4% surface elevation steps,
 * 6-8% hairline borders, and a single crisp accent color.
 */
enum class HivaPalette(
    val id: String,
    val title: String,
    val subtitle: String,
    val swatchPrimary: Color,
    val swatchBg: Color
) {
    SAPPHIRE(
        id = "sapphire",
        title = "Sapphire",
        subtitle = "آبی کنسول",
        swatchPrimary = Color(0xFF0A84FF),
        swatchBg = Color(0xFF05080D)
    ),
    TERMINAL_EMERALD(
        id = "terminal_emerald",
        title = "Emerald",
        subtitle = "سبز ترمینال",
        swatchPrimary = Color(0xFF00E676),
        swatchBg = Color(0xFF050A08)
    ),
    TITANIUM_MONO(
        id = "titanium_mono",
        title = "Titanium",
        subtitle = "تیتانیوم مونو",
        swatchPrimary = Color(0xFFD6DAE0),
        swatchBg = Color(0xFF07080B)
    );

    companion object {
        fun fromId(id: String?): HivaPalette = entries.firstOrNull { it.id == id } ?: SAPPHIRE
    }
}

data class HivaPaletteColors(
    val palette: HivaPalette,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceTertiary: Color,
    val separator: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val secondaryAccent: Color,
    val dockGlass: Color,
    val sheenColor: Color
)

fun HivaPalette.toColors(): HivaPaletteColors = when (this) {
    HivaPalette.SAPPHIRE -> HivaPaletteColors(
        palette = this,
        background = Color(0xFF05080D),
        surface = Color(0xFF0E131B),
        surfaceElevated = Color(0xFF161D28),
        surfaceTertiary = Color(0xFF1F2735),
        separator = Color(0x14FFFFFF),
        accent = Color(0xFF0A84FF),
        accentSoft = Color(0x220A84FF),
        onAccent = Color.White,
        secondaryAccent = Color(0xFF0A84FF),
        dockGlass = Color(0xDF0B1017),
        sheenColor = Color(0xFF5CAEFF)
    )
    HivaPalette.TERMINAL_EMERALD -> HivaPaletteColors(
        palette = this,
        background = Color(0xFF050A08),
        surface = Color(0xFF0C1511),
        surfaceElevated = Color(0xFF14201B),
        surfaceTertiary = Color(0xFF1D2C26),
        separator = Color(0x14FFFFFF),
        accent = Color(0xFF00E676),
        accentSoft = Color(0x2200E676),
        onAccent = Color(0xFF04140B),
        secondaryAccent = Color(0xFF00E676),
        dockGlass = Color(0xE00A130F),
        sheenColor = Color(0xFF00E676)
    )
    HivaPalette.TITANIUM_MONO -> HivaPaletteColors(
        palette = this,
        background = Color(0xFF07080B),
        surface = Color(0xFF101217),
        surfaceElevated = Color(0xFF191C23),
        surfaceTertiary = Color(0xFF232730),
        separator = Color(0x14FFFFFF),
        accent = Color(0xFFD6DAE0),
        accentSoft = Color(0x20D6DAE0),
        onAccent = Color(0xFF090B0E),
        secondaryAccent = Color(0xFFD6DAE0),
        dockGlass = Color(0xE00E1015),
        sheenColor = Color(0xFFFFFFFF)
    )
}

val LocalHivaPalette = staticCompositionLocalOf { HivaPalette.SAPPHIRE.toColors() }

object HivaTheme {
    val colors: HivaPaletteColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHivaPalette.current
}

/**
 * Isolated SharedPreferences store for UI palette choice only.
 */
object HivaThemeStore {
    private const val PREFS_NAME = "hiva_theme_prefs"
    private const val KEY_PALETTE = "selected_palette"

    private val _palette = MutableStateFlow(HivaPalette.SAPPHIRE)
    val palette: StateFlow<HivaPalette> = _palette.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _palette.value = HivaPalette.fromId(prefs.getString(KEY_PALETTE, HivaPalette.SAPPHIRE.id))
        loaded = true
    }

    fun select(context: Context, palette: HivaPalette) {
        _palette.value = palette
        loaded = true
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PALETTE, palette.id)
            .apply()
    }
}
