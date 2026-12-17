package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.local.AppAccentColor
import com.example.data.local.AppVisualStyle
import com.example.data.local.ThemeMode

private fun curatedDarkScheme(accent: AppAccentColor): ColorScheme = when (accent) {
    AppAccentColor.OCEAN_BLUE -> darkColorScheme(
        primary = BluePrimaryDark,
        onPrimary = BlueOnPrimaryDark,
        primaryContainer = BluePrimaryContainerDark,
        onPrimaryContainer = BlueOnPrimaryContainerDark,
        secondary = BlueSecondaryDark,
        onSecondary = BlueOnPrimaryDark,
        secondaryContainer = BlueSecondaryContainerDark,
        onSecondaryContainer = BlueOnSecondaryContainerDark,
        background = BlueDarkBackground,
        onBackground = Color(0xFFE5F0F8),
        surface = BlueDarkSurface,
        onSurface = Color(0xFFE5F0F8),
        surfaceVariant = BlueDarkSurfaceVariant,
        onSurfaceVariant = Color(0xFFA2B8CA),
        surfaceContainerLow = BlueDarkSurface,
        surfaceContainer = BlueDarkSurfaceVariant,
        surfaceContainerHigh = BlueDarkSurfaceElevated,
        outline = Color(0xFF33495E),
        error = DangerRose
    )
    AppAccentColor.ROYAL_INDIGO -> darkColorScheme(
        primary = IndigoPrimaryDark,
        onPrimary = IndigoOnPrimaryDark,
        primaryContainer = IndigoPrimaryContainerDark,
        onPrimaryContainer = IndigoOnPrimaryContainerDark,
        secondary = IndigoSecondaryDark,
        onSecondary = IndigoOnPrimaryDark,
        secondaryContainer = IndigoSecondaryContainerDark,
        onSecondaryContainer = IndigoOnSecondaryContainerDark,
        background = IndigoDarkBackground,
        onBackground = Color(0xFFE7E8F6),
        surface = IndigoDarkSurface,
        onSurface = Color(0xFFE7E8F6),
        surfaceVariant = IndigoDarkSurfaceVariant,
        onSurfaceVariant = Color(0xFFAAB0CE),
        surfaceContainerLow = IndigoDarkSurface,
        surfaceContainer = IndigoDarkSurfaceVariant,
        surfaceContainerHigh = IndigoDarkSurfaceElevated,
        outline = Color(0xFF383E63),
        error = DangerRose
    )
    AppAccentColor.WARM_AMBER -> darkColorScheme(
        primary = AmberPrimaryDark,
        onPrimary = AmberOnPrimaryDark,
        primaryContainer = AmberPrimaryContainerDark,
        onPrimaryContainer = AmberOnPrimaryContainerDark,
        secondary = AmberSecondaryDark,
        onSecondary = AmberOnPrimaryDark,
        secondaryContainer = AmberSecondaryContainerDark,
        onSecondaryContainer = AmberOnSecondaryContainerDark,
        background = AmberDarkBackground,
        onBackground = Color(0xFFF6EFE2),
        surface = AmberDarkSurface,
        onSurface = Color(0xFFF6EFE2),
        surfaceVariant = AmberDarkSurfaceVariant,
        onSurfaceVariant = Color(0xFFC8BCA3),
        surfaceContainerLow = AmberDarkSurface,
        surfaceContainer = AmberDarkSurfaceVariant,
        surfaceContainerHigh = AmberDarkSurfaceElevated,
        outline = Color(0xFF4F4430),
        error = DangerRose
    )
    AppAccentColor.ROSE_CORAL -> darkColorScheme(
        primary = RosePrimaryDark,
        onPrimary = RoseOnPrimaryDark,
        primaryContainer = RosePrimaryContainerDark,
        onPrimaryContainer = RoseOnPrimaryContainerDark,
        secondary = RoseSecondaryDark,
        onSecondary = RoseOnPrimaryDark,
        secondaryContainer = RoseSecondaryContainerDark,
        onSecondaryContainer = RoseOnSecondaryContainerDark,
        background = RoseDarkBackground,
        onBackground = Color(0xFFF9EAEF),
        surface = RoseDarkSurface,
        onSurface = Color(0xFFF9EAEF),
        surfaceVariant = RoseDarkSurfaceVariant,
        onSurfaceVariant = Color(0xFFCCAAB4),
        surfaceContainerLow = RoseDarkSurface,
        surfaceContainer = RoseDarkSurfaceVariant,
        surfaceContainerHigh = RoseDarkSurfaceElevated,
        outline = Color(0xFF53343F),
        error = DangerRose
    )
    else -> darkColorScheme(
        primary = ToscaPrimaryDark,
        onPrimary = ToscaOnPrimaryDark,
        primaryContainer = ToscaPrimaryContainerDark,
        onPrimaryContainer = ToscaOnPrimaryContainerDark,
        secondary = ToscaSecondaryDark,
        onSecondary = ToscaOnSecondaryDark,
        secondaryContainer = ToscaSecondaryContainerDark,
        onSecondaryContainer = ToscaOnSecondaryContainerDark,
        background = ToscaDarkBackground,
        onBackground = ToscaDarkOnSurface,
        surface = ToscaDarkSurface,
        onSurface = ToscaDarkOnSurface,
        surfaceVariant = ToscaDarkSurfaceVariant,
        onSurfaceVariant = ToscaDarkOnSurfaceVariant,
        surfaceContainerLow = ToscaDarkSurface,
        surfaceContainer = ToscaDarkSurfaceVariant,
        surfaceContainerHigh = ToscaDarkSurfaceElevated,
        outline = ToscaDarkOutline,
        error = DangerRose
    )
}

