# Brief: Business Profile, Branding, Appearance & Backup Center Security

- **App:** BizQuote (`com.aistudio.bizquote.qtxrkp`)
- **Mode:** `explore` / `reproduce`

## Test Steps
1. Open `Settings` -> `Business Profile`: update company details, GSTIN, bank details, upload/crop Logo, Signature, Header Banner, and Footer Banner; verify preview updates immediately.
2. Open `Appearance`: switch between Minimalist Ink, Midnight Dark, Ocean Slate, Forest Emerald, Warm Ivory, and Obsidian Emerald; adjust Font Scale (`Small` -> `XL`); confirm zero clipped controls.
3. Open `Backup Center`: tap `Save Backup to Device`, verify success message and `Restore Latest Local` appears.
4. **Security Check (DEF-002 Regression):** Sign out of Account A and sign in with Account B on the same emulator. Open `Backup Center` and verify Account B does NOT see Account A's `Restore Latest Local` button or any Account A workspace records.
