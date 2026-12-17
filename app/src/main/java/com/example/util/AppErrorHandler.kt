package com.example.util

import android.util.Log
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.FileNotFoundException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class AppError(
    val title: String,
    val message: String,
    val canRetry: Boolean,
    val technicalDetails: String? = null
) {
    /** Single-line user-friendly summary suitable for Snackbar / inline banner display. */
    val userSummary: String
        get() = "$title: $message"
}

/**
 * Centralized error mapping and logging utility.
 * Translates technical exceptions (Firestore, Auth, Network, I/O, Validation) into
 * clear, actionable user-facing messages without exposing raw stack traces or credentials.
 */
object AppErrorHandler {

    private const val TAG = "BizQuoteError"

    fun mapException(
        throwable: Throwable,
        actionLabel: String = "complete this action"
    ): AppError {
        val root = unwrapRootCause(throwable)
        val technical = "${root::class.java.simpleName}: ${root.message.orEmpty()}"
        safeLog(actionLabel, technical, root)

        return when (root) {
            is IllegalArgumentException -> {
                val clean = sanitizeValidationMessage(root.message)
                AppError(
                    title = "Check your input",
                    message = clean ?: "Some fields could not $actionLabel because the entered values are invalid. Review the highlighted fields and try again.",
                    canRetry = false,
                    technicalDetails = technical
                )
            }

            is IllegalStateException -> {
                val msg = root.message.orEmpty()
                when {
                    msg.contains("signed in", ignoreCase = true) ||
                        msg.contains("mismatch", ignoreCase = true) -> {
                        AppError(
                            title = "Session required",
                            message = "Your sign-in session is no longer active. Sign in with Google again to $actionLabel.",
                            canRetry = false,
                            technicalDetails = technical
                        )
                    }
                    else -> {
                        AppError(
                            title = "Action unavailable",
                            message = "Unable to $actionLabel right now. Refresh the screen and try again.",
                            canRetry = true,
                            technicalDetails = technical
                        )
                    }
                }
            }

            is BackupTooLargeException -> AppError(
                title = "Backup is too large",
                message = root.message.orEmpty(),
                canRetry = false,
                technicalDetails = technical
            )

            is FirebaseFirestoreException -> mapFirestoreException(root, actionLabel, technical)

            is FirebaseAuthException -> AppError(
                title = "Authentication failed",
                message = "Could not verify your Google account to $actionLabel. Check your internet connection and try signing in again.",
                canRetry = true,
                technicalDetails = technical
            )

            is UnknownHostException -> AppError(
                title = "No internet connection",
                message = "Could not $actionLabel because the device appears to be offline. Reconnect to Wi-Fi or mobile data and retry.",
                canRetry = true,
                technicalDetails = technical
            )

            is SocketTimeoutException -> AppError(
                title = "Connection timed out",
                message = "The request to $actionLabel took too long to respond. Check your network signal and retry.",
                canRetry = true,
                technicalDetails = technical
            )

            is FileNotFoundException -> AppError(
                title = "File not found",
                message = "Could not $actionLabel because the selected file was moved or deleted. Choose the file again.",
                canRetry = false,
                technicalDetails = technical
            )

            is SecurityException -> AppError(
                title = "File access denied",
                message = "Could not $actionLabel because access to the selected file was denied. Re-select the file using the system picker.",
                canRetry = false,
                technicalDetails = technical
            )

            is IOException -> AppError(
                title = "File or network error",
                message = "Could not $actionLabel due to a storage or network interruption. Ensure storage is available and retry.",
                canRetry = true,
                technicalDetails = technical
            )

            else -> {
                val msg = root.message.orEmpty()
                when {
                    msg.contains("UNAVAILABLE", ignoreCase = true) ||
                        msg.contains("Unable to resolve host", ignoreCase = true) ||
                        msg.contains("offline", ignoreCase = true) -> {
                        AppError(
                            title = "Connection unavailable",
                            message = "Could not $actionLabel while offline. Check your internet connection and tap Retry.",
                            canRetry = true,
                            technicalDetails = technical
                        )
                    }
                    msg.contains("PERMISSION_DENIED", ignoreCase = true) -> {
                        AppError(
                            title = "Permission denied",
                            message = "Your account does not have permission to $actionLabel. Verify you are signed into the correct Google account.",
                            canRetry = false,
                            technicalDetails = technical
                        )
                    }
                    msg.contains("DEADLINE_EXCEEDED", ignoreCase = true) ||
                        msg.contains("timeout", ignoreCase = true) -> {
                        AppError(
                            title = "Request timed out",
                            message = "Could not $actionLabel in time because the server took too long to respond. Tap Retry to try again.",
                            canRetry = true,
                            technicalDetails = technical
                        )
                    }
                    else -> {
                        AppError(
                            title = "Unable to $actionLabel",
                            message = "An unexpected error prevented the app from completing this request. Your entered data has been kept—please try again.",
                            canRetry = true,
                            technicalDetails = technical
                        )
                    }
                }
            }
        }
    }

