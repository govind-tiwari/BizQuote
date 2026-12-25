package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AgeRestrictedTreatment
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * AdMob for free-plan users only. Premium, credits-only and unknown/loading
 * entitlement states never request or show ads.
 *
 * Frequency policy (Google policy): no interstitial on app load/exit, at most one
 * interstitial after every two user actions, logical breaks only, never
 * back-to-back. On top of that: no full-screen ad in the first 60 seconds and
 * at least 90 seconds between full-screen ads (interstitial + app open).
 */
object AdsManager {
  private const val TAG = "AdsManager"
  private const val FULL_SCREEN_COOLDOWN_MS = 90_000L
  private const val FIRST_FULL_SCREEN_DELAY_MS = 60_000L
  private const val APP_OPEN_MIN_BACKGROUND_MS = 30_000L
  private const val APP_OPEN_EXPIRY_MS = 4L * 60 * 60 * 1000

  val bannerAdUnitId: String get() = AdsConfig.bannerAdUnitId
  private val interstitialAdUnitId: String get() = AdsConfig.interstitialAdUnitId
  private val appOpenAdUnitId: String get() = AdsConfig.appOpenAdUnitId
  private val rewardedAdUnitId: String get() = AdsConfig.rewardedAdUnitId

  var eligible by mutableStateOf(false)
    private set
  var canRequestAds by mutableStateOf(false)
    private set
  var privacyOptionsRequired by mutableStateOf(false)
    private set

  private var appStartMillis = 0L
  private var consentStarted = false
  private var initialized = false
  private var consentInformation: ConsentInformation? = null

  private var actionsSinceFullScreen = 0
  private var lastFullScreenMillis = 0L
  private var showingFullScreen = false
  private var backgroundedAtMillis = 0L
  private var suppressNextForeground = false

  private var interstitialAd: InterstitialAd? = null
  private var interstitialLoading = false
  private var appOpenAd: AppOpenAd? = null
  private var appOpenLoadedAtMillis = 0L
  private var appOpenLoading = false
  private var rewardedAd: RewardedAd? = null
  private var rewardedLoading = false

  fun onAppStart() {
    if (appStartMillis == 0L) appStartMillis = System.currentTimeMillis()
  }

  /** Called when the entitlement is known. [isFreePlan] false covers paid and unknown. */
  fun setEligible(activity: Activity?, isFreePlan: Boolean) {
    eligible = isFreePlan
    if (!isFreePlan) {
      interstitialAd = null
      appOpenAd = null
      rewardedAd = null
      return
    }
    if (activity != null) startConsentAndInit(activity)
  }

