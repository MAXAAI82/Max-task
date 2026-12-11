package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.ads.UnityAdsManager
import com.example.data.model.DEFAULT_UNITY_BANNER_PLACEMENT_ID
import com.example.data.model.DEFAULT_UNITY_GAME_ID
import com.example.ui.theme.MaxTaskTheme
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize

private const val TAG_BANNER = "UnityBannerAdView"

private tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}

/**
 * Genuine Unity Ads BannerView composable (placement: BP_Banner_Android).
 * Waits for UnityAdsManager.ensureInitialized() before loading and cleanly destroys
 * the BannerView on disposal.
 */
@Composable
fun UnityBannerAdView(
    unityAdsManager: UnityAdsManager,
    gameId: String = DEFAULT_UNITY_GAME_ID,
    placementId: String = DEFAULT_UNITY_BANNER_PLACEMENT_ID,
    testMode: Boolean = true,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val colors = MaxTaskTheme.colors
    val context = LocalContext.current
    val activity = remember(context) { context.findActivityOrNull() } ?: return
    val cleanGameId = gameId.trim().ifBlank { DEFAULT_UNITY_GAME_ID }
    val cleanPlacement = placementId.trim().ifBlank { DEFAULT_UNITY_BANNER_PLACEMENT_ID }

    var sdkReady by remember(cleanGameId, testMode) { mutableStateOf(false) }
    var bannerStatus by remember(cleanPlacement) { mutableStateOf("Loading Unity Banner...") }
    var bannerLoaded by remember(cleanPlacement) { mutableStateOf(false) }
    var bannerFailed by remember(cleanPlacement) { mutableStateOf<String?>(null) }

    LaunchedEffect(cleanGameId, testMode) {
        unityAdsManager.ensureInitialized(activity, cleanGameId, testMode) { res ->
            if (res.isSuccess) {
                sdkReady = true
            } else {
                bannerFailed = res.exceptionOrNull()?.message ?: "Unity SDK init failed"
            }
        }
    }

    val bannerView = remember(activity, cleanPlacement, sdkReady) {
        if (!sdkReady) {
            null
        } else {
            runCatching {
                BannerView(activity, cleanPlacement, UnityBannerSize(320, 50)).apply {
                    listener = object : BannerView.Listener() {
                        override fun onBannerLoaded(bannerAdView: BannerView?) {
                            bannerLoaded = true
                            bannerFailed = null
                            bannerStatus = "Unity Banner Active"
                            Log.i(TAG_BANNER, "Unity Banner loaded: $cleanPlacement")
                        }

                        override fun onBannerFailedToLoad(
                            bannerAdView: BannerView?,
                            errorInfo: BannerErrorInfo?
                        ) {
                            bannerLoaded = false
                            val code = errorInfo?.errorCode?.name ?: "BANNER_ERROR"
                            val msg = errorInfo?.errorMessage?.takeIf { it.isNotBlank() }
                                ?: "Unable to load banner ad."
                            bannerFailed = "Unity Banner unavailable ($code): $msg"
                            Log.w(TAG_BANNER, "Unity Banner failed ($code) for $cleanPlacement: $msg")
                        }

                        override fun onBannerClick(bannerAdView: BannerView?) {
                            Log.d(TAG_BANNER, "Unity Banner clicked: $cleanPlacement")
                        }

                        override fun onBannerLeftApplication(bannerAdView: BannerView?) {
                            Log.d(TAG_BANNER, "Unity Banner left application: $cleanPlacement")
                        }
                    }
                    load()
                }
            }.onFailure { err ->
                bannerFailed = "Unity Banner init error: ${err.message ?: err.javaClass.simpleName}"
                Log.e(TAG_BANNER, "Error creating Unity BannerView", err)
            }.getOrNull()
        }
    }

    DisposableEffect(bannerView) {
        onDispose {
            runCatching { bannerView?.destroy() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.cardSurface)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .padding(vertical = 6.dp, horizontal = 8.dp)
            .testTag("unity_banner_container"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (bannerView != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            )
                        }
                    },
                    update = { container ->
                        if (bannerView.parent !== container) {
                            (bannerView.parent as? ViewGroup)?.removeView(bannerView)
                            container.removeAllViews()
                            val lp = FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.WRAP_CONTENT,
                                FrameLayout.LayoutParams.WRAP_CONTENT,
                                Gravity.CENTER
                            )
                            container.addView(bannerView, lp)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (!bannerLoaded) {
            Text(
                text = bannerFailed ?: bannerStatus,
                style = MaterialTheme.typography.labelSmall,
                color = if (bannerFailed != null) colors.statusWarningFg else colors.textMuted
            )
        }
    }
}