private fun curatedLightScheme(accent: AppAccentColor): ColorScheme = when (accent) {
    AppAccentColor.OCEAN_BLUE -> lightColorScheme(
        primary = BluePrimaryLight,
        onPrimary = Color.White,
        primaryContainer = BluePrimaryContainerLight,
        onPrimaryContainer = BlueOnPrimaryContainerLight,
        secondary = BlueSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = BlueSecondaryContainerLight,
        onSecondaryContainer = BlueOnPrimaryContainerLight,
        background = BlueLightBackground,
        onBackground = Color(0xFF0E1B26),
        surface = Color.White,
        onSurface = Color(0xFF0E1B26),
        surfaceVariant = BlueLightSurfaceVariant,
        onSurfaceVariant = Color(0xFF475C6E),
        surfaceContainerLow = BlueLightBackground,
        surfaceContainer = Color.White,
        surfaceContainerHigh = BlueLightSurfaceVariant,
        outline = Color(0xFFB5CADB),
        error = DangerRose
    )
    AppAccentColor.ROYAL_INDIGO -> lightColorScheme(
        primary = IndigoPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = IndigoPrimaryContainerLight,
        onPrimaryContainer = IndigoOnPrimaryContainerLight,
        secondary = IndigoSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = IndigoSecondaryContainerLight,
        onSecondaryContainer = IndigoOnPrimaryContainerLight,
        background = IndigoLightBackground,
        onBackground = Color(0xFF14162B),
        surface = Color.White,
        onSurface = Color(0xFF14162B),
        surfaceVariant = IndigoLightSurfaceVariant,
        onSurfaceVariant = Color(0xFF4D506E),
        surfaceContainerLow = IndigoLightBackground,
        surfaceContainer = Color.White,
        surfaceContainerHigh = IndigoLightSurfaceVariant,
        outline = Color(0xFFC2C4DC),
        error = DangerRose
    )
    AppAccentColor.WARM_AMBER -> lightColorScheme(
        primary = AmberPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = AmberPrimaryContainerLight,
        onPrimaryContainer = AmberOnPrimaryContainerLight,
        secondary = AmberSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = AmberSecondaryContainerLight,
        onSecondaryContainer = AmberOnPrimaryContainerLight,
        background = AmberLightBackground,
        onBackground = Color(0xFF211A0E),
        surface = Color.White,
        onSurface = Color(0xFF211A0E),
        surfaceVariant = AmberLightSurfaceVariant,
        onSurfaceVariant = Color(0xFF665842),
        surfaceContainerLow = AmberLightBackground,
        surfaceContainer = Color.White,
        surfaceContainerHigh = AmberLightSurfaceVariant,
        outline = Color(0xFFD6C8AE),
        error = DangerRose
    )
    AppAccentColor.ROSE_CORAL -> lightColorScheme(
        primary = RosePrimaryLight,
        onPrimary = Color.White,
        primaryContainer = RosePrimaryContainerLight,
        onPrimaryContainer = RoseOnPrimaryContainerLight,
        secondary = RoseSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = RoseSecondaryContainerLight,
        onSecondaryContainer = RoseOnPrimaryContainerLight,
        background = RoseLightBackground,
        onBackground = Color(0xFF241117),
        surface = Color.White,
        onSurface = Color(0xFF241117),
        surfaceVariant = RoseLightSurfaceVariant,
        onSurfaceVariant = Color(0xFF6B4B55),
        surfaceContainerLow = RoseLightBackground,
        surfaceContainer = Color.White,
        surfaceContainerHigh = RoseLightSurfaceVariant,
        outline = Color(0xFFDBC0C7),
        error = DangerRose
    )
    else -> lightColorScheme(
        primary = ToscaPrimaryLight,
        onPrimary = ToscaOnPrimaryLight,
        primaryContainer = ToscaPrimaryContainerLight,
        onPrimaryContainer = ToscaOnPrimaryContainerLight,
        secondary = ToscaSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = ToscaSecondaryContainerLight,
        onSecondaryContainer = ToscaOnSecondaryContainerLight,
        background = ToscaLightBackground,
        onBackground = ToscaLightOnSurface,
        surface = ToscaLightSurface,
        onSurface = ToscaLightOnSurface,
        surfaceVariant = ToscaLightSurfaceVariant,
        onSurfaceVariant = ToscaLightOnSurfaceVariant,
        surfaceContainerLow = ToscaLightBackground,
        surfaceContainer = ToscaLightSurface,
        surfaceContainerHigh = ToscaLightSurfaceVariant,
        outline = ToscaLightOutline,
        error = DangerRose
    )
}

