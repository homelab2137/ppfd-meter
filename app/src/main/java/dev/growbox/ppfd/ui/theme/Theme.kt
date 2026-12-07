package dev.growbox.ppfd.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.growbox.ppfd.model.LightVerdict

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Jasny"),
    DARK("dark", "Ciemny");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

private val BotanicalLightColors = lightColorScheme(
    primary = Color(0xFF1F6A3D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCBEFD5),
    onPrimaryContainer = Color(0xFF062914),
    secondary = Color(0xFF476452),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD7E7DB),
    onSecondaryContainer = Color(0xFF10281A),
    tertiary = Color(0xFF8B5A0E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFAE6C3),
    onTertiaryContainer = Color(0xFF2D1A00),
    background = Color(0xFFF2F5EF),
    onBackground = Color(0xFF121C15),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121C15),
    surfaceVariant = Color(0xFFE3EAE0),
    onSurfaceVariant = Color(0xFF47574C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF2EA),
    surfaceContainer = Color(0xFFE5ECE1),
    surfaceContainerHigh = Color(0xFFDCE5D8),
    outline = Color(0xFF75857A),
    outlineVariant = Color(0xFFD0DBD0),
    error = Color(0xFFB42318),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF55110B),
)

private val BotanicalDarkColors = darkColorScheme(
    primary = Color(0xFF76D996),
    onPrimary = Color(0xFF04391B),
    primaryContainer = Color(0xFF164F2C),
    onPrimaryContainer = Color(0xFFC5F4D2),
    secondary = Color(0xFFB3CCB9),
    onSecondary = Color(0xFF1F3527),
    secondaryContainer = Color(0xFF2E4536),
    onSecondaryContainer = Color(0xFFD4E8D9),
    tertiary = Color(0xFFF3BC62),
    onTertiary = Color(0xFF442A00),
    tertiaryContainer = Color(0xFF593A0A),
    onTertiaryContainer = Color(0xFFFDE5BC),
    background = Color(0xFF0D140F),
    onBackground = Color(0xFFE6EFE8),
    surface = Color(0xFF151F18),
    onSurface = Color(0xFFE6EFE8),
    surfaceVariant = Color(0xFF222E26),
    onSurfaceVariant = Color(0xFFA6B8AB),
    surfaceContainerLowest = Color(0xFF0B110D),
    surfaceContainerLow = Color(0xFF1E2B22),
    surfaceContainer = Color(0xFF233228),
    surfaceContainerHigh = Color(0xFF2B3D31),
    outline = Color(0xFF718376),
    outlineVariant = Color(0xFF2A3A2F),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF540F0B),
    errorContainer = Color(0xFF4B1513),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Immutable
data class BotanicalSemanticColors(
    val optimalFg: Color,
    val optimalBg: Color,
    val warningFg: Color,
    val warningBg: Color,
    val dangerFg: Color,
    val dangerBg: Color,
    val gaugeTrack: Color,
    val gaugeOptimalArc: Color,
    val gaugeWarningArc: Color,
    val cardBorder: Color,
    val isDark: Boolean,
) {
    fun fgFor(verdict: LightVerdict): Color = when (verdict) {
        LightVerdict.OPTIMAL -> optimalFg
        LightVerdict.SLIGHTLY_LOW, LightVerdict.SLIGHTLY_HIGH -> warningFg
        LightVerdict.TOO_DARK, LightVerdict.TOO_BRIGHT -> dangerFg
    }

    fun bgFor(verdict: LightVerdict): Color = when (verdict) {
        LightVerdict.OPTIMAL -> optimalBg
        LightVerdict.SLIGHTLY_LOW, LightVerdict.SLIGHTLY_HIGH -> warningBg
        LightVerdict.TOO_DARK, LightVerdict.TOO_BRIGHT -> dangerBg
    }
}

private val LightSemanticColors = BotanicalSemanticColors(
    optimalFg = Color(0xFF156532),
    optimalBg = Color(0xFFD6F3DF),
    warningFg = Color(0xFF945600),
    warningBg = Color(0xFFFEF0CF),
    dangerFg = Color(0xFFB42318),
    dangerBg = Color(0xFFFEE4E2),
    gaugeTrack = Color(0xFFDDE5DA),
    gaugeOptimalArc = Color(0xFF2B8A4E),
    gaugeWarningArc = Color(0xFFE09F3E),
    cardBorder = Color(0xFFD5DFD2),
    isDark = false,
)

private val DarkSemanticColors = BotanicalSemanticColors(
    optimalFg = Color(0xFF7CE09B),
    optimalBg = Color(0xFF143C23),
    warningFg = Color(0xFFF7C261),
    warningBg = Color(0xFF3E2B07),
    dangerFg = Color(0xFFFF8A80),
    dangerBg = Color(0xFF471614),
    gaugeTrack = Color(0xFF26352B),
    gaugeOptimalArc = Color(0xFF56C97F),
    gaugeWarningArc = Color(0xFFDFA343),
    cardBorder = Color(0xFF28382D),
    isDark = true,
)

val LocalBotanicalColors = staticCompositionLocalOf { LightSemanticColors }

private val BotanicalTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 62.sp,
        lineHeight = 66.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun PpfdMeterTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) BotanicalDarkColors else BotanicalLightColors
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalBotanicalColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BotanicalTypography,
            content = content,
        )
    }
}
