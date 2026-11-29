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

private val LightColorScheme = lightColorScheme(
    primary = PurplePrimary,
    onPrimary = Color.White,
    primaryContainer = PurpleSoft,
    onPrimaryContainer = PurplePrimaryVariant,
    secondary = PurpleAccent,
    onSecondary = Color.White,
    secondaryContainer = PurpleSoftContainer,
    onSecondaryContainer = PurplePrimary,
    tertiary = EmeraldSuccess,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = Color(0xFF065F46),
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = Color(0xFF991B1B),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = PurpleBorder,
    outlineVariant = Color(0xFFECE7F8)
)

private val DarkColorScheme = darkColorScheme(
    primary = PurpleDarkPrimary,
    onPrimary = PurpleDarkOnPrimary,
    primaryContainer = PurpleDarkPrimaryContainer,
    onPrimaryContainer = PurpleDarkOnPrimaryContainer,
    secondary = PurpleDarkSecondary,
    onSecondary = PurpleDarkOnPrimary,
    secondaryContainer = PurpleDarkSurfaceVariant,
    onSecondaryContainer = PurpleDarkOnPrimaryContainer,
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = EmeraldDarkContainer,
    onTertiaryContainer = Color(0xFFA7F3D0),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = CrimsonDarkContainer,
    onErrorContainer = Color(0xFFFEE2E2),
    background = PurpleDarkBackground,
    onBackground = Color(0xFFF5F3FF),
    surface = PurpleDarkSurface,
    onSurface = Color(0xFFF5F3FF),
    surfaceVariant = PurpleDarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFC4B8E0),
    outline = PurpleDarkOutline,
    outlineVariant = Color(0xFF2D2442)
)

val MessShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MessManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MessTypography,
        shapes = MessShapes,
        content = content
    )
}
