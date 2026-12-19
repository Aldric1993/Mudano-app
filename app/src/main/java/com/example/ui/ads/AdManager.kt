package com.example.ui.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AdUiState(
    val isInitialized: Boolean = false,
    val isRewardedLoading: Boolean = false,
    val isRewardedReady: Boolean = false,
    val lastError: String? = null,
)

/**
 * Manages Google AdMob rewarded video and banner ads.
 * Currently configured with Google's official TEST ad unit IDs so the app can be safely
 * tested during development without triggering invalid-traffic policy violations.
 * Replace these unit IDs and ADMOB_APP_ID in app/build.gradle.kts with your live AdMob IDs
 * before publishing to Google Play to earn real ad revenue.
 */
class AdManager {
    private var rewardedAd: RewardedAd? = null
    private val _state = MutableStateFlow(AdUiState())
    val state: StateFlow<AdUiState> = _state.asStateFlow()

    fun initialize(context: Context) {
        if (_state.value.isInitialized) return
        val appContext = context.applicationContext
        runCatching {
            MobileAds.initialize(appContext) {
                _state.value = _state.value.copy(isInitialized = true)
                loadRewardedAd(appContext)
            }
        }.onFailure { err ->
            Log.w(TAG, "AdMob init skipped: ${err.message}")
            _state.value = _state.value.copy(lastError = "Ad SDK unavailable on this device")
        }
    }

    fun loadRewardedAd(context: Context) {
        if (_state.value.isRewardedLoading || rewardedAd != null) return
        _state.value = _state.value.copy(isRewardedLoading = true, lastError = null)

        val request = AdRequest.Builder().build()
        RewardedAd.load(
            context.applicationContext,
            TEST_REWARDED_AD_UNIT_ID,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    _state.value = _state.value.copy(
                        isRewardedLoading = false,
                        isRewardedReady = true,
                        lastError = null,
                    )
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    rewardedAd = null
                    _state.value = _state.value.copy(
                        isRewardedLoading = false,
                        isRewardedReady = false,
                        lastError = "Test ad unavailable (${loadAdError.code}). Retry in a moment.",
                    )
                }
            },
        )
    }

    fun showRewardedAd(
        activity: Activity,
        onUserEarnedReward: () -> Unit,
        onUnavailable: (String) -> Unit,
    ) {
        val ad = rewardedAd
        if (ad == null) {
            loadRewardedAd(activity)
            onUnavailable(_state.value.lastError ?: "Loading rewarded ad… please tap again in a second.")
            return
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                _state.value = _state.value.copy(isRewardedReady = false)
                loadRewardedAd(activity)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewardedAd = null
                _state.value = _state.value.copy(
                    isRewardedReady = false,
                    lastError = adError.message,
                )
                onUnavailable("Could not display ad: ${adError.message}")
                loadRewardedAd(activity)
            }
        }

        ad.show(activity) { _ ->
            onUserEarnedReward()
        }
    }

    companion object {
        private const val TAG = "AdManager"

        // Official Google AdMob TEST unit IDs — replace with your own before publishing!
        const val TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
        const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
        const val REWARDED_AD_COIN_BONUS = 2_000L
    }
}

@Composable
fun AdMobBannerSlot(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { context ->
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = AdManager.TEST_BANNER_AD_UNIT_ID
                runCatching {
                    loadAd(AdRequest.Builder().build())
                }
            }
        },
    )
}
