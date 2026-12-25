package com.example.ads

import com.example.BuildConfig

/**
 * Single place for BizQuote AdMob IDs. Real IDs are used only in release
 * builds; debug always uses Google test IDs. The App ID also lives in
 * AndroidManifest.xml (APPLICATION_ID meta-data) as AdMob requires.
 */
object AdsConfig {
  // ca-app-pub-2978487741500764~3068457241 (manifest APPLICATION_ID)
  val bannerAdUnitId: String
    get() = if (BuildConfig.DEBUG) TEST_BANNER else "ca-app-pub-2978487741500764/7410706136"
  val interstitialAdUnitId: String
    get() = if (BuildConfig.DEBUG) TEST_INTERSTITIAL else "ca-app-pub-2978487741500764/4225305446"
  val appOpenAdUnitId: String
    get() = if (BuildConfig.DEBUG) TEST_APP_OPEN else "ca-app-pub-2978487741500764/7247054606"
  val rewardedAdUnitId: String
    get() = if (BuildConfig.DEBUG) TEST_REWARDED else "ca-app-pub-2978487741500764/4429319570"

  private const val TEST_BANNER = "ca-app-pub-3940256099942544/9214589741"
  private const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
  private const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"
  private const val TEST_APP_OPEN = "ca-app-pub-3940256099942544/9257395921"
}
