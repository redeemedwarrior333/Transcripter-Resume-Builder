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

private val FolioLightColorScheme = lightColorScheme(
    primary = OxfordNavy,
    onPrimary = Color.White,
    primaryContainer = OxfordNavyContainer,
    onPrimaryContainer = OxfordNavyDarkText,
    secondary = ParchmentAmber,
    onSecondary = Color.White,
    secondaryContainer = ParchmentAmberContainer,
    onSecondaryContainer = ParchmentAmberDarkText,
    tertiary = SageTeal,
    onTertiary = Color.White,
    tertiaryContainer = SageTealContainer,
    onTertiaryContainer = SageTealDarkText,
    background = IvoryBackground,
    onBackground = OxfordNavy,
    surface = IvorySurface,
    onSurface = SlateInk,
    surfaceVariant = IvorySurfaceMid,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = IvorySurfaceLow,
    surfaceContainer = IvorySurfaceMid,
    surfaceContainerHigh = IvorySurfaceHigh,
    outline = SlateOutline,
    outlineVariant = SlateOutlineVariant,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = CrimsonErrorDark
)

private val FolioDarkColorScheme = darkColorScheme(
    primary = IceBluePrimary,
    onPrimary = OxfordNavyDarkText,
    primaryContainer = IceBlueContainer,
    onPrimaryContainer = IceBlueText,
    secondary = WarmGoldDark,
    onSecondary = ParchmentAmberDarkText,
    secondaryContainer = WarmGoldContainerDark,
    onSecondaryContainer = ParchmentAmberContainer,
    tertiary = MintTealDark,
    onTertiary = SageTealDarkText,
    tertiaryContainer = MintTealContainerDark,
    onTertiaryContainer = SageTealContainer,
    background = MidnightBackground,
    onBackground = LightInk,
    surface = MidnightSurface,
    onSurface = LightInk,
    surfaceVariant = MidnightSurfaceMid,
    onSurfaceVariant = LightInkSecondary,
    surfaceContainerLowest = MidnightBackground,
    surfaceContainerLow = MidnightSurfaceLow,
    surfaceContainer = MidnightSurfaceMid,
    surfaceContainerHigh = MidnightSurfaceHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

val FolioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FolioPressTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FolioDarkColorScheme else FolioLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FolioTypography,
        shapes = FolioShapes,
        content = content
    )
}
