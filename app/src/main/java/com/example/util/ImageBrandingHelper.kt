package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream

object ImageBrandingHelper {

    fun validateAndDecodeImageUri(
        context: Context,
        uri: Uri,
        maxDecodeDimension: Int = 1200
    ): Result<Bitmap> {
        return try {
            var fileName: String? = null
            var fileSize: Long? = null
            context.contentResolver.query(
                uri,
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
            val mimeType = context.contentResolver.getType(uri)
            val validation = FormValidators.validateImageUpload(
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = fileSize
            )
            if (!validation.isValid) {
                return Result.failure(IllegalArgumentException(validation.errorMessage))
            }
            val bitmap = uriToBitmap(context, uri, maxDecodeDimension)
                ?: return Result.failure(
                    IllegalArgumentException(
                        "Unable to read the selected image file. Please choose a valid, uncorrupted PNG, JPG, or WEBP image."
                    )
                )
            Result.success(bitmap)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun uriToBitmap(context: Context, uri: Uri, maxDecodeDimension: Int = 1200): Bitmap? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val raw = inputStream.use { BitmapFactory.decodeStream(it) } ?: return null
            val ratio = minOf(
                maxDecodeDimension.toFloat() / raw.width.coerceAtLeast(1),
                maxDecodeDimension.toFloat() / raw.height.coerceAtLeast(1),
                1f
            )
            if (ratio < 1f) {
                val w = (raw.width * ratio).toInt().coerceAtLeast(1)
                val h = (raw.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(raw, w, h, true)
            } else {
                raw
            }
        } catch (_: Exception) {
            null
        }
    }

    fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        if (degrees % 360f == 0f) return source
        return try {
            val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } catch (_: Exception) {
            source
        }
    }

    fun cropNormalizedBitmap(
        source: Bitmap,
        normLeft: Float,
        normTop: Float,
        normRight: Float,
        normBottom: Float
    ): Bitmap {
        val l = normLeft.coerceIn(0f, 0.95f)
        val t = normTop.coerceIn(0f, 0.95f)
        val r = normRight.coerceIn(l + 0.05f, 1f)
        val b = normBottom.coerceIn(t + 0.05f, 1f)

        val x = (l * source.width).toInt().coerceIn(0, (source.width - 1).coerceAtLeast(0))
        val y = (t * source.height).toInt().coerceIn(0, (source.height - 1).coerceAtLeast(0))
        val w = ((r - l) * source.width).toInt().coerceIn(1, source.width - x)
        val h = ((b - t) * source.height).toInt().coerceIn(1, source.height - y)
        return try {
            Bitmap.createBitmap(source, x, y, w, h)
        } catch (_: Exception) {
            source
        }
    }

    fun uriToCompactBase64(context: Context, uri: Uri, maxDimension: Int = 420): String? {
        return try {
            val original = uriToBitmap(context, uri, maxDimension * 2) ?: return null
            bitmapToCompactBase64(original, maxDimension)
        } catch (_: Exception) {
            null
        }
    }

    fun bitmapToCompactBase64(bitmap: Bitmap, maxDimension: Int = 420): String {
        val ratio = minOf(
            maxDimension.toFloat() / bitmap.width.coerceAtLeast(1),
            maxDimension.toFloat() / bitmap.height.coerceAtLeast(1),
            1f
        )
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = if (targetW != bitmap.width || targetH != bitmap.height) {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            bitmap
        }

        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 90, output)
        var bytes = output.toByteArray()
        if (bytes.size > 75_000) {
            output.reset()
            val flattened = if (scaled.hasAlpha()) {
                Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888).also { bg ->
                    val c = Canvas(bg)
                    c.drawColor(Color.WHITE)
                    c.drawBitmap(scaled, 0f, 0f, null)
                }
            } else {
                scaled
            }
            flattened.compress(Bitmap.CompressFormat.JPEG, 82, output)
            bytes = output.toByteArray()
        }
        return Base64.encodeToString(bytes, Base64.NO_WRAP).take(115000)
    }

    fun base64ToBitmap(base64Str: String): Bitmap? {
        if (base64Str.isBlank()) return null
        return try {
            val clean = base64Str.substringAfter("base64,", base64Str)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun base64ToImageBitmap(base64Str: String): ImageBitmap? {
        return base64ToBitmap(base64Str)?.asImageBitmap()
    }

    /**
     * Generates a sleek monogram logo bitmap for businesses that want a 1-tap studio logo.
     */
    fun generateMonogramLogoBase64(businessName: String): String {
        val size = 240
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                Color.parseColor("#0F172A"),
                Color.parseColor("#059669"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(8f, 8f, size - 8f, size - 8f), 48f, 48f, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.parseColor("#34D399")
        }
        canvas.drawRoundRect(RectF(20f, 20f, size - 20f, size - 20f), 36f, 36f, borderPaint)

        val initials = businessName.trim()
            .split("\\s+".toRegex())
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "BQ" }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 86f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val yPos = (size / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(initials, size / 2f, yPos, textPaint)
        return bitmapToCompactBase64(bmp, 240)
    }

    /**
     * Generates a sleek geometric header banner for quotations.
     */
    fun generateHeaderBannerBase64(businessName: String, tagline: String): String {
        val width = 600
        val height = 110
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                Color.parseColor("#0F172A"),
                Color.parseColor("#1E293B"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Emerald geometric accent ribbon
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10B981")
            style = Paint.Style.FILL
        }
        val path = Path().apply {
            moveTo(width * 0.68f, 0f)
            lineTo(width.toFloat(), 0f)
            lineTo(width.toFloat(), height.toFloat())
            lineTo(width * 0.58f, height.toFloat())
            close()
        }
        canvas.drawPath(path, accentPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(businessName.ifBlank { "BizQuote Enterprise" }.take(28), 28f, 48f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A7F3D0")
            textSize = 15f
        }
        canvas.drawText(
            tagline.ifBlank { "OFFICIAL COMMERCIAL QUOTATION" }.take(44),
            28f,
            78f,
            subPaint
        )

        return bitmapToCompactBase64(bmp, 600)
    }

    /**
     * Generates a matching minimalist footer banner for quotations.
     */
    fun generateFooterBannerBase64(businessName: String, websiteOrEmail: String): String {
        val width = 600
        val height = 74
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val topBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10B981")
        }
        canvas.drawRect(0f, 0f, width.toFloat(), 6f, topBarPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val footerCopy = buildString {
            append("Thank you for partnering with ")
            append(businessName.ifBlank { "our business" }.take(26))
            if (websiteOrEmail.isNotBlank()) {
                append("  •  ")
                append(websiteOrEmail.take(30))
            }
        }
        canvas.drawText(footerCopy, width / 2f, 44f, textPaint)
        return bitmapToCompactBase64(bmp, 600)
    }
}
