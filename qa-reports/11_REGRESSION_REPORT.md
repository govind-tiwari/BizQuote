# 11 — Regression Report

## 1. Before vs. After Verification Comparison

| Suite | Before Fixes | After Fixes | Delta / Regressions |
| :--- | :--- | :--- | :--- |
| **Backend Tests (`functions/test/*.test.js`)** | 30 / 32 passed (**2 FAILED** — DEF-001) | **36 / 36 passed** (`0` failed, `0` skipped) | +2 fixed existing tests, +4 new regression tests, **0 regressions** |
| **Firestore Security Rules (`firestore.test.js`)** | 8 / 8 passed (`0` failed) | **8 / 8 passed** (`0` failed, `0` skipped) | **0 regressions** |
| **Android Unit & Robolectric Tests (`:app:testDebugUnitTest`)** | 127 / 127 passed (15 classes) | **136 / 136 passed** (16 classes, `0` failed, `0` skipped) | +9 new QA/regression tests, **0 regressions** across all 127 baseline tests |
| **Android Lint (`:app:lintDebug`)** | 0 errors, 107 warnings | **0 errors, 106 warnings** | -1 warning (`RedundantLabel` fixed), **0 new warnings** |
| **App Compilation (`compile_applet`)** | Succeeded | **Succeeded** | **0 build breaks** |

## 2. Per-Defect Regression Proof

| Defect ID | Pre-Fix Failure Proof | Post-Fix Pass Proof |
| :--- | :--- | :--- |
| **DEF-001** | `backend_tests_baseline.log` (`vercelAdapter.test.js:102, 249` FAIL) & `backend_poc_before_fix.log` (subtest 1 FAIL) | `backend_tests_final.log`: tests 29, 30, 33, 34 **PASS** |
| **DEF-002** | Code inspection (`DataBackupHelper.kt:89, 440-442, 558-578` shared path & plaintext PIN) | `android_unit_tests_final.log` (`ComprehensiveQaMatrixRobolectricTest`: User B cannot see/read User A backup, Compose button disappears on UID switch, `passwordPin` absent) **PASS** |
| **DEF-003** | `backend_poc_before_fix.log` (subtest 4 FAIL: `MAX_REQUEST_BODY_BYTES` undefined) | `backend_tests_final.log`: test 32 (`413 PAYLOAD_TOO_LARGE` on `1 MiB + 1 KiB` stream) **PASS** |
| **DEF-004** | Code inspection (`UserPreferencesStore.kt:310`, `DataBackupHelper.kt:547` unbounded stream reads when `SIZE == null`) | `android_unit_tests_final.log` (`ComprehensiveQaMatrixRobolectricTest`: `5 MB + 1 byte` stream throws `IllegalArgumentException`) **PASS** |
| **DEF-005** | `backend_poc_before_fix.log` (subtest 3 FAIL: `500 !== 400` on `/api/payment-status/%E0%A4%A`) | `backend_tests_final.log`: test 31 (`400 INVALID_PATH_PARAMETER` on payment-status & warranty GET/PATCH) **PASS** |
| **DEF-006** | Code inspection (`FirestoreErrorHandler.kt:31, 36-37`, empty `backup_rules.xml` & `data_extraction_rules.xml`) | `android_unit_tests_final.log` (`maskEmailForLogs`, `maskUidForLogs` verified) + `android_lint_final.log` (valid backup XML rules, 0 errors) **PASS** |
| **DEF-007** | `android_lint_overview.txt` (`1 warning RedundantLabel`) | `android_lint_final_overview.txt` (`RedundantLabel` absent, 0 errors) **PASS** |

## 3. Clean Workspace Hygiene Verification
- Temporary Firestore emulator test dependencies were installed strictly outside the repo under `/tmp/rules-test` (`NODE_PATH`), leaving zero stray root `node_modules` or `package.json` edits.
- `functions/node_modules/` is already ignored by `.gitignore:20`.
