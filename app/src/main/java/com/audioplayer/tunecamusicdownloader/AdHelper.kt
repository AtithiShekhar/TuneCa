package com.audioplayer.tunecamusicdownloader

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AdHelper private constructor(private val context: Context) {
    companion object {
        @Volatile
        private var instance: AdHelper? = null
        fun getInstance(context: Context): AdHelper {
            return instance ?: synchronized(this) {
                instance ?: AdHelper(context.applicationContext).also { instance = it }
            }
        }
        private const val BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/630097811100"
        private const val NATIVE_AD_UNIT_ID = "ca-app-pub-3940256099942544/224769611000"
        private const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/103317371200"
    }
    private val _nativeAd = MutableStateFlow<NativeAd?>(null)
    val nativeAd: StateFlow<NativeAd?> = _nativeAd.asStateFlow()
    private var _interstitialAd: InterstitialAd? = null
    private var _songPlayCount = 0
    private var _lastAdShowTime = 0L
    private val _minAdInterval = 60000L
    private val _songPlayCountFlow = MutableStateFlow(0)
    val songPlayCount: StateFlow<Int> = _songPlayCountFlow.asStateFlow()

    init {
        MobileAds.initialize(context) {
            Log.d("AdHelper", "AdMob initialized")
            loadInterstitialAd()
        }
    }

    fun loadBannerAd(): AdView {
        val adView = AdView(context).apply {
            setAdSize(AdSize.BANNER)
            adUnitId = BANNER_AD_UNIT_ID
            loadAd(AdRequest.Builder().build())
            adListener = object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.e("AdHelper", "Banner ad failed to load: ${error.message}")
                }
                override fun onAdLoaded() {
                    Log.d("AdHelper", "Banner ad loaded successfully") } } }
        return adView
    }

    fun loadNativeAd(onAdLoaded: () -> Unit, onAdFailed: (String) -> Unit) {
        if (_nativeAd.value != null) {
            Log.d("AdHelper", "Native ad already loaded")
            onAdLoaded()
            return
        }
        val adLoader = com.google.android.gms.ads.AdLoader.Builder(context, NATIVE_AD_UNIT_ID)
            .forNativeAd { ad: NativeAd ->
                _nativeAd.value = ad
                Log.d("AdHelper", "Native ad loaded successfully")
                onAdLoaded()
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    _nativeAd.value = null
                    Log.e("AdHelper", "Native ad failed to load: ${error.message}")
                    onAdFailed(error.message)
                }
            })
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                    .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                    .build()
            )
            .build()
        adLoader.loadAd(AdRequest.Builder().build())
    }

    fun destroyNativeAd() {
        _nativeAd.value?.destroy()
        _nativeAd.value = null
        Log.d("AdHelper", "Native ad destroyed")
    }

    fun loadInterstitialAd() {
        if (_interstitialAd != null) {
            Log.d("AdHelper", "Interstitial ad already loaded")
            return
        }
        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(context, INTERSTITIAL_AD_UNIT_ID, adRequest, object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(interstitialAd: InterstitialAd) {
                _interstitialAd = interstitialAd
                Log.d("AdHelper", "Interstitial ad loaded successfully")
                _interstitialAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdClicked() {
                        Log.d("AdHelper", "Interstitial ad clicked")
                    }
                    override fun onAdDismissedFullScreenContent() {
                        Log.d("AdHelper", "Interstitial ad dismissed")
                        _interstitialAd = null
                        _lastAdShowTime = System.currentTimeMillis()
                        _songPlayCountFlow.value = 0 // Reset
                        loadInterstitialAd() // Preload
                    }
                    override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                        Log.e("AdHelper", "Interstitial ad failed to show: ${adError.message}")
                        _interstitialAd = null
                        loadInterstitialAd()
                    }
                    override fun onAdImpression() {
                        Log.d("AdHelper", "Interstitial ad impression recorded")
                    }
                    override fun onAdShowedFullScreenContent() {
                        Log.d("AdHelper", "Interstitial ad showed full screen content")
                    }
                }
            }
            override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                Log.e("AdHelper", "Interstitial ad failed to load: ${loadAdError.message}")
                _interstitialAd = null
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    loadInterstitialAd()
                }, 5000L) } }) }

    fun showInterstitialAd(activity: Activity, onAdClosed: () -> Unit) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - _lastAdShowTime < _minAdInterval) {
            Log.d("AdHelper", "Too soon to show ad, waiting...")
            onAdClosed()
            return
        }
        _interstitialAd?.let { ad ->
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    Log.d("AdHelper", "Interstitial ad dismissed")
                    _interstitialAd = null
                    _lastAdShowTime = currentTime
                    _songPlayCountFlow.value = 0
                    onAdClosed()
                    loadInterstitialAd()
                }
                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    Log.e("AdHelper", "Interstitial ad failed to show: ${adError.message}")
                    _interstitialAd = null
                    onAdClosed()
                    loadInterstitialAd()
                }
                override fun onAdShowedFullScreenContent() {
                    Log.d("AdHelper", "Interstitial ad showed full screen content") } }
            ad.show(activity)
        } ?: run {
            Log.d("AdHelper", "Interstitial ad not ready")
            loadInterstitialAd()
            onAdClosed() } }

    fun incrementSongCount() {
        _songPlayCount++
        _songPlayCountFlow.value = _songPlayCount
        Log.d("AdHelper", "Song count: $_songPlayCount")
    }

    fun shouldShowInterstitialAd(): Boolean {
        val currentTime = System.currentTimeMillis()
        return _songPlayCount >= 4 &&
                _interstitialAd != null &&
                (currentTime - _lastAdShowTime) >= _minAdInterval
    }

    fun resetSongCount() {
        _songPlayCount = 0
        _songPlayCountFlow.value = 0 } }