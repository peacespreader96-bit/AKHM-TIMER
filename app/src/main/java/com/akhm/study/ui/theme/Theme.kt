package com.akhm.study.ui.theme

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.akhm.study.domain.AppThemeMode

@Immutable
data class AkhmColors(
    val isDark: Boolean,
    val bg: Color,
    val bg2: Color,
    val glass: Color,
    val glass2: Color,
    val line: Color,
    val line2: Color,
    val ink: Color,
    val muted: Color,
    val cyan: Color,
    val blue: Color,
    val violet: Color,
    val mint: Color,
    val amber: Color,
    val red: Color,
    val shadow: Color,
    val navSurface: Color,
    val inputBg: Color,
    val orbCyan: Color,
    val orbViolet: Color,
    val matrixLine: Color
)

val DarkAkhmColors = AkhmColors(
    isDark = true,
    bg = Color(0xFF070B17),
    bg2 = Color(0xFF0C1326),
    glass = Color(0xB3101930),
    glass2 = Color(0xD614203B),
    line = Color(0x2E8FAEE2),
    line2 = Color(0x5279EEFF),
    ink = Color(0xFFEFF8FF),
    muted = Color(0xFF9EB3CF),
    cyan = Color(0xFF6AF0FF),
    blue = Color(0xFF7D9CFF),
    violet = Color(0xFFBD8CFF),
    mint = Color(0xFF83FFD1),
    amber = Color(0xFFFFCF78),
    red = Color(0xFFFF7D98),
    shadow = Color(0x57000000),
    navSurface = Color(0xD4080F1F),
    inputBg = Color(0x45040A16),
    orbCyan = Color(0x8C32DAFF),
    orbViolet = Color(0x6BA15BFF),
    matrixLine = Color(0x1277A7E5)
)

val LightAkhmColors = AkhmColors(
    isDark = false,
    bg = Color(0xFFEAF1FB),
    bg2 = Color(0xFFDCE8F8),
    glass = Color(0xBDFFFFFF),
    glass2 = Color(0xE6FFFFFF),
    line = Color(0x29365382),
    line2 = Color(0x5C149CB8),
    ink = Color(0xFF12223C),
    muted = Color(0xFF586D89),
    cyan = Color(0xFF087F99),
    blue = Color(0xFF4269D8),
    violet = Color(0xFF8554BD),
    mint = Color(0xFF087D61),
    amber = Color(0xFF98600A),
    red = Color(0xFFB93458),
    shadow = Color(0x1F28436E),
    navSurface = Color(0xE0F7FBFF),
    inputBg = Color(0xA6FFFFFF),
    orbCyan = Color(0x5732DAFF),
    orbViolet = Color(0x47A15BFF),
    matrixLine = Color(0x0F365382)
)

val LocalAkhmColors = staticCompositionLocalOf { DarkAkhmColors }

private val AkhmTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        letterSpacing = 1.4.sp
    )
)

@Composable
fun AkhmTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val palette = if (themeMode == AppThemeMode.DARK) DarkAkhmColors else LightAkhmColors
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            background = palette.bg,
            surface = palette.glass,
            surfaceVariant = palette.glass2,
            onBackground = palette.ink,
            onSurface = palette.ink,
            onSurfaceVariant = palette.muted,
            primary = palette.cyan,
            secondary = palette.blue,
            tertiary = palette.violet,
            error = palette.red,
            outline = palette.line,
            outlineVariant = palette.line2
        )
    } else {
        lightColorScheme(
            background = palette.bg,
            surface = palette.glass,
            surfaceVariant = palette.glass2,
            onBackground = palette.ink,
            onSurface = palette.ink,
            onSurfaceVariant = palette.muted,
            primary = palette.cyan,
            secondary = palette.blue,
            tertiary = palette.violet,
            error = palette.red,
            outline = palette.line,
            outlineVariant = palette.line2
        )
    }

    CompositionLocalProvider(LocalAkhmColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AkhmTypography,
            content = content
        )
    }
}