private fun neoBrutalismScheme(accent: AppAccentColor, isDark: Boolean): ColorScheme {
    val (accentPrimary, accentOnPrimary, accentContainer, accentSecondaryContainer) = when (accent) {
        AppAccentColor.OCEAN_BLUE -> listOf(Color(0xFF0099FF), Color(0xFF0A0A0A), Color(0xFF7DD3FC), Color(0xFFBAE6FD))
        AppAccentColor.ROYAL_INDIGO -> listOf(Color(0xFF6366F1), Color.White, Color(0xFFC7D2FE), Color(0xFFE0E7FF))
        AppAccentColor.WARM_AMBER -> listOf(Color(0xFFFFC700), Color(0xFF111111), Color(0xFFFFE46B), Color(0xFFFFF3B0))
        AppAccentColor.ROSE_CORAL -> listOf(Color(0xFFFF4D6D), Color.White, Color(0xFFFFB3C1), Color(0xFFFFCCD5))
        else -> listOf(Color(0xFF00D084), Color(0xFF111111), Color(0xFF9BF6D3), Color(0xFFD0FBE8))
    }

    return if (isDark) {
        darkColorScheme(
            primary = accentPrimary,
            onPrimary = accentOnPrimary,
            primaryContainer = Color(0xFF2B2B36),
            onPrimaryContainer = accentContainer,
            secondary = accentContainer,
            onSecondary = NeoLightInk,
            secondaryContainer = Color(0xFF2E2E3B),
            onSecondaryContainer = NeoDarkInk,
            tertiaryContainer = accentPrimary,
            onTertiaryContainer = accentOnPrimary,
            background = NeoDarkBackground,
            onBackground = NeoDarkInk,
            surface = NeoDarkSurface,
            onSurface = NeoDarkInk,
            surfaceVariant = NeoDarkSurfaceVariant,
            onSurfaceVariant = NeoDarkOnSurfaceVariant,
            surfaceContainerLow = NeoDarkSurface,
            surfaceContainer = NeoDarkSurface,
            surfaceContainerHigh = NeoDarkSurfaceVariant,
            outline = NeoDarkInk,
            outlineVariant = NeoDarkInk,
            error = Color(0xFFFF5C5C),
            onError = NeoLightInk,
            errorContainer = Color(0xFF4A1818),
            onErrorContainer = Color(0xFFFFD6D6)
        )
    } else {
        lightColorScheme(
            primary = accentPrimary,
            onPrimary = accentOnPrimary,
            primaryContainer = accentContainer,
            onPrimaryContainer = NeoLightInk,
            secondary = NeoLightInk,
            onSecondary = Color.White,
            secondaryContainer = accentSecondaryContainer,
            onSecondaryContainer = NeoLightInk,
            tertiaryContainer = Color(0xFFFFE566),
            onTertiaryContainer = NeoLightInk,
            background = NeoLightBackground,
            onBackground = NeoLightInk,
            surface = NeoLightSurface,
            onSurface = NeoLightInk,
            surfaceVariant = NeoLightSurfaceVariant,
            onSurfaceVariant = NeoLightOnSurfaceVariant,
            surfaceContainerLow = NeoLightSurface,
            surfaceContainer = NeoLightSurface,
            surfaceContainerHigh = NeoLightSurfaceVariant,
            outline = NeoLightInk,
            outlineVariant = NeoLightInk,
            error = Color(0xFFE63946),
            onError = Color.White,
            errorContainer = Color(0xFFFFD6D9),
            onErrorContainer = NeoLightInk
        )
    }
}

