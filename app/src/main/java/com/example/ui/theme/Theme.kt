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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPreset
import com.example.data.model.ThemeMode

@Immutable
data class SoraVisuals(
    val glassSurface: Color = SoraGlassDark,
    val glassBorder: Color = SoraBorderDark,
    val glassBorderStrong: Color = SoraBorderStrongDark,
    val cardRadius: Dp = 20.dp,
    val pillRadius: Dp = 26.dp,
    val glassOpacity: Float = 0.78f,
    val reducedMotion: Boolean = false,
    val reducedTransparency: Boolean = false,
    val gradientAccent: Boolean = true,
    val isDark: Boolean = true,
    val secondaryAccent: Color = ElectricBluePrimary,
)

val LocalSoraVisuals = staticCompositionLocalOf { SoraVisuals() }

private fun accentPair(preset: AccentPreset): Triple<Color, Color, Color> = when (preset) {
    AccentPreset.VIOLET -> Triple(VioletPrimary, VioletContainer, ElectricBluePrimary)
    AccentPreset.ELECTRIC_BLUE -> Triple(ElectricBluePrimary, ElectricBlueContainer, VioletPrimary)
    AccentPreset.CYAN -> Triple(CyanAuroraPrimary, CyanAuroraContainer, ElectricBluePrimary)
    AccentPreset.ROSE -> Triple(RoseQuartzPrimary, RoseQuartzContainer, VioletPrimary)
    AccentPreset.EMERALD -> Triple(EmeraldMintPrimary, EmeraldMintContainer, CyanAuroraPrimary)
    AccentPreset.AMBER -> Triple(AmberGoldPrimary, AmberGoldContainer, RoseQuartzPrimary)
}

@Composable
fun SoraTheme(
    themeMode: ThemeMode = ThemeMode.AMOLED,
    accentPreset: AccentPreset = AccentPreset.VIOLET,
    cornerRadiusDp: Int = 20,
    glassOpacity: Float = 0.78f,
    fontScale: Float = 1f,
    reducedMotion: Boolean = false,
    reducedTransparency: Boolean = false,
    gradientAccent: Boolean = true,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveMode = when (themeMode) {
        ThemeMode.SYSTEM -> if (systemDark) ThemeMode.AMOLED else ThemeMode.LIGHT
        else -> themeMode
    }
    val (accent, accentContainer, secondaryAccent) = accentPair(accentPreset)
    val isDark = effectiveMode != ThemeMode.LIGHT

    val colorScheme = when (effectiveMode) {
        ThemeMode.AMOLED -> darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF0A0614),
            primaryContainer = accentContainer,
            onPrimaryContainer = Color(0xFFF3EEFF),
            secondary = secondaryAccent,
            onSecondary = Color(0xFF06101E),
            secondaryContainer = Color(0xFF1A1F33),
            onSecondaryContainer = SoraTextDark,
            tertiary = CyanAuroraPrimary,
            background = SoraBlack,
            onBackground = SoraTextDark,
            surface = SoraSurface,
            onSurface = SoraTextDark,
            surfaceVariant = SoraElevated,
            onSurfaceVariant = SoraMutedDark,
            surfaceContainerLowest = SoraBlack,
            surfaceContainerLow = SoraSurface,
            surfaceContainer = SoraElevated,
            surfaceContainerHigh = SoraElevatedHigh,
            surfaceContainerHighest = Color(0xFF222230),
            outline = SoraBorderStrongDark,
            outlineVariant = SoraBorderDark,
            error = SoraError,
            onError = Color(0xFF1A0404),
            errorContainer = SoraErrorContainer,
            onErrorContainer = Color(0xFFFFDAD6),
        )
        ThemeMode.GRAPHITE -> darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF0A0614),
            primaryContainer = accentContainer,
            onPrimaryContainer = Color(0xFFF3EEFF),
            secondary = secondaryAccent,
            onSecondary = Color(0xFF06101E),
            secondaryContainer = Color(0xFF252A3D),
            onSecondaryContainer = SoraTextDark,
            tertiary = CyanAuroraPrimary,
            background = GraphiteBg,
            onBackground = SoraTextDark,
            surface = GraphiteSurface,
            onSurface = SoraTextDark,
            surfaceVariant = GraphiteElevated,
            onSurfaceVariant = Color(0xFFA0A3B5),
            surfaceContainerLowest = GraphiteBg,
            surfaceContainerLow = GraphiteSurface,
            surfaceContainer = GraphiteElevated,
            surfaceContainerHigh = GraphiteElevatedHigh,
            surfaceContainerHighest = Color(0xFF32374C),
            outline = SoraBorderStrongDark,
            outlineVariant = SoraBorderDark,
            error = SoraError,
            onError = Color(0xFF1A0404),
            errorContainer = SoraErrorContainer,
            onErrorContainer = Color(0xFFFFDAD6),
        )
        ThemeMode.LIGHT, ThemeMode.SYSTEM -> lightColorScheme(
            primary = accent.copy(red = (accent.red * 0.65f), green = (accent.green * 0.6f), blue = (accent.blue * 0.85f)),
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.16f),
            onPrimaryContainer = SoraLightText,
            secondary = secondaryAccent.copy(red = secondaryAccent.red * 0.65f, green = secondaryAccent.green * 0.65f),
            onSecondary = Color.White,
            secondaryContainer = SoraLightElevated,
            onSecondaryContainer = SoraLightText,
            background = SoraLightBg,
            onBackground = SoraLightText,
            surface = SoraLightSurface,
            onSurface = SoraLightText,
            surfaceVariant = SoraLightElevated,
            onSurfaceVariant = SoraLightMuted,
            surfaceContainerLowest = SoraLightSurface,
            surfaceContainerLow = SoraLightBg,
            surfaceContainer = SoraLightElevated,
            surfaceContainerHigh = SoraLightElevatedHigh,
            outline = Color(0x28000000),
            outlineVariant = SoraLightBorder,
            error = Color(0xFFDC2626),
            onError = Color.White,
        )
    }

    val clampedAlpha = if (reducedTransparency) 0.98f else glassOpacity.coerceIn(0.45f, 0.98f)
    val glassBase = if (isDark) Color(0xFF14141F) else Color(0xFFFFFFFF)
    val radius = cornerRadiusDp.coerceIn(8, 28).dp

    val visuals = SoraVisuals(
        glassSurface = glassBase.copy(alpha = clampedAlpha),
        glassBorder = if (isDark) SoraBorderDark else SoraLightBorder,
        glassBorderStrong = if (isDark) SoraBorderStrongDark else Color(0x26000000),
        cardRadius = radius,
        pillRadius = (radius.value + 6f).dp,
        glassOpacity = clampedAlpha,
        reducedMotion = reducedMotion,
        reducedTransparency = reducedTransparency,
        gradientAccent = gradientAccent,
        isDark = isDark,
        secondaryAccent = secondaryAccent,
    )

    val shapes = Shapes(
        extraSmall = RoundedCornerShape((radius.value * 0.4f).dp),
        small = RoundedCornerShape((radius.value * 0.6f).dp),
        medium = RoundedCornerShape((radius.value * 0.8f).dp),
        large = RoundedCornerShape(radius),
        extraLarge = RoundedCornerShape((radius.value + 6f).dp),
    )

    CompositionLocalProvider(LocalSoraVisuals provides visuals) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildSoraTypography(fontScale),
            shapes = shapes,
            content = content,
        )
    }
}
