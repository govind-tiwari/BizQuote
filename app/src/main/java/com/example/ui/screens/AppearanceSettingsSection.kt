package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.DestructiveConfirmationDialog
import com.example.ui.components.FieldErrorText
import com.example.ui.components.ValidationErrorBanner
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.AppThemeSpec
import com.example.ui.theme.BuiltInFonts
import com.example.ui.theme.BuiltInThemes
import com.example.ui.theme.ContrastUtils
import com.example.ui.theme.FontFamilyResolver
import com.example.ui.theme.FontOption
import com.example.ui.theme.FontSizePreset
import com.example.ui.theme.UserAppearanceState
import com.example.ui.theme.parseHexColorOrDefault
import com.example.util.FormValidators
import kotlin.math.roundToInt

/**
 * Full Appearance, Custom Theme, Custom Font, Adjustable Font Size, and
 * Onboarding Guided Tour customization panel embedded in Settings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettingsSection(
    appearanceState: UserAppearanceState,
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onSelectTheme: (String) -> Unit,
    onSaveCustomTheme: (AppThemeSpec) -> Result<Unit>,
    onDeleteCustomTheme: (String) -> Unit,
    onSelectFont: (String) -> Unit,
    onImportCustomFontUri: (android.net.Uri) -> Result<FontOption>,
    onDeleteCustomFont: (String) -> Unit,
    onChangeFontScale: (Float) -> Unit,
    onResetAppearanceDefaults: () -> Unit,
    onRestartOnboardingTour: () -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current

    var previewThemeId by remember(appearanceState.selectedThemeId) {
        mutableStateOf(appearanceState.selectedThemeId)
    }
    val previewTheme = appearanceState.allThemes.firstOrNull { it.id == previewThemeId }
        ?: appearanceState.activeTheme

    var previewFontId by remember(appearanceState.selectedFontId) {
        mutableStateOf(appearanceState.selectedFontId)
    }
    val previewFont = appearanceState.allFonts.firstOrNull { it.id == previewFontId }
        ?: appearanceState.activeFont

    var showCustomThemeEditor by remember { mutableStateOf(false) }
    var editingTheme by remember { mutableStateOf<AppThemeSpec?>(null) }
    var themeToDelete by remember { mutableStateOf<AppThemeSpec?>(null) }
    var fontToDelete by remember { mutableStateOf<FontOption?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var fontUploadError by remember { mutableStateOf<String?>(null) }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            fontUploadError = null
            val res = onImportCustomFontUri(uri)
            res.onSuccess { imported ->
                previewFontId = imported.id
                onNotify("Font '${imported.displayName}' imported! Preview it below and tap 'Apply Font'.")
            }.onFailure { err ->
                fontUploadError = err.message ?: "Could not import font file. Please select a valid .ttf or .otf file under 5 MB."
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // =====================================================================
        // -1. Language Selector (English / हिन्दी / Hinglish)
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appearance_language_section")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = strings.settings.languageTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.settings.languageSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val isSelected = currentLanguage == lang
                        Surface(
                            onClick = {
                                onSelectLanguage(lang)
                                val targetStrings = com.example.ui.i18n.AppLocalization.forLanguage(lang)
                                onNotify(String.format(targetStrings.settings.languageChangedToast, lang.nativeName))
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics {
                                    role = Role.RadioButton
                                    selected = isSelected
                                }
                                .testTag("language_option_${lang.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = String.format(strings.settings.languageSelected, lang.nativeName),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = lang.nativeName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // =====================================================================
        // 0. Theme Mode (System Default / Light / Dark)
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appearance_theme_mode_section")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = strings.appearance.modeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.appearance.modeSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val isSelected = appearanceState.themeMode == mode
                            val modeLabel = when (mode) {
                                AppThemeMode.SYSTEM -> strings.appearance.modeSystem
                                AppThemeMode.LIGHT -> strings.appearance.modeLight
                                AppThemeMode.DARK -> strings.appearance.modeDark
                            }
                            Surface(
                                onClick = {
                                    onSelectThemeMode(mode)
                                    onNotify("${strings.appearance.modeTitle}: $modeLabel")
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (isSelected) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .semantics {
                                        role = Role.Tab
                                        selected = isSelected
                                    }
                                    .testTag("theme_mode_${mode.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = modeLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // =====================================================================
        // 1. Themes & Custom Theme Studio
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appearance_themes_section")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                strings.appearance.themesTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Preview and apply built-in light/dark themes or design your own.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            editingTheme = null
                            showCustomThemeEditor = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("create_custom_theme_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.appearance.customTheme, fontSize = 12.sp)
                    }
                }

                // Built-in & Custom Theme Swatch Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    appearanceState.allThemes.forEach { theme ->
                        val isActive = theme.id == appearanceState.selectedThemeId
                        val isPreviewing = theme.id == previewThemeId
                        ThemeSwatchCard(
                            theme = theme,
                            isActive = isActive,
                            isSelectedForPreview = isPreviewing,
                            onSelectPreview = { previewThemeId = theme.id },
                            onEdit = if (theme.isCustom) {
                                {
                                    editingTheme = theme
                                    showCustomThemeEditor = true
                                }
                            } else null,
                            onDelete = if (theme.isCustom) {
                                { themeToDelete = theme }
                            } else null
                        )
                    }
                }

                // Live Preview Before Apply Card
                ThemeLivePreviewBox(
                    theme = previewTheme,
                    isAlreadyApplied = previewTheme.id == appearanceState.selectedThemeId,
                    onApply = {
                        onSelectTheme(previewTheme.id)
                        onNotify("Theme '${previewTheme.name}' applied.")
                    }
                )
            }
        }

        // =====================================================================
        // 2. Fonts & Custom Font Importer
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appearance_fonts_section")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.FontDownload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                strings.appearance.fontsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Select a bundled font or import your own .ttf / .otf file (max 5 MB).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                ValidationErrorBanner(
                    message = fontUploadError,
                    testTagValue = "font_upload_error_banner"
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    appearanceState.allFonts.forEach { font ->
                        val isApplied = font.id == appearanceState.selectedFontId
                        val isPreviewed = font.id == previewFontId
                        Surface(
                            onClick = {
                                fontUploadError = null
                                previewFontId = font.id
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isPreviewed -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                width = if (isApplied) 1.5.dp else 1.dp,
                                color = if (isApplied) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("font_chip_${font.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column {
                                    Text(
                                        text = font.displayName,
                                        fontFamily = FontFamilyResolver.resolve(font),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = if (isPreviewed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isApplied) "${font.category} • Active" else font.category,
                                        fontSize = 12.sp,
                                        color = if (isPreviewed) {
                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                if (font.isCustom) {
                                    IconButton(
                                        onClick = { fontToDelete = font },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("delete_custom_font_${font.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Delete custom font ${font.displayName}",
                                            tint = if (isPreviewed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Font Preview Box before Apply
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val sampleFamily = remember(previewFont) { FontFamilyResolver.resolve(previewFont) }
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "PREVIEW: ${previewFont.displayName.uppercase()}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (previewFont.id == appearanceState.selectedFontId) {
                                Text(
                                    "ACTIVE",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        Text(
                            text = "Quotation QT-2026-042 — ₹1,45,000.00",
                            fontFamily = sampleFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "The quick brown fox jumps over 1234567890 cleanly across cards, tables, and invoices.",
                            fontFamily = sampleFamily,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    fontUploadError = null
                                    fontPickerLauncher.launch(arrayOf("*/*"))
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("import_custom_font_button")
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.appearance.importFont, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = {
                                    onSelectFont(previewFont.id)
                                    onNotify("Font '${previewFont.displayName}' applied.")
                                },
                                enabled = previewFont.id != appearanceState.selectedFontId,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("apply_font_button")
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (previewFont.id == appearanceState.selectedFontId) "Applied" else "Apply Font",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // =====================================================================
        // 3. Adjustable Font Size
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appearance_font_size_section")
        ) {
            var sliderValue by remember(appearanceState.fontScale) {
                mutableFloatStateOf(appearanceState.fontScale)
            }
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.FormatSize,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                strings.appearance.fontSizeTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Scales text comfortably across every screen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "${(sliderValue * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("font_scale_percentage_label")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FontSizePreset.entries.forEach { preset ->
                        val selected = kotlin.math.abs(appearanceState.fontScale - preset.scale) < 0.03f
                        Surface(
                            onClick = {
                                sliderValue = preset.scale
                                onChangeFontScale(preset.scale)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("font_size_preset_${preset.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = preset.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    onValueChangeFinished = { onChangeFontScale(sliderValue) },
                    valueRange = UserAppearanceState.MIN_FONT_SCALE..UserAppearanceState.MAX_FONT_SCALE,
                    steps = 9,
                    modifier = Modifier.testTag("font_size_slider")
                )
            }
        }

        // =====================================================================
        // 4. Reset Appearance & Restart Onboarding Guided Tour
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRestartOnboardingTour,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("restart_onboarding_tour_button")
                    ) {
                        Icon(Icons.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.appearance.restartTour, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("reset_appearance_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.appearance.resetDefaults, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    // Custom Theme Creator / Editor Dialog
    if (showCustomThemeEditor) {
        CustomThemeEditorDialog(
            initialTheme = editingTheme,
            onDismiss = { showCustomThemeEditor = false },
            onSave = { spec ->
                val result = onSaveCustomTheme(spec)
                result.onSuccess {
                    previewThemeId = spec.id.ifBlank { appearanceState.selectedThemeId }
                    showCustomThemeEditor = false
                    onNotify("Custom theme '${spec.name}' saved and applied.")
                }
                result
            }
        )
    }

    // Confirm Delete Custom Theme
    themeToDelete?.let { target ->
        DestructiveConfirmationDialog(
            title = "Delete Custom Theme",
            message = "Are you sure you want to delete this custom theme? If it is currently active, the app will revert to Minimalist Ink.",
            affectedItemLabel = target.name,
            confirmButtonText = "Delete Theme",
            onConfirm = {
                onDeleteCustomTheme(target.id)
                if (previewThemeId == target.id) previewThemeId = BuiltInThemes.DEFAULT_THEME_ID
                themeToDelete = null
                onNotify("Custom theme '${target.name}' deleted.")
            },
            onDismiss = { themeToDelete = null }
        )
    }

    // Confirm Delete Custom Font
    fontToDelete?.let { target ->
        DestructiveConfirmationDialog(
            title = "Delete Custom Font",
            message = "Are you sure you want to delete this imported font file from your device? This action cannot be undone.",
            affectedItemLabel = target.displayName,
            confirmButtonText = "Delete Font",
            onConfirm = {
                onDeleteCustomFont(target.id)
                if (previewFontId == target.id) previewFontId = BuiltInFonts.DEFAULT_FONT_ID
                fontToDelete = null
                onNotify("Custom font '${target.displayName}' removed.")
            },
            onDismiss = { fontToDelete = null }
        )
    }

    // Confirm Reset Appearance Defaults
    if (showResetConfirm) {
        DestructiveConfirmationDialog(
            title = "Reset Appearance Settings",
            message = "Restore the default Minimalist Ink theme, Inter font, and 100% text size? Your saved custom themes and imported fonts will remain available.",
            confirmButtonText = "Reset Defaults",
            isDestructive = false,
            onConfirm = {
                onResetAppearanceDefaults()
                previewThemeId = BuiltInThemes.DEFAULT_THEME_ID
                previewFontId = BuiltInFonts.DEFAULT_FONT_ID
                showResetConfirm = false
                onNotify("Appearance restored to default settings.")
            },
            onDismiss = { showResetConfirm = false }
        )
    }
}

@Composable
private fun ThemeSwatchCard(
    theme: AppThemeSpec,
    isActive: Boolean,
    isSelectedForPreview: Boolean,
    onSelectPreview: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val bgColor = parseHexColorOrDefault(theme.backgroundHex, Color(0xFFFAFAFA))
    val surfaceColor = parseHexColorOrDefault(theme.surfaceHex, Color.White)
    val primaryColor = parseHexColorOrDefault(theme.primaryHex, Color(0xFF09090B))
    val secondaryColor = parseHexColorOrDefault(theme.secondaryHex, Color(0xFF059669))
    val textColor = parseHexColorOrDefault(theme.textHex, Color(0xFF09090B))
    val borderColor = parseHexColorOrDefault(theme.borderHex, Color(0xFFE4E4E7))

    Surface(
        onClick = onSelectPreview,
        shape = RoundedCornerShape(16.dp),
        color = surfaceColor,
        border = BorderStroke(
            width = if (isSelectedForPreview) 2.dp else 1.dp,
            color = if (isSelectedForPreview) MaterialTheme.colorScheme.primary else borderColor
        ),
        modifier = Modifier
            .width(176.dp)
            .testTag("theme_card_${theme.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(bgColor)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(16.dp).clip(CircleShape).background(primaryColor))
                Box(Modifier.size(16.dp).clip(CircleShape).background(secondaryColor))
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(surfaceColor)
                        .border(1.dp, borderColor, CircleShape)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (theme.isDark) "Dark" else "Light",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }
            Text(
                text = theme.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isActive) "Active" else if (theme.isCustom) "Custom" else "Built-in",
                    fontSize = 12.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                    color = if (isActive) secondaryColor else textColor.copy(alpha = 0.78f)
                )
                if (onEdit != null || onDelete != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onEdit != null) {
                            IconButton(
                                onClick = { onEdit() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("edit_custom_theme_${theme.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Edit ${theme.name}",
                                    tint = textColor.copy(alpha = 0.8f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (onDelete != null) {
                            IconButton(
                                onClick = { onDelete() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_custom_theme_${theme.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete ${theme.name}",
                                    tint = Color(0xFFE11D48),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeLivePreviewBox(
    theme: AppThemeSpec,
    isAlreadyApplied: Boolean,
    onApply: () -> Unit
) {
    val bgColor = parseHexColorOrDefault(theme.backgroundHex, Color(0xFFFAFAFA))
    val surfaceColor = parseHexColorOrDefault(theme.surfaceHex, Color.White)
    val primaryColor = parseHexColorOrDefault(theme.primaryHex, Color(0xFF09090B))
    val onPrimaryColor = ContrastUtils.bestForegroundFor(primaryColor)
    val secondaryColor = parseHexColorOrDefault(theme.secondaryHex, Color(0xFF059669))
    val textColor = parseHexColorOrDefault(theme.textHex, Color(0xFF09090B))
    val mutedColor = parseHexColorOrDefault(theme.mutedTextHex, Color(0xFF52525B))
    val borderColor = parseHexColorOrDefault(theme.borderHex, Color(0xFFE4E4E7))

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_live_preview_box")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PREVIEW: ${theme.name}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Text(
                        text = theme.description,
                        fontSize = 12.sp,
                        color = mutedColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onApply,
                    enabled = !isAlreadyApplied,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = onPrimaryColor
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("apply_theme_button")
                ) {
                    Text(
                        if (isAlreadyApplied) "Applied" else "Apply Theme",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Mini Card Preview inside the Preview Box
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = surfaceColor,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("QT-2026-019", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = mutedColor)
                        Text("Vertex Architecture Group", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = secondaryColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            "₹85,400",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = secondaryColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomThemeEditorDialog(
    initialTheme: AppThemeSpec?,
    onDismiss: () -> Unit,
    onSave: (AppThemeSpec) -> Result<Unit>
) {
    var name by remember { mutableStateOf(initialTheme?.name ?: "") }
    var isDark by remember { mutableStateOf(initialTheme?.isDark ?: false) }
    var backgroundHex by remember { mutableStateOf(initialTheme?.backgroundHex ?: "#FAFAFA") }
    var surfaceHex by remember { mutableStateOf(initialTheme?.surfaceHex ?: "#FFFFFF") }
    var surfaceVariantHex by remember { mutableStateOf(initialTheme?.surfaceVariantHex ?: "#F4F4F5") }
    var primaryHex by remember { mutableStateOf(initialTheme?.primaryHex ?: "#1D4ED8") }
    var secondaryHex by remember { mutableStateOf(initialTheme?.secondaryHex ?: "#059669") }
    var textHex by remember { mutableStateOf(initialTheme?.textHex ?: "#09090B") }
    var mutedTextHex by remember { mutableStateOf(initialTheme?.mutedTextHex ?: "#52525B") }
    var borderHex by remember { mutableStateOf(initialTheme?.borderHex ?: "#E4E4E7") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val contrastRatio = remember(textHex, surfaceHex) {
        ContrastUtils.calculateContrastRatio(textHex, surfaceHex)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                if (initialTheme == null) "Create Custom Theme" else "Edit Custom Theme",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ValidationErrorBanner(message = errorMsg, testTagValue = "custom_theme_error_banner")

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Theme Name *") },
                    placeholder = { Text("e.g., Studio Cobalt") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_theme_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dark Mode Base", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = isDark,
                        onCheckedChange = { dark ->
                            isDark = dark
                            if (dark && backgroundHex.equals("#FAFAFA", ignoreCase = true)) {
                                backgroundHex = "#0F172A"
                                surfaceHex = "#1E293B"
                                surfaceVariantHex = "#334155"
                                textHex = "#F8FAFC"
                                mutedTextHex = "#94A3B8"
                                borderHex = "#475569"
                            } else if (!dark && backgroundHex.equals("#0F172A", ignoreCase = true)) {
                                backgroundHex = "#FAFAFA"
                                surfaceHex = "#FFFFFF"
                                surfaceVariantHex = "#F4F4F5"
                                textHex = "#09090B"
                                mutedTextHex = "#52525B"
                                borderHex = "#E4E4E7"
                            }
                        }
                    )
                }

                // Contrast Check Indicator
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (contrastRatio >= 4.5) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (contrastRatio >= 4.5) {
                            "Text contrast ratio: ${"%.1f".format(contrastRatio)}:1 (WCAG AA readable)"
                        } else {
                            "Low contrast (${"%.1f".format(contrastRatio)}:1). Choose a darker text or lighter card color for readability (>= 4.5:1)."
                        },
                        fontSize = 12.sp,
                        color = if (contrastRatio >= 4.5) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                ColorTokenHexField("Background Color", backgroundHex, listOf("#FAFAFA", "#F8FAFC", "#FAF8F5", "#09090B", "#0F172A")) { backgroundHex = it; errorMsg = null }
                ColorTokenHexField("Card / Surface Color", surfaceHex, listOf("#FFFFFF", "#F8FAFC", "#18181B", "#1E293B")) { surfaceHex = it; errorMsg = null }
                ColorTokenHexField("Primary Action Color", primaryHex, listOf("#09090B", "#1D4ED8", "#047857", "#7C3AED", "#B45309", "#34D399")) { primaryHex = it; errorMsg = null }
                ColorTokenHexField("Accent / Secondary Color", secondaryHex, listOf("#059669", "#0284C7", "#D97706", "#E11D48", "#38BDF8")) { secondaryHex = it; errorMsg = null }
                ColorTokenHexField("Main Text Color", textHex, listOf("#09090B", "#0F172A", "#1C1917", "#FAFAFA", "#F8FAFC")) { textHex = it; errorMsg = null }
                ColorTokenHexField("Border Color", borderHex, listOf("#E4E4E7", "#CBD5E1", "#D1FAE5", "#3F3F46", "#334155")) { borderHex = it; errorMsg = null }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    val draft = AppThemeSpec(
                        id = initialTheme?.id ?: "",
                        name = name.trim(),
                        description = if (isDark) "Custom dark palette" else "Custom light palette",
                        isDark = isDark,
                        isCustom = true,
                        backgroundHex = backgroundHex.trim(),
                        surfaceHex = surfaceHex.trim(),
                        surfaceVariantHex = surfaceVariantHex.trim(),
                        primaryHex = primaryHex.trim(),
                        secondaryHex = secondaryHex.trim(),
                        textHex = textHex.trim(),
                        mutedTextHex = mutedTextHex.trim(),
                        borderHex = borderHex.trim()
                    )
                    val res = onSave(draft)
                    res.onFailure { err ->
                        errorMsg = err.message ?: "Check the color hex values and theme name."
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_custom_theme_button")
            ) {
                Text("Save & Apply")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorTokenHexField(
    label: String,
    value: String,
    swatches: List<String>,
    onChange: (String) -> Unit
) {
    val validation = FormValidators.validateHexColor(value, label)
    val previewColor = parseHexColorOrDefault(value, Color.Gray)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            isError = !validation.isValid,
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(previewColor)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            swatches.forEach { hex ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onChange(hex) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(parseHexColorOrDefault(hex, Color.Gray))
                            .border(
                                width = if (value.equals(hex, ignoreCase = true)) 2.dp else 1.dp,
                                color = if (value.equals(hex, ignoreCase = true)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                    )
                }
            }
        }
        FieldErrorText(errorMessage = validation.errorMessage)
    }
}
