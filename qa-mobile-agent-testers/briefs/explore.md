# Brief: Full Exploratory QA (`explore`)

- **App:** BizQuote (`com.aistudio.bizquote.qtxrkp`)
- **Mode:** `explore`

## Mission
Perform a structured exploratory walkthrough of BizQuote starting from cold launch:
1. Verify Splash -> Google Sign-In screen loads cleanly with no visual clipping, readable typography, and responsive `Continue with Google` CTA.
2. After signing in with the QA test Google account, explore all 4 primary bottom-bar tabs (`Quotes`, `Catalog`, `Warranty`, `Settings`) plus secondary screens (Quotation Builder, Warranty Builder/Edit, Business Profile, Appearance Settings, Backup Center, Plans & Billing).
3. Record any layout overlaps, clipped labels, unlabelled icons, dead taps, infinite spinners, snackbar/error glitches, or unexpected crashes in logcat.
4. Capture screenshots and UI hierarchy dumps for every discovered anomaly.