private fun claymorphismScheme(accent: AppAccentColor, isDark: Boolean): ColorScheme {
    val base = if (isDark) curatedDarkScheme(accent) else curatedLightScheme(accent)
    return if (isDark) {
        val (bg, surf, surfHigh) = when (accent) {
            AppAccentColor.OCEAN_BLUE -> Triple(Color(0xFF17202D), Color(0xFF212D3E), Color(0xFF28374C))
            AppAccentColor.ROYAL_INDIGO -> Triple(Color(0xFF191C2E), Color(0xFF232842), Color(0xFF2B3151))
            AppAccentColor.WARM_AMBER -> Triple(Color(0xFF221E16), Color(0xFF2E281D), Color(0xFF383124))
            AppAccentColor.ROSE_CORAL -> Triple(Color(0xFF24181E), Color(0xFF312129), Color(0xFF3B2832))
            else -> Triple(Color(0xFF162221), Color(0xFF1F2F2E), Color(0xFF263B39))
        }
        base.copy(
            background = bg,
            surface = surf,
            surfaceContainerLow = surf,
            surfaceContainer = surf,
            surfaceContainerHigh = surfHigh,
            surfaceVariant = surfHigh
        )
    } else {
        val (bg, surf, surfHigh) = when (accent) {
            AppAccentColor.OCEAN_BLUE -> Triple(Color(0xFFE6EFF8), Color(0xFFF3F8FD), Color(0xFFEBF3FB))
            AppAccentColor.ROYAL_INDIGO -> Triple(Color(0xFFE9EBF8), Color(0xFFF5F6FE), Color(0xFFEDEFFA))
            AppAccentColor.WARM_AMBER -> Triple(Color(0xFFF6EFE2), Color(0xFFFCF8F0), Color(0xFFF5ECD9))
            AppAccentColor.ROSE_CORAL -> Triple(Color(0xFFF7E9EE), Color(0xFFFDF5F8), Color(0xFFF6E7EC))
            else -> Triple(Color(0xFFE6F1EE), Color(0xFFF4FAF8), Color(0xFFEBF5F2))
        }
        base.copy(
            background = bg,
            surface = surf,
            surfaceContainerLow = surf,
            surfaceContainer = surf,
            surfaceContainerHigh = surfHigh,
            surfaceVariant = surfHigh
        )
    }
}

fun shapesForVisualStyle(style: AppVisualStyle): Shapes = when (style) {
    AppVisualStyle.MATERIAL -> Shapes(
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(28.dp)
    )
    AppVisualStyle.NEO_BRUTALISM -> Shapes(
        small = RoundedCornerShape(4.dp),
        medium = RoundedCornerShape(6.dp),
        large = RoundedCornerShape(8.dp),
        extraLarge = RoundedCornerShape(10.dp)
    )
    AppVisualStyle.CLAYMORPHISM -> Shapes(
        small = RoundedCornerShape(18.dp),
        medium = RoundedCornerShape(24.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(32.dp)
    )
}

@Composable
fun ArzipkuTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentColor: AppAccentColor = AppAccentColor.TOSCA,
    visualStyle: AppVisualStyle = AppVisualStyle.MATERIAL,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when (visualStyle) {
        AppVisualStyle.NEO_BRUTALISM -> neoBrutalismScheme(accentColor, isDark)
        AppVisualStyle.CLAYMORPHISM -> claymorphismScheme(accentColor, isDark)
        AppVisualStyle.MATERIAL -> when {
            accentColor == AppAccentColor.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            isDark -> curatedDarkScheme(accentColor)
            else -> curatedLightScheme(accentColor)
        }
    }

    val animatedScheme = colorScheme.animatedColors()

    CompositionLocalProvider(
        LocalAppVisualStyle provides visualStyle,
        LocalIsDarkTheme provides isDark
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = ArzipkuTypography,
            shapes = shapesForVisualStyle(visualStyle),
            content = content
        )
    }
}

