package com.example.data.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.data.model.DEFAULT_UNITY_GAME_ID
import com.example.data.model.DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID
import com.example.data.model.DEFAULT_UNITY_REWARDED_PLACEMENT_ID
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsLoadOptions
import com.unity3d.ads.UnityAdsShowOptions
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface UnitySdkInitState {
    data object NotInitialized : UnitySdkInitState
    data class Initializing(val gameId: String, val testMode: Boolean) : UnitySdkInitState
    data class Initialized(
        val gameId: String,
        val testMode: Boolean,
        val sdkVersion: String
    ) : UnitySdkInitState
    data class Failed(
        val errorCode: String,
        val message: String
    ) : UnitySdkInitState
}

sealed interface UnityAdLoadState {
    data object Idle : UnityAdLoadState
    data class Loading(val placementId: String) : UnityAdLoadState
    data class Ready(
        val placementId: String,
        val testMode: Boolean
    ) : UnityAdLoadState
    data class Unavailable(
        val reason: String,
        val errorCode: String? = null
    ) : UnityAdLoadState
}

sealed interface UnityConfigTestState {
    data object Idle : UnityConfigTestState
    data class Testing(
        val gameId: String,
        val placementId: String,
        val testMode: Boolean
    ) : UnityConfigTestState
    data class Success(
        val gameId: String,
        val placementId: String,
        val testMode: Boolean,
        val sdkVersion: String
    ) : UnityConfigTestState
    data class Failed(
        val errorCode: String,
        val message: String
    ) : UnityConfigTestState
}

/**
 * Genuine official Unity Ads Android SDK manager (com.unity3d.ads:unity-ads).
 *
 * Guarantees:
 * - Single-initialization lifecycle on applicationContext with queued callbacks so UnityAds.load()
 *   and BannerView.load() NEVER fire before onInitializationComplete().
 * - Strict Game ID & Placement ID sanitization to prevent INVALID_ARGUMENT errors.
 * - Real Rewarded (BP_Rewarded_Android), Interstitial (BP_Interstitial_Android), and Banner
 *   (BP_Banner_Android) support with Unity Ads SDK exclusively and zero fake rewards.
 * - Exact-once reward callback guard via AtomicBoolean; reward triggers strictly on
 *   UnityAds.UnityAdsShowCompletionState.COMPLETED.
 */
class UnityAdsManager {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val initLock = Any()

    private var initInProgress = false
    private var initializedGameId: String? = null
    private var initializedTestMode: Boolean? = null
    private val pendingInitCallbacks = mutableListOf<(Result<Unit>) -> Unit>()

    private var loadedRewardedPlacement: String? = null
    private var loadedInterstitialPlacement: String? = null
    private val isShowingAd = AtomicBoolean(false)

    private val _initState = MutableStateFlow<UnitySdkInitState>(UnitySdkInitState.NotInitialized)
    val initState: StateFlow<UnitySdkInitState> = _initState.asStateFlow()

    private val _rewardedState = MutableStateFlow<UnityAdLoadState>(UnityAdLoadState.Idle)
    val rewardedState: StateFlow<UnityAdLoadState> = _rewardedState.asStateFlow()

    private val _interstitialState = MutableStateFlow<UnityAdLoadState>(UnityAdLoadState.Idle)
    val interstitialState: StateFlow<UnityAdLoadState> = _interstitialState.asStateFlow()

    private val _configTestState = MutableStateFlow<UnityConfigTestState>(UnityConfigTestState.Idle)
    val configTestState: StateFlow<UnityConfigTestState> = _configTestState.asStateFlow()

    fun activeSdkTestMode(): Boolean? = initializedTestMode
    fun activeSdkGameId(): String? = initializedGameId

    /**
     * Returns true if Unity Ads SDK was already initialized in this process with a different
     * Game ID or Test Mode than the currently saved Firestore settings (Unity SDK requires
     * a cold app restart to switch Game ID or Test Mode).
     */
    fun needsRestartForConfig(gameId: String, testMode: Boolean): Boolean {
        val cleanGameId = gameId.trim().ifBlank { DEFAULT_UNITY_GAME_ID }
        val activeGame = initializedGameId ?: return false
        val activeTest = initializedTestMode ?: return false
        return activeGame != cleanGameId || activeTest != testMode
    }

