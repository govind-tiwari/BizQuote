# 10 — Fixes & Changes Log

## 1. Production Source Code Fixes (Minimal Root-Cause Patches)

| File | Defect(s) | Change Summary |
| :--- | :--- | :--- |
| `functions/src/httpRouter.js` | DEF-001, DEF-005 | Added `safeDecodePathParam` (400 on malformed URL encoding); updated `sendJson` with `includeBodyTiming = false` default so `X-Response-Time-Ms` header stays on all timed routes while `serverTimingMs` JSON body property is included only on `/api/create-order`, `/api/verify-payment`, and `/api/payment-status/:orderId`. |
| `functions/api/[...path].mjs` | DEF-003 | Exported `MAX_REQUEST_BODY_BYTES = 1024 * 1024` (1 MiB); enforced byte cap in `readRawBody` across pre-supplied buffers/strings and async stream chunks; mapped `PaymentHttpError(413)` cleanly to HTTP `413 PAYLOAD_TOO_LARGE`. |
| `app/src/main/java/com/example/util/DataBackupHelper.kt` | DEF-002, DEF-004 | Omitted plaintext `passwordPin` from `serializeWorkspaceToJson`; isolated internal latest backup under `filesDir/backups/<sanitizedUserId>/BizQuote_Latest_Backup.json`; removed legacy unscoped backup file on export; added `userId` scoping to `hasLatestLocalBackup`, `getLatestLocalBackupInfo`, `readLatestLocalBackup`; added `readStreamWithLimit` (10 MB cap) in `readBackupFromDocumentUri`. |
| `app/src/main/java/com/example/ui/screens/DataBackupCenterComponents.kt` | DEF-002 | Keyed `lastLocalExport` and `localBackupStatusInfo` on `remember(userId)` and passed `userId` to `DataBackupHelper.getLatestLocalBackupInfo` and `readLatestLocalBackup`. |
| `app/src/main/java/com/example/data/UserPreferencesStore.kt` | DEF-004 | Replaced unbounded `input.readBytes()` in `importCustomFontFromUri` with `DataBackupHelper.readStreamWithLimit(..., FormValidators.MAX_FONT_FILE_BYTES, ...)` (5 MB cap). |
| `app/src/main/java/com/example/data/FirestoreErrorHandler.kt` | DEF-006 | Added `maskEmailForLogs` and `maskUidForLogs` to redact PII before logging via `Log.e("FirestoreError", ...)`; wrapped `FirebaseAuth.getInstance()` safely for non-initialized test environments. |
| `app/src/main/res/xml/backup_rules.xml` | DEF-006 | Excluded `file/backups`, `database/.`, and `sharedpref/.` from legacy Android Auto Backup. |
| `app/src/main/res/xml/data_extraction_rules.xml` | DEF-006 | Excluded `file/backups`, `database/.`, and `sharedpref/.` from Android 12+ cloud backup and `file/backups` from device-to-device transfer. |
| `app/src/main/AndroidManifest.xml` | DEF-007 | Removed redundant `android:label="@string/app_name"` from `MainActivity` (line 29). Did NOT modify `applicationId`, `namespace`, or `RazorpayInitializer` safety override. |

## 2. New Automated Regression & QA Matrix Tests Added

| File | Coverage |
| :--- | :--- |
| `functions/test/securityAndContract.test.js` | 4 new Node tests covering DEF-001 (`/api/health` contract + `/api/create-order` timing), DEF-003 (`413 PAYLOAD_TOO_LARGE` DoS protection), and DEF-005 (`400 INVALID_PATH_PARAMETER` on malformed percent-encoding). |
| `app/src/test/java/com/example/ComprehensiveQaMatrixRobolectricTest.kt` | 9 new Robolectric/Compose tests covering 4 device/a11y/RTL personas (`320dp`, `768dp`, `Dark + 2.0x font`, `RTL`), WCAG 2.1 AA contrast across all 6 built-in themes + 10 semantic color pairs, DEF-002 cross-account backup isolation + no plaintext PIN export, DEF-004 bounded stream reader, DEF-006 PII log masking, and JVM layout/backup benchmarks. |

## 3. `mobile-agent-testers` CI & QA Integration Artifacts Added
- `.github/workflows/agent-testers.yml`
- `qa-mobile-agent-testers/README.md`, `personas.yml`, `briefs/*.md` (8 briefs), `maestro/flows/*.yaml` (2 starter flows)
- `qa-reports/01_EXECUTIVE_SUMMARY.md` through `16_EVIDENCE_INDEX.md` + `qa-reports/evidence/*`
- `walkthrough.md`
