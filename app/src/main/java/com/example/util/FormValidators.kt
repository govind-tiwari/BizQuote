package com.example.util

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null
) {
    companion object {
        val VALID = ValidationResult(true, null)
        fun invalid(message: String) = ValidationResult(false, message)
    }
}

/**
 * Centralized, consistent validation engine for all BizQuote forms, fields,
 * dependent relationships, passwords, and file uploads.
 *
 * Every error message explicitly communicates:
 * 1. Which field has the issue
 * 2. What is wrong & why it is invalid
 * 3. What to enter or correct (with an example when helpful)
 */
object FormValidators {

    const val MAX_IMAGE_FILE_BYTES: Long = 5L * 1024L * 1024L // 5 MB
    const val MAX_BACKUP_FILE_BYTES: Long = 10L * 1024L * 1024L // 10 MB
    const val MAX_FONT_FILE_BYTES: Long = 5L * 1024L * 1024L // 5 MB

    const val MAX_LINE_ITEMS = 50

    // Day first: 05/12/2026 is 5 December
    private val ACCEPTED_DATE_PATTERNS = listOf("yyyy-MM-dd", "dd MMM yyyy", "dd/MM/yyyy", "MM/dd/yyyy")

    private val UPI_ID_REGEX = Regex("^[A-Za-z0-9._-]{2,}@[A-Za-z][A-Za-z0-9.-]+$")

