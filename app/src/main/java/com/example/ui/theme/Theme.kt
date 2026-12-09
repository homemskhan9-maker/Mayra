package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MyraDarkColorScheme = darkColorScheme(
    primary = ImperialGold,
    onPrimary = ObsidianBlack,
    primaryContainer = DeepBronzeGold,
    onPrimaryContainer = ChampagneGold,
    secondary = CrimsonRuby,
    onSecondary = IvoryWhite,
    secondaryContainer = Color(0xFF471219),
    onSecondaryContainer = IvoryWhite,
    tertiary = ChampagneGold,
    background = ObsidianBlack,
    onBackground = IvoryWhite,
    surface = MidnightSurface,
    onSurface = IvoryWhite,
    surfaceVariant = GlassCardElevated,
    onSurfaceVariant = MutedSilver,
    outline = SubtleBorderGold,
    error = CrimsonGlow,
    onError = ObsidianBlack
)

private val MyraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun MyraAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MyraDarkColorScheme,
        typography = MyraTypography,
        shapes = MyraShapes,
        content = content
    )
}
