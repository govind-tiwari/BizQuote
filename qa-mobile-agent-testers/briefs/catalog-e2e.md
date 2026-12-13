# Brief: Customers, Products & Terms Catalog CRUD

- **App:** BizQuote (`com.aistudio.bizquote.qtxrkp`)
- **Mode:** `explore`

## Test Steps
1. Open `Catalog` -> `Customers`: test empty state, Add Customer form validation (blank name, invalid email, invalid phone), valid creation, search/no-results, edit, and cancel/confirm delete.
2. Switch to `Products`: test Add Product with zero/negative rate, invalid tax >100%, valid INR product creation, search by name/SKU, edit, and delete confirmation.
3. Verify keyboard IME handling (`adjustResize`) keeps Save buttons reachable on 320dp screens and under 200% font scale.
