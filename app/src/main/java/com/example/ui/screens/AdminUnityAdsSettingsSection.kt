package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ads.UnityConfigTestState
import com.example.data.ads.UnitySdkInitState
import com.example.data.model.AdClaim
import com.example.data.model.AppSettings
import com.example.data.model.DEFAULT_UNITY_BANNER_PLACEMENT_ID
import com.example.data.model.DEFAULT_UNITY_GAME_ID
import com.example.data.model.DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID
import com.example.data.model.DEFAULT_UNITY_REWARDED_PLACEMENT_ID
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
import com.example.ui.theme.BorderBlueSubtle
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.BorderGreyStrong
import com.example.ui.theme.DarkGrey
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedGrey
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.SurfaceGrey

private val UNITY_GAME_ID_PATTERN = Regex("^[0-9]{4,20}$")
private val UNITY_PLACEMENT_PATTERN = Regex("^[A-Za-z0-9_\\-]{2,80}$")

@Composable
fun AdminUnityAdsSettingsSection(
    settings: AppSettings,
    adClaims: List<AdClaim>,
    todayDateKey: String,
    busy: Boolean,
    unityInitState: UnitySdkInitState,
    needsRestartForConfig: Boolean,
    configTestState: UnityConfigTestState,
    onSaveSettings: (AppSettings) -> Unit,
    onTestUnityConfig: (gameId: String, placementId: String, testMode: Boolean) -> Unit,
    onResetTestState: () -> Unit,
    onNotify: (String) -> Unit
) {
    var unityGameId by remember(settings) { mutableStateOf(settings.effectiveUnityGameId()) }
    var rewardedPlacementId by remember(settings) { mutableStateOf(settings.effectiveRewardedPlacementId()) }
    var interstitialPlacementId by remember(settings) { mutableStateOf(settings.effectiveInterstitialPlacementId()) }
    var bannerPlacementId by remember(settings) { mutableStateOf(settings.effectiveBannerPlacementId()) }

    var unityTestMode by remember(settings) { mutableStateOf(settings.unityTestMode) }
    var rewardedEnabled by remember(settings) { mutableStateOf(settings.adsEnabled) }
    var interstitialEnabled by remember(settings) { mutableStateOf(settings.interstitialAdsEnabled) }
    var bannerEnabled by remember(settings) { mutableStateOf(settings.bannerAdsEnabled) }

    var dailyAdLimit by remember(settings) { mutableStateOf(settings.dailyAdLimit.toString()) }
    var rewardPerAd by remember(settings) { mutableStateOf(settings.rewardPerAd.toString()) }
    var adFrequency by remember(settings) { mutableStateOf(settings.adFrequencyMinutes.toString()) }

    val cleanGameId = unityGameId.trim()
    val cleanRewarded = rewardedPlacementId.trim()
    val cleanInterstitial = interstitialPlacementId.trim()
    val cleanBanner = bannerPlacementId.trim()

    val isGameIdValid = UNITY_GAME_ID_PATTERN.matches(cleanGameId)
    val isRewardedValid = UNITY_PLACEMENT_PATTERN.matches(cleanRewarded)
    val isInterstitialValid = UNITY_PLACEMENT_PATTERN.matches(cleanInterstitial)
    val isBannerValid = UNITY_PLACEMENT_PATTERN.matches(cleanBanner)

    val todayClaims = remember(adClaims, todayDateKey) { adClaims.filter { it.dateKey == todayDateKey } }
    val todayVerified = todayClaims.count { it.status == "VERIFIED" || it.status == "CREDITED" }
    val todayCoins = todayClaims.filter { it.status == "VERIFIED" || it.status == "CREDITED" }.sumOf { it.rewardCoins }
    val lifetimeVerified = adClaims.count { it.status == "VERIFIED" || it.status == "CREDITED" }
    val lifetimeCoins = adClaims.filter { it.status == "VERIFIED" || it.status == "CREDITED" }.sumOf { it.rewardCoins }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Live Unity Ads Overview Card
        GlassCard(modifier = Modifier.fillMaxWidth(), elevated = true, accentGlow = ElectricBlue) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Unity Ads SDK Configuration",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = DeepBlack
                        )
                        Text(
                            text = "Project: Max Task • Official Unity Ads Android SDK",
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkGrey
                        )
                    }
                    GlassStatusPill(
                        label = if (unityTestMode) "TEST MODE" else "PRODUCTION",
                        statusType = if (unityTestMode) "PENDING" else "VERIFIED"
                    )
                }

                val sdkBadge = when (unityInitState) {
                    UnitySdkInitState.NotInitialized -> "SDK idle (initializes automatically on Ads screen or test)"
                    is UnitySdkInitState.Initializing -> "Initializing Unity SDK (Game ID ${unityInitState.gameId})..."
                    is UnitySdkInitState.Initialized ->
                        "SDK v${unityInitState.sdkVersion} ready • Game ID ${unityInitState.gameId} • ${if (unityInitState.testMode) "Test Mode" else "Production"}"
                    is UnitySdkInitState.Failed -> "Init failed (${unityInitState.errorCode}): ${unityInitState.message}"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(IceBlueTint)
                        .border(1.dp, BorderBlueSubtle, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = sdkBadge,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = DeepBlack
                    )
                }

                if (needsRestartForConfig) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SoftWhite)
                            .border(1.dp, BorderGreyStrong, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Unity Ads SDK initializes once per app launch. Restart the app after changing Game ID or Test Mode for the live SDK process to pick up the change.",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepBlack
                        )
                    }
                }
            }
        }

        // 2. Unity Ads Stats KPIs
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ad Performance ($todayDateKey)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnityStatTile("Today Ads", "$todayVerified", Modifier.weight(1f))
                    UnityStatTile("Today Coins", "$todayCoins", Modifier.weight(1f))
                    UnityStatTile("Total Ads", "$lifetimeVerified", Modifier.weight(1f))
                    UnityStatTile("Total Coins", "$lifetimeCoins", Modifier.weight(1f))
                }
            }
        }

        // 3. Unity Game ID, Placements & Mode Controls
        GlassCard(modifier = Modifier.fillMaxWidth(), elevated = true, accentGlow = ElectricBlue) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Unity Game ID & Active Placements",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )

                GlassTextField(
                    value = unityGameId,
                    onValueChange = {
                        if (it.all(Char::isDigit)) {
                            unityGameId = it
                            onResetTestState()
                        }
                    },
                    label = "Unity Android Game ID (default: $DEFAULT_UNITY_GAME_ID)",
                    testTagName = "admin_unity_game_id_input"
                )
                if (!isGameIdValid) {
                    Text(
                        text = "Enter a valid numeric Unity Game ID (4–20 digits).",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepBlack
                    )
                }

                GlassTextField(
                    value = rewardedPlacementId,
                    onValueChange = {
                        rewardedPlacementId = it
                        onResetTestState()
                    },
                    label = "Rewarded Placement ID (default: $DEFAULT_UNITY_REWARDED_PLACEMENT_ID)",
                    testTagName = "admin_unity_rewarded_input"
                )

                GlassTextField(
                    value = interstitialPlacementId,
                    onValueChange = {
                        interstitialPlacementId = it
                        onResetTestState()
                    },
                    label = "Interstitial Placement ID (default: $DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID)",
                    testTagName = "admin_unity_interstitial_input"
                )

                GlassTextField(
                    value = bannerPlacementId,
                    onValueChange = {
                        bannerPlacementId = it
                        onResetTestState()
                    },
                    label = "Banner Placement ID (default: $DEFAULT_UNITY_BANNER_PLACEMENT_ID)",
                    testTagName = "admin_unity_banner_input"
                )

                // Unity Test Mode Toggle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (unityTestMode) SoftWhite else IceBlueTint)
                        .border(1.dp, if (unityTestMode) BorderGreyStrong else BorderBlueSubtle, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        UnityToggleRow(
                            label = "Unity Test Mode",
                            checked = unityTestMode,
                            testTagName = "admin_unity_test_mode_switch",
                            onCheckedChange = {
                                unityTestMode = it
                                onResetTestState()
                            }
                        )
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = if (unityTestMode) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (unityTestMode) DeepBlack else ElectricBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (unityTestMode) {
                                    "Test Mode ON: Serves official Unity test ads. Users will NOT receive real wallet coins from test ads."
                                } else {
                                    "Production Mode ON: Serves live Unity ads and credits real coins on COMPLETED rewarded callbacks."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = DarkGrey
                            )
                        }
                    }
                }

                // Placement Enable / Disable Toggles
                Text(
                    text = "Placement Controls",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )

                UnityToggleRow(
                    label = "Enable Rewarded Ads ($cleanRewarded)",
                    checked = rewardedEnabled,
                    testTagName = "admin_unity_rewarded_toggle",
                    onCheckedChange = { rewardedEnabled = it }
                )
                UnityToggleRow(
                    label = "Enable Interstitial Ads ($cleanInterstitial)",
                    checked = interstitialEnabled,
                    testTagName = "admin_unity_interstitial_toggle",
                    onCheckedChange = { interstitialEnabled = it }
                )
                UnityToggleRow(
                    label = "Enable Banner Ads ($cleanBanner)",
                    checked = bannerEnabled,
                    testTagName = "admin_unity_banner_toggle",
                    onCheckedChange = { bannerEnabled = it }
                )

                // Daily Limit & Reward Economy
                Text(
                    text = "Rewarded Ad Limits & Coins",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextField(
                        value = dailyAdLimit,
                        onValueChange = { if (it.all(Char::isDigit)) dailyAdLimit = it },
                        label = "Daily Ad Limit",
                        modifier = Modifier.weight(1f),
                        testTagName = "admin_unity_daily_limit_input"
                    )
                    GlassTextField(
                        value = rewardPerAd,
                        onValueChange = { if (it.all(Char::isDigit)) rewardPerAd = it },
                        label = "Coins / Ad",
                        modifier = Modifier.weight(1f),
                        testTagName = "admin_unity_reward_per_ad_input"
                    )
                    GlassTextField(
                        value = adFrequency,
                        onValueChange = { if (it.all(Char::isDigit)) adFrequency = it },
                        label = "Freq (min)",
                        modifier = Modifier.weight(0.9f),
                        testTagName = "admin_unity_freq_input"
                    )
                }

                // Save Button
                GlassPrimaryButton(
                    text = "Save Unity Settings",
                    icon = Icons.Rounded.Save,
                    loading = busy,
                    enabled = !busy && isGameIdValid && isRewardedValid && isInterstitialValid && isBannerValid,
                    testTagName = "admin_save_unity_settings_button",
                    onClick = {
                        val parsedLimit = (dailyAdLimit.toLongOrNull() ?: settings.dailyAdLimit).coerceIn(1L, 100L)
                        val parsedReward = (rewardPerAd.toLongOrNull() ?: settings.rewardPerAd).coerceIn(1L, 5000L)
                        val parsedFreq = (adFrequency.toLongOrNull() ?: settings.adFrequencyMinutes).coerceIn(0L, 1440L)
                        onSaveSettings(
                            settings.copy(
                                unityGameId = cleanGameId,
                                unityRewardedPlacementId = cleanRewarded,
                                unityInterstitialPlacementId = cleanInterstitial,
                                unityBannerPlacementId = cleanBanner,
                                unityTestMode = unityTestMode,
                                adsEnabled = rewardedEnabled,
                                interstitialAdsEnabled = interstitialEnabled,
                                bannerAdsEnabled = bannerEnabled,
                                dailyAdLimit = parsedLimit,
                                rewardPerAd = parsedReward,
                                adFrequencyMinutes = parsedFreq
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Restore Official Max Task Defaults
                GlassSecondaryButton(
                    text = "Restore Max Task Unity Defaults",
                    icon = Icons.Rounded.Restore,
                    accentColor = DarkGrey,
                    enabled = !busy,
                    testTagName = "admin_restore_unity_defaults_button",
                    onClick = {
                        unityGameId = DEFAULT_UNITY_GAME_ID
                        rewardedPlacementId = DEFAULT_UNITY_REWARDED_PLACEMENT_ID
                        interstitialPlacementId = DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID
                        bannerPlacementId = DEFAULT_UNITY_BANNER_PLACEMENT_ID
                        onResetTestState()
                        onNotify("Restored Max Task Unity defaults — tap Save Unity Settings to apply.")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 4. Live Unity Ads SDK Diagnostic (no fake success, no coin credits)
        GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = BorderGrey) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Unity Ads SDK Load Diagnostic",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )
                Text(
                    text = "Verifies live Unity SDK initialization and UnityAds.load() for Rewarded placement \"$cleanRewarded\" without displaying an ad or awarding coins.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )

                GlassSecondaryButton(
                    text = if (configTestState is UnityConfigTestState.Testing) {
                        "Testing Unity Placement..."
                    } else {
                        "Test Unity Rewarded Load"
                    },
                    icon = Icons.Rounded.Science,
                    accentColor = ElectricBlue,
                    enabled = configTestState !is UnityConfigTestState.Testing && isGameIdValid && isRewardedValid,
                    testTagName = "admin_test_unity_config_button",
                    onClick = {
                        onTestUnityConfig(cleanGameId, cleanRewarded, unityTestMode)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                when (configTestState) {
                    UnityConfigTestState.Idle -> Unit
                    is UnityConfigTestState.Testing -> {
                        Text(
                            text = "Initializing Game ID ${configTestState.gameId} & loading ${configTestState.placementId}...",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricBlue
                        )
                    }
                    is UnityConfigTestState.Success -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(IceBlueTint)
                                .border(1.dp, BorderBlueSubtle, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ElectricBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Unity SDK v${configTestState.sdkVersion} loaded placement \"${configTestState.placementId}\" successfully (Game ID ${configTestState.gameId}, ${if (configTestState.testMode) "Test Mode" else "Production"}).",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = DeepBlack
                            )
                        }
                    }
                    is UnityConfigTestState.Failed -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SoftWhite)
                                .border(1.dp, BorderGreyStrong, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = DeepBlack,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Unity SDK diagnostic failed (${configTestState.errorCode}): ${configTestState.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = DeepBlack
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnityToggleRow(
    label: String,
    checked: Boolean,
    testTagName: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = DeepBlack,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTagName),
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = ElectricBlue,
                uncheckedThumbColor = PureWhite,
                uncheckedTrackColor = SurfaceGrey,
                uncheckedBorderColor = BorderGreyStrong
            )
        )
    }
}

@Composable
private fun UnityStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SoftWhite)
            .border(1.dp, BorderGrey, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = ElectricBlue
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MutedGrey
        )
    }
}
