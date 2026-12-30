package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.components.WordByWordFadeText
import com.example.ui.components.magneticPress
import com.example.ui.components.tiltOnTouch
import com.example.ui.components.touchFollowGlow
import com.example.ui.i18n.LocalAppStrings
import com.example.util.AppErrorHandler
import com.example.util.ProductAnalytics
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private fun isOAuthConfigurationFailureMessage(rawMsg: String): Boolean {
    return rawMsg.contains("28444") ||
        rawMsg.contains("Developer console", ignoreCase = true) ||
        rawMsg.contains("not set up", ignoreCase = true) ||
        rawMsg.contains("not authorized", ignoreCase = true) ||
        rawMsg.contains("DEVELOPER_ERROR", ignoreCase = true) ||
        rawMsg.contains("reauth failed", ignoreCase = true) ||
        rawMsg.contains("10:") ||
        rawMsg.contains("[16]")
}

fun getRuntimeSigningCertificateFingerprints(context: Context): Pair<String, String>? {
    return runCatching {
        val packageManager = context.packageManager
        val packageName = context.packageName
        val signatureBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val packageInfo = packageManager.getPackageInfo(
                packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
            val signingInfo = packageInfo.signingInfo
            val signatures = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo?.signingCertificateHistory
            }
            signatures?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val packageInfo = packageManager.getPackageInfo(
                packageName,
                PackageManager.GET_SIGNATURES
            )
            @Suppress("DEPRECATION")
            packageInfo.signatures?.firstOrNull()?.toByteArray()
        }
        if (signatureBytes == null || signatureBytes.isEmpty()) return@runCatching null
        val sha1 = MessageDigest.getInstance("SHA-1").digest(signatureBytes)
            .joinToString(":") { "%02X".format(it) }
        val sha256 = MessageDigest.getInstance("SHA-256").digest(signatureBytes)
            .joinToString(":") { "%02X".format(it) }
        sha1 to sha256
    }.getOrNull()
}

