package com.example.ads

import com.example.data.EntitlementSummary

/**
 * True only when the entitlement is known (profile loaded) and the user has
 * never paid: no active Monthly Premium and no purchased credits remaining.
 * Premium, credits-only and unknown/loading states return false, so no ads.
 */
fun EntitlementSummary.isFreeForAds(profileLoaded: Boolean): Boolean {
  if (!profileLoaded) return false
  if (isPremiumActive) return false
  if (purchasedCreditsRemaining > 0) return false
  return true
}
