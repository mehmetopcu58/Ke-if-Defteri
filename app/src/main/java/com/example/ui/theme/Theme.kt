package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KesifLightColorScheme = lightColorScheme(
    primary = KesifBlue,
    onPrimary = Color.White,
    primaryContainer = KesifBlueSoft,
    onPrimaryContainer = KesifNavy,
    secondary = KesifNavy,
    onSecondary = Color.White,
    secondaryContainer = KesifSurfaceVariant,
    onSecondaryContainer = KesifNavy,
    tertiary = KesifAmber,
    onTertiary = Color.White,
    tertiaryContainer = KesifAmberSoft,
    onTertiaryContainer = Color(0xFF6B3800),
    background = KesifBackground,
    onBackground = KesifTextPrimary,
    surface = KesifSurface,
    onSurface = KesifTextPrimary,
    surfaceVariant = KesifSurfaceVariant,
    onSurfaceVariant = KesifTextSecondary,
    outline = KesifOutline,
    outlineVariant = KesifOutlineSoft,
    error = KesifRed,
    onError = Color.White,
    errorContainer = KesifRedSoft,
    onErrorContainer = KesifRed,
)

private val KesifDarkColorScheme = darkColorScheme(
    primary = Color(0xFF6BA6FF),
    onPrimary = KesifNavyDeep,
    primaryContainer = Color(0xFF1A3A6A),
    onPrimaryContainer = Color(0xFFD9E6FF),
    secondary = Color(0xFF9FB8DC),
    onSecondary = KesifNavyDeep,
    secondaryContainer = KesifDarkSurfaceVariant,
    onSecondaryContainer = KesifDarkText,
    tertiary = Color(0xFFFFB25E),
    onTertiary = Color(0xFF472300),
    tertiaryContainer = Color(0xFF5D3408),
    onTertiaryContainer = Color(0xFFFFE1C2),
    background = KesifDarkBg,
    onBackground = KesifDarkText,
    surface = KesifDarkSurface,
    onSurface = KesifDarkText,
    surfaceVariant = KesifDarkSurfaceVariant,
    onSurfaceVariant = KesifDarkTextSecondary,
    outline = KesifDarkOutline,
    outlineVariant = Color(0xFF23354C),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF5F0E0E),
    errorContainer = Color(0xFF4E1B1B),
    onErrorContainer = Color(0xFFFFDAD6),
)

val KesifShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun KesifDefteriTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) KesifDarkColorScheme else KesifLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = KesifTypography,
        shapes = KesifShapes,
        content = content,
    )
}
