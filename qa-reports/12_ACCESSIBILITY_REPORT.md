# 12 — Accessibility Report

## 1. WCAG 2.1 AA Color Contrast Audit (Programmatically Measured)
All 6 built-in themes in `AppearanceModels.kt` and all 10 Light/Dark semantic status badge pairs in `Theme.kt` were evaluated programmatically using `ContrastUtils.calculateContrastRatio` inside `ComprehensiveQaMatrixRobolectricTest` (target: `>= 4.5:1` for normal text).

### Built-In Theme Color Schemes (All Pass WCAG 2.1 AA)

| Theme ID | `onBackground / background` | `onSurface / surface` | `onSurfaceVariant / surface` | `onPrimary / primary` | `onErrorContainer / errorContainer` | Verdict |
| :--- | :-: | :-: | :-: | :-: | :-: | :-: |
| `minimalist_light` | 19.06:1 | 19.90:1 | 7.73:1 | 19.90:1 | 5.72:1 | **PASS** |
| `midnight_dark` | 19.06:1 | 16.97:1 | 6.91:1 | 19.06:1 | 11.08:1 | **PASS** |
| `ocean_slate` | 17.06:1 | 17.85:1 | 7.58:1 | 17.85:1 | 5.72:1 | **PASS** |
| `forest_emerald` | 14.13:1 | 14.91:1 | 10.31:1 | 9.72:1 | 5.72:1 | **PASS** |
| `warm_ivory` | 16.50:1 | 17.49:1 | 7.63:1 | 15.17:1 | 5.72:1 | **PASS** |
| `obsidian_emerald` | 18.00:1 | 16.96:1 | 6.92:1 | 10.35:1 | 11.08:1 | **PASS** |

### Semantic Status Badge Pairs (All Pass WCAG 2.1 AA)

| Semantic Token | Light Mode Contrast | Dark Mode Contrast | Verdict |
| :--- | :-: | :-: | :-: |
| `success` (`onSuccessContainer / successContainer`) | 5.21:1 | 7.58:1 | **PASS** |
| `info` (`onInfoContainer / infoContainer`) | 5.57:1 | 7.13:1 | **PASS** |
| `danger` (`onDangerContainer / dangerContainer`) | 5.72:1 | 11.08:1 | **PASS** |
| `neutral` (`onNeutralContainer / neutralContainer`) | 7.03:1 | 10.08:1 | **PASS** |
| `whatsapp` (`onWhatsappContainer / whatsappContainer`) | 5.02:1 | 5.02:1 | **PASS** |

## 2. Font Scaling, Layout Direction & Touch Targets
- **Font Scaling (`Theme.kt:120-129`):** Composes system `LocalDensity.fontScale` with user-selected in-app `fontScale` (`0.85x–1.35x`) up to `2.2x`. Verified under `fontScale = 2.0f` + Dark Mode on `AuthScreen` with scrollable layout and zero crash.
- **RTL Support (`AndroidManifest.xml:23`):** `android:supportsRtl="true"`. Verified `LayoutDirection.Rtl` rendering under `ldrtl-w411dp-h915dp-xxhdpi` without crash.
- **Touch Targets:** Static grep scan across `app/src/main/java/com/example/ui/` found **0** `IconButton` or `.clickable` controls forced below `45.dp`, and Robolectric assertions verified `>= 48.dp` height on primary CTAs (`google_sign_in_button`, `add_customer_fab`, `DataBackupCenterComponents` buttons).
- **Testability & Semantics:** `374` `Modifier.testTag(...)` hooks are present across Compose UI screens; decorative icons inside labeled buttons correctly use `contentDescription = null` (so TalkBack avoids duplicate announcements), while standalone icon buttons and status icons provide descriptive labels, and live checkout status banners use `Modifier.semantics { liveRegion = LiveRegionMode.Polite }`.

## 3. Improvements & Live-Device Gaps
- **IMP-A11Y-01 (Recommended Follow-Up):** Run live TalkBack screen-reader traversal and Switch Access focus-order verification on a physical device or CI emulator (especially inside `QuotationBuilderScreen`, `WarrantyEditScreen`, and `RazorpayPlansAndCheckoutDialog`), as Robolectric cannot emulate TalkBack audio focus traversal.
- **IMP-A11Y-02 (Recommended Follow-Up):** For user-created custom themes in `AppearanceSettingsSection.kt`, consider warning users visually when a custom foreground/background pair falls below `4.5:1` using the existing `ContrastUtils.meetsWcagAA(...)` helper.
