package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class SemanticStatusColors(
    val successContainer: Color,
    val onSuccessContainer: Color,
    val successBorder: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val infoBorder: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val dangerBorder: Color,
    val neutralContainer: Color,
    val onNeutralContainer: Color,
    val neutralBorder: Color,
    val whatsappContainer: Color,
    val onWhatsappContainer: Color
)

val LightSemanticStatusColors = SemanticStatusColors(
    successContainer = Emerald50,
    onSuccessContainer = Emerald700,
    successBorder = Emerald200,
    infoContainer = Sky50,
    onInfoContainer = Sky700,
    infoBorder = Sky200,
    dangerContainer = Rose50,
    onDangerContainer = Rose700,
    dangerBorder = Rose200,
    neutralContainer = Ink100,
    onNeutralContainer = Ink600,
    neutralBorder = Ink200,
    whatsappContainer = Color(0xFF15803D),
    onWhatsappContainer = PureWhite
)

val DarkSemanticStatusColors = SemanticStatusColors(
    successContainer = Color(0xFF064E3B),
    onSuccessContainer = Emerald200,
    successBorder = Color(0xFF047857),
    infoContainer = Color(0xFF0C4A6E),
    onInfoContainer = Sky200,
    infoBorder = Color(0xFF0369A1),
    dangerContainer = Color(0xFF4C0519),
    onDangerContainer = Rose200,
    dangerBorder = Color(0xFF9F1239),
    neutralContainer = Ink800,
    onNeutralContainer = Ink300,
    neutralBorder = Color(0xFF3F3F46),
    whatsappContainer = Color(0xFF15803D),
    onWhatsappContainer = PureWhite
)

val LocalBizQuoteAppearance = staticCompositionLocalOf { UserAppearanceState.DEFAULT }
val LocalSemanticStatusColors = staticCompositionLocalOf { LightSemanticStatusColors }

// Canonical shape scale: Badges/Chips/InnerTabs = 8dp, Inputs/Buttons = 12dp, Cards/Surfaces = 16dp, Dialogs = 20dp
val BizQuoteShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    appearanceState: UserAppearanceState? = null,
    content: @Composable () -> Unit
) {
    val systemIsDark = isSystemInDarkTheme()
    val resolvedAppearance = appearanceState ?: if (darkTheme) {
        UserAppearanceState(
            themeMode = AppThemeMode.DARK,
            selectedThemeId = BuiltInThemes.MidnightDark.id
        )
    } else {
        UserAppearanceState(
            themeMode = AppThemeMode.LIGHT,
            selectedThemeId = BuiltInThemes.MinimalistLight.id
        )
    }

    val activeTheme = resolvedAppearance.resolveTheme(systemIsDark = systemIsDark)
    val colorScheme = remember(activeTheme) { activeTheme.toColorScheme() }
    val semanticColors = if (activeTheme.isDark) DarkSemanticStatusColors else LightSemanticStatusColors
    val resolvedFont = remember(resolvedAppearance.activeFont) {
        FontFamilyResolver.resolve(resolvedAppearance.activeFont)
    }
    val typography = remember(resolvedFont) {
        buildBizQuoteTypography(
            primaryFont = resolvedFont,
            monoFont = JetBrainsMonoFontFamily
        )
    }

    val baseDensity = LocalDensity.current
    val clampedScale = resolvedAppearance.fontScale.coerceIn(
        UserAppearanceState.MIN_FONT_SCALE,
        UserAppearanceState.MAX_FONT_SCALE
    )
    val scaledDensity = remember(baseDensity, clampedScale) {
        Density(
            density = baseDensity.density,
            fontScale = (baseDensity.fontScale * clampedScale).coerceIn(0.75f, 2.2f)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !activeTheme.isDark
            insetsController.isAppearanceLightNavigationBars = !activeTheme.isDark
        }
    }

    val selectionColors = remember(colorScheme) {
        TextSelectionColors(
            handleColor = colorScheme.primary,
            backgroundColor = colorScheme.primary.copy(alpha = 0.25f)
        )
    }

    CompositionLocalProvider(
        LocalBizQuoteAppearance provides resolvedAppearance,
        LocalSemanticStatusColors provides semanticColors,
        LocalDensity provides scaledDensity,
        LocalTextSelectionColors provides selectionColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = BizQuoteShapes,
            content = content
        )
    }
}
