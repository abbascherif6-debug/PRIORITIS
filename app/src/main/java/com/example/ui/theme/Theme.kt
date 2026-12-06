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
import androidx.compose.ui.unit.dp
import com.example.data.ImportanceLevel

@Immutable
data class PrioritisSemanticColors(
    val importanceLow: Color,
    val importanceMedium: Color,
    val importanceHigh: Color,
    val importanceCritical: Color,
    val whatsAppAccent: Color,
    val flashlightAccent: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val heroGlow: Color,
    val alertBgStart: Color,
    val alertBgEnd: Color,
    val goldAccent: Color,
    val limeAccent: Color
) {
    fun colorFor(level: ImportanceLevel): Color = when (level) {
        ImportanceLevel.LOW -> importanceLow
        ImportanceLevel.MEDIUM -> importanceMedium
        ImportanceLevel.HIGH -> importanceHigh
        ImportanceLevel.CRITICAL -> importanceCritical
    }
}

private val LightPrioritisSemanticColors = PrioritisSemanticColors(
    importanceLow = ImportanceLowLight,
    importanceMedium = ImportanceMediumLight,
    importanceHigh = ImportanceHighLight,
    importanceCritical = ImportanceCriticalLight,
    whatsAppAccent = PrioritisEmerald,
    flashlightAccent = GoldenBell,
    heroStart = HeroEmeraldStart,
    heroMid = HeroEmeraldMid,
    heroEnd = HeroEmeraldEnd,
    heroGlow = HeroGoldGlow,
    alertBgStart = AlertForestStart,
    alertBgEnd = AlertForestEnd,
    goldAccent = GoldenBell,
    limeAccent = LeafLimeAccent
)

private val DarkPrioritisSemanticColors = PrioritisSemanticColors(
    importanceLow = ImportanceLowDark,
    importanceMedium = ImportanceMediumDark,
    importanceHigh = ImportanceHighDark,
    importanceCritical = ImportanceCriticalDark,
    whatsAppAccent = LuminousEmerald,
    flashlightAccent = BrightBellGold,
    heroStart = HeroEmeraldStart,
    heroMid = HeroEmeraldMid,
    heroEnd = HeroEmeraldEnd,
    heroGlow = HeroGoldGlow,
    alertBgStart = AlertForestStart,
    alertBgEnd = AlertForestEnd,
    goldAccent = BrightBellGold,
    limeAccent = LuminousEmerald
)

val LocalPulseColors = staticCompositionLocalOf { LightPrioritisSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = LuminousEmerald,
    onPrimary = Color(0xFF00290C),
    primaryContainer = DeepEmeraldContainer,
    onPrimaryContainer = SoftMintTint,
    secondary = BrightBellGold,
    onSecondary = Color(0xFF332100),
    secondaryContainer = DeepGoldContainer,
    onSecondaryContainer = SoftGoldTint,
    tertiary = ImportanceLowDark,
    onTertiary = Color(0xFF002624),
    tertiaryContainer = Color(0xFF0E3D3A),
    onTertiaryContainer = Color(0xFFC2F5F1),
    background = PineObsidian,
    onBackground = CrispMintWhite,
    surface = ForestGraphite,
    onSurface = CrispMintWhite,
    surfaceVariant = MossCardDark,
    onSurfaceVariant = SoftSageTextDark,
    outline = PineOutlineDark,
    error = ImportanceCriticalDark,
    onError = Color(0xFF3B0808)
)

private val LightColorScheme = lightColorScheme(
    primary = PrioritisEmerald,
    onPrimary = Color.White,
    primaryContainer = PrioritisMintContainer,
    onPrimaryContainer = OnPrioritisMint,
    secondary = DeepForestSecondary,
    onSecondary = Color.White,
    secondaryContainer = SunburstContainer,
    onSecondaryContainer = OnSunburst,
    tertiary = GoldenBell,
    onTertiary = Color(0xFF2B1B00),
    tertiaryContainer = SunburstContainer,
    onTertiaryContainer = OnSunburst,
    background = MintAlabaster,
    onBackground = DeepPineInk,
    surface = PureWhiteSurface,
    onSurface = DeepPineInk,
    surfaceVariant = SoftSageSurface,
    onSurfaceVariant = MutedForestSlate,
    outline = SageOutline,
    error = ImportanceCriticalLight,
    onError = Color.White
)

private val PrioritisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PulseTaskTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkPrioritisSemanticColors else LightPrioritisSemanticColors

    CompositionLocalProvider(LocalPulseColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = PrioritisShapes,
            content = content
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) = PulseTaskTheme(darkTheme = darkTheme, content = content)
