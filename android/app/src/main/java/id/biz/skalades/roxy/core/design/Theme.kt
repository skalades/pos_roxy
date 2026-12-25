package id.biz.skalades.roxy.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val RoxyColorScheme = lightColorScheme(
    primary = RoxyColors.Primary,
    onPrimary = Color.White,
    primaryContainer = RoxyColors.PrimarySoft,
    onPrimaryContainer = RoxyColors.PrimaryDark,
    secondary = RoxyColors.Ink,
    onSecondary = Color.White,
    background = RoxyColors.Canvas,
    onBackground = RoxyColors.TextMain,
    surface = RoxyColors.Surface,
    onSurface = RoxyColors.TextMain,
    surfaceVariant = RoxyColors.SurfaceMuted,
    onSurfaceVariant = RoxyColors.TextMuted,
    outline = RoxyColors.Border,
    error = RoxyColors.DangerSolid,
    onError = Color.White,
    errorContainer = RoxyColors.DangerBg,
    onErrorContainer = RoxyColors.DangerText,
)

private val RoxyTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
        color = RoxyColors.TextMain
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
        color = RoxyColors.TextMain
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = RoxyColors.TextMain
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = RoxyColors.TextMain
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = RoxyColors.TextMain
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = RoxyColors.TextMuted
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp,
        color = RoxyColors.TextMuted
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.4.sp,
        color = RoxyColors.TextMuted
    )
)

@Composable
fun RoxyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RoxyColorScheme,
        typography = RoxyTypography,
        content = content
    )
}
