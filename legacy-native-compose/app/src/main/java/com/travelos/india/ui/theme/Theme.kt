// Colours and type taken from the website: dark "space" by default, "Blue & White" as the light option.
package com.travelos.india.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data class TosColors(
    val bg: Color, val navy: Color, val panel: Color, val panel2: Color, val line: Color, val text: Color, val muted: Color,
    val accent: Color, val accent2: Color, val onAccent: Color, val saffron: Color, val green: Color, val red: Color, val light: Boolean,
) {
    val gradient: Brush get() = Brush.horizontalGradient(listOf(accent, accent2))
}

/** name -> (label, first colour, second colour) */
val ACCENTS: Map<String, Triple<String, Color, Color>> = linkedMapOf(
    "classic" to Triple("Classic", Color(0xFF3D7CFF), Color(0xFF22E5D0)),
    "orange" to Triple("Saffron", Color(0xFFF26B21), Color(0xFFFF9A5C)),
    "rose" to Triple("Rose", Color(0xFFE0457B), Color(0xFFFF7BA6)),
    "purple" to Triple("Purple", Color(0xFF7E22CE), Color(0xFFC084FC)),
    "green" to Triple("Green", Color(0xFF1E9E5A), Color(0xFF4ADE80)),
    "gold" to Triple("Gold", Color(0xFFCA8A04), Color(0xFFFACC15)),
)

private fun colors(light: Boolean, accent: String): TosColors {
    val (_, first, second) = ACCENTS[accent] ?: ACCENTS.getValue("classic")
    val highlight = if (light) first else second
    return if (light) TosColors(
        bg = Color(0xFFEDF3FF), navy = Color(0xFFFFFFFF), panel = Color(0xFFFFFFFF), panel2 = Color(0xFFF3F7FF),
        line = Color(0x1F102456), text = Color(0xFF0E1A3A), muted = Color(0xFF55657F), accent = first, accent2 = second,
        onAccent = Color(0xFF04101A), saffron = Color(0xFFE8590C), green = Color(0xFF15803D), red = Color(0xFFD92D20), light = true,
    ).copy(accent = highlight)
    else TosColors(
        bg = Color(0xFF05060C), navy = Color(0xFF0D1226), panel = Color(0xFF131A34), panel2 = Color(0xFF181F3E),
        line = Color(0x24FFFFFF), text = Color(0xFFF3F5FA), muted = Color(0xFF8892AA), accent = first, accent2 = second,
        onAccent = Color(0xFF04101A), saffron = Color(0xFFFF8A3D), green = Color(0xFF33C97F), red = Color(0xFFFF5C6C), light = false,
    )
}

private val LocalTos = staticCompositionLocalOf { colors(false, "classic") }

object Tos {
    val c: TosColors @Composable get() = LocalTos.current
}

private fun style(size: Int, weight: FontWeight, line: Int) = TextStyle(fontSize = size.sp, fontWeight = weight, lineHeight = line.sp)

private val Type = Typography(
    headlineMedium = style(26, FontWeight.ExtraBold, 32),
    headlineSmall = style(22, FontWeight.ExtraBold, 28),
    titleLarge = style(19, FontWeight.ExtraBold, 25),
    titleMedium = style(16, FontWeight.Bold, 22),
    titleSmall = style(14, FontWeight.Bold, 19),
    bodyLarge = style(15, FontWeight.Normal, 22),
    bodyMedium = style(14, FontWeight.Normal, 20),
    bodySmall = style(12, FontWeight.Normal, 17),
    labelLarge = style(14, FontWeight.Bold, 18),
    labelMedium = style(12, FontWeight.SemiBold, 16),
    labelSmall = style(11, FontWeight.SemiBold, 14),
)

@Composable
fun TosTheme(light: Boolean, accent: String, content: @Composable () -> Unit) {
    val c = colors(light, accent)
    val base = if (light) lightColorScheme() else darkColorScheme()
    val scheme = base.copy(
        primary = if (light) c.accent else c.accent2, onPrimary = if (light) Color.White else c.onAccent,
        primaryContainer = c.panel2, onPrimaryContainer = c.text, secondary = c.accent, secondaryContainer = c.panel2,
        onSecondaryContainer = c.text, tertiary = c.saffron, background = c.bg, onBackground = c.text, surface = c.panel,
        onSurface = c.text, surfaceVariant = c.panel2, onSurfaceVariant = c.muted, surfaceContainer = c.panel,
        surfaceContainerHigh = c.panel, surfaceContainerHighest = c.panel2, surfaceContainerLow = c.navy,
        outline = c.line, outlineVariant = c.line, error = c.red,
    )
    CompositionLocalProvider(LocalTos provides c) {
        MaterialTheme(colorScheme = scheme, typography = Type, content = content)
    }
}
