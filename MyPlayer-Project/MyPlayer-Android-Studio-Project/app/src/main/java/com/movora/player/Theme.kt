package com.movora.player

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

/** accent index used when the user picks their own colour */
const val CUSTOM_ACCENT = 100

enum class AccentColor(val label: String, val dark: Color, val light: Color) {
    Emerald("Emerald", Color(0xFF00C896), Color(0xFF007F63)),
    Sky("Sky", Color(0xFF5BC0F8), Color(0xFF0B6FA8)),
    Amber("Amber", Color(0xFFFFB74D), Color(0xFF9A5B00)),
    Rose("Rose", Color(0xFFFF8FA3), Color(0xFFB3204A)),
    Violet("Violet", Color(0xFFB39DFF), Color(0xFF5E35B1)),
    Orange("Orange", Color(0xFFFF8A50), Color(0xFFBF360C)),
    Teal("Teal", Color(0xFF4DD0E1), Color(0xFF00838F)),
    Lime("Lime", Color(0xFFC0E34D), Color(0xFF5A7300))
}

val PALETTE_NAMES = listOf("Graphite", "Slate", "Stone", "Charcoal")

private class Pal(
    val bg: Color, val surface: Color, val card: Color, val high: Color,
    val text: Color, val text2: Color, val outline: Color
)

private fun darkPal(index: Int, amoled: Boolean): Pal {
    if (amoled) return Pal(
        Color.Black, Color(0xFF080808), Color(0xFF141414), Color(0xFF1E1E1E),
        Color(0xFFF1F2F4), Color(0xFFA4A9B2), Color(0xFF3A3A3D)
    )
    return when (index) {
        1 -> Pal(Color(0xFF0F1318), Color(0xFF171C23), Color(0xFF222A33), Color(0xFF2C3642),
            Color(0xFFEEF2F7), Color(0xFF9FB0C2), Color(0xFF3E4B5A))           // cool slate
        2 -> Pal(Color(0xFF141312), Color(0xFF1C1B19), Color(0xFF282623), Color(0xFF34312D),
            Color(0xFFF4F1EC), Color(0xFFADA89F), Color(0xFF4D4943))           // warm stone
        3 -> Pal(Color(0xFF0E0E0F), Color(0xFF161617), Color(0xFF222224), Color(0xFF2D2D30),
            Color(0xFFF2F2F3), Color(0xFFA0A0A6), Color(0xFF424246))           // neutral charcoal
        else -> Pal(Color(0xFF131417), Color(0xFF1B1D21), Color(0xFF25282D), Color(0xFF30343A),
            Color(0xFFF1F2F4), Color(0xFFA4A9B2), Color(0xFF4A4F57))           // graphite
    }
}

private fun lightPal(index: Int): Pal = when (index) {
    1 -> Pal(Color(0xFFEFF3F7), Color.White, Color(0xFFE3E9F0), Color(0xFFD5DDE7),
        Color(0xFF131A22), Color(0xFF55637A), Color(0xFFB2BDCB))
    2 -> Pal(Color(0xFFF5F3F0), Color.White, Color(0xFFECE8E3), Color(0xFFE0DBD4),
        Color(0xFF1C1A17), Color(0xFF6B665E), Color(0xFFC4BEB5))
    3 -> Pal(Color(0xFFF3F3F4), Color.White, Color(0xFFE8E8EA), Color(0xFFDADADD),
        Color(0xFF151516), Color(0xFF5F5F66), Color(0xFFBDBDC2))
    else -> Pal(Color(0xFFF1F2F4), Color.White, Color(0xFFE9EBEF), Color(0xFFDDE0E6),
        Color(0xFF16181C), Color(0xFF5B616B), Color(0xFFB5BAC3))
}

private fun buildScheme(dark: Boolean, p: Pal, primary: Color): ColorScheme {
    val onPrimary = if (primary.luminance() > 0.45f) Color(0xFF101114) else Color.White
    val container = primary.copy(alpha = if (dark) 0.20f else 0.14f).compositeOver(p.surface)
    return if (dark) {
        darkColorScheme(
            primary = primary, onPrimary = onPrimary,
            primaryContainer = container, onPrimaryContainer = primary,
            secondary = p.text2, onSecondary = p.bg,
            secondaryContainer = container, onSecondaryContainer = primary,
            background = p.bg, onBackground = p.text,
            surface = p.surface, onSurface = p.text,
            surfaceVariant = p.card, onSurfaceVariant = p.text2,
            surfaceContainerLowest = p.bg, surfaceContainerLow = p.surface,
            surfaceContainer = p.surface, surfaceContainerHigh = p.card,
            surfaceContainerHighest = p.high,
            outline = p.outline, outlineVariant = p.high,
            error = Color(0xFFFF5252)
        )
    } else {
        lightColorScheme(
            primary = primary, onPrimary = onPrimary,
            primaryContainer = container, onPrimaryContainer = primary,
            secondary = p.text2, onSecondary = Color.White,
            secondaryContainer = container, onSecondaryContainer = primary,
            background = p.bg, onBackground = p.text,
            surface = p.surface, onSurface = p.text,
            surfaceVariant = p.card, onSurfaceVariant = p.text2,
            surfaceContainerLowest = p.surface, surfaceContainerLow = p.bg,
            surfaceContainer = p.surface, surfaceContainerHigh = p.card,
            surfaceContainerHighest = p.high,
            outline = p.outline, outlineVariant = p.high,
            error = Color(0xFFD32F2F)
        )
    }
}

@Composable
fun MyPlayerTheme(s: AppSettings, content: @Composable () -> Unit) {
    val dark = when (s.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current

    val scheme = if (s.dynamicColor && Build.VERSION.SDK_INT >= 31) {
        val base = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        if (dark && s.amoled) base.copy(
            background = Color.Black, surface = Color.Black,
            surfaceVariant = Color(0xFF141414),
            surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF080808),
            surfaceContainer = Color(0xFF0C0C0C), surfaceContainerHigh = Color(0xFF141414),
            surfaceContainerHighest = Color(0xFF1E1E1E)
        ) else base
    } else {
        val accents = AccentColor.values()
        val primary: Color = if (s.accent == CUSTOM_ACCENT) {
            val c = Color(s.customAccent)
            if (dark || c.luminance() <= 0.4f) c else lerp(c, Color.Black, 0.4f)
        } else {
            val a = accents[s.accent.coerceIn(0, accents.size - 1)]
            if (dark) a.dark else a.light
        }
        val pal = if (dark) darkPal(s.palette, s.amoled) else lightPal(s.palette)
        buildScheme(dark, pal, primary)
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
