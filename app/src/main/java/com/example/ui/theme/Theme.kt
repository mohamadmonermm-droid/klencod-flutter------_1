package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val IndustrialDarkColors = darkColorScheme(
    primary = SafetyAmberBright,
    onPrimary = SteelNavy950,
    primaryContainer = SafetyAmberDarkContainer,
    onPrimaryContainer = SafetyAmberBright,
    secondary = InspectionBlue,
    onSecondary = Color.White,
    secondaryContainer = InspectionBlueDarkContainer,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = WeldManufacturerGreenBright,
    onTertiary = SteelNavy950,
    background = SteelNavy950,
    onBackground = SteelSlate100,
    surface = SteelNavy900,
    onSurface = SteelSlate100,
    surfaceVariant = SteelNavy800,
    onSurfaceVariant = SteelSlate300,
    surfaceContainerLowest = Color(0xFF070C13),
    surfaceContainerLow = Color(0xFF0E1724),
    surfaceContainer = SteelNavy900,
    surfaceContainerHigh = SteelNavy800,
    surfaceContainerHighest = SteelNavy700,
    outline = SteelSlate600,
    outlineVariant = Color(0xFF1F2F42),
    error = WeldExternalRedBright,
    onError = Color.White,
    errorContainer = WeldExternalDarkContainer,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val IndustrialLightColors = lightColorScheme(
    primary = SteelNavy900,
    onPrimary = Color.White,
    primaryContainer = SafetyAmberSoft,
    onPrimaryContainer = SafetyAmber,
    secondary = InspectionBlue,
    onSecondary = Color.White,
    secondaryContainer = InspectionBlueSoft,
    onSecondaryContainer = Color(0xFF0369A1),
    tertiary = WeldManufacturerGreen,
    onTertiary = Color.White,
    background = SteelCanvasLight,
    onBackground = SteelNavy900,
    surface = SteelSurfaceLight,
    onSurface = SteelNavy900,
    surfaceVariant = SteelSurfaceHighLight,
    onSurfaceVariant = SteelSlate500,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color.White,
    surfaceContainerHigh = SteelSurfaceHighLight,
    surfaceContainerHighest = SteelSlate100,
    outline = SteelSlate300,
    outlineVariant = SteelSlate200,
    error = WeldExternalRed,
    onError = Color.White,
    errorContainer = WeldExternalSoft,
    onErrorContainer = Color(0xFF991B1B)
)

@Immutable
data class SemanticWeldColors(
    val manufacturer: Color,
    val manufacturerContainer: Color,
    val external: Color,
    val externalContainer: Color,
    val uncertain: Color,
    val uncertainContainer: Color,
    val accentAmber: Color,
    val accentAmberContainer: Color
)

private val LightSemanticColors = SemanticWeldColors(
    manufacturer = WeldManufacturerGreen,
    manufacturerContainer = WeldManufacturerSoft,
    external = WeldExternalRed,
    externalContainer = WeldExternalSoft,
    uncertain = WeldUncertainAmber,
    uncertainContainer = WeldUncertainSoft,
    accentAmber = SafetyAmber,
    accentAmberContainer = SafetyAmberSoft
)

private val DarkSemanticColors = SemanticWeldColors(
    manufacturer = WeldManufacturerGreenBright,
    manufacturerContainer = WeldManufacturerDarkContainer,
    external = WeldExternalRedBright,
    externalContainer = WeldExternalDarkContainer,
    uncertain = WeldUncertainAmberBright,
    uncertainContainer = WeldUncertainDarkContainer,
    accentAmber = SafetyAmberBright,
    accentAmberContainer = SafetyAmberDarkContainer
)

val LocalWeldColors = staticCompositionLocalOf { LightSemanticColors }

private val IndustrialShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun WeldInspectorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) IndustrialDarkColors else IndustrialLightColors
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    // Enforce Right-to-Left layout direction for the Arabic industrial inspection interface
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalWeldColors provides semanticColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = IndustrialTypography,
            shapes = IndustrialShapes,
            content = content
        )
    }
}
