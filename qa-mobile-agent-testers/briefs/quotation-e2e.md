# Brief: Quotation & Tax Invoice End-to-End Journey

- **App:** BizQuote (`com.aistudio.bizquote.qtxrkp`)
- **Mode:** `explore` / `reproduce`

## Test Steps
1. Open `Quotes` tab and tap `New Quotation`.
2. Open the Customer picker; confirm ALL saved customers appear and search filtering works cleanly.
3. Add 3+ products with varying quantities, rates, and GST %; verify live Subtotal, Tax, Discount, and Grand Total match exact 2-decimal INR math (`₹`).
4. Toggle Terms & Conditions clauses, save quotation, and confirm it appears at the top of the Quotes dashboard.
5. Open Preview -> export standard A4 PDF and Fit-to-Single-Page PDF -> confirm FileProvider share sheet / Downloads save succeeds without crash.
6. Convert quotation to Tax Invoice and verify invoice number/date appear properly.
7. Trigger Delete -> confirm Destructive Confirmation Dialog cancels cleanly on Cancel and deletes only on Confirm.
