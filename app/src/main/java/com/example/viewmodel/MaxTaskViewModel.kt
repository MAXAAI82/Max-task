package com.example.viewmodel

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ads.UnityAdLoadState
import com.example.data.ads.UnityAdsManager
import com.example.data.ads.UnitySdkInitState
import com.example.data.model.AdClaim
import com.example.data.model.Announcement
import com.example.data.model.AppSettings
import com.example.data.model.PayoutTier
import com.example.data.model.PromoBanner
import com.example.data.model.RedeemRedemption
import com.example.data.model.ReferralRecord
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UiState
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.repository.MaxTaskRepository
import com.example.data.repository.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface WalletSuccessEvent {
    data class CodeRedeemed(val code: String, val rewardCoins: Long) : WalletSuccessEvent
    data class WithdrawalSubmitted(val upiId: String, val amountCoins: Long) : WalletSuccessEvent
    data class PayoutSubmitted(
        val type: String,
        val tierLabel: String,
        val coins: Long,
        val destination: String
    ) : WalletSuccessEvent
}

class MaxTaskViewModel(
    private val repository: MaxTaskRepository,
    val currentUserId: String,
    val adManager: UnityAdsManager
) : ViewModel() {

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorToast = MutableStateFlow<String?>(null)
    val errorToast: StateFlow<String?> = _errorToast.asStateFlow()

    private val _actionBusy = MutableStateFlow(false)
    val actionBusy: StateFlow<Boolean> = _actionBusy.asStateFlow()

    private val _walletSuccessEvent = MutableStateFlow<WalletSuccessEvent?>(null)
    val walletSuccessEvent: StateFlow<WalletSuccessEvent?> = _walletSuccessEvent.asStateFlow()

    val unityInitState: StateFlow<UnitySdkInitState> = adManager.initState
    val rewardedAdState: StateFlow<UnityAdLoadState> = adManager.rewardedState
    val interstitialAdState: StateFlow<UnityAdLoadState> = adManager.interstitialState

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toSafeUiState("Failed to load profile")

    val settingsState: StateFlow<UiState<AppSettings>> =
        repository.observeAppSettings(currentUserId).toSafeUiState("Failed to load app settings")

    val tasksState: StateFlow<UiState<List<TaskItem>>> =
        repository.observeActiveTasks(currentUserId).toSafeUiState("Failed to load tasks")

    val submissionsState: StateFlow<UiState<List<TaskSubmission>>> =
        repository.observeUserSubmissions(currentUserId).toSafeUiState("Failed to load task submissions")

    val adClaimsState: StateFlow<UiState<List<AdClaim>>> =
        repository.observeUserAdClaims(currentUserId).toSafeUiState("Failed to load daily ads")

    val referralsState: StateFlow<UiState<List<ReferralRecord>>> =
        repository.observeUserReferrals(currentUserId).toSafeUiState("Failed to load referrals")

    val myReferralClaimState: StateFlow<UiState<ReferralRecord?>> =
        repository.observeMyReferralClaim(currentUserId).toSafeUiState("Failed to load referral status")

    val withdrawalsState: StateFlow<UiState<List<WithdrawalRequest>>> =
        repository.observeUserWithdrawals(currentUserId).toSafeUiState("Failed to load withdrawals")

    val transactionsState: StateFlow<UiState<List<WalletTransaction>>> =
        repository.observeUserTransactions(currentUserId).toSafeUiState("Failed to load transactions")

    val redemptionsState: StateFlow<UiState<List<RedeemRedemption>>> =
        repository.observeUserRedemptions(currentUserId).toSafeUiState("Failed to load redeem history")

    val bannersState: StateFlow<UiState<List<PromoBanner>>> =
        repository.observeActiveBanners(currentUserId).toSafeUiState("Failed to load banners")

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        repository.observeActiveAnnouncements(currentUserId).toSafeUiState("Failed to load announcements")

    val notificationsState: StateFlow<UiState<List<UserNotification>>> =
        repository.observeUserNotifications(currentUserId).toSafeUiState("Failed to load notifications")

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfileExists()
            result.onFailure { err ->
                val message = friendlyFirestoreMessage(
                    err,
                    "Signed in, but could not sync your profile with Firestore."
                )
                _statusBanner.value = message
                _errorToast.value = message
            }
        }
    }

    fun todayDateKey(): String = repository.currentDateKeyUtc()

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun clearErrorToast() {
        _errorToast.value = null
    }

    fun clearWalletSuccessEvent() {
        _walletSuccessEvent.value = null
    }

    fun showMessage(message: String) {
        _statusBanner.value = message
    }

    fun preloadUnityAds(context: Context) {
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        val gameId = settings.effectiveUnityGameId()
        val testMode = settings.unityTestMode

        if (settings.adsEnabled) {
            adManager.loadRewardedAd(
                context = context,
                gameId = gameId,
                placementId = settings.effectiveRewardedPlacementId(),
                testMode = testMode
            )
        }
        if (settings.interstitialAdsEnabled) {
            adManager.loadInterstitialAd(
                context = context,
                gameId = gameId,
                placementId = settings.effectiveInterstitialPlacementId(),
                testMode = testMode
            )
        }
    }

    fun watchRewardedAd(activity: Activity) {
        val profile = (profileState.value as? UiState.Success)?.data
        if (profile?.accountBlocked == true) {
            _statusBanner.value = "Account restricted. Contact support."
            return
        }
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (!settings.adsEnabled) {
            _statusBanner.value = "Daily rewarded ads are currently paused by admin."
            return
        }
        val today = todayDateKey()
        val todayCount = (adClaimsState.value as? UiState.Success)?.data
            ?.count { it.dateKey == today } ?: 0
        if (!settings.unityTestMode && todayCount >= settings.dailyAdLimit) {
            _statusBanner.value = "Daily ad limit reached (${settings.dailyAdLimit}/${settings.dailyAdLimit}). Resets at midnight UTC."
            return
        }

        adManager.showRewardedAd(
            activity = activity,
            placementId = settings.effectiveRewardedPlacementId(),
            onCompletedReward = { placementId, servedInTestMode ->
                if (settings.unityTestMode || servedInTestMode) {
                    val testMsg = "Unity Test Ad completed — Test Mode is ON, so no real wallet coins were credited."
                    _statusBanner.value = testMsg
                    _errorToast.value = testMsg
                    preloadUnityAds(activity)
                    return@showRewardedAd
                }
                viewModelScope.launch {
                    _actionBusy.value = true
                    val result = repository.recordVerifiedAdCompletion(
                        placementId = placementId,
                        settings = settings,
                        completedTodayCount = todayCount
                    )
                    _actionBusy.value = false
                    result.onSuccess { claim ->
                        val creditMsg = "+${claim.rewardCoins} Coins credited to your wallet!"
                        _statusBanner.value = creditMsg
                        _errorToast.value = creditMsg
                        preloadUnityAds(activity)
                    }.onFailure { err ->
                        val errMsg = friendlyFirestoreMessage(err, "Could not credit Unity ad reward.")
                        _statusBanner.value = errMsg
                        _errorToast.value = errMsg
                        preloadUnityAds(activity)
                    }
                }
            },
            onSkipped = {
                _statusBanner.value = "Ad skipped before completion — watch the full Unity Rewarded Ad to earn coins."
                preloadUnityAds(activity)
            },
            onFailedToShow = { reason ->
                _statusBanner.value = reason
                preloadUnityAds(activity)
            }
        )
    }

    fun showInterstitialAd(activity: Activity) {
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (!settings.interstitialAdsEnabled) {
            _statusBanner.value = "Unity Interstitial Ads are disabled in Admin settings."
            return
        }
        adManager.showInterstitialAd(
            activity = activity,
            placementId = settings.effectiveInterstitialPlacementId(),
            onClosed = {
                _statusBanner.value = "Unity Interstitial Ad closed."
                preloadUnityAds(activity)
            },
            onFailedToShow = { reason ->
                _statusBanner.value = reason
                preloadUnityAds(activity)
            }
        )
    }

    fun submitTask(task: TaskItem, proofText: String, proofUrl: String?) {
        val profile = (profileState.value as? UiState.Success)?.data
        if (profile == null) {
            _statusBanner.value = "Profile still loading. Please retry."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.submitTaskProof(task, profile, proofText, proofUrl)
            _actionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Proof submitted for \"${task.title}\" — awaiting admin review."
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Task submission failed.")
            }
        }
    }

    fun applyReferralCode(code: String) {
        val profile = (profileState.value as? UiState.Success)?.data
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (profile == null) {
            _statusBanner.value = "Profile still loading. Please retry."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.applyReferralCode(code, profile, settings)
            _actionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Referral code applied! Bonus will credit after verification."
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Could not apply referral code.")
            }
        }
    }

    fun redeemCode(codeInput: String) {
        val profile = (profileState.value as? UiState.Success)?.data
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (profile == null) {
            _statusBanner.value = "Profile still loading. Please retry."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.redeemCode(codeInput, profile, settings)
            _actionBusy.value = false
            result.onSuccess { record ->
                _walletSuccessEvent.value = WalletSuccessEvent.CodeRedeemed(
                    code = record.code,
                    rewardCoins = record.rewardCoins
                )
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Redeem code could not be verified.")
            }
        }
    }

    fun requestWithdrawal(upiId: String, amountText: String) {
        val profile = (profileState.value as? UiState.Success)?.data
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (profile == null) {
            _statusBanner.value = "Profile still loading. Please retry."
            return
        }
        val amount = amountText.trim().toLongOrNull()
        if (amount == null || amount <= 0L) {
            _statusBanner.value = "Enter a valid coin amount to withdraw."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.requestWithdrawal(upiId, amount, profile, settings)
            _actionBusy.value = false
            result.onSuccess { req ->
                _walletSuccessEvent.value = WalletSuccessEvent.WithdrawalSubmitted(
                    upiId = req.upiId,
                    amountCoins = req.amountCoins
                )
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Withdrawal request failed.")
            }
        }
    }

    fun requestPayoutTier(tier: PayoutTier, upiId: String?, deliveryContact: String?) {
        val profile = (profileState.value as? UiState.Success)?.data
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (profile == null) {
            _statusBanner.value = "Profile still loading. Please retry."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.requestPayoutTier(
                tier = tier,
                upiIdInput = upiId,
                deliveryContactInput = deliveryContact,
                profile = profile,
                settings = settings
            )
            _actionBusy.value = false
            result.onSuccess { req ->
                val destination = if (req.isRedeemCode) req.deliveryContact.orEmpty() else req.upiId
                _walletSuccessEvent.value = WalletSuccessEvent.PayoutSubmitted(
                    type = req.type,
                    tierLabel = req.tierLabel,
                    coins = req.effectiveCoins,
                    destination = destination
                )
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Payout request failed.")
            }
        }
    }

    fun updateDisplayName(newName: String) {
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.updateDisplayName(newName)
            _actionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Profile display name updated."
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Failed to update display name.")
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    /**
     * Two-tier Flow error unwrapping: preserves true coroutine CancellationException
     * while unwrapping Firestore snapshot cancellation into UiState.Error.
     */
    private fun <T> Flow<T>.toSafeUiState(fallbackError: String): StateFlow<UiState<T>> {
        return map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError, fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )
    }

    private companion object {
        const val TAG = "MaxTaskVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