// ============================================================================
// SPLASH SCREEN — Fast (~300ms), Theme-Aware, Respects System Bar Polarity
// ============================================================================
@Composable
fun BizQuoteSplashScreen(onSplashFinished: () -> Unit) {
    val strings = LocalAppStrings.current
    val scale = remember { Animatable(0.94f) }
    val progress = remember { Animatable(0.25f) }

    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
        )
        delay(40)
        onSplashFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 28.dp)
            .testTag("splash_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.scale(scale.value)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp,
                modifier = Modifier.size(80.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = "BizQuote Brand Mark",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "BizQuote",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.6).sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = strings.auth.appTagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier
                    .width(160.dp)
                    .height(4.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
        ) {
            Text(
                text = "Ready for A4 PDF & WhatsApp",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private tailrec fun Context.findAuthActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findAuthActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: IllegalStateException) {
        onUnauthenticated()
        return
    }
    if (currentUser != null) {
        scope.launch {
            runCatching { currentUser.getIdToken(false).await() }
            onAuthSuccess()
        }
        return
    }
    val activity = context.findAuthActivity()
    if (activity == null) {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                // Force-refresh Firebase ID token so Firestore SDK receives fresh auth credentials before listeners attach
                runCatching { authResult.user?.getIdToken(true)?.await() }
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findAuthActivity()
    if (activity == null) {
        onAuthError("Unable to start Google Sign-In because no active screen was found.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                // Ensure fresh Firebase Auth token is ready before authenticated Firestore listeners start
                runCatching { authResult.user?.getIdToken(true)?.await() }
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            val rawMsg = listOfNotNull(e.errorMessage?.toString(), e.message).joinToString(" | ")
            if (isOAuthConfigurationFailureMessage(rawMsg)) {
                val runtimeCerts = getRuntimeSigningCertificateFingerprints(context)
                val certDetails = if (runtimeCerts != null) {
                    "\nInstalled APK SHA-1: ${runtimeCerts.first}\nSHA-256: ${runtimeCerts.second}"
                } else ""
                Log.e("Auth", "Google OAuth configuration error (${e.type}): $rawMsg $certDetails", e)
                onAuthError(
                    "Google Sign-In was blocked by Google Play Services due to an OAuth / signing certificate configuration mismatch.$certDetails"
                )
            } else {
                Log.w("Auth", "Google Sign-In cancelled or dismissed (${e.type}): $rawMsg", e)
                onAuthCancelled()
            }
        } catch (e: NoCredentialException) {
            val rawMsg = listOfNotNull(e.errorMessage?.toString(), e.message).joinToString(" | ")
            Log.w("Auth", "No Google credential available (${e.type}): $rawMsg", e)
            onAuthError(
                "No Google account is available for sign-in on this device. Add a Google account in device Settings and try again."
            )
        } catch (e: GetCredentialProviderConfigurationException) {
            val rawMsg = listOfNotNull(e.errorMessage?.toString(), e.message).joinToString(" | ")
            Log.e("Auth", "Credential provider configuration error (${e.type}): $rawMsg", e)
            onAuthError(
                "Google Play Services sign-in provider is unavailable on this device. Update Google Play Services and try again."
            )
        } catch (e: GetCredentialUnsupportedException) {
            val rawMsg = listOfNotNull(e.errorMessage?.toString(), e.message).joinToString(" | ")
            Log.e("Auth", "Credential Manager unsupported (${e.type}): $rawMsg", e)
            onAuthError(
                "Google Sign-In via Credential Manager is not supported on this device. Update Google Play Services and try again."
            )
        } catch (e: GetCredentialException) {
            val rawMsg = listOfNotNull(e.errorMessage?.toString(), e.message).joinToString(" | ")
            if (isOAuthConfigurationFailureMessage(rawMsg)) {
                val runtimeCerts = getRuntimeSigningCertificateFingerprints(context)
                val certDetails = if (runtimeCerts != null) {
                    "\nInstalled APK SHA-1: ${runtimeCerts.first}\nSHA-256: ${runtimeCerts.second}"
                } else ""
                Log.e("Auth", "Google OAuth configuration error (${e.type}): $rawMsg $certDetails", e)
                onAuthError(
                    "Google Sign-In failed due to an OAuth / signing certificate mismatch.$certDetails"
                )
            } else {
                Log.w("Auth", "Google Sign-In credential error (${e.type}): $rawMsg", e)
                val mapped = AppErrorHandler.mapException(e, "sign in with Google")
                onAuthError(mapped.userSummary)
            }
        } catch (e: Exception) {
            val rawMsg = e.message.orEmpty()
            if (isOAuthConfigurationFailureMessage(rawMsg)) {
                val runtimeCerts = getRuntimeSigningCertificateFingerprints(context)
                val certDetails = if (runtimeCerts != null) {
                    "\nInstalled APK SHA-1: ${runtimeCerts.first}\nSHA-256: ${runtimeCerts.second}"
                } else ""
                Log.e("Auth", "Google OAuth configuration failure: $rawMsg $certDetails", e)
                onAuthError(
                    "Google Sign-In failed due to an OAuth / signing certificate mismatch.$certDetails"
                )
            } else {
                val mapped = AppErrorHandler.mapException(e, "sign in with Google")
                onAuthError(mapped.userSummary)
            }
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onBeforeSignOut: () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    // 1. Synchronously detach active Firestore snapshot listeners BEFORE revoking auth credentials
    runCatching { onBeforeSignOut() }
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}

// ============================================================================
// AUTH SCREEN — Honest, Theme-Aware Google Sign-In Workspace Entry
// ============================================================================
@Composable
fun AuthScreen(
    suppressAutoSignIn: Boolean = false,
    onAuthSuccess: (loginIdentifier: String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val triggerGoogleSignIn = {
        errorMessage = null
        if (!isLoading) {
            isLoading = true
            ProductAnalytics.track(
                name = ProductAnalytics.Event.AUTH_SIGN_IN_STARTED,
                stage = ProductAnalytics.Stage.ACTIVATION
            )
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    ProductAnalytics.track(
                        name = ProductAnalytics.Event.AUTH_SIGN_IN_SUCCEEDED,
                        stage = ProductAnalytics.Stage.ACTIVATION
                    )
                    onAuthSuccess(Firebase.auth.currentUser?.email.orEmpty())
                },
                onAuthError = { msg ->
                    isLoading = false
                    errorMessage = msg
                },
                scope = scope,
                onAuthCancelled = {
                    isLoading = false
                }
            )
        }
    }

    LaunchedEffect(suppressAutoSignIn) {
        if (!suppressAutoSignIn) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { onAuthSuccess(Firebase.auth.currentUser?.email.orEmpty()) },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .testTag("auth_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Brand Mark & Title
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = "BizQuote Icon",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WordByWordFadeText(
                            text = strings.auth.signInTitle,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            wordDelayMs = 60L
                        )
                        Text(
                            text = strings.auth.signInSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Clear Benefit-Oriented Value Proposition Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tiltOnTouch(maxTiltDegrees = 4.5f)
                        .touchFollowGlow(glowColor = MaterialTheme.colorScheme.primary)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AuthFeatureHighlightRow(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "Branded Quotations & 1-Tap Tax Invoices",
                            subtitle = "Automatic GST totals, your logo & signature, ready to download or share on WhatsApp."
                        )
                        AuthFeatureHighlightRow(
                            icon = Icons.Rounded.Groups,
                            title = "Product Warranty Certificates & Saved Catalog",
                            subtitle = "Reuse saved customers, items, and dedicated warranty clauses without retyping."
                        )
                        AuthFeatureHighlightRow(
                            icon = Icons.Rounded.CloudDone,
                            title = "Free Every Month · Private Cloud Sync",
                            subtitle = "Start free with 10 quotations & 5 warranty certificates every month. No payment card required."
                        )
                    }
                }

                AnimatedVisibility(visible = errorMessage != null, enter = fadeIn()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_error_banner")
                    ) {
                        SelectionContainer {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                // Single Honest Primary CTA
                Button(
                    onClick = triggerGoogleSignIn,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .magneticPress(enabled = !isLoading)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.auth.signingIn,
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "G",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.auth.continueWithGoogle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Honest Account Creation Note
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 8.dp)
            ) {
                Text(
                    text = strings.auth.privacyNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AuthFeatureHighlightRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
