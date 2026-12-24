package com.example.proje.ui

import com.example.proje.util.*

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.example.proje.data.AccentPalette
import com.example.proje.data.AppSettings
import com.example.proje.data.ThemeMode
import com.example.proje.model.Priority
import com.example.proje.platform.applySystemBarStyle

val DoneGreen = Color(0xFF16A34A)
val DoneGreenDark = Color(0xFF4ADE80)
val TodayOrange = Color(0xFFEA580C)
val TodayOrangeDark = Color(0xFFFB923C)
val ScaffoldBackground = Color(0xFFF6F6FB)

private val OtsLightColorScheme = lightColorScheme(
    primary = Color(0xFF5A5892),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2DFFF),
    onPrimaryContainer = Color(0xFF424178),
    secondary = Color(0xFF5E5C71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E0F9),
    onSecondaryContainer = Color(0xFF464559),
    tertiary = Color(0xFF7A5368),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8EA),
    onTertiaryContainer = Color(0xFF603C50),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFFCF8FF),
    onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFFCF8FF),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE4E1EC),
    onSurfaceVariant = Color(0xFF47464F),
    outline = Color(0xFF787680),
    outlineVariant = Color(0xFFC8C5D0),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF313036),
    inverseOnSurface = Color(0xFFF3EFF7),
    inversePrimary = Color(0xFFC3C0FF),
    surfaceDim = Color(0xFFDCD9E0),
    surfaceBright = Color(0xFFFCF8FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F2FA),
    surfaceContainer = Color(0xFFF0ECF4),
    surfaceContainerHigh = Color(0xFFEAE7EF),
    surfaceContainerHighest = Color(0xFFE5E1E9),
)

private val OtsDarkColorScheme = darkColorScheme(
    primary = Color(0xFFC3C0FF),
    onPrimary = Color(0xFF2B2A5C),
    primaryContainer = Color(0xFF424178),
    onPrimaryContainer = Color(0xFFE2DFFF),
    secondary = Color(0xFFC7C4DD),
    onSecondary = Color(0xFF303044),
    secondaryContainer = Color(0xFF464559),
    onSecondaryContainer = Color(0xFFE3E0F9),
    tertiary = Color(0xFFE5B9D0),
    onTertiary = Color(0xFF442637),
    tertiaryContainer = Color(0xFF603C50),
    onTertiaryContainer = Color(0xFFFFD8EA),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF131218),
    onBackground = Color(0xFFE5E1E9),
    surface = Color(0xFF131218),
    onSurface = Color(0xFFE5E1E9),
    surfaceVariant = Color(0xFF47464F),
    onSurfaceVariant = Color(0xFFC8C5D0),
    outline = Color(0xFF928F99),
    outlineVariant = Color(0xFF47464F),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE5E1E9),
    inverseOnSurface = Color(0xFF313036),
    inversePrimary = Color(0xFF5A5892),
    surfaceDim = Color(0xFF131218),
    surfaceBright = Color(0xFF39383F),
    surfaceContainerLowest = Color(0xFF0E0D12),
    surfaceContainerLow = Color(0xFF1B1A20),
    surfaceContainer = Color(0xFF1F1E25),
    surfaceContainerHigh = Color(0xFF2A2930),
    surfaceContainerHighest = Color(0xFF35343B),
)

/** Ders adından türetilen sabit renk paleti (açık ve koyu temada okunaklı tonlar). */
private val subjectPalette = listOf(
    Color(0xFF2563EB),
    Color(0xFFDB2777),
    Color(0xFF7C3AED),
    Color(0xFF0891B2),
    Color(0xFF16A34A),
    Color(0xFFD97706),
    Color(0xFFDC2626),
    Color(0xFF4F46E5),
    Color(0xFF0D9488),
    Color(0xFF9333EA),
    Color(0xFFB45309),
    Color(0xFF475569),
)