  private fun startConsentAndInit(activity: Activity) {
    if (consentStarted) {
      if (canRequestAds) initAds(activity)
      return
    }
    consentStarted = true
    val params = ConsentRequestParameters.Builder().build()
    val info = UserMessagingPlatform.getConsentInformation(activity)
    consentInformation = info
    info.requestConsentInfoUpdate(
      activity,
      params,
      {
        privacyOptionsRequired =
          info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
          if (formError != null) Log.w(TAG, "Consent form error: ${formError.message}")
          canRequestAds = info.canRequestAds()
          privacyOptionsRequired =
            info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
          if (canRequestAds && eligible) initAds(activity)
        }
      },
      { requestError ->
        Log.w(TAG, "Consent info update failed: ${requestError.message}")
        canRequestAds = info.canRequestAds()
        if (canRequestAds && eligible) initAds(activity)
      },
    )
    // A previous session may already have consent; do not wait for the update.
    canRequestAds = info.canRequestAds()
    if (canRequestAds) initAds(activity)
  }

  private fun initAds(activity: Activity) {
    if (initialized) {
      preloadAll(activity)
      return
    }
    // Target audience includes 16-17: teen treatment + T-rated ads at most.
    // The app is not child-directed.
    MobileAds.setRequestConfiguration(
      RequestConfiguration.Builder()
        .setAgeRestrictedTreatment(AgeRestrictedTreatment.TEEN)
        .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_T)
        .build(),
    )
    MobileAds.initialize(activity.applicationContext) {
      initialized = true
      if (eligible) preloadAll(activity)
    }
  }

  fun showPrivacyOptions(activity: Activity) {
    UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
      if (formError != null) Log.w(TAG, "Privacy options form error: ${formError.message}")
      consentInformation?.let { info ->
        canRequestAds = info.canRequestAds()
        privacyOptionsRequired =
          info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
      }
    }
  }

  fun recordUserAction() {
    if (eligible) actionsSinceFullScreen++
  }

  private fun canShowFullScreen(requireActions: Boolean): Boolean {
    if (!eligible || !initialized || !canRequestAds || showingFullScreen) return false
    val now = System.currentTimeMillis()
    if (appStartMillis != 0L && now - appStartMillis < FIRST_FULL_SCREEN_DELAY_MS) return false
    if (lastFullScreenMillis != 0L && now - lastFullScreenMillis < FULL_SCREEN_COOLDOWN_MS) return false
    if (requireActions && actionsSinceFullScreen < 2) return false
    return true
  }

  private fun markFullScreenShown() {
    showingFullScreen = true
    lastFullScreenMillis = System.currentTimeMillis()
    actionsSinceFullScreen = 0
  }

  private fun preloadAll(context: Context) {
    loadInterstitial(context)
    loadAppOpen(context)
    loadRewarded(context)
  }

  private fun loadInterstitial(context: Context) {
    if (!eligible || !initialized || interstitialAd != null || interstitialLoading) return
    interstitialLoading = true
    InterstitialAd.load(
      context.applicationContext,
      interstitialAdUnitId,
      AdRequest.Builder().build(),
      object : InterstitialAdLoadCallback() {
        override fun onAdLoaded(ad: InterstitialAd) {
          interstitialLoading = false
          interstitialAd = ad
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
          interstitialLoading = false
          Log.w(TAG, "Interstitial failed to load: ${error.message}")
        }
      },
    )
  }

  /**
   * Shows an interstitial at a logical break if every cap allows it, then runs
   * [onDone]. When no ad is shown, [onDone] runs immediately so navigation is
   * never blocked waiting for an ad.
   */
  fun maybeShowInterstitial(activity: Activity, onDone: () -> Unit) {
    val ad = interstitialAd
    if (ad == null || !canShowFullScreen(requireActions = true)) {
      if (eligible && initialized) loadInterstitial(activity)
      onDone()
      return
    }
    interstitialAd = null
    markFullScreenShown()
    var finished = false
    fun finish() {
      if (finished) return
      finished = true
      showingFullScreen = false
      loadInterstitial(activity)
      onDone()
    }
    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
      override fun onAdDismissedFullScreenContent() = finish()
      override fun onAdFailedToShowFullScreenContent(error: AdError) {
        Log.w(TAG, "Interstitial failed to show: ${error.message}")
        finish()
      }
    }
    ad.show(activity)
  }

  private fun loadAppOpen(context: Context) {
    if (!eligible || !initialized || appOpenLoading) return
    if (appOpenAd != null && System.currentTimeMillis() - appOpenLoadedAtMillis < APP_OPEN_EXPIRY_MS) return
    appOpenAd = null
    appOpenLoading = true
    AppOpenAd.load(
      context.applicationContext,
      appOpenAdUnitId,
      AdRequest.Builder().build(),
      object : AppOpenAd.AppOpenAdLoadCallback() {
        override fun onAdLoaded(ad: AppOpenAd) {
          appOpenLoading = false
          appOpenAd = ad
          appOpenLoadedAtMillis = System.currentTimeMillis()
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
          appOpenLoading = false
          Log.w(TAG, "App open failed to load: ${error.message}")
        }
      },
    )
  }

  /** Call before launching WhatsApp/PDF viewer/checkout so returning shows no app-open ad. */
  fun noteExternalIntent() {
    suppressNextForeground = true
  }

  fun onAppBackground() {
    // A full-screen ad backgrounds the activity; that is not the user leaving.
    if (!showingFullScreen) backgroundedAtMillis = System.currentTimeMillis()
  }

  fun onAppForeground(activity: Activity) {
    val backgroundedAt = backgroundedAtMillis
    backgroundedAtMillis = 0L
    if (suppressNextForeground) {
      suppressNextForeground = false
      return
    }
    if (backgroundedAt == 0L) return // Cold start: never an app-open ad before login/workspace.
    if (System.currentTimeMillis() - backgroundedAt < APP_OPEN_MIN_BACKGROUND_MS) return
    val ad = appOpenAd
    val expired = System.currentTimeMillis() - appOpenLoadedAtMillis >= APP_OPEN_EXPIRY_MS
    if (ad == null || expired || !canShowFullScreen(requireActions = false)) {
      if (eligible && initialized) loadAppOpen(activity)
      return
    }
    appOpenAd = null
    markFullScreenShown()
    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
      override fun onAdDismissedFullScreenContent() {
        showingFullScreen = false
        loadAppOpen(activity)
      }

      override fun onAdFailedToShowFullScreenContent(error: AdError) {
        Log.w(TAG, "App open failed to show: ${error.message}")
        showingFullScreen = false
        loadAppOpen(activity)
      }
    }
    ad.show(activity)
  }

  private fun loadRewarded(context: Context, onLoaded: (() -> Unit)? = null, onFailed: (() -> Unit)? = null) {
    if (!eligible || !initialized || rewardedLoading) {
      onFailed?.invoke()
      return
    }
    if (rewardedAd != null) {
      onLoaded?.invoke()
      return
    }
    rewardedLoading = true
    RewardedAd.load(
      context.applicationContext,
      rewardedAdUnitId,
      AdRequest.Builder().build(),
      object : RewardedAdLoadCallback() {
        override fun onAdLoaded(ad: RewardedAd) {
          rewardedLoading = false
          rewardedAd = ad
          onLoaded?.invoke()
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
          rewardedLoading = false
          Log.w(TAG, "Rewarded failed to load: ${error.message}")
          onFailed?.invoke()
        }
      },
    )
  }

  /**
   * Rewarded download gate. [onReward] runs only after the reward is earned.
   * If no ad can be loaded/shown, [onUnavailable] runs so the caller can let
   * the download proceed instead of blocking the user forever.
   */
  fun showRewarded(
    activity: Activity,
    onReward: () -> Unit,
    onUnavailable: () -> Unit,
    onDismissWithoutReward: () -> Unit,
  ) {
    if (!eligible || !initialized || !canRequestAds || showingFullScreen) {
      onUnavailable()
      return
    }
    loadRewarded(
      activity,
      onLoaded = {
        val ad = rewardedAd
        if (ad == null) {
          onUnavailable()
          return@loadRewarded
        }
        rewardedAd = null
        var earned = false
        var finished = false
        markFullScreenShown()
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
          override fun onAdDismissedFullScreenContent() {
            if (finished) return
            finished = true
            showingFullScreen = false
            loadRewarded(activity)
            if (earned) onReward() else onDismissWithoutReward()
          }

          override fun onAdFailedToShowFullScreenContent(error: AdError) {
            Log.w(TAG, "Rewarded failed to show: ${error.message}")
            if (finished) return
            finished = true
            showingFullScreen = false
            loadRewarded(activity)
            onUnavailable()
          }
        }
        ad.show(activity) { earned = true }
      },
      onFailed = onUnavailable,
    )
  }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
