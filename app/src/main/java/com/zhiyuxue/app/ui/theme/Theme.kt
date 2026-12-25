package com.zhiyuxue.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Mirrors web/src/styles.css :root tokens. */
object SiteColors {
    val ink = Color(0xFF1A2332)
    val muted = Color(0xFF5C6B7A)
    val line = Color(0xFFE3EBF1)
    val surface = Color(0xFFFFFFFF)
    val canvas = Color(0xFFF4F6F8)
    val accent = Color(0xFF1A73A8)
    val accentSoft = Color(0xFFEEF5FA)
    val danger = Color(0xFFB42318)
    val ok = Color(0xFF1F6B3A)
}

val SiteCardShape = RoundedCornerShape(6.dp)
val SiteControlShape = RoundedCornerShape(4.dp)

private val LightColors = lightColorScheme(
    primary = SiteColors.accent,
    onPrimary = Color.White,
    primaryContainer = SiteColors.accentSoft,
    onPrimaryContainer = SiteColors.accent,
    background = SiteColors.canvas,
    surface = SiteColors.surface,
    onBackground = SiteColors.ink,
    onSurface = SiteColors.ink,
    onSurfaceVariant = SiteColors.muted,
    outline = SiteColors.line,
    error = SiteColors.danger,
    secondaryContainer = SiteColors.accentSoft,
    onSecondaryContainer = SiteColors.accent
)

private val SiteTypography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = SiteColors.ink
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = SiteColors.ink
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = SiteColors.muted
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        color = SiteColors.ink
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        color = SiteColors.ink
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        color = SiteColors.ink
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        color = SiteColors.muted
    )
)

@Composable
fun ZhiYuXueTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = SiteTypography,
        content = content
    )
}
