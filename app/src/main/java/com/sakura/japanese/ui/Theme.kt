package com.sakura.japanese.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.sakura.japanese.R

/** Bundled Noto Sans JP subset, so kanji use Japanese rather than Chinese letter shapes. */
val JapaneseFont = FontFamily(Font(R.font.sakura_jp))

private val Light = lightColorScheme(
    primary = Color(0xFFB03A6A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E4),
    onPrimaryContainer = Color(0xFF3E0021),
    secondary = Color(0xFF8A5060),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE6EC),
    onSecondaryContainer = Color(0xFF37101D),
    tertiary = Color(0xFF3F6B4F),
    tertiaryContainer = Color(0xFFD5EFD9),
    onTertiaryContainer = Color(0xFF0B2413),
    background = Color(0xFFFFF8F3),
    onBackground = Color(0xFF231A1C),
    surface = Color(0xFFFFF8F3),
    onSurface = Color(0xFF231A1C),
    surfaceVariant = Color(0xFFF6E7E9),
    onSurfaceVariant = Color(0xFF55434A),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFCEDF0),
    surfaceContainerHigh = Color(0xFFF9E8EB),
    surfaceContainerHighest = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFFB1C8),
    onPrimary = Color(0xFF5E1138),
    primaryContainer = Color(0xFF7D294F),
    onPrimaryContainer = Color(0xFFFFD9E4),
    secondary = Color(0xFFE5BCC6),
    onSecondary = Color(0xFF442931),
    secondaryContainer = Color(0xFF5D3F47),
    onSecondaryContainer = Color(0xFFFFD9E1),
    tertiary = Color(0xFFA6D3B1),
    tertiaryContainer = Color(0xFF274E36),
    onTertiaryContainer = Color(0xFFC1F0CC),
    background = Color(0xFF1A1216),
    onBackground = Color(0xFFF0DEE2),
    surface = Color(0xFF1A1216),
    onSurface = Color(0xFFF0DEE2),
    surfaceVariant = Color(0xFF514347),
    onSurfaceVariant = Color(0xFFD6C1C6),
    surfaceContainerLow = Color(0xFF241A1F),
    surfaceContainer = Color(0xFF291E23),
    surfaceContainerHigh = Color(0xFF34282D),
    surfaceContainerHighest = Color(0xFF2C2126),
)

private fun japaneseTypography(): Typography {
    val t = Typography()
    fun androidx.compose.ui.text.TextStyle.jp() = copy(fontFamily = JapaneseFont)
    return Typography(
        displayLarge = t.displayLarge.jp(), displayMedium = t.displayMedium.jp(),
        displaySmall = t.displaySmall.jp(), headlineLarge = t.headlineLarge.jp(),
        headlineMedium = t.headlineMedium.jp(), headlineSmall = t.headlineSmall.jp(),
        titleLarge = t.titleLarge.jp(), titleMedium = t.titleMedium.jp(),
        titleSmall = t.titleSmall.jp(), bodyLarge = t.bodyLarge.jp(),
        bodyMedium = t.bodyMedium.jp(), bodySmall = t.bodySmall.jp(),
        labelLarge = t.labelLarge.jp(), labelMedium = t.labelMedium.jp(),
        labelSmall = t.labelSmall.jp(),
    )
}

@Composable
fun SakuraTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = japaneseTypography(),
        shapes = Shapes(medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp)),
        content = content,
    )
}
