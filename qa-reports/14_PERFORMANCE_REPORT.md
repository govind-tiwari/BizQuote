# 14 — Performance Report

## 1. Measured Local JVM / Robolectric Baselines
> **Measurement Caveat:** Timings below were measured on the cloud Linux JVM running Robolectric SDK 36 (`ComprehensiveQaMatrixRobolectricTest`, `qa-reports/evidence/android_unit_tests_summary.txt`) and Node.js 22 (`backend_tests_final.log`). They establish algorithmic/CPU baselines and **do not** substitute for real Android device GPU frame timing, Skia PDF encoding, or cold-start profiling.

| Operation | Workload | Measured Duration | Payload / Output Metrics | Assessment |
| :--- | :--- | :---: | :--- | :--- |
| **Quotation PDF Layout & Pagination** | 25 line items + 8 multi-line T&Cs (`measureQuotationLayout`) | **181 ms** | 2 A4 pages (`singlePageHeightPt = 1561`) | Fast; runs off main thread via `generateQuotationPdfAsync` (`Dispatchers.IO`) |
| **Warranty Certificate PDF Layout** | Full snapshot + 4-column invoice strip (`measureWarrantyLayout`) | **24 ms** | 1 A4 page (`singlePageHeightPt = 842`) | Very fast |
| **Full Workspace Backup Roundtrip** | 200 Customers + 200 Products + 20 T&Cs + 25-item Quotation (`serialize` + `parse`) | **67 ms** | 91,659 bytes (~89.5 KiB JSON) | Fast; note UI call in `DataBackupCenterComponents.kt:362` runs synchronously on click (see `IMP-PERF-01`) |
| **Backend Serverless Router & Crypto** | 36 full API/HMAC/idempotency tests (`node --test`) | **1.81 s total** (~1–7 ms per handler call) | Warm in-memory path < 10 ms | Well within Vercel `maxDuration: 10s` |

## 2. Static Performance & Resource Audit (`:app:lintDebug`)
- **Unused Resources (`18` lint warnings):** `android_lint_final_overview.txt` reports 18 `UnusedResources` warnings; release builds already enable `isMinifyEnabled = true` and `isShrinkResources = true` (`app/build.gradle.kts`), which strips unused resources at release packaging time.
- **Startup Optimization Verified:** `AndroidManifest.xml:49-58` suppresses eager `com.razorpay.RazorpayInitializer` background WebView spin-up at cold launch; `BizQuoteSplashScreen` completes in ~300 ms; `PdfAndWhatsAppHelper.generateQuotationPdfAsync` executes PDF rendering on `Dispatchers.IO`.
- **Memory Safety Hardened:** `DEF-004` bounded SAF stream reading (`5 MB` fonts / `10 MB` backups) eliminates `OutOfMemoryError` risk from unbounded virtual provider streams.

## 3. Recommended Performance Improvements (Non-Blocking)
- **IMP-PERF-01:** Offload `DataBackupHelper.exportBackupToLocalStorage(...)` and `readBackupFromDocumentUri(...)` inside `DataBackupCenterComponents.kt` to `Dispatchers.IO` via `rememberCoroutineScope()`, especially for workspaces containing large Base64 header/footer/logo banners (potentially 1–5 MB JSON).
- **IMP-PERF-02:** Execute real-device cold-start, `adb shell dumpsys gfxinfo`, and `dumpsys meminfo` profiling via `.github/workflows/agent-testers.yml` (already captures `meminfo.txt`) to establish actual ARM64 frame-drop and memory baselines.
