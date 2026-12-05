package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.data.CurrencyConfig
import kotlin.math.max
import kotlin.math.min

/**
 * Extensible theme definition supporting both built-in light/dark palettes
 * and user-created custom themes.
 */
data class AppThemeSpec(
    val id: String,
    val name: String,
    val description: String,
    val isDark: Boolean,
    val isCustom: Boolean = false,
    val backgroundHex: String,
    val surfaceHex: String,
    val surfaceVariantHex: String,
    val primaryHex: String,
    val secondaryHex: String,
    val textHex: String,
    val mutedTextHex: String,
    val borderHex: String,
    val errorHex: String = if (isDark) "#F87171" else "#E11D48"
) {
    fun toColorScheme(): ColorScheme {
        val bg = parseHexColorOrDefault(backgroundHex, if (isDark) Ink950 else Ink50)
        val surface = parseHexColorOrDefault(surfaceHex, if (isDark) Ink900 else PureWhite)
        val surfaceVar = parseHexColorOrDefault(surfaceVariantHex, if (isDark) Ink800 else Ink100)
        val primary = parseHexColorOrDefault(primaryHex, if (isDark) PureWhite else Ink950)
        val secondary = parseHexColorOrDefault(secondaryHex, if (isDark) EmeraldTeal500 else WhatsAppEmerald600)
        val text = parseHexColorOrDefault(textHex, if (isDark) PureWhite else Ink950)
        val mutedText = parseHexColorOrDefault(mutedTextHex, if (isDark) Ink300 else Ink600)
        val border = parseHexColorOrDefault(borderHex, if (isDark) Ink800 else Ink200)
        val error = parseHexColorOrDefault(errorHex, if (isDark) Color(0xFFF87171) else Rose600)

        val onPrimary = ContrastUtils.bestForegroundFor(primary)
        val onSecondary = ContrastUtils.bestForegroundFor(secondary)
        val onError = ContrastUtils.bestForegroundFor(error)
        val lightPrimaryContainer = blendColors(base = surface, overlay = primary, alpha = 0.08f)
        val onLightPrimaryContainer = ContrastUtils.bestForegroundFor(lightPrimaryContainer)
        val darkPrimaryContainer = blendColors(base = surface, overlay = primary, alpha = 0.10f)
        val onDarkPrimaryContainer = ContrastUtils.bestForegroundFor(darkPrimaryContainer)

        return if (isDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = darkPrimaryContainer,
                onPrimaryContainer = onDarkPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = Color(0xFF064E3B),
                onSecondaryContainer = Emerald200,
                tertiary = Sky200,
                onTertiary = Ink950,
                tertiaryContainer = Color(0xFF0C4A6E),
                onTertiaryContainer = Sky200,
                background = bg,
                onBackground = text,
                surface = surface,
                onSurface = text,
                surfaceVariant = surfaceVar,
                onSurfaceVariant = mutedText,
                outline = border,
                outlineVariant = border.copy(alpha = 0.7f),
                error = error,
                onError = onError,
                errorContainer = Color(0xFF4C0519),
                onErrorContainer = Rose200
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = lightPrimaryContainer,
                onPrimaryContainer = onLightPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = Emerald50,
                onSecondaryContainer = Emerald700,
                tertiary = Sky700,
                onTertiary = PureWhite,
                tertiaryContainer = Sky50,
                onTertiaryContainer = Sky700,
                background = bg,
                onBackground = text,
                surface = surface,
                onSurface = text,
                surfaceVariant = surfaceVar,
                onSurfaceVariant = mutedText,
                outline = border,
                outlineVariant = border,
                error = error,
                onError = onError,
                errorContainer = Rose50,
                onErrorContainer = Rose700
            )
        }
    }
}

private fun blendColors(base: Color, overlay: Color, alpha: Float): Color {
    val a = alpha.coerceIn(0f, 1f)
    val inv = 1f - a
    return Color(
        red = base.red * inv + overlay.red * a,
        green = base.green * inv + overlay.green * a,
        blue = base.blue * inv + overlay.blue * a,
        alpha = 1f
    )
}