@Composable
private fun ColorScheme.animatedColors(): ColorScheme {
    val spec = ArzipkuMotionSpecs.ColorTween
    val animPrimary by animateColorAsState(primary, spec, label = "cPrimary")
    val animOnPrimary by animateColorAsState(onPrimary, spec, label = "cOnPrimary")
    val animPrimaryContainer by animateColorAsState(primaryContainer, spec, label = "cPrimaryCont")
    val animOnPrimaryContainer by animateColorAsState(onPrimaryContainer, spec, label = "cOnPrimaryCont")
    val animSecondary by animateColorAsState(secondary, spec, label = "cSecondary")
    val animSecondaryContainer by animateColorAsState(secondaryContainer, spec, label = "cSecondaryCont")
    val animOnSecondaryContainer by animateColorAsState(onSecondaryContainer, spec, label = "cOnSecondaryCont")
    val animTertiaryContainer by animateColorAsState(tertiaryContainer, spec, label = "cTertiaryCont")
    val animOnTertiaryContainer by animateColorAsState(onTertiaryContainer, spec, label = "cOnTertiaryCont")
    val animBackground by animateColorAsState(background, spec, label = "cBackground")
    val animOnBackground by animateColorAsState(onBackground, spec, label = "cOnBackground")
    val animSurface by animateColorAsState(surface, spec, label = "cSurface")
    val animOnSurface by animateColorAsState(onSurface, spec, label = "cOnSurface")
    val animSurfaceVariant by animateColorAsState(surfaceVariant, spec, label = "cSurfaceVar")
    val animOnSurfaceVariant by animateColorAsState(onSurfaceVariant, spec, label = "cOnSurfaceVar")
    val animSurfaceContainerLow by animateColorAsState(surfaceContainerLow, spec, label = "cSurfLow")
    val animSurfaceContainer by animateColorAsState(surfaceContainer, spec, label = "cSurf")
    val animSurfaceContainerHigh by animateColorAsState(surfaceContainerHigh, spec, label = "cSurfHigh")
    val animOutline by animateColorAsState(outline, spec, label = "cOutline")
    val animOutlineVariant by animateColorAsState(outlineVariant, spec, label = "cOutlineVar")
    val animError by animateColorAsState(error, spec, label = "cError")
    val animErrorContainer by animateColorAsState(errorContainer, spec, label = "cErrorCont")
    val animOnErrorContainer by animateColorAsState(onErrorContainer, spec, label = "cOnErrorCont")

    return copy(
        primary = animPrimary,
        onPrimary = animOnPrimary,
        primaryContainer = animPrimaryContainer,
        onPrimaryContainer = animOnPrimaryContainer,
        secondary = animSecondary,
        secondaryContainer = animSecondaryContainer,
        onSecondaryContainer = animOnSecondaryContainer,
        tertiaryContainer = animTertiaryContainer,
        onTertiaryContainer = animOnTertiaryContainer,
        background = animBackground,
        onBackground = animOnBackground,
        surface = animSurface,
        onSurface = animOnSurface,
        surfaceVariant = animSurfaceVariant,
        onSurfaceVariant = animOnSurfaceVariant,
        surfaceContainerLow = animSurfaceContainerLow,
        surfaceContainer = animSurfaceContainer,
        surfaceContainerHigh = animSurfaceContainerHigh,
        outline = animOutline,
        outlineVariant = animOutlineVariant,
        error = animError,
        errorContainer = animErrorContainer,
        onErrorContainer = animOnErrorContainer
    )
}
