package com.example.ui.screens

import android.app.Activity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ads.UnityAdLoadState
import com.example.data.ads.UnityAdsManager
import com.example.data.ads.UnitySdkInitState
import com.example.data.model.AdClaim
import com.example.data.model.AppSettings
import com.example.ui.components.CyanFeatureIconBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.UnityBannerAdView
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.CyanBadgeText
import com.example.ui.theme.CyanGlowEnd
import com.example.ui.theme.CyanGlowStart
import com.example.ui.theme.CyanHighlight
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyInputSurface
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AdsScreen(
    settings: AppSettings,
    adClaims: List<AdClaim>,
    unityAdsManager: UnityAdsManager,
    unityInitState: UnitySdkInitState,
    rewardedAdState: UnityAdLoadState,
    interstitialAdState: UnityAdLoadState,
    todayDateKey: String,
    actionBusy: Boolean,
    onPreloadAds: () -> Unit,
    onWatchRewardedAd: (Activity) -> Unit,
    onShowInterstitialAd: (Activity) -> Unit
) {
    val colors = MaxTaskTheme.colors
    val context = LocalContext.current
    val activity = context as? Activity

    val todayClaims = remember(adClaims, todayDateKey) {
        adClaims.filter { it.dateKey == todayDateKey }
    }
    val completedToday = todayClaims.size
    val dailyLimit = settings.dailyAdLimit.toInt().coerceAtLeast(1)
    val remainingToday = (dailyLimit - completedToday).coerceAtLeast(0)
    val animatedProgress by animateFloatAsState(
        targetValue = (completedToday.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "ads_ring_progress"
    )

    val effectiveGameId = settings.effectiveUnityGameId()
    val effectiveRewardedId = settings.effectiveRewardedPlacementId()
    val effectiveInterstitialId = settings.effectiveInterstitialPlacementId()
    val effectiveBannerId = settings.effectiveBannerPlacementId()
    val isTestMode = settings.unityTestMode || (unityInitState as? UnitySdkInitState.Initialized)?.testMode == true
    val needsRestart = unityAdsManager.needsRestartForConfig(effectiveGameId, settings.unityTestMode)

    LaunchedEffect(
        settings.adsEnabled,
        settings.interstitialAdsEnabled,
        effectiveGameId,
        effectiveRewardedId,
        effectiveInterstitialId,
        settings.unityTestMode
    ) {
        val rewardedLoadedOther = (rewardedAdState as? UnityAdLoadState.Ready)?.placementId != null &&
            (rewardedAdState as? UnityAdLoadState.Ready)?.placementId != effectiveRewardedId
        val interstitialLoadedOther = (interstitialAdState as? UnityAdLoadState.Ready)?.placementId != null &&
            (interstitialAdState as? UnityAdLoadState.Ready)?.placementId != effectiveInterstitialId

        val needRewarded = settings.adsEnabled &&
            (isTestMode || remainingToday > 0) &&
            (rewardedAdState is UnityAdLoadState.Idle || rewardedLoadedOther)
        val needInterstitial = settings.interstitialAdsEnabled &&
            (interstitialAdState is UnityAdLoadState.Idle || interstitialLoadedOther)

        if (needRewarded || needInterstitial) {
            onPreloadAds()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ads_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Daily Rewarded Ads",
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (isTestMode) {
                            "Unity Ads Test Mode — verification only"
                        } else {
                            "Instant wallet credit on Unity ad completion"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                GlassStatusPill(
                    label = if (isTestMode) "TEST MODE" else "UNITY LIVE",
                    statusType = if (isTestMode) "PENDING" else "VERIFIED"
                )
            }
        }

        // Clear Unity Test Mode Indicator Banner (never gives real coins in Test Mode)
        if (isTestMode) {
            item(key = "unity_test_mode_banner", contentType = "notice") {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unity_test_mode_indicator"),
                    accentGlow = colors.statusWarningFg
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        CyanFeatureIconBadge(
                            icon = Icons.Rounded.Warning,
                            contentDescription = "Unity Test Mode active",
                            size = 38.dp,
                            iconSize = 20.dp,
                            tint = colors.statusWarningFg
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "UNITY TEST MODE ACTIVE",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.statusWarningFg
                            )
                            Text(
                                text = "Official Unity test ads are enabled (Game ID $effectiveGameId). Watching test ads verifies playback only and will NOT credit real coins to your wallet. Switch to Production Mode in Admin > Unity Ads when going live.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        if (needsRestart) {
            item(key = "unity_restart_notice", contentType = "notice") {
                GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = CyanHighlight) {
                    Row(verticalAlignment = Alignment.Top) {
                        CyanFeatureIconBadge(
                            icon = Icons.Rounded.Info,
                            contentDescription = "Restart required",
                            size = 36.dp,
                            iconSize = 18.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Unity Ads settings were updated in Admin. Close and reopen the app so Unity Ads SDK re-initializes with the new Game ID / Test Mode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Main Unity Rewarded Ads Gauge Card (BP_Rewarded_Android)
        item(key = "ads_gauge_card", contentType = "gauge") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                elevated = false,
                accentGlow = CyanHighlight
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(176.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 14.dp.toPx()
                            val inset = strokeWidth / 2f
                            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                            drawArc(
                                color = NavyInputSurface,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(CyanGlowStart, CyanBadgeText, CyanGlowEnd, CyanGlowStart)
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$completedToday / $dailyLimit",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 30.sp,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "$remainingToday remaining",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isTestMode) "0 coins (Test Mode)" else "+${settings.rewardPerAd} coins / ad",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isTestMode) colors.statusWarningFg else CyanHighlight
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    val (statusText, statusColor) = when {
                        !settings.adsEnabled ->
                            "Daily rewarded ads are currently paused by admin" to colors.statusNegativeFg
                        !isTestMode && remainingToday == 0 ->
                            "Daily limit complete! Resets automatically at 00:00 UTC" to colors.statusPositiveFg
                        unityInitState is UnitySdkInitState.Initializing ->
                            "Initializing Unity Ads SDK (Game ID ${unityInitState.gameId})..." to colors.textSecondary
                        unityInitState is UnitySdkInitState.Failed ->
                            unityInitState.message to colors.statusNegativeFg
                        rewardedAdState is UnityAdLoadState.Loading ->
                            "Loading Unity Rewarded Ad (${rewardedAdState.placementId})..." to colors.textSecondary
                        rewardedAdState is UnityAdLoadState.Ready ->
                            if (isTestMode) {
                                "Unity Test Rewarded Ad Ready (${rewardedAdState.placementId}) — no real coins credited" to colors.statusWarningFg
                            } else {
                                "Unity Rewarded Ad Ready (${rewardedAdState.placementId}) — watch to completion to earn" to CyanHighlight
                            }
                        rewardedAdState is UnityAdLoadState.Unavailable ->
                            rewardedAdState.reason to colors.statusWarningFg
                        else ->
                            "Tap Reload Unity Ads to load placement $effectiveRewardedId" to colors.textSecondary
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.inputSurface)
                            .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = statusColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    val canWatchRewarded = settings.adsEnabled &&
                        (isTestMode || remainingToday > 0) &&
                        rewardedAdState is UnityAdLoadState.Ready &&
                        activity != null &&
                        !actionBusy

                    GlassPrimaryButton(
                        text = when {
                            !settings.adsEnabled -> "Rewarded Ads Paused"
                            !isTestMode && remainingToday == 0 -> "Daily Limit Reached ($dailyLimit/$dailyLimit)"
                            rewardedAdState is UnityAdLoadState.Loading || unityInitState is UnitySdkInitState.Initializing ->
                                "Loading Unity Rewarded Ad..."
                            rewardedAdState is UnityAdLoadState.Ready ->
                                if (isTestMode) {
                                    "Watch Unity Test Ad (No Coins)"
                                } else {
                                    "Watch Rewarded Ad (+${settings.rewardPerAd} Coins)"
                                }
                            else -> "Unity Rewarded Ad Not Ready"
                        },
                        icon = Icons.Rounded.PlayCircle,
                        loading = rewardedAdState is UnityAdLoadState.Loading ||
                            unityInitState is UnitySdkInitState.Initializing ||
                            actionBusy,
                        enabled = canWatchRewarded,
                        pillShape = true,
                        testTagName = "watch_rewarded_ad_button",
                        onClick = {
                            if (activity != null) {
                                onWatchRewardedAd(activity)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    GlassSecondaryButton(
                        text = "Reload Unity Ads Inventory",
                        icon = Icons.Rounded.Refresh,
                        accentColor = CyanBadgeText,
                        enabled = (settings.adsEnabled || settings.interstitialAdsEnabled) &&
                            rewardedAdState !is UnityAdLoadState.Loading,
                        testTagName = "reload_ad_button",
                        onClick = onPreloadAds,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Unity Interstitial Ad Card (BP_Interstitial_Android)
        if (settings.interstitialAdsEnabled) {
            item(key = "unity_interstitial_card", contentType = "interstitial") {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                CyanFeatureIconBadge(
                                    icon = Icons.Rounded.Slideshow,
                                    contentDescription = "Unity Interstitial Ad",
                                    size = 40.dp,
                                    iconSize = 20.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Unity Interstitial Ad",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "Placement: $effectiveInterstitialId • Display only",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            GlassStatusPill(
                                label = when (interstitialAdState) {
                                    is UnityAdLoadState.Ready -> "READY"
                                    is UnityAdLoadState.Loading -> "LOADING"
                                    is UnityAdLoadState.Unavailable -> "UNAVAILABLE"
                                    UnityAdLoadState.Idle -> "IDLE"
                                },
                                statusType = when (interstitialAdState) {
                                    is UnityAdLoadState.Ready -> "VERIFIED"
                                    is UnityAdLoadState.Loading -> "PENDING"
                                    else -> "REJECTED"
                                }
                            )
                        }

                        if (interstitialAdState is UnityAdLoadState.Unavailable) {
                            Text(
                                text = interstitialAdState.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.statusWarningFg
                            )
                        }

                        GlassSecondaryButton(
                            text = if (interstitialAdState is UnityAdLoadState.Ready) {
                                "Show Unity Interstitial Ad"
                            } else if (interstitialAdState is UnityAdLoadState.Loading) {
                                "Loading Interstitial..."
                            } else {
                                "Interstitial Not Loaded"
                            },
                            icon = Icons.Rounded.Slideshow,
                            accentColor = CyanBadgeText,
                            enabled = interstitialAdState is UnityAdLoadState.Ready && activity != null && !actionBusy,
                            testTagName = "show_interstitial_ad_button",
                            onClick = {
                                if (activity != null) {
                                    onShowInterstitialAd(activity)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Real Unity Banner Ad Placement (BP_Banner_Android)
        if (settings.bannerAdsEnabled) {
            item(key = "unity_banner_slot", contentType = "banner") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "UNITY BANNER ($effectiveBannerId)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.textMuted
                    )
                    UnityBannerAdView(
                        unityAdsManager = unityAdsManager,
                        gameId = effectiveGameId,
                        placementId = effectiveBannerId,
                        testMode = settings.unityTestMode,
                        enabled = settings.bannerAdsEnabled
                    )
                }
            }
        }

        // Instant Unity Reward Verification Transparency Card
        item(key = "ad_security_info", contentType = "info") {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Row(verticalAlignment = Alignment.Top) {
                    CyanFeatureIconBadge(
                        icon = Icons.Rounded.Verified,
                        contentDescription = null,
                        size = 40.dp,
                        iconSize = 20.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Unity Ads Completion Verification",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Real coins are credited strictly inside Unity Ads' COMPLETED callback in Production Mode. Skipped ads, failed ads, and Test Mode ads never add coins. Each daily slot ($todayDateKey) enforces your daily limit and blocks duplicate rewards.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Daily Ad History
        item(key = "ad_history_header", contentType = "section_header") {
            GlassSectionHeader(
                title = "Daily Ad Earning History",
                subtitle = "${adClaims.size} total verified ad sessions"
            )
        }

        if (adClaims.isEmpty()) {
            item(key = "ad_history_empty", contentType = "empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.History,
                    title = "No Completed Ads Yet",
                    message = "Watch a Unity Rewarded Ad to completion in Production Mode to record your first daily earning."
                )
            }
        } else {
            items(adClaims, key = { it.id }, contentType = { "ad_claim" }) { claim ->
                val timeStr = remember(claim.createdAt) {
                    claim.createdAt?.let {
                        SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(it.toDate())
                    } ?: claim.dateKey
                }
                val isVerifiedOrCredited = claim.status == "VERIFIED" || claim.status == "CREDITED"
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(14.dp),
                    accentGlow = if (isVerifiedOrCredited) CyanHighlight else BorderGrey
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Daily Ad #${claim.adIndex}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                GlassStatusPill(
                                    label = claim.status.replace('_', ' '),
                                    statusType = claim.status
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${claim.dateKey} • $timeStr",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Text(
                            text = "+${claim.rewardCoins}",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = if (isVerifiedOrCredited) CyanHighlight else colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}