enum class AppThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(raw: String?): AppThemeMode {
            return entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: LIGHT
        }
    }
}

data class FontOption(
    val id: String,
    val displayName: String,
    val category: String,
    val isCustom: Boolean = false,
    val filePath: String = ""
)

enum class FontSizePreset(val label: String, val scale: Float) {
    SMALL("Small", 0.88f),
    DEFAULT("Default", 1.0f),
    LARGE("Large", 1.15f),
    EXTRA_LARGE("XL", 1.28f)
}

data class UserAppearanceState(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val selectedThemeId: String = BuiltInThemes.DEFAULT_THEME_ID,
    val currencyCode: String = CurrencyConfig.CODE_INR,
    val customThemes: List<AppThemeSpec> = emptyList(),
    val selectedFontId: String = BuiltInFonts.DEFAULT_FONT_ID,
    val customFonts: List<FontOption> = emptyList(),
    val fontScale: Float = FontSizePreset.DEFAULT.scale,
    val onboardingCompleted: Boolean = false
) {
    val allThemes: List<AppThemeSpec>
        get() = BuiltInThemes.ALL + customThemes

    val activeTheme: AppThemeSpec
        get() = allThemes.firstOrNull { it.id == selectedThemeId } ?: BuiltInThemes.MinimalistLight

    /**
     * Resolves the effective theme taking [themeMode] and Android's system dark mode into account.
     */
    fun resolveTheme(systemIsDark: Boolean): AppThemeSpec {
        val chosen = activeTheme
        val wantDark = when (themeMode) {
            AppThemeMode.SYSTEM -> systemIsDark
            AppThemeMode.LIGHT -> false
            AppThemeMode.DARK -> true
        }
        if (chosen.isDark == wantDark) return chosen
        return if (wantDark) {
            when (chosen.id) {
                BuiltInThemes.ForestEmerald.id -> BuiltInThemes.ObsidianEmerald
                else -> BuiltInThemes.MidnightDark
            }
        } else {
            when (chosen.id) {
                BuiltInThemes.ObsidianEmerald.id -> BuiltInThemes.ForestEmerald
                else -> BuiltInThemes.MinimalistLight
            }
        }
    }

    val allFonts: List<FontOption>
        get() = BuiltInFonts.ALL + customFonts

    val activeFont: FontOption
        get() = allFonts.firstOrNull { it.id == selectedFontId } ?: BuiltInFonts.Inter

    companion object {
        const val MIN_FONT_SCALE = 0.85f
        const val MAX_FONT_SCALE = 1.35f
        val DEFAULT = UserAppearanceState()
    }
}

object BuiltInThemes {
    const val DEFAULT_THEME_ID = "minimalist_light"

    val MinimalistLight = AppThemeSpec(
        id = DEFAULT_THEME_ID,
        name = "Minimalist Ink",
        description = "Crisp white cards on soft alabaster with obsidian ink",
        isDark = false,
        backgroundHex = "#FAFAFA",
        surfaceHex = "#FFFFFF",
        surfaceVariantHex = "#F4F4F5",
        primaryHex = "#09090B",
        secondaryHex = "#059669",
        textHex = "#09090B",
        mutedTextHex = "#52525B",
        borderHex = "#E4E4E7"
    )

    val MidnightDark = AppThemeSpec(
        id = "midnight_dark",
        name = "Midnight Dark",
        description = "Low-glare charcoal dark workspace with high contrast",
        isDark = true,
        backgroundHex = "#09090B",
        surfaceHex = "#18181B",
        surfaceVariantHex = "#27272A",
        primaryHex = "#FAFAFA",
        secondaryHex = "#10B981",
        textHex = "#FAFAFA",
        mutedTextHex = "#A1A1AA",
        borderHex = "#3F3F46"
    )

    val OceanSlate = AppThemeSpec(
        id = "ocean_slate",
        name = "Ocean Slate",
        description = "Executive deep navy primary with cool sky surfaces",
        isDark = false,
        backgroundHex = "#F8FAFC",
        surfaceHex = "#FFFFFF",
        surfaceVariantHex = "#EFF6FF",
        primaryHex = "#0F172A",
        secondaryHex = "#0284C7",
        textHex = "#0F172A",
        mutedTextHex = "#475569",
        borderHex = "#CBD5E1"
    )