    private val GSTIN_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][0-9A-Z]{3}$")

    private val EMAIL_REGEX = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    )

    private val PHONE_ALLOWED_CHARS_REGEX = Regex("^[+()\\-\\s0-9]+$")

    private val URL_REGEX = Regex(
        "^(https?://)?([A-Za-z0-9-]+\\.)+[A-Za-z]{2,}(/[A-Za-z0-9._~:/?#\\[\\]@!$&'()*+,;=%-]*)?$"
    )

    private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

    // =========================================================================
    // Primitive Field Validators
    // =========================================================================

    fun validateRequiredText(
        value: String,
        fieldLabel: String,
        minLength: Int = 1,
        maxLength: Int = 120,
        example: String? = null
    ): ValidationResult {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            val suffix = example?.let { " For example: $it." }.orEmpty()
            return ValidationResult.invalid(
                "$fieldLabel is required. Please enter a value.$suffix"
            )
        }
        if (trimmed.length < minLength) {
            return ValidationResult.invalid(
                "$fieldLabel is too short (${trimmed.length} characters). Enter at least $minLength characters."
            )
        }
        if (trimmed.length > maxLength) {
            return ValidationResult.invalid(
                "$fieldLabel exceeds the maximum length of $maxLength characters (currently ${trimmed.length}). Shorten the text."
            )
        }
        return ValidationResult.VALID
    }

    fun validateOptionalText(
        value: String,
        fieldLabel: String,
        maxLength: Int = 300
    ): ValidationResult {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return ValidationResult.VALID
        if (trimmed.length > maxLength) {
            return ValidationResult.invalid(
                "$fieldLabel exceeds the maximum length of $maxLength characters (currently ${trimmed.length}). Shorten the text."
            )
        }
        return ValidationResult.VALID
    }

    fun validateEmail(
        value: String,
        fieldLabel: String = "Email address",
        required: Boolean = false
    ): ValidationResult {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            return if (required) {
                ValidationResult.invalid(
                    "$fieldLabel is required. Enter a valid email address, for example, user@example.com."
                )
            } else {
                ValidationResult.VALID
            }
        }
        if (trimmed.length > 120) {
            return ValidationResult.invalid(
                "$fieldLabel is too long (maximum 120 characters). Enter a shorter email address."
            )
        }
        if (!EMAIL_REGEX.matches(trimmed)) {
            return ValidationResult.invalid(
                "$fieldLabel is not in a valid format. Enter a valid email address, for example, user@example.com."
            )
        }
        return ValidationResult.VALID
    }

    fun validatePhone(
        value: String,
        fieldLabel: String = "Phone number",
        required: Boolean = false
    ): ValidationResult {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            return if (required) {
                ValidationResult.invalid(
                    "$fieldLabel is required. Enter 7 to 15 digits, for example, +91 98765 43210."
                )
            } else {
                ValidationResult.VALID
            }
        }
        if (trimmed.length > 40) {
            return ValidationResult.invalid(
                "$fieldLabel is too long (maximum 40 characters). Remove extra characters."
            )
        }
        if (!PHONE_ALLOWED_CHARS_REGEX.matches(trimmed)) {
            return ValidationResult.invalid(
                "$fieldLabel contains invalid characters. Use digits, spaces, +, -, or parentheses, for example, +91 98765 43210."
            )
        }
        val digitsCount = trimmed.count { it.isDigit() }
        if (digitsCount !in 7..15) {
            return ValidationResult.invalid(
                "$fieldLabel must contain between 7 and 15 digits (found $digitsCount). For example, +91 98765 43210."
            )
        }
        return ValidationResult.VALID
    }

    fun validateUrl(
        value: String,
        fieldLabel: String = "Website URL",
        required: Boolean = false
    ): ValidationResult {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            return if (required) {
                ValidationResult.invalid(
                    "$fieldLabel is required. Enter a valid web address, for example, https://yourcompany.com."
                )
            } else {
                ValidationResult.VALID
            }
        }
        if (trimmed.length > 120) {
            return ValidationResult.invalid(
                "$fieldLabel exceeds the maximum length of 120 characters."
            )
        }
        if (!URL_REGEX.matches(trimmed)) {
            return ValidationResult.invalid(
                "$fieldLabel is not a valid web address. Enter a valid URL, for example, https://yourcompany.com."
            )
        }
        return ValidationResult.VALID
    }

    fun validateNonNegativeNumber(
        rawValue: String,
        fieldLabel: String,
        required: Boolean = true,
        minValue: Double = 0.0,
        maxValue: Double = 999_999_999.0,
        allowZero: Boolean = true,
        example: String = "1500"
    ): ValidationResult {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) {
            return if (required) {
                ValidationResult.invalid(
                    "$fieldLabel is required. Enter a numeric value, for example, $example."
                )
            } else {
                ValidationResult.VALID
            }
        }
        val parsed = trimmed.toDoubleOrNull()
            ?: return ValidationResult.invalid(
                "$fieldLabel must be a valid number without letters or symbols. For example, $example."
            )
        if (!parsed.isFinite()) {
            return ValidationResult.invalid(
                "$fieldLabel must be a finite numeric value."
            )
        }
        if (!allowZero && parsed <= minValue) {
            return ValidationResult.invalid(
                "$fieldLabel must be greater than $minValue. Enter a positive number, for example, $example."
            )
        }
        if (allowZero && parsed < minValue) {
            return ValidationResult.invalid(
                "$fieldLabel cannot be negative (minimum $minValue). Enter a value of $minValue or higher."
            )
        }
        if (parsed > maxValue) {
            return ValidationResult.invalid(
                "$fieldLabel exceeds the allowed limit of ${"%.0f".format(Locale.US, maxValue)}. Enter a smaller value."
            )
        }
        return ValidationResult.VALID
    }

    fun validateTaxPercent(
        rawValue: String,
        fieldLabel: String = "Tax / GST (%)",
        required: Boolean = false
    ): ValidationResult {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) {
            return if (required) {
                ValidationResult.invalid(
                    "$fieldLabel is required. Enter a percentage between 0 and 100, for example, 18."
                )
            } else {
                ValidationResult.VALID
            }
        }
        val parsed = trimmed.toDoubleOrNull()
            ?: return ValidationResult.invalid(
                "$fieldLabel must be a valid number between 0 and 100, for example, 18."
            )
        if (!parsed.isFinite() || parsed < 0.0 || parsed > 100.0) {
            return ValidationResult.invalid(
                "$fieldLabel must be between 0% and 100% (entered $trimmed). Enter a valid tax rate like 0, 5, 12, or 18."
            )
        }
        return ValidationResult.VALID
    }

    fun validateDiscount(
        rawDiscount: String,
        maxAllowedTotal: Double
    ): ValidationResult {
        val trimmed = rawDiscount.trim()
        if (trimmed.isEmpty()) return ValidationResult.VALID
        val parsed = trimmed.toDoubleOrNull()
            ?: return ValidationResult.invalid(
                "Discount must be a valid number, for example, 500 or 0."
            )
        if (!parsed.isFinite() || parsed < 0.0) {
            return ValidationResult.invalid(
                "Discount cannot be negative. Enter 0 or a positive amount."
            )
        }
        if (maxAllowedTotal > 0.0 && parsed > maxAllowedTotal) {
            return ValidationResult.invalid(
                "Discount (${"%.2f".format(Locale.US, parsed)}) cannot exceed the subtotal (${"%.2f".format(Locale.US, maxAllowedTotal)}). Reduce the discount amount."
            )
        }
        return ValidationResult.VALID
    }

    fun validateHexColor(value: String, fieldLabel: String): ValidationResult {
        val trimmed = value.trim()
        if (!HEX_COLOR_REGEX.matches(trimmed)) {
            return ValidationResult.invalid(
                "$fieldLabel must be a valid 6-digit hex color code starting with #, for example, #0F172A."
            )
        }
        return ValidationResult.VALID
    }

    fun validateOptionalDateText(
        value: String,
        fieldLabel: String,
        required: Boolean = false
    ): ValidationResult {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            return if (required) {
                ValidationResult.invalid(
                    "$fieldLabel is required. Enter a date such as 2026-12-31 or 31 Dec 2026."
                )
            } else {
                ValidationResult.VALID
            }
        }
        if (trimmed.length > 40) {
            return ValidationResult.invalid(
                "$fieldLabel is too long (maximum 40 characters). Use a standard date like 2026-12-31."
            )
        }
        val matchesKnown = ACCEPTED_DATE_PATTERNS.any { pattern ->
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                sdf.parse(trimmed) != null
            } catch (_: Exception) {
                false
            }
        }
        if (!matchesKnown) {
            return ValidationResult.invalid(
                "$fieldLabel format is not recognized. Use YYYY-MM-DD or DD MMM YYYY, for example, 2026-12-31."
            )
        }
        return ValidationResult.VALID
    }

    /** Start of the given day in the device time zone, or null if the text is not one complete date. */
    fun parseFlexibleDateMillis(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return ACCEPTED_DATE_PATTERNS.firstNotNullOfOrNull { pattern ->
            val position = ParsePosition(0)
            val parsed = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(trimmed, position)
            // A two-digit year parses as year 26, which gives a negative time
            parsed?.time?.takeIf { position.index == trimmed.length && it > 0L }
        }
    }

    fun formatDisplayDate(raw: String): String {
        val millis = parseFlexibleDateMillis(raw) ?: return raw
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis))
    }

    fun validateUpiId(value: String): ValidationResult {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return ValidationResult.VALID
        if (trimmed.length > 100) {
            return ValidationResult.invalid("UPI ID is too long (maximum 100 characters). Enter a shorter UPI ID.")
        }
        if (!UPI_ID_REGEX.matches(trimmed)) {
            return ValidationResult.invalid("UPI ID is not in a valid format. Enter it as name@bank, for example, yourshop@okhdfcbank.")
        }
        return ValidationResult.VALID
    }

    /** Soft hint only: foreign tax numbers are allowed in this field, so it must never block a save. */
    fun gstinWarning(value: String): String? {
        val cleaned = value.trim().uppercase(Locale.US)
        if (cleaned.isEmpty() || GSTIN_REGEX.matches(cleaned)) return null
        return "This does not look like a 15-character GSTIN, for example, 27AABCU9603R1ZM. Check it. You can still save."
    }

    // =========================================================================
    // File Upload Validators (Images, Backups, Custom Fonts)
    // =========================================================================

    fun validateImageUpload(
        fileName: String?,
        mimeType: String?,
        sizeBytes: Long?
    ): ValidationResult {
        val allowedMimes = setOf("image/png", "image/jpeg", "image/jpg", "image/webp", "image/heic", "image/heif")
        val allowedExts = setOf("png", "jpg", "jpeg", "webp", "heic", "heif")
        val lowerMime = mimeType?.lowercase(Locale.US)?.trim().orEmpty()
        val ext = fileName?.substringAfterLast('.', "")?.lowercase(Locale.US)?.trim().orEmpty()

        val mimeValid = lowerMime.isNotEmpty() && lowerMime in allowedMimes
        val extValid = ext.isNotEmpty() && ext in allowedExts
        if (lowerMime.isNotEmpty() && !mimeValid && !extValid) {
            return ValidationResult.invalid(
                "Unsupported image format ($lowerMime). Please upload a PNG, JPG, or WEBP image."
            )
        }
        if (lowerMime.isEmpty() && ext.isNotEmpty() && !extValid) {
            return ValidationResult.invalid(
                "Unsupported file extension (.$ext). Please choose a .png, .jpg, or .webp image."
            )
        }
        if (sizeBytes != null && sizeBytes <= 0L) {
            return ValidationResult.invalid(
                "Selected image file is empty. Please choose a valid PNG, JPG, or WEBP image."
            )
        }
        if (sizeBytes != null && sizeBytes > MAX_IMAGE_FILE_BYTES) {
            val mb = sizeBytes / (1024.0 * 1024.0)
            return ValidationResult.invalid(
                "Image file is too large (${"%.1f".format(Locale.US, mb)} MB). Maximum supported size is 5 MB."
            )
        }
        return ValidationResult.VALID
    }

    fun validateBackupFileUpload(
        fileName: String?,
        mimeType: String?,
        sizeBytes: Long?
    ): ValidationResult {
        val ext = fileName?.substringAfterLast('.', "")?.lowercase(Locale.US)?.trim().orEmpty()
        val lowerMime = mimeType?.lowercase(Locale.US)?.trim().orEmpty()
        val allowedMimes = setOf("application/json", "text/json", "text/plain", "application/octet-stream")

        if (ext.isNotEmpty() && ext != "json") {
            return ValidationResult.invalid(
                "Unsupported backup file format (.$ext). Please select a BizQuote .json backup file."
            )
        }
        if (ext.isEmpty() && lowerMime.isNotEmpty() && lowerMime !in allowedMimes) {
            return ValidationResult.invalid(
                "Unsupported backup file type ($lowerMime). Please select a valid .json backup file."
            )
        }
        if (sizeBytes != null && sizeBytes <= 0L) {
            return ValidationResult.invalid(
                "Selected backup file is empty. Export a fresh BizQuote backup and try again."
            )
        }
        if (sizeBytes != null && sizeBytes > MAX_BACKUP_FILE_BYTES) {
            val mb = sizeBytes / (1024.0 * 1024.0)
            return ValidationResult.invalid(
                "Backup file is too large (${"%.1f".format(Locale.US, mb)} MB). Maximum supported size is 10 MB."
            )
        }
        return ValidationResult.VALID
    }

    /**
     * Validates custom font uploads for Android Typeface compatibility and safety.
     * - Allows .ttf and .otf (supported natively by Android Typeface.createFromFile)
     * - Explicitly explains why .woff/.woff2 cannot be loaded by Android's native Typeface engine
     * - Rejects executables, scripts, archives, or oversized files
     * - Verifies TrueType/OpenType magic bytes when header bytes are provided
     */
    fun validateFontUpload(
        fileName: String?,
        mimeType: String?,
        sizeBytes: Long?,
        headerBytes: ByteArray? = null
    ): ValidationResult {
        val ext = fileName?.substringAfterLast('.', "")?.lowercase(Locale.US)?.trim().orEmpty()
        val lowerMime = mimeType?.lowercase(Locale.US)?.trim().orEmpty()

        if (ext == "woff" || ext == "woff2" || lowerMime.contains("woff")) {
            return ValidationResult.invalid(
                "WOFF/WOFF2 web fonts are not supported directly by Android's native font engine. Please upload the desktop .ttf or .otf version of this font."
            )
        }

        val allowedExts = setOf("ttf", "otf")
        val allowedMimes = setOf(
            "font/ttf",
            "font/otf",
            "application/x-font-ttf",
            "application/x-font-truetype",
            "application/x-font-opentype",
            "application/font-sfnt",
            "application/octet-stream"
        )

        if (ext.isNotEmpty() && ext !in allowedExts) {
            return ValidationResult.invalid(
                "Unsupported font file format (.$ext). Please upload a TrueType (.ttf) or OpenType (.otf) font file."
            )
        }
        if (ext.isEmpty() && lowerMime.isNotEmpty() && lowerMime !in allowedMimes) {
            return ValidationResult.invalid(
                "Unsupported file type ($lowerMime). Please upload a valid .ttf or .otf font file."
            )
        }
        if (sizeBytes != null && sizeBytes <= 12L) {
            return ValidationResult.invalid(
                "Selected font file is empty or corrupted. Choose a valid .ttf or .otf font file."
            )
        }
        if (sizeBytes != null && sizeBytes > MAX_FONT_FILE_BYTES) {
            val mb = sizeBytes / (1024.0 * 1024.0)
            return ValidationResult.invalid(
                "Font file is too large (${"%.1f".format(Locale.US, mb)} MB). Maximum supported font size is 5 MB."
            )
        }
        if (headerBytes != null) {
            if (!hasValidSfntHeader(headerBytes)) {
                return ValidationResult.invalid(
                    "Invalid font file signature. The selected file is not a valid TrueType (.ttf) or OpenType (.otf) font."
                )
            }
        }
        return ValidationResult.VALID
    }

    /**
     * Checks standard SFNT magic bytes for TrueType / OpenType fonts:
     * - 0x00 0x01 0x00 0x00 (TrueType)
     * - 'O' 'T' 'T' 'O' (OpenType CFF)
     * - 't' 'r' 'u' 'e' (Apple TrueType)
     * - 't' 't' 'c' 'f' (TrueType Collection)
     */
    fun hasValidSfntHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        val isTrueType = b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00
        val tag = String(bytes.copyOfRange(0, 4), Charsets.US_ASCII)
        return isTrueType || tag == "OTTO" || tag == "true" || tag == "ttcf"
    }

    // =========================================================================
    // Composite Form Validators (Returning Field Key -> Actionable Error Message)
    // =========================================================================

    fun validateCustomerForm(
        name: String,
        companyName: String,
        phone: String,
        email: String,
        address: String,
        taxId: String
    ): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        validateRequiredText(name, "Customer name", minLength = 2, maxLength = 120, example = "Aarav Mehta")
            .errorMessage?.let { errors["name"] = it }
        validateOptionalText(companyName, "Company name", maxLength = 120)
            .errorMessage?.let { errors["companyName"] = it }
        validatePhone(phone, "Phone / WhatsApp number", required = false)
            .errorMessage?.let { errors["phone"] = it }
        validateEmail(email, "Email address", required = false)
            .errorMessage?.let { errors["email"] = it }
        validateOptionalText(address, "Billing address", maxLength = 300)
            .errorMessage?.let { errors["address"] = it }
        validateOptionalText(taxId, "GST / Tax ID", maxLength = 60)
            .errorMessage?.let { errors["taxId"] = it }
        return errors
    }

    fun validateProductForm(
        name: String,
        unit: String,
        rateText: String,
        taxText: String,
        sku: String,
        description: String
    ): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        validateRequiredText(name, "Product / Service name", minLength = 2, maxLength = 120, example = "Italian Marble Flooring")
            .errorMessage?.let { errors["name"] = it }
        validateRequiredText(unit, "Unit", minLength = 1, maxLength = 30, example = "sq/ft, pcs, kg, or hrs")
            .errorMessage?.let { errors["unit"] = it }
        validateNonNegativeNumber(rateText, "Unit rate", required = true, minValue = 0.0, allowZero = true, example = "1450")
            .errorMessage?.let { errors["rate"] = it }
        validateTaxPercent(taxText, "GST / Tax %", required = false)
            .errorMessage?.let { errors["taxPercent"] = it }
        validateOptionalText(sku, "SKU / HSN code", maxLength = 60)
            .errorMessage?.let { errors["sku"] = it }
        validateOptionalText(description, "Description", maxLength = 400)
            .errorMessage?.let { errors["description"] = it }
        return errors
    }

    fun validateTermForm(
        title: String,
        content: String
    ): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        validateRequiredText(title, "Term heading", minLength = 2, maxLength = 120, example = "Payment Milestones")
            .errorMessage?.let { errors["title"] = it }
        validateRequiredText(content, "Clause details", minLength = 5, maxLength = 1000, example = "50% advance payment upon confirmation.")
            .errorMessage?.let { errors["content"] = it }
        return errors
    }

    fun validateBusinessProfileForm(
        businessName: String,
        tagline: String,
        phone: String,
        email: String,
        address: String,
        taxId: String,
        website: String,
        bankDetails: String,
        quotePrefix: String,
        currencySymbol: String
    ): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        validateRequiredText(businessName, "Business name", minLength = 2, maxLength = 120, example = "Apex Interior Studio")
            .errorMessage?.let { errors["businessName"] = it }
        validateOptionalText(tagline, "Tagline", maxLength = 150)
            .errorMessage?.let { errors["tagline"] = it }
        validatePhone(phone, "Business phone", required = false)
            .errorMessage?.let { errors["phone"] = it }
        validateEmail(email, "Business email", required = false)
            .errorMessage?.let { errors["email"] = it }
        validateOptionalText(address, "Business address", maxLength = 300)
            .errorMessage?.let { errors["address"] = it }
        validateOptionalText(taxId, "GST / Tax ID", maxLength = 60)
            .errorMessage?.let { errors["taxId"] = it }
        validateUrl(website, "Business website", required = false)
            .errorMessage?.let { errors["website"] = it }
        validateOptionalText(bankDetails, "Bank / UPI details", maxLength = 400)
            .errorMessage?.let { errors["bankDetails"] = it }
        validateRequiredText(quotePrefix, "Quote prefix", minLength = 1, maxLength = 20, example = "QT-")
            .errorMessage?.let { errors["quotePrefix"] = it }
        validateRequiredText(currencySymbol, "Currency symbol", minLength = 1, maxLength = 10, example = "₹ or $")
            .errorMessage?.let { errors["currencySymbol"] = it }
        return errors
    }

    fun validatePasswordChangeForm(
        hasExistingPassword: Boolean,
        oldPassword: String,
        newPassword: String,
        confirmPassword: String
    ): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        if (hasExistingPassword && oldPassword.trim().isEmpty()) {
            errors["oldPassword"] = "Current password is required to verify your identity before changing it."
        }
        val cleanNew = newPassword.trim()
        if (cleanNew.isEmpty()) {
            errors["newPassword"] = "New password / PIN is required. Enter at least 4 characters."
        } else if (cleanNew.length < 4) {
            errors["newPassword"] = "New password must contain at least 4 characters (currently ${cleanNew.length})."
        } else if (cleanNew.length > 60) {
            errors["newPassword"] = "New password cannot exceed 60 characters (currently ${cleanNew.length})."
        } else if (hasExistingPassword && oldPassword.trim().isNotEmpty() && cleanNew == oldPassword.trim()) {
            errors["newPassword"] = "New password must be different from your current password."
        }

        if (confirmPassword.trim().isEmpty()) {
            errors["confirmPassword"] = "Confirm password is required. Re-enter your new password to confirm."
        } else if (cleanNew != confirmPassword.trim()) {
            errors["confirmPassword"] = "Passwords do not match. Re-enter the exact same new password in both fields."
        }
        return errors
    }

    fun validateLineItemForm(
        productName: String,
        quantityText: String,
        unit: String,
        rateText: String,
        taxText: String
    ): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        validateRequiredText(productName, "Item / Service name", minLength = 2, maxLength = 120, example = "Modular Woodwork")
            .errorMessage?.let { errors["productName"] = it }
        validateNonNegativeNumber(quantityText, "Quantity", required = true, minValue = 0.0, allowZero = false, example = "10")
            .errorMessage?.let { errors["quantity"] = it }
        validateRequiredText(unit, "Unit", minLength = 1, maxLength = 30, example = "sq/ft or pcs")
            .errorMessage?.let { errors["unit"] = it }
        validateNonNegativeNumber(rateText, "Unit rate", required = true, minValue = 0.0, allowZero = true, example = "1450")
            .errorMessage?.let { errors["rate"] = it }
        validateTaxPercent(taxText, "GST / Tax %", required = false)
            .errorMessage?.let { errors["taxPercent"] = it }
        return errors
    }

    fun validateQuotationForm(
        hasCustomer: Boolean,
        quoteNumber: String,
        validUntil: String,
        itemsCount: Int,
        discountText: String,
        subtotalPlusTax: Double,
        notes: String
    ): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        if (!hasCustomer) {
            errors["customer"] = "Customer selection is required. Choose an existing customer or tap '+ Quick Client' to add one."
        }
        validateRequiredText(quoteNumber, "Quotation number", minLength = 2, maxLength = 50, example = "QT-2026-001")
            .errorMessage?.let { errors["quoteNumber"] = it }
        validateOptionalDateText(validUntil, "Valid until date", required = false)
            .errorMessage?.let { errors["validUntil"] = it }
        if (itemsCount <= 0) {
            errors["items"] = "At least one product or service line item is required. Select a product from the catalog or add a custom item."
        } else if (itemsCount > MAX_LINE_ITEMS) {
            errors["items"] = "A quotation can have at most $MAX_LINE_ITEMS line items (currently $itemsCount). Remove some items or create a second quotation."
        }
        validateDiscount(discountText, subtotalPlusTax)
            .errorMessage?.let { errors["discount"] = it }
        validateOptionalText(notes, "Additional notes", maxLength = 500)
            .errorMessage?.let { errors["notes"] = it }
        return errors
    }

    fun validateInvoiceConversionForm(
        invoiceNumber: String,
        invoiceDate: String
    ): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        validateRequiredText(invoiceNumber, "Invoice number", minLength = 2, maxLength = 50, example = "INV-2026-001")
            .errorMessage?.let { errors["invoiceNumber"] = it }
        validateOptionalDateText(invoiceDate, "Invoice date", required = true)
            .errorMessage?.let { errors["invoiceDate"] = it }
        return errors
    }

    /**
     * Validates optional business identifier entered on the Auth screen before Google Sign-In.
     * Since it is optional, blank input is valid; if filled, validates either email or phone format.
     */
    fun validateOptionalAuthIdentifier(identifier: String): ValidationResult {
        val trimmed = identifier.trim()
        if (trimmed.isEmpty()) return ValidationResult.VALID
        return if (trimmed.contains("@") || trimmed.any { it.isLetter() }) {
            validateEmail(trimmed, fieldLabel = "Business email", required = false)
        } else {
            validatePhone(trimmed, fieldLabel = "Business phone number", required = false)
        }
    }
}
