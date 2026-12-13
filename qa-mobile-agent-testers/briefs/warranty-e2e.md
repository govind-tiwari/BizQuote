# Brief: Warranty Certificate Creation, 7-Day Edit Window & PDF Export

- **App:** BizQuote (`com.aistudio.bizquote.qtxrkp`)
- **Mode:** `explore` / `reproduce`

## Test Steps
1. Navigate to the `Warranty` tab and start creating a new Warranty Certificate.
2. Link an existing customer, product (or invoice line item), set duration (1–5 years), verify auto-computed expiry date including leap-day handling.
3. Select Warranty Terms & Conditions clauses and submit; verify quota counter updates (`5/month IST` on Free, unlimited on Premium).
4. Open the created certificate within the 7-day edit window -> tap Edit -> modify covered quantity, notes, and expiry -> save and verify updated values persist after relaunch.
5. Export Warranty Certificate A4 PDF and verify header/footer banners and 4-column invoice metrics strip render cleanly without text overlap.