    val ForestEmerald = AppThemeSpec(
        id = "forest_emerald",
        name = "Forest Emerald",
        description = "Fresh botanical emerald accents with calm sage tint",
        isDark = false,
        backgroundHex = "#F5FAF7",
        surfaceHex = "#FFFFFF",
        surfaceVariantHex = "#ECFDF5",
        primaryHex = "#064E3B",
        secondaryHex = "#059669",
        textHex = "#052E16",
        mutedTextHex = "#374151",
        borderHex = "#D1FAE5"
    )

    val WarmIvory = AppThemeSpec(
        id = "warm_ivory",
        name = "Warm Ivory",
        description = "Editorial warm stone paper with rich espresso typography",
        isDark = false,
        backgroundHex = "#FAF8F5",
        surfaceHex = "#FFFFFF",
        surfaceVariantHex = "#F3EFEA",
        primaryHex = "#292524",
        secondaryHex = "#B45309",
        textHex = "#1C1917",
        mutedTextHex = "#57534E",
        borderHex = "#E7E5E4"
    )

    val ObsidianEmerald = AppThemeSpec(
        id = "obsidian_emerald",
        name = "Obsidian Emerald",
        description = "Deep slate dark mode highlighted with vivid emerald",
        isDark = true,
        backgroundHex = "#0B1120",
        surfaceHex = "#111827",
        surfaceVariantHex = "#1E293B",
        primaryHex = "#34D399",
        secondaryHex = "#38BDF8",
        textHex = "#F8FAFC",
        mutedTextHex = "#94A3B8",
        borderHex = "#334155"
    )

    val ALL: List<AppThemeSpec> = listOf(
        MinimalistLight,
        MidnightDark,
        OceanSlate,
        ForestEmerald,
        WarmIvory,
        ObsidianEmerald
    )
}

object BuiltInFonts {
    const val DEFAULT_FONT_ID = "inter"

    val Inter = FontOption(DEFAULT_FONT_ID, "Inter", "Modern Sans (Default)")
    val PlusJakarta = FontOption("plus_jakarta_sans", "Plus Jakarta Sans", "Friendly Geometric")
    val SpaceGrotesk = FontOption("space_grotesk", "Space Grotesk", "Technical Sans")
    val Outfit = FontOption("outfit", "Outfit", "Clean Display")
    val Merriweather = FontOption("merriweather", "Merriweather", "Editorial Serif")
    val JetBrainsMono = FontOption("jetbrains_mono", "JetBrains Mono", "Monospace")

    val ALL: List<FontOption> = listOf(
        Inter,
        PlusJakarta,
        SpaceGrotesk,
        Outfit,
        Merriweather,
        JetBrainsMono
    )
}

fun parseHexColorOrDefault(hex: String, fallback: Color): Color {
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6) return fallback
    return try {
        Color(android.graphics.Color.parseColor("#$clean"))
    } catch (_: Exception) {
        fallback
    }
}

object ContrastUtils {
    /**
     * Computes WCAG 2.1 contrast ratio between two colors (range 1.0 to 21.0).
     */
    fun calculateContrastRatio(foreground: Color, background: Color): Double {
        val l1 = foreground.luminance().toDouble()
        val l2 = background.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun calculateContrastRatio(fgHex: String, bgHex: String): Double {
        val fg = parseHexColorOrDefault(fgHex, Ink950)
        val bg = parseHexColorOrDefault(bgHex, PureWhite)
        return calculateContrastRatio(fg, bg)
    }

    fun meetsWcagAA(fgHex: String, bgHex: String): Boolean {
        return calculateContrastRatio(fgHex, bgHex) >= 4.5
    }

    fun bestForegroundFor(background: Color): Color {
        val whiteContrast = calculateContrastRatio(PureWhite, background)
        val darkContrast = calculateContrastRatio(Ink950, background)
        return if (whiteContrast >= darkContrast) PureWhite else Ink950
    }
}
