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
 * Three ultra-refined OLED palettes selectable in Profile without adding clutter:
 * - SAPPHIRE: Pure iOS OLED black + Apple System Blue
 * - TERMINAL_EMERALD: Obsidian charcoal + crisp security-tool Emerald
 * - TITANIUM_MONO: Deep graphite black + cool Titanium Silver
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
        subtitle = "آبی آیفونی",
        swatchPrimary = Color(0xFF0A84FF),
        swatchBg = Color(0xFF000000)
    ),
    TERMINAL_EMERALD(
        id = "terminal_emerald",
        title = "Emerald",
        subtitle = "سبز ترمینال",
        swatchPrimary = Color(0xFF00E676),
        swatchBg = Color(0xFF070A09)
    ),
    TITANIUM_MONO(
        id = "titanium_mono",
        title = "Titanium",
        subtitle = "تیتانیوم مونو",
        swatchPrimary = Color(0xFFD6DAE0),
        swatchBg = Color(0xFF08080A)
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
        background = Color(0xFF000000),
        surface = Color(0xFF1C1C1E),
        surfaceElevated = Color(0xFF2C2C2E),
        separator = Color(0xFF38383A),
        accent = Color(0xFF0A84FF),
        accentSoft = Color(0x260A84FF),
        onAccent = Color.White,
        secondaryAccent = Color(0xFF64D2FF),
        dockGlass = Color(0xDC161618),
        sheenColor = Color(0xFF64A8FF)
    )
    HivaPalette.TERMINAL_EMERALD -> HivaPaletteColors(
        palette = this,
        background = Color(0xFF070A09),
        surface = Color(0xFF101714),
        surfaceElevated = Color(0xFF192420),
        separator = Color(0xFF25352F),
        accent = Color(0xFF00E676),
        accentSoft = Color(0x2600E676),
        onAccent = Color(0xFF04140B),
        secondaryAccent = Color(0xFF00E5FF),
        dockGlass = Color(0xE00C1310),
        sheenColor = Color(0xFF00E676)
    )
    HivaPalette.TITANIUM_MONO -> HivaPaletteColors(
        palette = this,
        background = Color(0xFF08080A),
        surface = Color(0xFF15161A),
        surfaceElevated = Color(0xFF22242A),
        separator = Color(0xFF343740),
        accent = Color(0xFFD6DAE0),
        accentSoft = Color(0x24D6DAE0),
        onAccent = Color(0xFF0B0C0F),
        secondaryAccent = Color(0xFF9EA6B2),
        dockGlass = Color(0xE0121317),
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
 * Never touches config caches, networking, or ViewModel logic.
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
