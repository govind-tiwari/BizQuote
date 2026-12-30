package com.example.ads

import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/** Adaptive banner. Renders nothing for premium/credits/unknown entitlement or before consent allows ad requests. */
@Composable
fun BannerAd(modifier: Modifier = Modifier) {
  if (!AdsManager.eligible || !AdsManager.canRequestAds || LocalInspectionMode.current) return
  val context = LocalContext.current
  val widthDp = LocalConfiguration.current.screenWidthDp
  if (widthDp <= 0) return
  val activity = context.findActivity()
  if (activity != null && (activity.isFinishing || activity.isDestroyed)) return
  val lifecycleOwner = LocalLifecycleOwner.current
  val adView = remember(widthDp, context) {
    runCatching {
      AdView(context).apply {
        adUnitId = AdsManager.bannerAdUnitId
        setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
        loadAd(AdRequest.Builder().build())
      }
    }.onFailure { err ->
      Log.w("BannerAd", "BannerAd initialization skipped safely: ${err.javaClass.simpleName}: ${err.message}")
    }.getOrNull()
  } ?: return
  DisposableEffect(lifecycleOwner, adView) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> runCatching { adView.resume() }
        Lifecycle.Event.ON_PAUSE -> runCatching { adView.pause() }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      runCatching { adView.destroy() }
    }
  }
  AndroidView(
    factory = { adView },
    modifier = modifier.fillMaxWidth().testTag("admob_banner"),
  )
}

/**
 * Returns a gate for quotation/invoice/warranty PDF download/share. Paid users run the action
 * directly. Free users first see a clear opt-in prompt; the action runs after
 * the rewarded ad is earned, or if no ad is available (never blocked forever).
 * Cancelling the prompt or closing the ad early does not run the action.
 */
@Composable
fun rememberRewardedExportGate(isFreePlan: Boolean): (() -> Unit) -> Unit {
  val context = LocalContext.current
  var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

  if (pendingAction != null) {
    AlertDialog(
      onDismissRequest = { pendingAction = null },
      shape = RoundedCornerShape(20.dp),
      title = { Text(stringResource(R.string.ads_rewarded_title)) },
      text = { Text(stringResource(R.string.ads_rewarded_message)) },
      confirmButton = {
        TextButton(
          onClick = {
            val action = pendingAction
            pendingAction = null
            val activity = context.findActivity()
            if (activity == null || action == null) {
              action?.invoke()
            } else {
              AdsManager.showRewarded(
                activity = activity,
                onReward = action,
                // No ad available: let the download proceed rather than block forever.
                onUnavailable = action,
                onDismissWithoutReward = {},
              )
            }
          },
          modifier = Modifier.testTag("rewarded_watch_ad"),
        ) { Text(stringResource(R.string.ads_rewarded_watch)) }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingAction = null },
          modifier = Modifier.testTag("rewarded_cancel"),
        ) { Text(stringResource(R.string.ads_rewarded_cancel)) }
      },
    )
  }

  return remember(isFreePlan) {
    { action: () -> Unit ->
      if (isFreePlan) pendingAction = action else action()
    }
  }
}
