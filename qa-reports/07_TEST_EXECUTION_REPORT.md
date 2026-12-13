# 07 — Test Execution Report

## 1. Executed Automated Test Suites (Container-Verified)

### A. Backend Payment, Entitlement & Security Suite (`node --test functions/test/*.test.js`)
- **Baseline Run (`qa-reports/evidence/backend_tests_baseline.log`):** `32` tests -> `30 passed`, **`2 failed`** (`vercelAdapter.test.js:102` and `vercelAdapter.test.js:249` due to `DEF-001`).
- **Pre-Fix Security PoC Run (`qa-reports/evidence/backend_poc_before_fix.log`):** `4` tests -> `1 passed`, **`3 failed`** (reproducing `DEF-001`, `DEF-003`, and `DEF-005`).
- **Final Post-Fix Run (`qa-reports/evidence/backend_tests_final.log`):** **`36 / 36 passed`** (`0 failed`, `0 skipped`, duration `1.81s`):
  - `functions/test/entitlementService.test.js` — 12 passed
  - `functions/test/paymentService.test.js` — 16 passed
  - `functions/test/securityAndContract.test.js` — 4 passed (new regression suite)
  - `functions/test/vercelAdapter.test.js` — 4 passed (2 previously failing tests now fixed)

### B. Firebase Firestore Security Rules Emulator (`firebase emulators:exec`)
- **Command:** `firebase emulators:exec --project demo-no-project --only firestore "NODE_PATH=/tmp/rules-test/node_modules node --test firestore.test.js"`
- **Baseline Run (`qa-reports/evidence/firestore_rules_baseline.log`):** `8 / 8 passed` (`18.06s`)
- **Final Post-Fix Run (`qa-reports/evidence/firestore_rules_final.log`):** **`8 / 8 passed`** (`0 failed`, `0 skipped`, `14.59s`)

### C. Android Unit & Robolectric Jetpack Compose Suite (`./gradlew :app:testDebugUnitTest`)
- **Baseline Run:** `127 / 127 passed` across 15 test classes.
- **Final Post-Fix Run (`qa-reports/evidence/android_unit_tests_final.log`, `android_unit_tests_summary.txt`):** **`136 / 136 passed`** (`0 failed`, `0 errors`, `0 skipped`, duration `1m 14s`):

| Test Class | Tests | Pass | Fail | Skip | Time |
| :--- | :-: | :-: | :-: | :-: | :-: |
| `com.example.ComprehensiveQaMatrixRobolectricTest` *(New QA Matrix)* | 9 | 9 | 0 | 0 | 15.325s |
| `com.example.CriticalBugRegressionTest` | 9 | 9 | 0 | 0 | 3.771s |
| `com.example.ExampleRobolectricTest` | 1 | 1 | 0 | 0 | 0.047s |
| `com.example.ExampleUnitTest` | 1 | 1 | 0 | 0 | 0.001s |
| `com.example.FormValidatorsAndErrorHandlerTest` | 14 | 14 | 0 | 0 | 0.023s |
| `com.example.PdfHeaderFullWidthRegressionTest` | 4 | 4 | 0 | 0 | 6.403s |
| `com.example.PreviewCurrencyThemeNavRobolectricTest` | 7 | 7 | 0 | 0 | 1.992s |
| `com.example.ProductUxAndFixesRobolectricTest` | 5 | 5 | 0 | 0 | 8.089s |
| `com.example.QuotationProductWarrantyFixesRobolectricTest` | 10 | 10 | 0 | 0 | 4.457s |
| `com.example.RazorpayPaymentIntegrationRobolectricTest` | 9 | 9 | 0 | 0 | 1.321s |
| `com.example.StartupLaunchRegressionTest` | 5 | 5 | 0 | 0 | 2.326s |
| `com.example.SubscriptionAndEntitlementRobolectricTest` | 7 | 7 | 0 | 0 | 0.949s |
| `com.example.UiWorkflowsAndConfirmationsRobolectricTest` | 22 | 22 | 0 | 0 | 6.567s |
| `com.example.UserPreferencesAndAppearanceTest` | 10 | 10 | 0 | 0 | 0.388s |
| `com.example.WarrantyAndPremiumRobolectricTest` | 11 | 11 | 0 | 0 | 1.557s |
| `com.example.WarrantyEditAndInvoiceDataTest` | 12 | 12 | 0 | 0 | 14.004s |
| **TOTAL** | **136** | **136** | **0** | **0** | — |

### D. Android Lint & Compilation Gates
- **`compile_applet` (Post-Fix):** **BUILD SUCCEEDED** (`0` compile errors).
- **`:app:lintDebug` Baseline (`android_lint_overview.txt`):** `0` errors, `107` warnings (including 1 `RedundantLabel` warning).
- **`:app:lintDebug` Final (`android_lint_final_overview.txt`):** **`0` errors, `106` warnings** (`RedundantLabel` resolved; zero new warnings).

### E. Backend Dependency Audit (`npm --prefix functions audit`)
- **Log:** `qa-reports/evidence/functions_npm_audit.log`
- **Result:** 0 critical, 0 high, 8 moderate advisories — all tracing to a single transitive dependency `uuid < 11.1.1` (`GHSA-w5hq-g745-h8pq`) inside `firebase-admin`/`@google-cloud/firestore` (see `13_SECURITY_REPORT.md` for exploitability analysis).

---

## 2. Blocked / Unexecuted Test Categories (Transparently Tracked)

| Suite / Check | Status | Exact Reason |
| :--- | :---: | :--- |
| `mobile-agent-testers` Autonomous Runs (`/explore`, `/reproduce`, `/compare`, `/improve`) | **BLOCKED** | No Android Emulator, no ADB device, and no Claude Code CLI / `ANTHROPIC_API_KEY` in container. Ready to execute via `.github/workflows/agent-testers.yml`. |
| Maestro YAML Smoke Flows (`qa-mobile-agent-testers/maestro/flows/*.yaml`) | **BLOCKED** | Authored and ready; Maestro CLI + emulator absent in container. |
| Google Play-Signed AAB OAuth Flow | **BLOCKED** | Requires real Android device installing AAB distributed from Play Console testing track. |
| Razorpay Android Checkout SDK Interactive Payment UI (UPI/Card) | **BLOCKED** | Requires live Android WebView/device and network reachability to Razorpay gateway. |
| Native Android Skia `PdfDocument.writeTo()` Binary Verification & WhatsApp Share Intent | **BLOCKED** | Robolectric SDK 36 stubs native `PdfDocument` JNI stream writing; layout/pagination engine verified locally (`measureQuotationLayout` / `measureWarrantyLayout`), final PDF viewing & WhatsApp handoff require real Android runtime. |
