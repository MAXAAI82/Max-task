package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.ads.RewardedAdManager
import com.example.data.model.AppSettings
import com.example.data.model.UiState
import com.example.data.repository.AdminRepository
import com.example.data.repository.MaxTaskRepository
import com.example.ui.components.GlassBottomNavigationBar
import com.example.ui.components.GlassWaterBackground
import com.example.ui.components.NavItem
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.components.rememberIsOnline
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminGateScreen
import com.example.ui.screens.AdsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GlassSplashScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.DarkGrey
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyBlueSoft
import com.example.viewmodel.AdminSessionState
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.MaxTaskViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    private val adManager by lazy { RewardedAdManager() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )
        adManager.initializeSdk(this)
        setContent {
            MaxTaskTheme {
                MaxTaskAppRoot(adManager = adManager)
            }
        }
    }
}

@Composable
fun MaxTaskAppRoot(adManager: RewardedAdManager) {
    var splashFinished by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (!splashFinished) {
        GlassSplashScreen(onFinished = { splashFinished = true })
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        // Key by uid so account switches / sign-out cleanly dispose all Firestore listeners
        key(uid) {
            AuthenticatedMaxTaskShell(
                currentUserId = uid,
                adManager = adManager,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedMaxTaskShell(
    currentUserId: String,
    adManager: RewardedAdManager,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isOnline by rememberIsOnline()
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: MaxTaskViewModel = viewModel(
        key = "user_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MaxTaskViewModel(
                    repository = MaxTaskRepository(db),
                    currentUserId = currentUserId,
                    adManager = adManager
                )
            }
        }
    )

    var selectedTab by remember { mutableStateOf("home") }
    var showAdminFlow by remember { mutableStateOf(false) }

    // Android back button returns from secondary tabs to Home cleanly
    BackHandler(enabled = selectedTab != "home" && !showAdminFlow) {
        selectedTab = "home"
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val submissionsState by viewModel.submissionsState.collectAsStateWithLifecycle()
    val adClaimsState by viewModel.adClaimsState.collectAsStateWithLifecycle()
    val referralsState by viewModel.referralsState.collectAsStateWithLifecycle()
    val myReferralClaimState by viewModel.myReferralClaimState.collectAsStateWithLifecycle()
    val withdrawalsState by viewModel.withdrawalsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val bannersState by viewModel.bannersState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val adLoadState by viewModel.adLoadState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val actionBusy by viewModel.actionBusy.collectAsStateWithLifecycle()

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val settings = (settingsState as? UiState.Success)?.data ?: AppSettings()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val submissions = (submissionsState as? UiState.Success)?.data.orEmpty()
    val adClaims = (adClaimsState as? UiState.Success)?.data.orEmpty()
    val referrals = (referralsState as? UiState.Success)?.data.orEmpty()
    val myReferralClaim = (myReferralClaimState as? UiState.Success)?.data
    val withdrawals = (withdrawalsState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val banners = (bannersState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()

    if (showAdminFlow) {
        AdminFlowContainer(
            currentUserId = currentUserId,
            currentSettings = settings,
            onExit = { showAdminFlow = false }
        )
        return
    }

    val navItems = remember {
        listOf(
            NavItem("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
            NavItem("tasks", "Tasks", Icons.Rounded.TaskAlt, Icons.Outlined.TaskAlt),
            NavItem("ads", "Ads", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle),
            NavItem("wallet", "Wallet", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
            NavItem("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
        )
    }

    GlassWaterBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 720.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = PureWhite.copy(alpha = 0.96f),
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .border(1.dp, BorderGrey, RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                    ) {
                        navItems.forEach { item ->
                            val selected = selectedTab == item.id
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = item.id },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricBlue,
                                    selectedTextColor = ElectricBlue,
                                    indicatorColor = IceBlueTint,
                                    unselectedIconColor = DeepBlack.copy(alpha = 0.72f),
                                    unselectedTextColor = DarkGrey
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .widthIn(max = 760.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        AnimatedVisibility(visible = !isOnline, enter = fadeIn(), exit = fadeOut()) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                OfflineStatusBanner(isOnline = isOnline)
                            }
                        }

                        when (selectedTab) {
                            "home" -> HomeScreen(
                                profile = profile,
                                settings = settings,
                                tasks = tasks,
                                submissions = submissions,
                                adClaims = adClaims,
                                transactions = transactions,
                                banners = banners,
                                announcements = announcements,
                                notifications = notifications,
                                todayDateKey = viewModel.todayDateKey(),
                                onNavigateTab = { selectedTab = it },
                                onMarkNotificationRead = viewModel::markNotificationRead,
                                onCopyReferralCode = { code ->
                                    viewModel.showMessage("Copied referral code: $code")
                                },
                                onSecretAdminTriggered = { showAdminFlow = true },
                                onStatusMessage = viewModel::showMessage
                            )

                            "tasks" -> TasksScreen(
                                tasks = tasks,
                                submissions = submissions,
                                settings = settings,
                                actionBusy = actionBusy,
                                onSubmitTask = viewModel::submitTask
                            )

                            "ads" -> AdsScreen(
                                settings = settings,
                                adClaims = adClaims,
                                adLoadState = adLoadState,
                                todayDateKey = viewModel.todayDateKey(),
                                actionBusy = actionBusy,
                                onPreloadAd = { viewModel.preloadRewardedAd(context) },
                                onWatchAd = { activity -> viewModel.watchRewardedAd(activity) }
                            )

                            "wallet" -> WalletScreen(
                                profile = profile,
                                settings = settings,
                                submissions = submissions,
                                adClaims = adClaims,
                                withdrawals = withdrawals,
                                transactions = transactions,
                                actionBusy = actionBusy,
                                onRequestWithdrawal = viewModel::requestWithdrawal
                            )

                            "profile" -> ProfileScreen(
                                profile = profile,
                                settings = settings,
                                referrals = referrals,
                                myReferralClaim = myReferralClaim,
                                actionBusy = actionBusy,
                                onUpdateDisplayName = viewModel::updateDisplayName,
                                onApplyReferralCode = viewModel::applyReferralCode,
                                onCopyCode = { code ->
                                    viewModel.showMessage("Referral code $code copied to clipboard!")
                                },
                                onSignOut = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = onSignedOut
                                    )
                                }
                            )
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (isWideScreen) 24.dp else 94.dp, start = 16.dp, end = 16.dp)
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = DeepBlack,
                            contentColor = PureWhite,
                            actionColor = SkyBlueSoft,
                            shape = RoundedCornerShape(16.dp)
                        )
                    }

                    if (!isWideScreen) {
                        GlassBottomNavigationBar(
                            items = navItems,
                            selectedId = selectedTab,
                            onSelect = { selectedTab = it },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminFlowContainer(
    currentUserId: String,
    currentSettings: AppSettings,
    onExit: () -> Unit
) {
    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AdminViewModel(
                    adminRepository = AdminRepository(db),
                    adminUid = currentUserId
                )
            }
        }
    )

    val sessionState by adminViewModel.sessionState.collectAsStateWithLifecycle()
    val feedback by adminViewModel.feedback.collectAsStateWithLifecycle()
    val busy by adminViewModel.busy.collectAsStateWithLifecycle()

    if (sessionState is AdminSessionState.Unlocked) {
        val usersState by adminViewModel.allUsers.collectAsStateWithLifecycle()
        val tasksState by adminViewModel.allTasks.collectAsStateWithLifecycle()
        val subsState by adminViewModel.allSubmissions.collectAsStateWithLifecycle()
        val adsState by adminViewModel.allAdClaims.collectAsStateWithLifecycle()
        val refsState by adminViewModel.allReferrals.collectAsStateWithLifecycle()
        val wdState by adminViewModel.allWithdrawals.collectAsStateWithLifecycle()
        val txState by adminViewModel.allTransactions.collectAsStateWithLifecycle()
        val bannersState by adminViewModel.allBanners.collectAsStateWithLifecycle()
        val annState by adminViewModel.allAnnouncements.collectAsStateWithLifecycle()

        AdminDashboardScreen(
            users = (usersState as? UiState.Success)?.data.orEmpty(),
            tasks = (tasksState as? UiState.Success)?.data.orEmpty(),
            submissions = (subsState as? UiState.Success)?.data.orEmpty(),
            adClaims = (adsState as? UiState.Success)?.data.orEmpty(),
            referrals = (refsState as? UiState.Success)?.data.orEmpty(),
            withdrawals = (wdState as? UiState.Success)?.data.orEmpty(),
            transactions = (txState as? UiState.Success)?.data.orEmpty(),
            banners = (bannersState as? UiState.Success)?.data.orEmpty(),
            announcements = (annState as? UiState.Success)?.data.orEmpty(),
            settings = currentSettings,
            feedback = feedback,
            busy = busy,
            onClearFeedback = adminViewModel::clearFeedback,
            onToggleUserBlocked = adminViewModel::toggleUserBlocked,
            onAdjustWallet = adminViewModel::adjustWallet,
            onSaveTask = adminViewModel::saveTask,
            onToggleTaskActive = adminViewModel::toggleTaskActive,
            onDeleteTask = adminViewModel::deleteTask,
            onReviewSubmission = adminViewModel::reviewSubmission,
            onReviewAdClaim = adminViewModel::reviewAdClaim,
            onReviewReferral = adminViewModel::reviewReferral,
            onReviewWithdrawal = adminViewModel::reviewWithdrawal,
            onSaveBanner = adminViewModel::saveBanner,
            onDeleteBanner = adminViewModel::deleteBanner,
            onPublishAnnouncement = adminViewModel::publishAnnouncement,
            onDeleteAnnouncement = adminViewModel::deleteAnnouncement,
            onSaveSettings = adminViewModel::saveAppSettings,
            onExit = onExit
        )
    } else {
        AdminGateScreen(
            sessionState = sessionState,
            feedback = feedback,
            busy = busy,
            onRetryCheck = adminViewModel::verifyAdminGate,
            onInitializePassword = adminViewModel::initializeAdminVaultPassword,
            onUnlock = adminViewModel::unlockAdminVault,
            onRotatePassword = adminViewModel::rotateAdminPassword,
            onExit = onExit
        )
    }
}
