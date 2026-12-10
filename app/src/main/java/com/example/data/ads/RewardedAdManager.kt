package com.example.data.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.data.model.DEFAULT_TEST_REWARDED_AD_UNIT_ID
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface RewardedAdLoadState {
    data object Idle : RewardedAdLoadState
    data object Loading : RewardedAdLoadState
    data class Ready(val adUnitId: String, val isTestUnit: Boolean) : RewardedAdLoadState
    data class Unavailable(val reason: String) : RewardedAdLoadState
}

/**
 * Genuine Google AdMob Rewarded Ads SDK integration.
 * Uses Google's official test rewarded ad unit during development until an administrator
 * configures a live AdMob publisher unit ID.
 * Never grants fake rewards — callbacks fire strictly from Google AdMob's
 * OnUserEarnedRewardListener upon genuine ad completion.
 */
class RewardedAdManager {
    private var rewardedAd: RewardedAd? = null
    private var loadedUnitId: String? = null

    private val _state = MutableStateFlow<RewardedAdLoadState>(RewardedAdLoadState.Idle)
    val state: StateFlow<RewardedAdLoadState> = _state.asStateFlow()

    fun initializeSdk(context: Context) {
        try {
            MobileAds.initialize(context.applicationContext) {
                Log.d(TAG, "Google Mobile Ads SDK initialized")
            }
        } catch (e: Exception) {
            Log.w(TAG, "MobileAds initialization warning: ${e.message}")
        }
    }

    fun loadRewardedAd(
        context: Context,
        adUnitId: String = DEFAULT_TEST_REWARDED_AD_UNIT_ID,
        userId: String,
        customSessionData: String
    ) {
        val resolvedUnitId = adUnitId.ifBlank { DEFAULT_TEST_REWARDED_AD_UNIT_ID }
        if (_state.value is RewardedAdLoadState.Loading) return
        if (rewardedAd != null && loadedUnitId == resolvedUnitId) {
            _state.value = RewardedAdLoadState.Ready(
                adUnitId = resolvedUnitId,
                isTestUnit = resolvedUnitId == DEFAULT_TEST_REWARDED_AD_UNIT_ID
            )
            return
        }

        _state.value = RewardedAdLoadState.Loading
        val adRequest = AdRequest.Builder().build()

        RewardedAd.load(
            context.applicationContext,
            resolvedUnitId,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    val ssvOptions = ServerSideVerificationOptions.Builder()
                        .setUserId(userId)
                        .setCustomData(customSessionData)
                        .build()
                    ad.setServerSideVerificationOptions(ssvOptions)
                    rewardedAd = ad
                    loadedUnitId = resolvedUnitId
                    _state.value = RewardedAdLoadState.Ready(
                        adUnitId = resolvedUnitId,
                        isTestUnit = resolvedUnitId == DEFAULT_TEST_REWARDED_AD_UNIT_ID
                    )
                    Log.d(TAG, "AdMob RewardedAd loaded for unit $resolvedUnitId")
                }

                override fun onAdFailedToLoad(loadError: LoadAdError) {
                    rewardedAd = null
                    loadedUnitId = null
                    val message = "Ad unavailable (${loadError.code}): ${loadError.message}"
                    Log.w(TAG, message)
                    _state.value = RewardedAdLoadState.Unavailable(
                        "No rewarded ad available right now. Verify internet connection and try reloading."
                    )
                }
            }
        )
    }

    fun showRewardedAd(
        activity: Activity,
        onEarnedReward: (adUnitId: String) -> Unit,
        onDismissedWithoutReward: () -> Unit,
        onFailedToShow: (String) -> Unit
    ) {
        val ad = rewardedAd
        val unitId = loadedUnitId ?: DEFAULT_TEST_REWARDED_AD_UNIT_ID
        if (ad == null) {
            onFailedToShow("Rewarded ad is not loaded yet. Tap Reload Ad first.")
            return
        }

        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                loadedUnitId = null
                _state.value = RewardedAdLoadState.Idle
                if (!earned) {
                    onDismissedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewardedAd = null
                loadedUnitId = null
                _state.value = RewardedAdLoadState.Unavailable(adError.message)
                onFailedToShow("Could not display ad: ${adError.message}")
            }
        }

        ad.show(activity) { _ ->
            earned = true
            onEarnedReward(unitId)
        }
    }

    private companion object {
        const val TAG = "RewardedAdManager"
    }
}