private fun normalizedSubjectKey(value: String): String = value
    .lowercase()
    .replace("i\u0307", "i")
    .replace('ı', 'i')
    .replace('İ', 'i')
    .replace('I', 'i')
    .replace(Regex("\\s+"), " ")
    .trim()

/** Seçili vurgu rengi; gradyanlar ve özel görseller buradan beslenir. */
val LocalAccentPalette = staticCompositionLocalOf { AccentPalette.VIOLET }

private fun lightSchemeFor(palette: AccentPalette): ColorScheme = OtsLightColorScheme.copy(
    primary = palette.primaryLight,
    onPrimary = Color.White,
    primaryContainer = lerp(Color.White, palette.primaryLight, 0.18f),
    onPrimaryContainer = lerp(palette.primaryLight, Color.Black, 0.32f),
    inversePrimary = palette.primaryDark,
    tertiary = palette.secondaryLight,
    onTertiary = Color.White,
    tertiaryContainer = lerp(Color.White, palette.secondaryLight, 0.18f),
    onTertiaryContainer = lerp(palette.secondaryLight, Color.Black, 0.32f),
)

private fun darkSchemeFor(palette: AccentPalette): ColorScheme = OtsDarkColorScheme.copy(
    primary = palette.primaryDark,
    onPrimary = lerp(palette.primaryDark, Color.Black, 0.72f),
    primaryContainer = lerp(OtsDarkColorScheme.surface, palette.primaryLight, 0.42f),
    onPrimaryContainer = lerp(Color.White, palette.primaryDark, 0.18f),
    inversePrimary = palette.primaryLight,
    tertiary = palette.secondaryDark,
    onTertiary = lerp(palette.secondaryDark, Color.Black, 0.72f),
    tertiaryContainer = lerp(OtsDarkColorScheme.surface, palette.secondaryLight, 0.42f),
    onTertiaryContainer = lerp(Color.White, palette.secondaryDark, 0.18f),
)

/** Seçili vurgu renginin canlı gradyanı. */
@Composable
fun accentBrush(): Brush {
    val palette = LocalAccentPalette.current
    return remember(palette) {
        Brush.linearGradient(listOf(palette.gradientStart, palette.gradientEnd))
    }
}

/** Seçili tema koyu mu? */
@Composable
fun isDarkScheme(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/** Ders adına göre her zaman aynı rengi döndürür. */
fun subjectColor(subject: String): Color {
    val key = normalizedSubjectKey(if (subject.isBlank()) "Genel" else subject)
    var hash = 0
    for (ch in key) {
        hash = hash * 31 + ch.code
    }
    val index = ((hash % subjectPalette.size) + subjectPalette.size) % subjectPalette.size
    return subjectPalette[index]
}

/** Koyu temaya göre uyarlanmış başarı (tamamlanan) rengi. */
fun doneColor(scheme: androidx.compose.material3.ColorScheme): Color =
    if (scheme.surface.luminance() < 0.5f) DoneGreenDark else DoneGreen

/** Koyu temaya göre uyarlanmış "bugün" rengi. */
fun todayColor(scheme: androidx.compose.material3.ColorScheme): Color =
    if (scheme.surface.luminance() < 0.5f) TodayOrangeDark else TodayOrange

/** Öncelik seviyesine göre renk. */
@Composable
fun priorityColor(priority: Priority): Color {
    val scheme = MaterialTheme.colorScheme
    return when (priority) {
        Priority.HIGH -> scheme.error
        Priority.MEDIUM -> todayColor(scheme)
        Priority.LOW -> scheme.onSurfaceVariant
    }
}

@Composable
fun OtsTheme(content: @Composable () -> Unit) {
    val settings = AppSettings.instance
    val dark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = settings.accent
    val scheme = remember(palette, dark) {
        if (dark) darkSchemeFor(palette) else lightSchemeFor(palette)
    }
    applySystemBarStyle(dark)
    CompositionLocalProvider(LocalAccentPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography(),
            content = content,
        )
    }
}
