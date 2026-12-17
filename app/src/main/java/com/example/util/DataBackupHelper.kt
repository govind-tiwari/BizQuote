package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.BusinessProfile
import com.example.data.CurrencyConfig
import com.example.data.Customer
import com.example.data.Product
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.TermCondition
import com.example.data.WarrantyTerm
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WorkspaceBackupBundle(
    val backupVersion: Int = 1,
    val exportedAtFormatted: String,
    val businessProfile: BusinessProfile?,
    val customers: List<Customer>,
    val products: List<Product>,
    val terms: List<TermCondition>,
    val quotations: List<Quotation>,
    val warrantyTerms: List<WarrantyTerm> = emptyList()
)

class BackupTooLargeException(message: String) : Exception(message)

data class LocalBackupExportResult(
    val file: File,
    val contentUri: Uri,
    val savedDisplayPath: String,
    val jsonContent: String,
    val summaryText: String
)

object DataBackupHelper {

    private const val LATEST_LOCAL_BACKUP_FILENAME = "BizQuote_Latest_Backup.json"

    // Older versions cut logo and signature to this length in a reduced cloud backup, which broke the image
    private const val LEGACY_CUT_IMAGE_LENGTH = 40000

    fun buildBackupFileName(now: Date = Date()): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now)
        return "BizQuote_Backup_$stamp.json"
    }

    /**
     * Serializes the user's entire workspace (BusinessProfile, Customers, Products, Terms, Quotations/Invoices)
     * into a structured JSON string for Local Storage or Cloud Backup.
     * Without banner images the image keys are left out, and a restore then keeps the present images.
     */
    fun serializeWorkspaceToJson(
        userId: String,
        businessProfile: BusinessProfile?,
        customers: List<Customer>,
        products: List<Product>,
        terms: List<TermCondition>,
        quotations: List<Quotation>,
        includeBannerImages: Boolean = true,
        warrantyTerms: List<WarrantyTerm> = emptyList()
    ): String {
        val nowFormatted = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        val root = JSONObject().apply {
            put("app", "BizQuote")
            put("backupVersion", 1)
            put("userId", userId)
            put("exportedAt", nowFormatted)
            put("exportedAtEpochMs", System.currentTimeMillis())
        }

        // 1. Business Profile
        if (businessProfile != null) {
            val profileJson = JSONObject().apply {
                put("businessName", businessProfile.businessName)
                put("tagline", businessProfile.tagline)
                put("email", businessProfile.email)
                put("phone", businessProfile.phone)
                put("address", businessProfile.address)
                put("taxId", businessProfile.taxId)
                put("website", businessProfile.website)
                put("bankDetails", businessProfile.bankDetails)
                put("quotePrefix", businessProfile.quotePrefix)
                put("currency", CurrencyConfig.CODE_INR)
                put("currencySymbol", CurrencyConfig.SYMBOL_INR)
                // Security: never export plaintext passwordPin in backup JSON files
                put("onlyShowHeaderFooter", businessProfile.onlyShowHeaderFooter)
                if (includeBannerImages) {
                    put("logoBase64", businessProfile.logoBase64)
                    put("signatureBase64", businessProfile.signatureBase64)
                    put("headerBase64", businessProfile.headerBase64)
                    put("footerBase64", businessProfile.footerBase64)
                }
                if (businessProfile.upiId.isNotBlank()) put("upiId", businessProfile.upiId)
                if (businessProfile.accentColorHex.isNotBlank()) put("accentColorHex", businessProfile.accentColorHex)
            }
            root.put("businessProfile", profileJson)
        }

        // 2. Customers
        val customersArray = JSONArray()
        customers.forEach { c ->
            customersArray.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("companyName", c.companyName)
                    put("phone", c.phone)
                    put("email", c.email)
                    put("address", c.address)
                    put("taxId", c.taxId)
                }
            )
        }
        root.put("customers", customersArray)

        // 3. Products
        val productsArray = JSONArray()
        products.forEach { p ->
            productsArray.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("description", p.description)
                    put("unit", p.unit)
                    put("rate", CurrencyConfig.roundAmount(p.rate))
                    put("taxPercent", CurrencyConfig.roundAmount(p.taxPercent))
                    put("currency", CurrencyConfig.CODE_INR)
                    put("sku", p.sku)
                }
            )
        }
        root.put("products", productsArray)

        // 4. Terms & Conditions (Quotation & Invoice T&Cs)
        val termsArray = JSONArray()
        terms.forEach { t ->
            termsArray.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("content", t.content)
                    put("defaultSelected", t.defaultSelected)
                    put("termType", t.termType)
                    put("fontStyle", t.fontStyle)
                    put("fontColor", t.fontColor)
                }
            )
        }
        root.put("terms", termsArray)

        // 5. Quotations & Tax Invoices
        val quotationsArray = JSONArray()
        quotations.forEach { q ->
            val itemsArray = JSONArray()
            q.items.forEach { item ->
                itemsArray.put(
                    JSONObject().apply {
                        put("productId", item.productId)
                        put("productName", item.productName)
                        put("description", item.description)
                        put("unit", item.unit)
                        put("quantity", item.quantity)
                        put("rate", item.rate)
                        put("taxPercent", item.taxPercent)
                        put("amount", item.amount)
                    }
                )
            }
            val selectedTermsArray = JSONArray()
            q.selectedTerms.forEach { selectedTermsArray.put(it) }

            val invoiceTermsArray = JSONArray()
            q.invoiceTerms.forEach { invoiceTermsArray.put(it) }

            quotationsArray.put(
                JSONObject().apply {
                    put("id", q.id)
                    put("quoteNumber", q.quoteNumber)
                    put("customerId", q.customerId)
                    put("customerName", q.customerName)
                    put("customerPhone", q.customerPhone)
                    put("customerEmail", q.customerEmail)
                    put("customerAddress", q.customerAddress)
                    put("status", q.status)
                    put("validUntil", q.validUntil)
                    put("items", itemsArray)
                    put("selectedTerms", selectedTermsArray)
                    put("invoiceNumber", q.invoiceNumber)
                    put("invoiceDate", q.invoiceDate)
                    put("invoiceTerms", invoiceTermsArray)
                    put("currency", CurrencyConfig.CODE_INR)
                    put("subtotal", CurrencyConfig.roundAmount(q.subtotal))
                    put("taxAmount", CurrencyConfig.roundAmount(q.taxAmount))
                    put("discountAmount", CurrencyConfig.roundAmount(q.discountAmount))
                    put("grandTotal", CurrencyConfig.roundAmount(q.grandTotal))
                    put("notes", q.notes)
                    if (q.customerTaxId.isNotBlank()) put("customerTaxId", q.customerTaxId)
                    if (q.amountReceived > 0.0) put("amountReceived", CurrencyConfig.roundAmount(q.amountReceived))
                    if (q.dueDate.isNotBlank()) put("dueDate", q.dueDate)
                }
            )
        }
        root.put("quotations", quotationsArray)

        // 6. Warranty Terms
        val warrantyTermsArray = JSONArray()
        warrantyTerms.forEach { t ->
            warrantyTermsArray.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("content", t.content)
                    put("defaultSelected", t.defaultSelected)
                    put("isActive", t.isActive)
                }
            )
        }
        root.put("warrantyTerms", warrantyTermsArray)

        return root.toString()
    }

    /**
     * Parses a JSON backup string back into a WorkspaceBackupBundle for restoring into the app & Firestore.
     */
    fun parseWorkspaceFromJson(jsonString: String, targetUserId: String): Result<WorkspaceBackupBundle> {
        return try {
            val trimmed = jsonString.trim()
            require(trimmed.isNotBlank()) { "Backup file is empty." }
            val root = JSONObject(trimmed)

            val exportedAt = root.optString("exportedAt", "Restored Backup")
            val version = root.optInt("backupVersion", 1)

            val profileObj = root.optJSONObject("businessProfile")
            val restoredProfile = profileObj?.let { p ->
                val isLegacyReducedBackup = p.optString("headerBase64").isBlank() && p.optString("footerBase64").isBlank()
                fun readImage(key: String): String = p.optString(key, "")
                    .takeUnless { isLegacyReducedBackup && it.length == LEGACY_CUT_IMAGE_LENGTH }
                    .orEmpty()
                BusinessProfile(
                    userId = targetUserId,
                    businessName = p.optString("businessName", "My Business"),
                    tagline = p.optString("tagline", ""),
                    email = p.optString("email", ""),
                    phone = p.optString("phone", ""),
                    address = p.optString("address", ""),
                    taxId = p.optString("taxId", ""),
                    website = p.optString("website", ""),
                    bankDetails = p.optString("bankDetails", ""),
                    quotePrefix = p.optString("quotePrefix", "QT-"),
                    currency = CurrencyConfig.CODE_INR,
                    currencySymbol = CurrencyConfig.SYMBOL_INR,
                    passwordPin = p.optString("passwordPin", ""),
                    logoBase64 = readImage("logoBase64"),
                    signatureBase64 = readImage("signatureBase64"),
                    headerBase64 = readImage("headerBase64"),
                    footerBase64 = readImage("footerBase64"),
                    onlyShowHeaderFooter = p.optBoolean("onlyShowHeaderFooter", true),
                    upiId = p.optString("upiId", ""),
                    accentColorHex = p.optString("accentColorHex", "")
                )
            }

            val customersList = mutableListOf<Customer>()
            val custArr = root.optJSONArray("customers") ?: JSONArray()
            for (i in 0 until custArr.length()) {
                val c = custArr.optJSONObject(i) ?: continue
                val name = c.optString("name", "").trim()
                if (name.isNotBlank()) {
                    customersList.add(
                        Customer(
                            id = c.optString("id", ""),
                            userId = targetUserId,
                            name = name,
                            companyName = c.optString("companyName", ""),
                            phone = c.optString("phone", ""),
                            email = c.optString("email", ""),
                            address = c.optString("address", ""),
                            taxId = c.optString("taxId", "")
                        )
                    )
                }
            }

            val productsList = mutableListOf<Product>()
            val prodArr = root.optJSONArray("products") ?: JSONArray()
            for (i in 0 until prodArr.length()) {
                val p = prodArr.optJSONObject(i) ?: continue
                val name = p.optString("name", "").trim()
                if (name.isNotBlank()) {
                    productsList.add(
                        Product(
                            id = p.optString("id", ""),
                            userId = targetUserId,
                            name = name,
                            description = p.optString("description", ""),
                            unit = p.optString("unit", "sq/ft").ifBlank { "sq/ft" },
                            rate = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(p.opt("rate"), 0.0)),
                            taxPercent = CurrencyConfig.roundAmount(
                                CurrencyConfig.parseNumericSafely(p.opt("taxPercent"), 0.0).coerceIn(0.0, 100.0)
                            ),
                            currency = CurrencyConfig.CODE_INR,
                            sku = p.optString("sku", "")
                        )
                    )
                }
            }

            val termsList = mutableListOf<TermCondition>()
            val termsArr = root.optJSONArray("terms") ?: JSONArray()
            for (i in 0 until termsArr.length()) {
                val t = termsArr.optJSONObject(i) ?: continue
                val title = t.optString("title", "").trim()
                val content = t.optString("content", "").trim()
                if (title.isNotBlank() && content.isNotBlank()) {
                    termsList.add(
                        TermCondition(
                            id = t.optString("id", ""),
                            userId = targetUserId,
                            title = title,
                            content = content,
                            defaultSelected = t.optBoolean("defaultSelected", true),
                            termType = t.optString("termType", "QUOTATION").ifBlank { "QUOTATION" },
                            fontStyle = t.optString("fontStyle", "NORMAL").ifBlank { "NORMAL" },
                            fontColor = t.optString("fontColor", "#0F172A").ifBlank { "#0F172A" }
                        )
                    )
                }
            }

            val quotationsList = mutableListOf<Quotation>()
            val quotesArr = root.optJSONArray("quotations") ?: JSONArray()
            for (i in 0 until quotesArr.length()) {
                val q = quotesArr.optJSONObject(i) ?: continue
                val itemsArr = q.optJSONArray("items") ?: JSONArray()
                val lineItems = mutableListOf<QuoteLineItem>()
                for (j in 0 until itemsArr.length()) {
                    val itemObj = itemsArr.optJSONObject(j) ?: continue
                    val qty = CurrencyConfig.roundQuantity(
                        CurrencyConfig.parseNumericSafely(itemObj.opt("quantity"), 1.0).coerceAtLeast(0.0001)
                    )
                    val rate = CurrencyConfig.roundAmount(
                        CurrencyConfig.parseNumericSafely(itemObj.opt("rate"), 0.0).coerceAtLeast(0.0)
                    )
                    val tax = CurrencyConfig.roundAmount(
                        CurrencyConfig.parseNumericSafely(itemObj.opt("taxPercent"), 0.0).coerceIn(0.0, 100.0)
                    )
                    val computedAmt = CurrencyConfig.computeLineAmount(qty, rate, tax)
                    val amt = if (itemObj.has("amount")) {
                        CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(itemObj.opt("amount"), computedAmt))
                    } else {
                        computedAmt
                    }
                    lineItems.add(
                        QuoteLineItem(
                            productId = itemObj.optString("productId", "custom"),
                            productName = itemObj.optString("productName", "Item"),
                            description = itemObj.optString("description", ""),
                            unit = itemObj.optString("unit", "sq/ft").ifBlank { "sq/ft" },
                            quantity = qty,
                            rate = rate,
                            taxPercent = tax,
                            amount = amt
                        )
                    )
                }

                val selectedTerms = mutableListOf<String>()
                val selArr = q.optJSONArray("selectedTerms") ?: JSONArray()
                for (k in 0 until selArr.length()) {
                    val s = selArr.optString(k, "").trim()
                    if (s.isNotBlank()) selectedTerms.add(s)
                }

                val invoiceTerms = mutableListOf<String>()
                val invArr = q.optJSONArray("invoiceTerms") ?: JSONArray()
                for (k in 0 until invArr.length()) {
                    val s = invArr.optString(k, "").trim()
                    if (s.isNotBlank()) invoiceTerms.add(s)
                }

                val custName = q.optString("customerName", "").trim()
                if (custName.isNotBlank() && lineItems.isNotEmpty()) {
                    quotationsList.add(
                        Quotation(
                            id = q.optString("id", ""),
                            userId = targetUserId,
                            quoteNumber = q.optString("quoteNumber", "QT-RESTORED"),
                            customerId = q.optString("customerId", "custom_client"),
                            customerName = custName,
                            customerPhone = q.optString("customerPhone", ""),
                            customerEmail = q.optString("customerEmail", ""),
                            customerAddress = q.optString("customerAddress", ""),
                            status = q.optString("status", "SENT").ifBlank { "SENT" },
                            validUntil = q.optString("validUntil", ""),
                            items = lineItems,
                            selectedTerms = selectedTerms,
                            invoiceNumber = q.optString("invoiceNumber", ""),
                            invoiceDate = q.optString("invoiceDate", ""),
                            invoiceTerms = invoiceTerms,
                            currency = CurrencyConfig.CODE_INR,
                            subtotal = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(q.opt("subtotal"), 0.0)),
                            taxAmount = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(q.opt("taxAmount"), 0.0)),
                            discountAmount = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(q.opt("discountAmount"), 0.0)),
                            grandTotal = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(q.opt("grandTotal"), 0.0)),
                            notes = q.optString("notes", ""),
                            customerTaxId = q.optString("customerTaxId", ""),
                            amountReceived = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(q.opt("amountReceived"), 0.0)),
                            dueDate = q.optString("dueDate", "")
                        )
                    )
                }
            }

            val warrantyTermsList = mutableListOf<WarrantyTerm>()
            val warrantyTermsArr = root.optJSONArray("warrantyTerms") ?: JSONArray()
            for (i in 0 until warrantyTermsArr.length()) {
                val t = warrantyTermsArr.optJSONObject(i) ?: continue
                val title = t.optString("title", "").trim()
                val content = t.optString("content", "").trim()
                if (title.isNotBlank() && content.isNotBlank()) {
                    warrantyTermsList.add(
                        WarrantyTerm(
                            id = t.optString("id", ""),
                            userId = targetUserId,
                            title = title,
                            content = content,
                            defaultSelected = t.optBoolean("defaultSelected", true),
                            isActive = t.optBoolean("isActive", true)
                        )
                    )
                }
            }

            Result.success(
                WorkspaceBackupBundle(
                    backupVersion = version,
                    exportedAtFormatted = exportedAt,
                    businessProfile = restoredProfile,
                    customers = customersList,
                    products = productsList,
                    terms = termsList,
                    quotations = quotationsList,
                    warrantyTerms = warrantyTermsList
                )
            )
        } catch (e: JSONException) {
            // The parser message contains the whole backup text, so it must not reach the user
            Result.failure(IllegalArgumentException("Invalid BizQuote backup JSON file. The file is damaged or incomplete. Choose another backup."))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid BizQuote backup JSON file: ${e.localizedMessage}"))
        }
    }

    /**
     * Saves the complete workspace JSON backup to Local Storage:
     * 1. Public Downloads/BizQuote/<fileName> via MediaStore (zero storage permissions needed)
     * 2. App internal backups directory (BizQuote_Latest_Backup.json) for instant 1-tap local restore
     * 3. Cache directory for FileProvider sharing
     */
    fun exportBackupToLocalStorage(
        context: Context,
        userId: String,
        businessProfile: BusinessProfile?,
        customers: List<Customer>,
        products: List<Product>,
        terms: List<TermCondition>,
        quotations: List<Quotation>,
        warrantyTerms: List<WarrantyTerm> = emptyList()
    ): Result<LocalBackupExportResult> {
        return try {
            val jsonContent = serializeWorkspaceToJson(
                userId = userId,
                businessProfile = businessProfile,
                customers = customers,
                products = products,
                terms = terms,
                quotations = quotations,
                includeBannerImages = true,
                warrantyTerms = warrantyTerms
            )
            val fileName = buildBackupFileName()

            // Save latest local backup copy inside user-isolated app storage for 1-tap restore
            val latestLocalFile = resolveUserLatestBackupFile(context, userId)
            latestLocalFile.parentFile?.mkdirs()
            latestLocalFile.writeText(jsonContent, Charsets.UTF_8)
            // Remove any legacy unscoped backup file so another account on the device cannot read it
            runCatching {
                val legacyFile = File(File(context.filesDir, "backups"), LATEST_LOCAL_BACKUP_FILENAME)
                if (legacyFile.exists()) legacyFile.delete()
            }

            // Save timestamped file in cacheDir/quotations/ (already configured in FileProvider paths)
            val shareDir = File(context.cacheDir, "quotations").apply { mkdirs() }
            val cacheBackupFile = File(shareDir, fileName)
            cacheBackupFile.writeText(jsonContent, Charsets.UTF_8)

            // Save to public Downloads/BizQuote/ via MediaStore on Android 10+
            val publicPath = saveJsonToPublicDownloads(context, jsonContent, fileName)

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheBackupFile
            )

            val summary = "${customers.size} Customers, ${products.size} Products, ${terms.size} T&Cs, ${quotations.size} Quotations/Invoices"
            Result.success(
                LocalBackupExportResult(
                    file = cacheBackupFile,
                    contentUri = contentUri,
                    savedDisplayPath = publicPath,
                    jsonContent = jsonContent,
                    summaryText = summary
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun saveJsonToPublicDownloads(context: Context, jsonContent: String, fileName: String): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BizQuote")
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonContent.toByteArray(Charsets.UTF_8))
                    }
                    "Downloads/BizQuote/$fileName"
                } else {
                    "App Storage/backups/$fileName"
                }
            } else {
                val fallbackDir = File(context.filesDir, "backups").apply { mkdirs() }
                val dest = File(fallbackDir, fileName)
                dest.writeText(jsonContent, Charsets.UTF_8)
                dest.absolutePath
            }
        } catch (_: Exception) {
            "App Storage/backups/$LATEST_LOCAL_BACKUP_FILENAME"
        }
    }

    /**
     * Writes the JSON backup directly to a user-chosen document URI from ActivityResultContracts.CreateDocument.
     */
    fun writeBackupToDocumentUri(context: Context, targetUri: Uri, jsonContent: String): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(jsonContent.toByteArray(Charsets.UTF_8))
            } ?: return Result.failure(IllegalStateException("Could not open selected file for writing."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Reads a JSON backup string from a user-chosen document URI from ActivityResultContracts.OpenDocument.
     */
    fun readBackupFromDocumentUri(context: Context, sourceUri: Uri): Result<String> {
        return try {
            var fileName: String? = null
            var fileSize: Long? = null
            context.contentResolver.query(
                sourceUri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) fileName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                }
            }
            val mimeType = context.contentResolver.getType(sourceUri)
            val validation = FormValidators.validateBackupFileUpload(
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = fileSize
            )
            if (!validation.isValid) {
                return Result.failure(IllegalArgumentException(validation.errorMessage))
            }
            val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                readStreamWithLimit(
                    inputStream = input,
                    maxBytes = FormValidators.MAX_BACKUP_FILE_BYTES,
                    limitExceededMessage = "Backup file is too large (max ${FormValidators.MAX_BACKUP_FILE_BYTES / (1024 * 1024)} MB)."
                )
            } ?: return Result.failure(IllegalStateException("Could not open the selected backup file. Re-select a valid BizQuote .json file."))
            val content = rawBytes.toString(Charsets.UTF_8)
            Result.success(content)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun readStreamWithLimit(
        inputStream: InputStream,
        maxBytes: Long,
        limitExceededMessage: String
    ): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException(limitExceededMessage)
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun sanitizeUserScope(userId: String): String {
        val cleaned = userId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return cleaned.take(64)
    }

    private fun resolveUserLatestBackupFile(context: Context, userId: String): File {
        val scope = sanitizeUserScope(userId)
        require(scope.isNotBlank()) { "Authenticated userId is required for local backup isolation." }
        return File(File(File(context.filesDir, "backups"), scope), LATEST_LOCAL_BACKUP_FILENAME)
    }

    /**
     * Checks if there is a saved local backup scoped to [userId] in app storage.
     */
    fun hasLatestLocalBackup(context: Context, userId: String = ""): Boolean {
        if (sanitizeUserScope(userId).isBlank()) return false
        val file = resolveUserLatestBackupFile(context, userId)
        return file.exists() && file.length() > 10L
    }

    fun getLatestLocalBackupInfo(context: Context, userId: String = ""): String? {
        if (sanitizeUserScope(userId).isBlank()) return null
        val file = resolveUserLatestBackupFile(context, userId)
        if (!file.exists()) return null
        val formattedDate = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(file.lastModified()))
        return "Latest local device backup: $formattedDate"
    }

    fun readLatestLocalBackup(context: Context, userId: String = ""): Result<String> {
        return try {
            require(sanitizeUserScope(userId).isNotBlank()) {
                "Sign in to access your account's local backup."
            }
            val file = resolveUserLatestBackupFile(context, userId)
            require(file.exists()) { "No local backup found on device yet. Tap 'Save Backup to Device' first." }
            Result.success(file.readText(Charsets.UTF_8))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Removes this user's backups and the shared document cache from app storage (account deletion).
     * Files that the user saved to Downloads stay.
     */
    fun deleteLocalBackups(context: Context, userId: String) {
        val scope = sanitizeUserScope(userId)
        if (scope.isBlank()) return
        val backupsDir = File(context.filesDir, "backups")
        File(backupsDir, scope).deleteRecursively()
        // Android 9 and older keep timestamped copies of all users in one folder
        backupsDir.listFiles { file -> file.isFile && file.extension == "json" }?.forEach { file ->
            if (runCatching { file.readText(Charsets.UTF_8).contains("\"$userId\"") }.getOrDefault(false)) file.delete()
        }
        File(context.cacheDir, "quotations").deleteRecursively()
    }

    fun shareBackupFile(context: Context, exportResult: LocalBackupExportResult) {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, exportResult.contentUri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "BizQuote Full Data Backup (${exportResult.summaryText})"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Save or Share BizQuote Backup"))
        } catch (_: Exception) {
        }
    }
}
