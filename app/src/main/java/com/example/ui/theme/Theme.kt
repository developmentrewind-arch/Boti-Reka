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

private val BotKuDarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF042519),
    primaryContainer = EmeraldPrimary,
    onPrimaryContainer = MintContainer,
    secondary = Color(0xFF8CD6CF),
    onSecondary = Color(0xFF042B28),
    secondaryContainer = TealSecondary,
    onSecondaryContainer = TealContainer,
    tertiary = AmberAccent,
    onTertiary = Color(0xFF332000),
    tertiaryContainer = Color(0xFF5C3E00),
    onTertiaryContainer = AmberContainer,
    background = SlateDarkBg,
    onBackground = TextDarkPrimary,
    surface = SlateDarkSurface,
    onSurface = TextDarkPrimary,
    surfaceVariant = SlateDarkSurfaceHigh,
    onSurfaceVariant = TextDarkSecondary,
    surfaceContainerLowest = SlateDarkBg,
    surfaceContainerLow = SlateDarkSurface,
    surfaceContainer = SlateDarkSurfaceHigh,
    surfaceContainerHigh = SlateDarkSurfaceHighest,
    surfaceContainerHighest = Color(0xFF28423C),
    outline = SlateDarkOutline,
    outlineVariant = Color(0xFF223631),
    error = ErrorDark,
    onError = Color(0xFF690005),
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
)

private val BotKuLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = TealContainer,
    onSecondaryContainer = OnTealContainer,
    tertiary = Color(0xFF9C6B00),
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    background = SoftLightBg,
    onBackground = TextLightPrimary,
    surface = SoftLightSurface,
    onSurface = TextLightPrimary,
    surfaceVariant = SoftLightSurfaceHigh,
    onSurfaceVariant = TextLightSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6FAF8),
    surfaceContainer = SoftLightSurfaceHigh,
    surfaceContainerHigh = Color(0xFFDFECE6),
    surfaceContainerHighest = Color(0xFFD5E5DE),
    outline = SoftLightOutline,
    outlineVariant = Color(0xFFDAE6E0),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

val BotKuShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun BotKuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) BotKuDarkColorScheme else BotKuLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BotKuTypography,
        shapes = BotKuShapes,
        content = content,
    )
}
