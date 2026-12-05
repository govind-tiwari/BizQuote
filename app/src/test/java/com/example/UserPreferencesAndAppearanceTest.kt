package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.UserPreferencesStore
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.AppThemeSpec
import com.example.ui.theme.BuiltInFonts
import com.example.ui.theme.BuiltInThemes
import com.example.ui.theme.ContrastUtils
import com.example.ui.theme.DarkSemanticStatusColors
import com.example.ui.theme.FontFamilyResolver
import com.example.ui.theme.FontOption
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LightSemanticStatusColors
import com.example.ui.theme.UserAppearanceState
import com.example.ui.theme.buildBizQuoteTypography
import com.example.ui.theme.parseHexColorOrDefault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UserPreferencesAndAppearanceTest {

    private lateinit var context: Context
    private lateinit var store: UserPreferencesStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        store = UserPreferencesStore(context)
    }

    @Test
    fun `built-in theme selection persists across store reloads`() {
        val uid = "user_theme_persist"
        val updated = store.selectTheme(uid, "midnight_dark")
        assertEquals("midnight_dark", updated.selectedThemeId)
        assertTrue(updated.activeTheme.isDark)

        // Simulate app restart with a fresh store instance
        val reloaded = UserPreferencesStore(context).loadState(uid)
        assertEquals("midnight_dark", reloaded.selectedThemeId)
        assertEquals("Midnight Dark", reloaded.activeTheme.name)
    }

    @Test
    fun `custom theme creation validates hex colors, saves, edits, persists, and deletes cleanly`() {
        val uid = "user_custom_theme"

        // Reject invalid hex color
        val invalidResult = store.saveCustomTheme(
            userId = uid,
            theme = AppThemeSpec(
                id = "",
                name = "Broken Theme",
                description = "Invalid hex test",
                isDark = false,
                backgroundHex = "not-hex",
                surfaceHex = "#FFFFFF",
                surfaceVariantHex = "#F4F4F5",
                primaryHex = "#09090B",
                secondaryHex = "#059669",
                textHex = "#09090B",
                mutedTextHex = "#71717A",
                borderHex = "#E4E4E7"
            )
        )
        assertTrue(invalidResult.isFailure)

        // Save valid custom theme
        val validSpec = AppThemeSpec(
            id = "",
            name = "Studio Cobalt",
            description = "Brand custom palette",
            isDark = false,
            backgroundHex = "#F8FAFC",
            surfaceHex = "#FFFFFF",
            surfaceVariantHex = "#EFF6FF",
            primaryHex = "#1D4ED8",
            secondaryHex = "#0284C7",
            textHex = "#0F172A",
            mutedTextHex = "#475569",
            borderHex = "#CBD5E1"
        )
        val saveResult = store.saveCustomTheme(uid, validSpec, activateImmediately = true)
        assertTrue(saveResult.isSuccess)
        val savedState = saveResult.getOrThrow()
        assertEquals(1, savedState.customThemes.size)
        val createdId = savedState.customThemes.first().id
        assertEquals(createdId, savedState.selectedThemeId)

        // Reload and verify persistence
        val reloaded = UserPreferencesStore(context).loadState(uid)
        assertEquals(createdId, reloaded.selectedThemeId)
        assertEquals("Studio Cobalt", reloaded.activeTheme.name)

        // Edit existing custom theme
        val edited = store.saveCustomTheme(
            uid,
            reloaded.customThemes.first().copy(name = "Studio Cobalt V2", primaryHex = "#1E40AF"),
            activateImmediately = true
        ).getOrThrow()
        assertEquals(1, edited.customThemes.size)
        assertEquals("Studio Cobalt V2", edited.activeTheme.name)

        // Delete active custom theme -> falls back to default theme
        val afterDelete = store.deleteCustomTheme(uid, createdId)
        assertTrue(afterDelete.customThemes.isEmpty())
        assertEquals(BuiltInThemes.DEFAULT_THEME_ID, afterDelete.selectedThemeId)
    }

    @Test
    fun `built-in themes all meet WCAG AA contrast ratios for primary and muted text on surfaces`() {
        BuiltInThemes.ALL.forEach { theme ->
            val primaryOnSurface = ContrastUtils.calculateContrastRatio(theme.textHex, theme.surfaceHex)
            val primaryOnVariant = ContrastUtils.calculateContrastRatio(theme.textHex, theme.surfaceVariantHex)
            val mutedOnSurface = ContrastUtils.calculateContrastRatio(theme.mutedTextHex, theme.surfaceHex)
            val mutedOnVariant = ContrastUtils.calculateContrastRatio(theme.mutedTextHex, theme.surfaceVariantHex)
            assertTrue(
                "Theme ${theme.name} textHex on surfaceHex should be >= 4.5 (was $primaryOnSurface)",
                primaryOnSurface >= 4.5
            )
            assertTrue(
                "Theme ${theme.name} textHex on surfaceVariantHex should be >= 4.5 (was $primaryOnVariant)",
                primaryOnVariant >= 4.5
            )
            assertTrue(
                "Theme ${theme.name} mutedTextHex on surfaceHex should be >= 4.5 (was $mutedOnSurface)",
                mutedOnSurface >= 4.5
            )
            assertTrue(
                "Theme ${theme.name} mutedTextHex on surfaceVariantHex should be >= 4.5 (was $mutedOnVariant)",
                mutedOnVariant >= 4.5
            )
        }
    }

    @Test
    fun `light and dark semantic status color palettes all meet WCAG AA contrast ratios`() {
        listOf("Light" to LightSemanticStatusColors, "Dark" to DarkSemanticStatusColors).forEach { (label, palette) ->
            val pairs = listOf(
                "success" to (palette.onSuccessContainer to palette.successContainer),
                "info" to (palette.onInfoContainer to palette.infoContainer),
                "danger" to (palette.onDangerContainer to palette.dangerContainer),
                "neutral" to (palette.onNeutralContainer to palette.neutralContainer),
                "whatsapp" to (palette.onWhatsappContainer to palette.whatsappContainer)
            )
            pairs.forEach { (name, colors) ->
                val ratio = ContrastUtils.calculateContrastRatio(colors.first, colors.second)
                assertTrue(
                    "$label semantic status '$name' should have WCAG AA contrast >= 4.5 (was $ratio)",
                    ratio >= 4.5
                )
            }
        }
    }

    @Test
    fun `custom font import validates, persists per user, deletes, and falls back gracefully when missing`() {
        val uid = "user_fonts_test"

        // Reject WOFF2 explicitly
        val woffBytes = "wOF2\u0000\u0001\u0000\u0000\u0000\u0000\u0000\u0000\u0000\u0000".toByteArray(Charsets.US_ASCII)
        val woffRes = store.importCustomFontFromBytes(uid, "Brand.woff2", "font/woff2", woffBytes)
        assertTrue(woffRes.isFailure)
        assertTrue(woffRes.exceptionOrNull()?.message.orEmpty().contains(".ttf or .otf"))

        // Import valid SFNT TrueType font bytes
        val validTtfBytes = ByteArray(128).apply {
            this[0] = 0x00
            this[1] = 0x01
            this[2] = 0x00
            this[3] = 0x00
        }
        val importRes = store.importCustomFontFromBytes(
            userId = uid,
            fileName = "AcmeSans.ttf",
            mimeType = "font/ttf",
            bytes = validTtfBytes,
            verifyTypeface = false // JVM Robolectric skips native Skia binary font parser on synthetic stub bytes
        )
        assertTrue(importRes.isSuccess)
        val (fontOption, stateAfterImport) = importRes.getOrThrow()
        assertEquals("AcmeSans", fontOption.displayName)
        assertTrue(File(fontOption.filePath).exists())
        assertEquals(1, stateAfterImport.customFonts.size)

        // Select imported font & verify persistence
        val selectedState = store.selectFont(uid, fontOption.id)
        assertEquals(fontOption.id, selectedState.selectedFontId)
        val reloaded = UserPreferencesStore(context).loadState(uid)
        assertEquals(fontOption.id, reloaded.selectedFontId)

        // Verify graceful fallback when a custom font file is missing on disk
        val brokenFont = FontOption(
            id = "missing_font",
            displayName = "Missing",
            category = "Custom",
            isCustom = true,
            filePath = "/non/existent/path/missing.ttf"
        )
        assertEquals(InterFontFamily, FontFamilyResolver.resolve(brokenFont))

        // Delete custom font -> file removed and selection resets to default font
        val afterDelete = store.deleteCustomFont(uid, fontOption.id)
        assertFalse(File(fontOption.filePath).exists())
        assertTrue(afterDelete.customFonts.isEmpty())
        assertEquals(BuiltInFonts.DEFAULT_FONT_ID, afterDelete.selectedFontId)
    }

    @Test
    fun `font size scaling clamps bounds, persists across sessions, and resets cleanly`() {
        val uid = "user_font_scale"

        val large = store.setFontScale(uid, 1.28f)
        assertEquals(1.28f, large.fontScale, 0.001f)
        assertEquals(1.28f, UserPreferencesStore(context).loadState(uid).fontScale, 0.001f)

        val tooHigh = store.setFontScale(uid, 5.0f)
        assertEquals(UserAppearanceState.MAX_FONT_SCALE, tooHigh.fontScale, 0.001f)

        val tooLow = store.setFontScale(uid, 0.2f)
        assertEquals(UserAppearanceState.MIN_FONT_SCALE, tooLow.fontScale, 0.001f)

        val reset = store.resetAppearanceToDefaults(uid)
        assertEquals(1.0f, reset.fontScale, 0.001f)
        assertEquals(BuiltInThemes.DEFAULT_THEME_ID, reset.selectedThemeId)
        assertEquals(BuiltInFonts.DEFAULT_FONT_ID, reset.selectedFontId)
    }

    @Test
    fun `user preferences, custom themes, custom fonts, and onboarding state are strictly isolated per user`() {
        val userA = "alice_uid_001"
        val userB = "bob_uid_002"

        // User A customizes everything and completes onboarding
        store.selectTheme(userA, "obsidian_emerald")
        store.selectFont(userA, "merriweather")
        store.setFontScale(userA, 1.25f)
        store.setOnboardingCompleted(userA, true)
        store.saveCustomTheme(
            userA,
            AppThemeSpec(
                id = "alice_custom",
                name = "Alice Gold",
                description = "Alice personal theme",
                isDark = false,
                backgroundHex = "#FFFBEB",
                surfaceHex = "#FFFFFF",
                surfaceVariantHex = "#FEF3C7",
                primaryHex = "#92400E",
                secondaryHex = "#D97706",
                textHex = "#1C1917",
                mutedTextHex = "#78716C",
                borderHex = "#FDE68A"
            ),
            activateImmediately = true
        )
        val validTtfBytes = ByteArray(128).apply {
            this[0] = 0x00; this[1] = 0x01; this[2] = 0x00; this[3] = 0x00
        }
        val imported = store.importCustomFontFromBytes(userA, "AliceScript.ttf", "font/ttf", validTtfBytes, verifyTypeface = false)
        assertTrue(imported.isSuccess)

        // Verify User B is completely unaffected by User A
        val stateB = UserPreferencesStore(context).loadState(userB)
        assertEquals(BuiltInThemes.DEFAULT_THEME_ID, stateB.selectedThemeId)
        assertEquals(BuiltInFonts.DEFAULT_FONT_ID, stateB.selectedFontId)
        assertEquals(1.0f, stateB.fontScale, 0.001f)
        assertFalse(stateB.onboardingCompleted)
        assertTrue(stateB.customThemes.isEmpty())
        assertTrue(stateB.customFonts.isEmpty())

        // Verify User A's settings are intact
        val stateA = UserPreferencesStore(context).loadState(userA)
        assertEquals("alice_custom", stateA.selectedThemeId)
        assertEquals("merriweather", stateA.selectedFontId)
        assertEquals(1.25f, stateA.fontScale, 0.001f)
        assertTrue(stateA.onboardingCompleted)
        assertEquals(1, stateA.customThemes.size)
        assertEquals(1, stateA.customFonts.size)
        assertNotNull(stateA.customFonts.first().filePath)
    }

    @Test
    fun `all built-in themes provide WCAG AA contrast on primaryContainer for text and muted text`() {
        BuiltInThemes.ALL.forEach { theme ->
            val scheme = theme.toColorScheme()
            val onContainerRatio = ContrastUtils.calculateContrastRatio(
                scheme.onPrimaryContainer,
                scheme.primaryContainer
            )
            val onSurfaceOverContainerRatio = ContrastUtils.calculateContrastRatio(
                scheme.onSurface,
                scheme.primaryContainer
            )
            val mutedOverContainerRatio = ContrastUtils.calculateContrastRatio(
                scheme.onSurfaceVariant,
                scheme.primaryContainer
            )
            assertTrue(
                "Theme ${theme.name} onPrimaryContainer on primaryContainer should be >= 4.5 (was $onContainerRatio)",
                onContainerRatio >= 4.5
            )
            assertTrue(
                "Theme ${theme.name} onSurface on primaryContainer should be >= 4.5 (was $onSurfaceOverContainerRatio)",
                onSurfaceOverContainerRatio >= 4.5
            )
            assertTrue(
                "Theme ${theme.name} onSurfaceVariant on primaryContainer should be >= 4.5 (was $mutedOverContainerRatio)",
                mutedOverContainerRatio >= 4.5
            )
        }
    }

    @Test
    fun `theme mode persists and resolves automatically with system dark mode`() {
        val uid = "user_theme_mode_system"
        val systemState = store.setThemeMode(uid, AppThemeMode.SYSTEM)
        assertEquals(AppThemeMode.SYSTEM, systemState.themeMode)
        assertFalse(systemState.resolveTheme(systemIsDark = false).isDark)
        assertTrue(systemState.resolveTheme(systemIsDark = true).isDark)

        val reloaded = UserPreferencesStore(context).loadState(uid)
        assertEquals(AppThemeMode.SYSTEM, reloaded.themeMode)
        assertTrue(reloaded.resolveTheme(systemIsDark = true).isDark)

        val lockedLight = store.setThemeMode(uid, AppThemeMode.LIGHT)
        assertFalse(lockedLight.resolveTheme(systemIsDark = true).isDark)

        val lockedDark = store.setThemeMode(uid, AppThemeMode.DARK)
        assertTrue(lockedDark.resolveTheme(systemIsDark = false).isDark)
    }

    @Test
    fun `labelSmall uses primary UI font family instead of monospace`() {
        val typo = buildBizQuoteTypography(primaryFont = InterFontFamily)
        assertEquals(InterFontFamily, typo.labelSmall.fontFamily)
    }
}
