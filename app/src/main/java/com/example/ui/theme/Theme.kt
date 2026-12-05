package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AnikaDarkColorScheme = darkColorScheme(
    primary = ElectricVolt,
    onPrimary = ObsidianVoid,
    primaryContainer = VoltTint,
    onPrimaryContainer = ElectricVoltBright,
    secondary = TerminalWhite,
    onSecondary = ObsidianVoid,
    secondaryContainer = ElevatedGraphite,
    onSecondaryContainer = TerminalWhite,
    tertiary = ElectricVoltBright,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TerminalWhite,
    surface = ConsoleSurface,
    onSurface = TerminalWhite,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = BrightSilver,
    outline = HairlineBorder,
    outlineVariant = CrispLabel,
    error = AlertCrimson,
    onError = ObsidianVoid,
    errorContainer = AlertCrimsonSurface,
    onErrorContainer = AlertCrimson
)

val AnikaShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun AnikaNexusTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AnikaDarkColorScheme,
        typography = AnikaTypography,
        shapes = AnikaShapes,
        content = content
    )
}