    private fun mapFirestoreException(
        e: FirebaseFirestoreException,
        actionLabel: String,
        technical: String
    ): AppError {
        return when (e.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE -> AppError(
                title = "Network unavailable",
                message = "Could not $actionLabel because cloud sync is temporarily unreachable. Check your internet connection and retry.",
                canRetry = true,
                technicalDetails = technical
            )

            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> AppError(
                title = "Request timed out",
                message = "Could not $actionLabel in time. Verify your connection and tap Retry.",
                canRetry = true,
                technicalDetails = technical
            )

            FirebaseFirestoreException.Code.PERMISSION_DENIED -> AppError(
                title = "Permission denied",
                message = "You do not have permission to $actionLabel. Sign out and sign back in with your authorized Google account.",
                canRetry = false,
                technicalDetails = technical
            )

            FirebaseFirestoreException.Code.UNAUTHENTICATED -> AppError(
                title = "Sign-in expired",
                message = "Your session expired before we could $actionLabel. Please sign in with Google again.",
                canRetry = false,
                technicalDetails = technical
            )

            FirebaseFirestoreException.Code.NOT_FOUND -> AppError(
                title = "Record not found",
                message = "Could not $actionLabel because the item no longer exists or was already deleted. Refresh the list to view current records.",
                canRetry = false,
                technicalDetails = technical
            )

            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> AppError(
                title = "Service busy",
                message = "Could not $actionLabel because cloud capacity is temporarily busy. Wait a moment and tap Retry.",
                canRetry = true,
                technicalDetails = technical
            )

            FirebaseFirestoreException.Code.INVALID_ARGUMENT -> AppError(
                title = "Invalid data",
                message = "Could not $actionLabel because some values are outside allowed limits. Review your inputs and try again.",
                canRetry = false,
                technicalDetails = technical
            )

            else -> AppError(
                title = "Sync error",
                message = "Could not $actionLabel due to a cloud synchronization issue. Your input is preserved—tap Retry.",
                canRetry = true,
                technicalDetails = technical
            )
        }
    }

    private fun unwrapRootCause(throwable: Throwable): Throwable {
        val chain = generateSequence(throwable) { it.cause }.take(8).toList()
        return chain.firstOrNull { it is FirebaseFirestoreException }
            ?: chain.firstOrNull { it is FirebaseAuthException }
            ?: chain.firstOrNull { it is IllegalArgumentException }
            ?: chain.firstOrNull { it is UnknownHostException || it is SocketTimeoutException }
            ?: chain.lastOrNull()
            ?: throwable
    }

    private fun sanitizeValidationMessage(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        // Never leak stack-like strings or class names
        if (trimmed.contains("java.") || trimmed.contains("kotlin.") || trimmed.contains("Exception:")) {
            return null
        }
        return trimmed
    }

    private fun safeLog(actionLabel: String, technical: String, throwable: Throwable) {
        try {
            Log.w(TAG, "Failed to $actionLabel — $technical", throwable)
        } catch (_: Throwable) {
            // Safe fallback under pure JVM unit tests where android.util.Log may not be mocked
        }
    }
}
