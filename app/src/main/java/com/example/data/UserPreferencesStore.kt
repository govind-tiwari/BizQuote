package com.example.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.AppThemeSpec
import com.example.ui.theme.BuiltInFonts
import com.example.ui.theme.BuiltInThemes
import com.example.ui.theme.FontOption
import com.example.ui.theme.UserAppearanceState
import com.example.util.FormValidators
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Per-user persistent store for theme, custom themes, typography, imported custom fonts,
 * adjustable font size, and onboarding completion state.
 *
 * Isolation guarantee: Every preference key and imported custom font directory is
 * strictly scoped to a sanitized `userId`, so one user's settings or fonts never
 * leak into another user's account.
 */
class UserPreferencesStore(private val context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadState(userId: String): UserAppearanceState {
        val key = keyForUser(userId)
        val rawJson = prefs.getString(key, null)
        if (rawJson == null) {
            val initialDefaults = UserAppearanceState.DEFAULT
            saveState(userId, initialDefaults)
            return initialDefaults
        }
        return try {
            val root = JSONObject(rawJson)
            val themeMode = AppThemeMode.fromId(root.optString("themeMode", AppThemeMode.LIGHT.id))
            val selectedThemeId = root.optString("selectedThemeId", BuiltInThemes.DEFAULT_THEME_ID)
                .ifBlank { BuiltInThemes.DEFAULT_THEME_ID }
            val currencyCode = CurrencyConfig.normalizeCode(root.optString("currencyCode", CurrencyConfig.CODE_INR))
            val selectedFontId = root.optString("selectedFontId", BuiltInFonts.DEFAULT_FONT_ID)
                .ifBlank { BuiltInFonts.DEFAULT_FONT_ID }
            val rawScale = root.optDouble("fontScale", 1.0).toFloat()
            val safeScale = if (rawScale.isFinite()) {
                rawScale.coerceIn(UserAppearanceState.MIN_FONT_SCALE, UserAppearanceState.MAX_FONT_SCALE)
            } else {
                1.0f
            }
            val onboardingCompleted = root.optBoolean("onboardingCompleted", false)

            val customThemes = mutableListOf<AppThemeSpec>()
            val themesArray = root.optJSONArray("customThemes") ?: JSONArray()
            for (i in 0 until themesArray.length()) {
                val obj = themesArray.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val name = obj.optString("name", "").trim()
                if (id.isNotBlank() && name.isNotBlank()) {
                    customThemes.add(
                        AppThemeSpec(
                            id = id,
                            name = name,
                            description = obj.optString("description", "Custom theme"),
                            isDark = obj.optBoolean("isDark", false),
                            isCustom = true,
                            backgroundHex = obj.optString("backgroundHex", "#FAFAFA"),
                            surfaceHex = obj.optString("surfaceHex", "#FFFFFF"),
                            surfaceVariantHex = obj.optString("surfaceVariantHex", "#F4F4F5"),
                            primaryHex = obj.optString("primaryHex", "#09090B"),
                            secondaryHex = obj.optString("secondaryHex", "#059669"),
                            textHex = obj.optString("textHex", "#09090B"),
                            mutedTextHex = obj.optString("mutedTextHex", "#71717A"),
                            borderHex = obj.optString("borderHex", "#E4E4E7"),
                            errorHex = obj.optString("errorHex", "#E11D48")
                        )
                    )
                }
            }

            val customFonts = mutableListOf<FontOption>()
            val fontsArray = root.optJSONArray("customFonts") ?: JSONArray()
            for (i in 0 until fontsArray.length()) {
                val obj = fontsArray.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val displayName = obj.optString("displayName", "").trim()
                val filePath = obj.optString("filePath", "").trim()
                if (id.isNotBlank() && displayName.isNotBlank() && filePath.isNotBlank()) {
                    customFonts.add(
                        FontOption(
                            id = id,
                            displayName = displayName,
                            category = "Custom Imported Font",
                            isCustom = true,
                            filePath = filePath
                        )
                    )
                }
            }

            val allThemeIds = BuiltInThemes.ALL.map { it.id }.toSet() + customThemes.map { it.id }
            val resolvedThemeId = if (selectedThemeId in allThemeIds) selectedThemeId else BuiltInThemes.DEFAULT_THEME_ID

            val allFontIds = BuiltInFonts.ALL.map { it.id }.toSet() + customFonts.map { it.id }
            val resolvedFontId = if (selectedFontId in allFontIds) selectedFontId else BuiltInFonts.DEFAULT_FONT_ID

            UserAppearanceState(
                themeMode = themeMode,
                selectedThemeId = resolvedThemeId,
                currencyCode = currencyCode,
                customThemes = customThemes,
                selectedFontId = resolvedFontId,
                customFonts = customFonts,
                fontScale = safeScale,
                onboardingCompleted = onboardingCompleted
            )
        } catch (_: Exception) {
            UserAppearanceState.DEFAULT
        }
    }

    fun saveState(userId: String, state: UserAppearanceState) {
        val root = JSONObject().apply {
            put("themeMode", state.themeMode.id)
            put("selectedThemeId", state.selectedThemeId)
            put("currencyCode", CurrencyConfig.CODE_INR)
            put("selectedFontId", state.selectedFontId)
            put(
                "fontScale",
                state.fontScale.coerceIn(UserAppearanceState.MIN_FONT_SCALE, UserAppearanceState.MAX_FONT_SCALE).toDouble()
            )
            put("onboardingCompleted", state.onboardingCompleted)

            val themesArr = JSONArray()
            state.customThemes.forEach { t ->
                themesArr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("name", t.name)
                        put("description", t.description)
                        put("isDark", t.isDark)
                        put("backgroundHex", t.backgroundHex)
                        put("surfaceHex", t.surfaceHex)
                        put("surfaceVariantHex", t.surfaceVariantHex)
                        put("primaryHex", t.primaryHex)
                        put("secondaryHex", t.secondaryHex)
                        put("textHex", t.textHex)
                        put("mutedTextHex", t.mutedTextHex)
                        put("borderHex", t.borderHex)
                        put("errorHex", t.errorHex)
                    }
                )
            }
            put("customThemes", themesArr)

            val fontsArr = JSONArray()
            state.customFonts.forEach { f ->
                fontsArr.put(
                    JSONObject().apply {
                        put("id", f.id)
                        put("displayName", f.displayName)
                        put("filePath", f.filePath)
                    }
                )
            }
            put("customFonts", fontsArr)
        }
        prefs.edit().putString(keyForUser(userId), root.toString()).apply()
    }

    fun setThemeMode(userId: String, mode: AppThemeMode): UserAppearanceState {
        val current = loadState(userId)
        val updated = current.copy(themeMode = mode)
        saveState(userId, updated)
        return updated
    }

    fun selectTheme(userId: String, themeId: String): UserAppearanceState {
        val current = loadState(userId)
        val chosen = current.allThemes.firstOrNull { it.id == themeId } ?: BuiltInThemes.MinimalistLight
        val updated = current.copy(
            themeMode = if (chosen.isDark) AppThemeMode.DARK else AppThemeMode.LIGHT,
            selectedThemeId = chosen.id
        )
        saveState(userId, updated)
        return updated
    }

    fun saveCustomTheme(userId: String, theme: AppThemeSpec, activateImmediately: Boolean = true): Result<UserAppearanceState> {
        val nameCheck = FormValidators.validateRequiredText(theme.name, "Theme name", minLength = 2, maxLength = 40, example = "Studio Cobalt")
        if (!nameCheck.isValid) return Result.failure(IllegalArgumentException(nameCheck.errorMessage))

        val colorChecks = listOf(
            FormValidators.validateHexColor(theme.backgroundHex, "Background color"),
            FormValidators.validateHexColor(theme.surfaceHex, "Surface / card color"),
            FormValidators.validateHexColor(theme.surfaceVariantHex, "Secondary surface color"),
            FormValidators.validateHexColor(theme.primaryHex, "Primary color"),
            FormValidators.validateHexColor(theme.secondaryHex, "Accent / secondary color"),
            FormValidators.validateHexColor(theme.textHex, "Text color"),
            FormValidators.validateHexColor(theme.mutedTextHex, "Muted text color"),
            FormValidators.validateHexColor(theme.borderHex, "Border color")
        )
        colorChecks.firstOrNull { !it.isValid }?.let {
            return Result.failure(IllegalArgumentException(it.errorMessage))
        }

        val current = loadState(userId)
        val cleanId = theme.id.ifBlank { "custom_${UUID.randomUUID().toString().take(8)}" }
        val cleanTheme = theme.copy(
            id = cleanId,
            name = theme.name.trim(),
            description = theme.description.trim().ifBlank { "Custom user theme" },
            isCustom = true
        )
        val updatedList = current.customThemes.filterNot { it.id == cleanId } + cleanTheme
        val updated = current.copy(
            themeMode = if (activateImmediately) {
                if (cleanTheme.isDark) AppThemeMode.DARK else AppThemeMode.LIGHT
            } else {
                current.themeMode
            },
            customThemes = updatedList,
            selectedThemeId = if (activateImmediately) cleanId else current.selectedThemeId
        )
        saveState(userId, updated)
        return Result.success(updated)
    }

    fun deleteCustomTheme(userId: String, themeId: String): UserAppearanceState {
        val current = loadState(userId)
        val remaining = current.customThemes.filterNot { it.id == themeId }
        val nextSelected = if (current.selectedThemeId == themeId) BuiltInThemes.DEFAULT_THEME_ID else current.selectedThemeId
        val updated = current.copy(customThemes = remaining, selectedThemeId = nextSelected)
        saveState(userId, updated)
        return updated
    }

    fun selectFont(userId: String, fontId: String): UserAppearanceState {
        val current = loadState(userId)
        val valid = current.allFonts.any { it.id == fontId }
        val updated = current.copy(
            selectedFontId = if (valid) fontId else BuiltInFonts.DEFAULT_FONT_ID
        )
        saveState(userId, updated)
        return updated
    }

    fun setFontScale(userId: String, scale: Float): UserAppearanceState {
        val current = loadState(userId)
        val clamped = scale.coerceIn(UserAppearanceState.MIN_FONT_SCALE, UserAppearanceState.MAX_FONT_SCALE)
        val updated = current.copy(fontScale = clamped)
        saveState(userId, updated)
        return updated
    }

    fun setOnboardingCompleted(userId: String, completed: Boolean): UserAppearanceState {
        val current = loadState(userId)
        val updated = current.copy(onboardingCompleted = completed)
        saveState(userId, updated)
        return updated
    }

    fun resetAppearanceToDefaults(userId: String): UserAppearanceState {
        val current = loadState(userId)
        val updated = current.copy(
            themeMode = AppThemeMode.LIGHT,
            selectedThemeId = BuiltInThemes.DEFAULT_THEME_ID,
            currencyCode = CurrencyConfig.CODE_INR,
            selectedFontId = BuiltInFonts.DEFAULT_FONT_ID,
            fontScale = 1.0f
        )
        saveState(userId, updated)
        return updated
    }

    /**
     * Safely imports a user-selected font from a Content URI into user-scoped internal storage.
     */
    fun importCustomFontFromUri(userId: String, uri: Uri): Result<Pair<FontOption, UserAppearanceState>> {
        return try {
            var fileName: String? = null
            var fileSize: Long? = null
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) fileName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                }
            }
            val mimeType = context.contentResolver.getType(uri)
            val preCheck = FormValidators.validateFontUpload(
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = fileSize
            )
            if (!preCheck.isValid) {
                return Result.failure(IllegalArgumentException(preCheck.errorMessage))
            }

            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                com.example.util.DataBackupHelper.readStreamWithLimit(
                    inputStream = input,
                    maxBytes = FormValidators.MAX_FONT_FILE_BYTES,
                    limitExceededMessage = "Font file is too large (max ${FormValidators.MAX_FONT_FILE_BYTES / (1024 * 1024)} MB)."
                )
            } ?: return Result.failure(
                IllegalArgumentException("Could not open the selected font file. Re-select a valid .ttf or .otf file.")
            )

            importCustomFontFromBytes(
                userId = userId,
                fileName = fileName ?: "custom_font.ttf",
                mimeType = mimeType,
                bytes = bytes
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Validates raw font bytes, writes into user-isolated storage, verifies native Typeface loading,
     * and persists the custom font option for the given user.
     */
    fun importCustomFontFromBytes(
        userId: String,
        fileName: String,
        mimeType: String?,
        bytes: ByteArray,
        verifyTypeface: Boolean = true
    ): Result<Pair<FontOption, UserAppearanceState>> {
        val header = bytes.take(8).toByteArray()
        val validation = FormValidators.validateFontUpload(
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = bytes.size.toLong(),
            headerBytes = header
        )
        if (!validation.isValid) {
            return Result.failure(IllegalArgumentException(validation.errorMessage))
        }

        val safeUserDir = File(File(context.applicationContext.filesDir, "user_fonts"), sanitizeKey(userId))
        safeUserDir.mkdirs()

        val ext = fileName.substringAfterLast('.', "ttf").lowercase().take(4)
        val cleanDisplayName = fileName
            .substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9 _-]"), " ")
            .trim()
            .ifBlank { "Custom Font" }
            .take(40)

        val fontId = "custom_font_${UUID.randomUUID().toString().take(8)}"
        val destFile = File(safeUserDir, "$fontId.$ext")

        return try {
            destFile.writeBytes(bytes)
            if (verifyTypeface) {
                val loaded = try {
                    Typeface.createFromFile(destFile)
                } catch (_: Throwable) {
                    null
                }
                if (loaded == null) {
                    destFile.delete()
                    return Result.failure(
                        IllegalArgumentException(
                            "The font file '$fileName' could not be loaded by Android. Ensure it is a valid, uncorrupted .ttf or .otf font."
                        )
                    )
                }
            }

            val newOption = FontOption(
                id = fontId,
                displayName = cleanDisplayName,
                category = "Custom Imported (.${ext})",
                isCustom = true,
                filePath = destFile.absolutePath
            )
            val current = loadState(userId)
            val updated = current.copy(customFonts = current.customFonts + newOption)
            saveState(userId, updated)
            Result.success(newOption to updated)
        } catch (e: Exception) {
            destFile.delete()
            Result.failure(e)
        }
    }

    fun deleteCustomFont(userId: String, fontId: String): UserAppearanceState {
        val current = loadState(userId)
        val target = current.customFonts.firstOrNull { it.id == fontId }
        if (target != null && target.filePath.isNotBlank()) {
            try {
                File(target.filePath).delete()
            } catch (_: Exception) {
            }
        }
        val remaining = current.customFonts.filterNot { it.id == fontId }
        val nextSelected = if (current.selectedFontId == fontId) BuiltInFonts.DEFAULT_FONT_ID else current.selectedFontId
        val updated = current.copy(customFonts = remaining, selectedFontId = nextSelected)
        saveState(userId, updated)
        return updated
    }

    /** Removes every local preference and imported font of this user (account deletion). */
    fun clearUser(userId: String) {
        prefs.edit().remove(keyForUser(userId)).apply()
        File(File(context.applicationContext.filesDir, "user_fonts"), sanitizeKey(userId)).deleteRecursively()
    }

    private fun keyForUser(userId: String): String = "appearance_${sanitizeKey(userId)}"

    private fun sanitizeKey(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9_-]"), "_")
        return cleaned.ifBlank { "guest" }
    }

    companion object {
        private const val PREFS_NAME = "bizquote_user_appearance_prefs"
    }
}
