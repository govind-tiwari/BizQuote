package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.math.BigDecimal
import java.math.RoundingMode

/** Builds the UPI payment link and its QR code for quotations and invoices. */
object UpiQr {

    /** A null or zero [amount] leaves the amount open, so the payer types it. */
    fun uri(upiId: String, payeeName: String, amount: Double?, note: String): String {
        val id = upiId.trim()
        return buildString {
            // Some UPI apps do not decode %40, so the @ stays as it is.
            append("upi://pay?pa=").append(Uri.encode(id, "@"))
            append("&pn=").append(Uri.encode(payeeName.trim().ifBlank { id }))
            if (amount != null && amount.isFinite() && amount > 0.0) {
                append("&am=").append(BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).toPlainString())
            }
            append("&cu=INR")
            if (note.isNotBlank()) append("&tn=").append(Uri.encode(note.trim()))
        }
    }

    /** Returns null if the content cannot be encoded. The white quiet zone is part of the image. */
    fun bitmap(content: String, sizePx: Int): Bitmap? {
        return try {
            val matrix = QRCodeWriter().encode(
                content,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)
            )
            val width = matrix.width
            val pixels = IntArray(width * matrix.height) { i ->
                if (matrix.get(i % width, i / width)) Color.BLACK else Color.WHITE
            }
            Bitmap.createBitmap(pixels, width, matrix.height, Bitmap.Config.ARGB_8888)
        } catch (_: Exception) {
            null
        }
    }
}