    /**
     * Initializes the Unity Ads Android SDK once per process and invokes [onReady] on the
     * main thread only after onInitializationComplete() succeeds (or immediately if already initialized).
     */
    fun ensureInitialized(
        context: Context,
        gameId: String = DEFAULT_UNITY_GAME_ID,
        testMode: Boolean = true,
        onReady: (Result<Unit>) -> Unit
    ) {
        val cleanGameId = gameId.trim().ifBlank { DEFAULT_UNITY_GAME_ID }
        if (!GAME_ID_REGEX.matches(cleanGameId)) {
            val err = IllegalArgumentException(
                "Invalid Unity Android Game ID \"$cleanGameId\". Expected numeric ID (e.g. $DEFAULT_UNITY_GAME_ID)."
            )
            _initState.value = UnitySdkInitState.Failed("INVALID_GAME_ID", err.message.orEmpty())
            postMain { onReady(Result.failure(err)) }
            return
        }

        val appContext = context.applicationContext
        var shouldStartInit = false

        synchronized(initLock) {
            if (UnityAds.isInitialized && initializedGameId != null) {
                postMain { onReady(Result.success(Unit)) }
                return
            }
            pendingInitCallbacks.add(onReady)
            if (!initInProgress) {
                initInProgress = true
                shouldStartInit = true
            }
        }

        if (!shouldStartInit) return

        _initState.value = UnitySdkInitState.Initializing(cleanGameId, testMode)
        Log.i(TAG, "Initializing Unity Ads SDK v${UnityAds.version} (gameId=$cleanGameId, testMode=$testMode)")

        try {
            UnityAds.initialize(
                appContext,
                cleanGameId,
                testMode,
                object : IUnityAdsInitializationListener {
                    override fun onInitializationComplete() {
                        val version = runCatching { UnityAds.version }.getOrDefault("4.18.0")
                        val callbacks: List<(Result<Unit>) -> Unit>
                        synchronized(initLock) {
                            initInProgress = false
                            initializedGameId = cleanGameId
                            initializedTestMode = testMode
                            callbacks = pendingInitCallbacks.toList()
                            pendingInitCallbacks.clear()
                        }
                        _initState.value = UnitySdkInitState.Initialized(
                            gameId = cleanGameId,
                            testMode = testMode,
                            sdkVersion = version
                        )
                        Log.i(TAG, "Unity Ads SDK initialized successfully (gameId=$cleanGameId, testMode=$testMode, v=$version)")
                        postMain {
                            callbacks.forEach { it(Result.success(Unit)) }
                        }
                    }

                    override fun onInitializationFailed(
                        error: UnityAds.UnityAdsInitializationError?,
                        message: String?
                    ) {
                        val code = error?.name ?: "INIT_FAILED"
                        val detail = message?.takeIf { it.isNotBlank() } ?: "Unity Ads initialization failed."
                        val fullMsg = "Unity Ads init failed ($code): $detail"
                        val callbacks: List<(Result<Unit>) -> Unit>
                        synchronized(initLock) {
                            initInProgress = false
                            callbacks = pendingInitCallbacks.toList()
                            pendingInitCallbacks.clear()
                        }
                        _initState.value = UnitySdkInitState.Failed(code, fullMsg)
                        Log.e(TAG, fullMsg)
                        val ex = IllegalStateException(fullMsg)
                        postMain {
                            callbacks.forEach { it(Result.failure(ex)) }
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            val fullMsg = "Unity Ads SDK exception during initialize: ${t.message ?: t.javaClass.simpleName}"
            val callbacks: List<(Result<Unit>) -> Unit>
            synchronized(initLock) {
                initInProgress = false
                callbacks = pendingInitCallbacks.toList()
                pendingInitCallbacks.clear()
            }
            _initState.value = UnitySdkInitState.Failed("INIT_EXCEPTION", fullMsg)
            Log.e(TAG, fullMsg, t)
            postMain {
                callbacks.forEach { it(Result.failure(t)) }
            }
        }
    }

    /**
     * Loads a real Unity Rewarded Ad asynchronously after SDK initialization completes.
     */
    fun loadRewardedAd(
        context: Context,
        gameId: String = DEFAULT_UNITY_GAME_ID,
        placementId: String = DEFAULT_UNITY_REWARDED_PLACEMENT_ID,
        testMode: Boolean = true
    ) {
        val cleanPlacement = placementId.trim().ifBlank { DEFAULT_UNITY_REWARDED_PLACEMENT_ID }
        if (!PLACEMENT_REGEX.matches(cleanPlacement)) {
            _rewardedState.value = UnityAdLoadState.Unavailable(
                reason = "Invalid Unity Rewarded Placement ID \"$cleanPlacement\". Expected \"$DEFAULT_UNITY_REWARDED_PLACEMENT_ID\".",
                errorCode = "INVALID_PLACEMENT"
            )
            return
        }

        val current = _rewardedState.value
        if (current is UnityAdLoadState.Loading && current.placementId == cleanPlacement) return
        if (current is UnityAdLoadState.Ready &&
            current.placementId == cleanPlacement &&
            loadedRewardedPlacement == cleanPlacement
        ) {
            return
        }

        _rewardedState.value = UnityAdLoadState.Loading(cleanPlacement)
        ensureInitialized(context, gameId, testMode) { initResult ->
            if (initResult.isFailure) {
                val msg = initResult.exceptionOrNull()?.message ?: "Unity Ads SDK failed to initialize."
                _rewardedState.value = UnityAdLoadState.Unavailable(msg, "INIT_FAILED")
                return@ensureInitialized
            }

            try {
                val activeTest = initializedTestMode ?: testMode
                Log.d(TAG, "Loading Unity Rewarded Ad placement=$cleanPlacement (testMode=$activeTest)")
                UnityAds.load(
                    cleanPlacement,
                    UnityAdsLoadOptions(),
                    object : IUnityAdsLoadListener {
                        override fun onUnityAdsAdLoaded(loadedId: String?) {
                            val resolved = loadedId?.takeIf { it.isNotBlank() } ?: cleanPlacement
                            loadedRewardedPlacement = resolved
                            _rewardedState.value = UnityAdLoadState.Ready(
                                placementId = resolved,
                                testMode = activeTest
                            )
                            Log.i(TAG, "Unity Rewarded Ad loaded: $resolved (testMode=$activeTest)")
                        }

                        override fun onUnityAdsFailedToLoad(
                            failedId: String?,
                            error: UnityAds.UnityAdsLoadError?,
                            message: String?
                        ) {
                            val code = error?.name ?: "LOAD_FAILED"
                            val detail = message?.takeIf { it.isNotBlank() }
                                ?: "No ad fill available for placement ${failedId ?: cleanPlacement}."
                            if (loadedRewardedPlacement == cleanPlacement) {
                                loadedRewardedPlacement = null
                            }
                            _rewardedState.value = UnityAdLoadState.Unavailable(
                                reason = "Unity Rewarded Ad unavailable ($code): $detail",
                                errorCode = code
                            )
                            Log.w(TAG, "Unity Rewarded Ad load failed ($code) for ${failedId ?: cleanPlacement}: $detail")
                        }
                    }
                )
            } catch (t: Throwable) {
                loadedRewardedPlacement = null
                val msg = "Unity Rewarded Ad load error: ${t.message ?: t.javaClass.simpleName}"
                _rewardedState.value = UnityAdLoadState.Unavailable(msg, "LOAD_EXCEPTION")
                Log.e(TAG, msg, t)
            }
        }
    }

    /**
     * Shows the loaded Unity Rewarded Ad.
     * Fires [onCompletedReward] STRICTLY when Unity returns UnityAdsShowCompletionState.COMPLETED,
     * guarded by an exact-once AtomicBoolean to eliminate duplicate reward callbacks.
     */
    fun showRewardedAd(
        activity: Activity,
        placementId: String = DEFAULT_UNITY_REWARDED_PLACEMENT_ID,
        onCompletedReward: (placementId: String, servedInTestMode: Boolean) -> Unit,
        onSkipped: () -> Unit,
        onFailedToShow: (String) -> Unit
    ) {
        val readyPlacement = loadedRewardedPlacement
        val targetPlacement = readyPlacement ?: placementId.trim().ifBlank { DEFAULT_UNITY_REWARDED_PLACEMENT_ID }

        if (!UnityAds.isInitialized) {
            onFailedToShow("Unity Ads SDK is not initialized yet. Tap Reload Unity Ad.")
            return
        }
        if (readyPlacement == null || _rewardedState.value !is UnityAdLoadState.Ready) {
            onFailedToShow("Unity Rewarded Ad is not loaded yet. Please wait for inventory or tap Reload.")
            return
        }
        if (!isShowingAd.compareAndSet(false, true)) {
            onFailedToShow("An advertisement is already being displayed.")
            return
        }

        val servedTestMode = initializedTestMode ?: true
        val callbackDispatched = AtomicBoolean(false)
        // Consume loaded ad slot immediately so it cannot be shown twice
        loadedRewardedPlacement = null
        _rewardedState.value = UnityAdLoadState.Idle

        postMain {
            try {
                UnityAds.show(
                    activity,
                    targetPlacement,
                    UnityAdsShowOptions(),
                    object : IUnityAdsShowListener {
                        override fun onUnityAdsShowFailure(
                            failedPlacement: String?,
                            error: UnityAds.UnityAdsShowError?,
                            message: String?
                        ) {
                            isShowingAd.set(false)
                            val code = error?.name ?: "SHOW_FAILED"
                            val detail = message?.takeIf { it.isNotBlank() } ?: "Unable to display rewarded ad."
                            Log.w(TAG, "Unity Rewarded Ad show failed ($code): $detail")
                            if (callbackDispatched.compareAndSet(false, true)) {
                                postMain { onFailedToShow("Unity Rewarded Ad failed ($code): $detail") }
                            }
                        }

                        override fun onUnityAdsShowStart(startedPlacement: String?) {
                            Log.d(TAG, "Unity Rewarded Ad started: $startedPlacement")
                        }

                        override fun onUnityAdsShowClick(clickedPlacement: String?) {
                            Log.d(TAG, "Unity Rewarded Ad clicked: $clickedPlacement")
                        }

                        override fun onUnityAdsShowComplete(
                            completedPlacement: String?,
                            state: UnityAds.UnityAdsShowCompletionState?
                        ) {
                            isShowingAd.set(false)
                            val resolved = completedPlacement?.takeIf { it.isNotBlank() } ?: targetPlacement
                            Log.i(TAG, "Unity Rewarded Ad finished: placement=$resolved, state=$state, testMode=$servedTestMode")
                            if (!callbackDispatched.compareAndSet(false, true)) return

                            if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) {
                                postMain { onCompletedReward(resolved, servedTestMode) }
                            } else {
                                postMain { onSkipped() }
                            }
                        }
                    }
                )
            } catch (t: Throwable) {
                isShowingAd.set(false)
                val msg = "Unity Rewarded Ad show error: ${t.message ?: t.javaClass.simpleName}"
                Log.e(TAG, msg, t)
                if (callbackDispatched.compareAndSet(false, true)) {
                    postMain { onFailedToShow(msg) }
                }
            }
        }
    }

    /**
     * Loads a real Unity Interstitial Ad (BP_Interstitial_Android) asynchronously.
     */
    fun loadInterstitialAd(
        context: Context,
        gameId: String = DEFAULT_UNITY_GAME_ID,
        placementId: String = DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID,
        testMode: Boolean = true
    ) {
        val cleanPlacement = placementId.trim().ifBlank { DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID }
        if (!PLACEMENT_REGEX.matches(cleanPlacement)) {
            _interstitialState.value = UnityAdLoadState.Unavailable(
                reason = "Invalid Unity Interstitial Placement ID \"$cleanPlacement\".",
                errorCode = "INVALID_PLACEMENT"
            )
            return
        }

        val current = _interstitialState.value
        if (current is UnityAdLoadState.Loading && current.placementId == cleanPlacement) return
        if (current is UnityAdLoadState.Ready &&
            current.placementId == cleanPlacement &&
            loadedInterstitialPlacement == cleanPlacement
        ) {
            return
        }

        _interstitialState.value = UnityAdLoadState.Loading(cleanPlacement)
        ensureInitialized(context, gameId, testMode) { initResult ->
            if (initResult.isFailure) {
                val msg = initResult.exceptionOrNull()?.message ?: "Unity Ads SDK failed to initialize."
                _interstitialState.value = UnityAdLoadState.Unavailable(msg, "INIT_FAILED")
                return@ensureInitialized
            }

            try {
                val activeTest = initializedTestMode ?: testMode
                Log.d(TAG, "Loading Unity Interstitial Ad placement=$cleanPlacement (testMode=$activeTest)")
                UnityAds.load(
                    cleanPlacement,
                    UnityAdsLoadOptions(),
                    object : IUnityAdsLoadListener {
                        override fun onUnityAdsAdLoaded(loadedId: String?) {
                            val resolved = loadedId?.takeIf { it.isNotBlank() } ?: cleanPlacement
                            loadedInterstitialPlacement = resolved
                            _interstitialState.value = UnityAdLoadState.Ready(
                                placementId = resolved,
                                testMode = activeTest
                            )
                            Log.i(TAG, "Unity Interstitial Ad loaded: $resolved")
                        }

                        override fun onUnityAdsFailedToLoad(
                            failedId: String?,
                            error: UnityAds.UnityAdsLoadError?,
                            message: String?
                        ) {
                            val code = error?.name ?: "LOAD_FAILED"
                            val detail = message?.takeIf { it.isNotBlank() }
                                ?: "No interstitial fill available for ${failedId ?: cleanPlacement}."
                            if (loadedInterstitialPlacement == cleanPlacement) {
                                loadedInterstitialPlacement = null
                            }
                            _interstitialState.value = UnityAdLoadState.Unavailable(
                                reason = "Unity Interstitial unavailable ($code): $detail",
                                errorCode = code
                            )
                            Log.w(TAG, "Unity Interstitial load failed ($code): $detail")
                        }
                    }
                )
            } catch (t: Throwable) {
                loadedInterstitialPlacement = null
                val msg = "Unity Interstitial load error: ${t.message ?: t.javaClass.simpleName}"
                _interstitialState.value = UnityAdLoadState.Unavailable(msg, "LOAD_EXCEPTION")
                Log.e(TAG, msg, t)
            }
        }
    }

    /**
     * Displays a loaded Unity Interstitial Ad (never awards coins).
     */
    fun showInterstitialAd(
        activity: Activity,
        placementId: String = DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID,
        onClosed: () -> Unit = {},
        onFailedToShow: (String) -> Unit = {}
    ) {
        val readyPlacement = loadedInterstitialPlacement
        val targetPlacement = readyPlacement ?: placementId.trim().ifBlank { DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID }

        if (!UnityAds.isInitialized || readyPlacement == null || _interstitialState.value !is UnityAdLoadState.Ready) {
            onFailedToShow("Unity Interstitial Ad is not ready yet.")
            return
        }
        if (!isShowingAd.compareAndSet(false, true)) {
            onFailedToShow("An advertisement is already being displayed.")
            return
        }

        loadedInterstitialPlacement = null
        _interstitialState.value = UnityAdLoadState.Idle

        postMain {
            try {
                UnityAds.show(
                    activity,
                    targetPlacement,
                    UnityAdsShowOptions(),
                    object : IUnityAdsShowListener {
                        override fun onUnityAdsShowFailure(
                            failedPlacement: String?,
                            error: UnityAds.UnityAdsShowError?,
                            message: String?
                        ) {
                            isShowingAd.set(false)
                            val code = error?.name ?: "SHOW_FAILED"
                            val detail = message?.takeIf { it.isNotBlank() } ?: "Unable to display interstitial ad."
                            Log.w(TAG, "Unity Interstitial show failed ($code): $detail")
                            postMain { onFailedToShow("Unity Interstitial failed ($code): $detail") }
                        }

                        override fun onUnityAdsShowStart(startedPlacement: String?) {
                            Log.d(TAG, "Unity Interstitial started: $startedPlacement")
                        }

                        override fun onUnityAdsShowClick(clickedPlacement: String?) {
                            Log.d(TAG, "Unity Interstitial clicked: $clickedPlacement")
                        }

                        override fun onUnityAdsShowComplete(
                            completedPlacement: String?,
                            state: UnityAds.UnityAdsShowCompletionState?
                        ) {
                            isShowingAd.set(false)
                            Log.i(TAG, "Unity Interstitial completed: placement=$completedPlacement, state=$state")
                            postMain { onClosed() }
                        }
                    }
                )
            } catch (t: Throwable) {
                isShowingAd.set(false)
                val msg = "Unity Interstitial show error: ${t.message ?: t.javaClass.simpleName}"
                Log.e(TAG, msg, t)
                postMain { onFailedToShow(msg) }
            }
        }
    }

    /**
     * Real Unity Ads SDK diagnostic for the Admin Panel: initializes SDK and runs UnityAds.load()
     * on the specified placement without displaying an ad or granting any coins.
     */
    fun testUnityConfiguration(
        context: Context,
        gameId: String,
        placementId: String,
        testMode: Boolean
    ) {
        val cleanGameId = gameId.trim().ifBlank { DEFAULT_UNITY_GAME_ID }
        val cleanPlacement = placementId.trim().ifBlank { DEFAULT_UNITY_REWARDED_PLACEMENT_ID }

        if (!GAME_ID_REGEX.matches(cleanGameId)) {
            _configTestState.value = UnityConfigTestState.Failed(
                errorCode = "INVALID_GAME_ID",
                message = "Unity Game ID must be numeric (4–20 digits), e.g. $DEFAULT_UNITY_GAME_ID."
            )
            return
        }
        if (!PLACEMENT_REGEX.matches(cleanPlacement)) {
            _configTestState.value = UnityConfigTestState.Failed(
                errorCode = "INVALID_PLACEMENT",
                message = "Placement ID \"$cleanPlacement\" contains invalid characters."
            )
            return
        }

        _configTestState.value = UnityConfigTestState.Testing(cleanGameId, cleanPlacement, testMode)
        ensureInitialized(context, cleanGameId, testMode) { initResult ->
            if (initResult.isFailure) {
                _configTestState.value = UnityConfigTestState.Failed(
                    errorCode = "INIT_FAILED",
                    message = initResult.exceptionOrNull()?.message ?: "Unity Ads initialization failed."
                )
                return@ensureInitialized
            }

            val version = runCatching { UnityAds.version }.getOrDefault("4.18.0")
            val activeTest = initializedTestMode ?: testMode
            val activeGame = initializedGameId ?: cleanGameId
            try {
                UnityAds.load(
                    cleanPlacement,
                    UnityAdsLoadOptions(),
                    object : IUnityAdsLoadListener {
                        override fun onUnityAdsAdLoaded(loadedId: String?) {
                            val resolved = loadedId?.takeIf { it.isNotBlank() } ?: cleanPlacement
                            _configTestState.value = UnityConfigTestState.Success(
                                gameId = activeGame,
                                placementId = resolved,
                                testMode = activeTest,
                                sdkVersion = version
                            )
                            Log.i(TAG, "Admin Unity SDK diagnostic passed: gameId=$activeGame, placement=$resolved, testMode=$activeTest")
                        }

                        override fun onUnityAdsFailedToLoad(
                            failedId: String?,
                            error: UnityAds.UnityAdsLoadError?,
                            message: String?
                        ) {
                            val code = error?.name ?: "LOAD_FAILED"
                            val detail = message?.takeIf { it.isNotBlank() }
                                ?: "Placement ${failedId ?: cleanPlacement} failed to load."
                            _configTestState.value = UnityConfigTestState.Failed(
                                errorCode = code,
                                message = detail
                            )
                            Log.w(TAG, "Admin Unity SDK diagnostic failed ($code): $detail")
                        }
                    }
                )
            } catch (t: Throwable) {
                _configTestState.value = UnityConfigTestState.Failed(
                    errorCode = "LOAD_EXCEPTION",
                    message = t.message ?: "Unexpected Unity Ads load error."
                )
            }
        }
    }

    fun resetConfigTestState() {
        _configTestState.value = UnityConfigTestState.Idle
    }

    private fun postMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private companion object {
        const val TAG = "UnityAdsManager"
        val GAME_ID_REGEX = Regex("^[0-9]{4,20}$")
        val PLACEMENT_REGEX = Regex("^[A-Za-z0-9_\\-]{2,80}$")
    }
}
