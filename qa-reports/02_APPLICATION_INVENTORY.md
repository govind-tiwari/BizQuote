# 02 — Application Inventory

## 1. Build & Platform Identity
- **App Name:** BizQuote (`metadata.json`, `app/src/main/res/values/strings.xml`)
- **Application ID:** `com.aistudio.bizquote.qtxrkp`
- **Android Namespace:** `com.example`
- **Version:** `versionCode = 8`, `versionName = "8.0"`
- **SDK Targets:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1` (`app/build.gradle.kts`)
- **UI Stack:** Kotlin + Jetpack Compose + Material 3 + Navigation Compose (state-driven screens with `BackHandler` support)
- **Backend & Persistence:**
  - **Firebase Project:** `gen-lang-client-0178866984` (Project Number `598445654188`)
  - **Firestore Database ID:** `ai-studio-android-bizquote-1f2701de-e927-414e-ba9f-8cc50ceb2086`
  - **Authentication:** Google Sign-In via Jetpack `CredentialManager` (`GetGoogleIdOption` / `GetSignInWithGoogleOption`) -> Firebase Auth
  - **Serverless API (`functions/`):** Node.js 22 HTTP handler deployable to Firebase Cloud Functions v2 (`functions/index.js`) and Vercel (`functions/api/[...path].mjs`, `functions/vercel.json`)
  - **Payments:** Razorpay Android SDK (`com.razorpay:checkout:1.6.41`) backed by server-side order creation, HMAC-SHA256 verification, webhook deduplication, and payment status reconciliation.

## 2. Android Source Module Map (`app/src/main/java/com/example/`)

| Layer | Files | Responsibilities |
| :--- | :--- | :--- |
| **Entry & Shell** | `MainActivity.kt` | Edge-to-edge scaffold, adaptive navigation (`NavigationBar` / `NavigationRail`), Razorpay `PaymentResultWithDataListener`, theme host, onboarding overlay |
| **Data Models & Storage** | `data/Models.kt`, `data/BizQuoteRepository.kt`, `data/UserPreferencesStore.kt`, `data/FirestoreErrorHandler.kt` | `BusinessProfile`, `Customer`, `Product`, `TermCondition`, `Quotation`, `QuoteLineItem`, `WarrantyCertificate`, `CloudBackupSnapshot`, `RazorpayPayment`, `EntitlementSummary`; Firestore listeners & CRUD; per-user SharedPreferences & custom font store; structured error logging |
| **State Management** | `ui/viewmodel/BizQuoteViewModel.kt` | `StateFlow` UI states, server-authorized quotation/warranty creation, Razorpay checkout orchestration, workspace backup/restore, catalog & profile mutations |
| **Screens (`ui/screens/`)** | `SplashAndAuthScreens.kt`, `QuotationsAndBuilderScreens.kt`, `CatalogCrudScreens.kt`, `WarrantyCertificateScreens.kt`, `WarrantyEditScreen.kt`, `BusinessProfileScreen.kt`, `AppearanceSettingsSection.kt`, `DataBackupCenterComponents.kt`, `RazorpayCheckoutDialog.kt`, `ImageCropperDialog.kt`, `OnboardingTourOverlay.kt` | Full user journeys: splash, Google auth, quotes dashboard, quotation builder/preview/invoice conversion, customers/products/terms CRUD, warranty builder/list/7-day edit, business profile & branding image cropper, 6 built-in + custom themes & fonts, local/cloud backup & restore, Razorpay plans & checkout |
| **Reusable Components** | `ui/components/ReusableDialogsAndFeedback.kt` | Destructive confirmation dialog, actionable error cards, premium/expired badges, plan entitlement overview card |
| **Theme & Typography** | `ui/theme/AppearanceModels.kt`, `Color.kt`, `Theme.kt`, `Type.kt` | 6 built-in themes, custom theme builder, WCAG `ContrastUtils`, 6 bundled Google Fonts + custom `.ttf/.otf` resolver, font scale clamping (`0.75x–2.2x`) |
| **Utilities (`util/`)** | `PdfAndWhatsAppHelper.kt`, `DataBackupHelper.kt`, `FormValidators.kt`, `ImageBrandingHelper.kt`, `RazorpayPaymentClient.kt`, `AppErrorHandler.kt`, `ProductAnalytics.kt` | A4 & single-page PDF engine for Quotations/Invoices/Warranties, WhatsApp/Chooser PDF sharing, JSON workspace serialization/SAF I/O, input & file upload validators, Base64 branding resize/crop, HTTP client for serverless payment/entitlement APIs |

## 3. Backend & Database Inventory (`functions/` & Root)

| File | Role |
| :--- | :--- |
| `firestore.rules` (470 lines) | Zero-trust per-user Firestore rules (`users/{userId}/*`), strict INR validation, client write-denial on server-owned `payments` & `usage_periods`, immutable audit fields, 7-day warranty edit enforcement |
| `firestore.test.js` (769 lines) | 8 comprehensive emulator test suites validating owner isolation, cross-user denial, entitlement forgery denial, INR rules, and 7-day warranty edit rules |
| `functions/src/httpRouter.js` | Framework-agnostic HTTP router for `/api/health`, `/api/entitlements`, `/api/quotations`, `/api/warranties`, `/api/warranties/:id`, `/api/create-order`, `/api/verify-payment`, `/api/payment-status/:orderId`, `/api/razorpay-webhook` |
| `functions/src/paymentService.js` | Server-authoritative Razorpay order pricing (₹100 Monthly Premium / ₹10 per quotation), `checkoutRef` order reuse, HMAC verification, webhook dedupe, payment reconciliation |
| `functions/src/entitlementService.js` | Server-enforced IST monthly quotas (10 free quotations/mo, 5 free warranties/mo, non-expiring credits, 30-day Premium), 7-day warranty edit validation, atomic Firestore transactions |
| `functions/src/firestoreStore.js` | Firestore Admin SDK persistence adapter with transaction guards |
| `functions/src/razorpayCrypto.js` | Constant-time HMAC-SHA256 verification for payment signatures and webhooks |
| `functions/api/[...path].mjs` | Vercel Node serverless adapter (`bodyParser: false` for raw webhook bytes, 1 MiB body limit, CORS headers, lazy Firebase Admin init) |

## 4. Permissions, Providers & Security Surface (`AndroidManifest.xml`)
- **Permissions:** Only `android.permission.INTERNET` (least-privilege; zero storage/camera/location/contacts permissions — uses Android Photo Picker & SAF `CreateDocument`/`OpenDocument` + MediaStore Downloads on API 29+).
- **Package Queries:** `com.whatsapp`, `com.whatsapp.w4b`, and `ACTION_SEND` (`application/pdf`).
- **Providers:** Non-exported `FileProvider` (`${applicationId}.fileprovider` scoped to `cacheDir/quotations/` via `res/xml/file_paths.xml`) and `androidx.startup.InitializationProvider` override suppressing eager `RazorpayInitializer`.
- **Auto-Backup:** `android:allowBackup="true"` now hardened via explicit exclusions in `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` (`DEF-006`).
