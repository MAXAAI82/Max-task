package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AdClaim
import com.example.data.model.Announcement
import com.example.data.model.AppSettings
import com.example.data.model.PromoBanner
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.ui.components.CoinValueText
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.GlassStatusPill
import com.example.ui.theme.BorderBlueSubtle
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.DarkGrey
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.DeepBlue
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassShadowBlue
import com.example.ui.theme.GlassShadowNeutral
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedGrey
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.SurfaceGrey
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HomeScreen(
    profile: UserProfile?,
    settings: AppSettings,
    tasks: List<TaskItem>,
    submissions: List<TaskSubmission>,
    adClaims: List<AdClaim>,
    transactions: List<WalletTransaction>,
    banners: List<PromoBanner>,
    announcements: List<Announcement>,
    notifications: List<UserNotification>,
    todayDateKey: String,
    onNavigateTab: (String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onCopyReferralCode: (String) -> Unit,
    onSecretAdminTriggered: () -> Unit,
    onStatusMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    // Discreet 7-tap entry on MAX TASK logo to open the Secret Admin Panel
    var logoTapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var showNotificationsDialog by remember { mutableStateOf(false) }

    val todayAdClaims = remember(adClaims, todayDateKey) {
        adClaims.filter { it.dateKey == todayDateKey }
    }
    val todayAdsWatched = todayAdClaims.size
    val dailyLimit = settings.dailyAdLimit.toInt().coerceAtLeast(1)
    val remainingAds = (dailyLimit - todayAdsWatched).coerceAtLeast(0)

    val pendingTaskCoins = remember(submissions) {
        submissions.filter { it.status == "PENDING" }.sumOf { it.rewardCoins }
    }
    val pendingAdCoins = remember(adClaims) {
        adClaims.filter { it.status == "PENDING_VERIFICATION" }.sumOf { it.rewardCoins }
    }
    val totalPendingRewards = pendingTaskCoins + pendingAdCoins

    val todayEarnedCoins = remember(todayAdClaims, transactions, todayDateKey) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val creditedToday = transactions.filter { tx ->
            tx.direction == "CREDIT" && tx.createdAt != null && sdf.format(tx.createdAt.toDate()) == todayDateKey
        }.sumOf { it.amountCoins }
        creditedToday
    }

    val unreadCount = remember(notifications) { notifications.count { !it.read } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Clean Top Bar: Secret 7-Tap MAX TASK Logo + Notifications + Profile
        item(key = "top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            val now = System.currentTimeMillis()
                            logoTapCount = if (now - lastTapMs <= 2200L) logoTapCount + 1 else 1
                            lastTapMs = now
                            if (logoTapCount in 5..6) {
                                onStatusMessage("${7 - logoTapCount} more tap(s) to open Admin Vault")
                            } else if (logoTapCount >= 7) {
                                logoTapCount = 0
                                onSecretAdminTriggered()
                            }
                        }
                        .padding(vertical = 4.dp, horizontal = 4.dp)
                        .testTag("max_task_logo_button")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_maxtask_icon_1796887578478),
                        contentDescription = "Max Task logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.2.dp, ElectricBlue, RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "MAX TASK",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = DeepBlack
                        )
                        Text(
                            text = profile?.displayName?.ifBlank { null }
                                ?: runCatching { Firebase.auth.currentUser?.displayName }.getOrNull()?.ifBlank { null }
                                ?: "Welcome back",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = ElectricBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        IconButton(
                            onClick = { showNotificationsDialog = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(PureWhite)
                                .border(1.dp, BorderGrey, CircleShape)
                                .testTag("home_notifications_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Notifications",
                                tint = ElectricBlue
                            )
                        }
                        if (unreadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(ElectricBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = unreadCount.coerceAtMost(9).toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = PureWhite
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(IceBlueTint)
                            .border(1.2.dp, ElectricBlue, CircleShape)
                            .clickable { onNavigateTab("profile") }
                            .testTag("home_profile_avatar"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!profile?.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.photoUrl,
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = (profile?.displayName?.firstOrNull()?.uppercaseChar() ?: 'M').toString(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElectricBlue
                            )
                        }
                    }
                }
            }
        }

        // Blocked / Maintenance Warning Banner if active
        if (profile?.accountBlocked == true || settings.maintenanceMode) {
            item(key = "status_alert") {
                GlassCard(accentGlow = DeepBlack) {
                    Text(
                        text = if (profile?.accountBlocked == true) {
                            "Account Restricted: Contact an administrator to review your account status."
                        } else {
                            "Maintenance Mode Active: Some reward actions are temporarily paused."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = DeepBlack
                    )
                }
            }
        }

        // 2. Electric Blue Gradient Hero Wallet Vault Card
        item(key = "hero_wallet") {
            val heroShape = RoundedCornerShape(26.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 16.dp,
                        shape = heroShape,
                        ambientColor = ElectricBlue.copy(alpha = 0.30f),
                        spotColor = ElectricBlue.copy(alpha = 0.28f)
                    )
                    .clip(heroShape)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(listOf(SkyBlueSoft, RoyalBlue)),
                        shape = heroShape
                    )
                    .clickable { onNavigateTab("wallet") }
                    .testTag("home_wallet_card")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_promo_vault_blue_1796889777089),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    ElectricBlue.copy(alpha = 0.90f),
                                    RoyalBlue.copy(alpha = 0.92f),
                                    DeepBlue.copy(alpha = 0.95f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "AVAILABLE WALLET BALANCE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = PureWhite.copy(alpha = 0.86f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (profile?.accountBlocked == true) DeepBlack
                                    else PureWhite.copy(alpha = 0.20f)
                                )
                                .border(
                                    1.dp,
                                    PureWhite.copy(alpha = 0.35f),
                                    RoundedCornerShape(50)
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (profile?.accountBlocked == true) "RESTRICTED" else "VERIFIED VAULT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CoinValueText(
                        coins = profile?.availableBalance ?: 0L,
                        fontSizeSp = 32,
                        color = PureWhite
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMetricTile(
                            label = "Total Earned",
                            value = "${profile?.totalEarned ?: 0L}",
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricTile(
                            label = "Today Credited",
                            value = "+$todayEarnedCoins",
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricTile(
                            label = "Pending",
                            value = "$totalPendingRewards",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 3. Admin-Created Featured Promotional Banners
        if (banners.isNotEmpty()) {
            item(key = "promo_banners_header") {
                GlassSectionHeader(
                    title = "Featured Promotions",
                    subtitle = "Live campaigns published by Max Task"
                )
            }
            item(key = "promo_banners_row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(banners, key = { it.id }) { banner ->
                        PromoBannerCard(
                            banner = banner,
                            onAction = {
                                val url = banner.actionUrl
                                if (!url.isNullOrBlank() && (url.startsWith("https://") || url.startsWith("http://"))) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                } else {
                                    onNavigateTab("tasks")
                                }
                            }
                        )
                    }
                }
            }
        }

        // 4. Daily Rewarded Ads Section
        item(key = "daily_ads_section") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = ElectricBlue,
                elevated = true
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(IceBlueTint)
                                    .border(1.dp, BorderBlueSubtle, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircle,
                                    contentDescription = null,
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Daily Rewarded Ads",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = DeepBlack
                                )
                                Text(
                                    text = "+${settings.rewardPerAd} coins per verified completion",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkGrey
                                )
                            }
                        }
                        GlassStatusPill(
                            label = if (settings.adsEnabled) "$remainingAds LEFT" else "PAUSED",
                            statusType = if (settings.adsEnabled && remainingAds > 0) "ACTIVE" else "PENDING"
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { (todayAdsWatched.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = ElectricBlue,
                        trackColor = SurfaceGrey
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$todayAdsWatched / $dailyLimit completed today",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkGrey
                        )
                        Text(
                            text = "Resets 00:00 UTC",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedGrey
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    GlassPrimaryButton(
                        text = if (settings.adsEnabled) "Open Daily Ads Hub" else "Ads Currently Paused",
                        icon = Icons.Rounded.PlayCircle,
                        enabled = settings.adsEnabled,
                        testTagName = "home_watch_ads_button",
                        onClick = { onNavigateTab("ads") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 5. Available Tasks Section Preview
        item(key = "tasks_preview_header") {
            GlassSectionHeader(
                title = "Available Tasks",
                subtitle = "${tasks.size} active missions ready",
                actionLabel = "View All",
                onActionClick = { onNavigateTab("tasks") }
            )
        }

        if (tasks.isEmpty()) {
            item(key = "tasks_empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.TaskAlt,
                    title = "No Active Tasks Yet",
                    message = "Tasks published by administrators will appear here instantly in real time."
                )
            }
        } else {
            items(tasks.take(3), key = { "home_task_${it.id}" }) { task ->
                val submission = submissions.firstOrNull { it.taskId == task.id }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = BorderGrey,
                    onClick = { onNavigateTab("tasks") }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlassStatusPill(label = task.category, statusType = task.category)
                                if (submission != null) {
                                    GlassStatusPill(label = submission.status, statusType = submission.status)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = DeepBlack,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = task.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkGrey,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "+${task.rewardCoins}",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = ElectricBlue
                            )
                            Text(
                                text = "COINS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedGrey
                            )
                        }
                    }
                }
            }
        }

        // 6. Referral Bonus Highlight Card
        item(key = "referral_highlight") {
            val refShape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 8.dp,
                        shape = refShape,
                        ambientColor = GlassShadowBlue,
                        spotColor = GlassShadowNeutral
                    )
                    .clip(refShape)
                    .border(1.dp, BorderBlueSubtle, refShape)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_promo_rewards_blue_1796889779380),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    PureWhite.copy(alpha = 0.92f),
                                    SoftWhite.copy(alpha = 0.84f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Invite & Earn +${settings.referralBonusCoins} Coins",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DeepBlack
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = settings.referralConditionText,
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkGrey
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val code = profile?.referralCode.orEmpty().ifBlank { "LOADING" }
                        GlassSecondaryButton(
                            text = "Copy $code",
                            accentColor = ElectricBlue,
                            testTagName = "home_copy_referral_button",
                            onClick = {
                                if (code != "LOADING") {
                                    clipboard.setText(AnnotatedString(code))
                                    onCopyReferralCode(code)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        GlassSecondaryButton(
                            text = "Referral Hub",
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            accentColor = DeepBlack,
                            testTagName = "home_referral_hub_button",
                            onClick = { onNavigateTab("profile") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 7. Latest Announcements
        item(key = "announcements_header") {
            GlassSectionHeader(
                title = "Latest Announcements",
                subtitle = "Official notices from Max Task admins"
            )
        }

        if (announcements.isEmpty()) {
            item(key = "announcements_empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.Campaign,
                    title = "All Caught Up",
                    message = "Admin broadcasts and new task alerts will show here."
                )
            }
        } else {
            items(announcements.take(3), key = { "ann_${it.id}" }) { ann ->
                GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = ElectricBlue) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ann.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = DeepBlack,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            GlassStatusPill(label = ann.category, statusType = ann.category)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = ann.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkGrey
                        )
                    }
                }
            }
        }

        // 8. Recent Earning History
        item(key = "recent_history_header") {
            GlassSectionHeader(
                title = "Recent Earning History",
                subtitle = "Verified backend ledger records",
                actionLabel = "Wallet",
                onActionClick = { onNavigateTab("wallet") }
            )
        }

        if (transactions.isEmpty()) {
            item(key = "tx_empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No Transactions Yet",
                    message = "Complete tasks, watch rewarded ads, or invite friends to build your verified ledger."
                )
            }
        } else {
            items(transactions.take(5), key = { "home_tx_${it.id}" }) { tx ->
                TransactionRowCard(tx)
            }
        }
    }

    if (showNotificationsDialog) {
        NotificationsDialog(
            notifications = notifications,
            onDismiss = { showNotificationsDialog = false },
            onMarkRead = onMarkNotificationRead
        )
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PureWhite.copy(alpha = 0.16f))
            .border(1.dp, PureWhite.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = PureWhite.copy(alpha = 0.82f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = PureWhite,
            maxLines = 1
        )
    }
}

@Composable
private fun PromoBannerCard(
    banner: PromoBanner,
    onAction: () -> Unit
) {
    val bgRes = when (banner.themeStyle) {
        "REWARDS" -> R.drawable.img_promo_rewards_blue_1796889779380
        else -> R.drawable.img_promo_vault_blue_1796889777089
    }
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .width(290.dp)
            .height(152.dp)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = GlassShadowBlue,
                spotColor = GlassShadowNeutral
            )
            .clip(shape)
            .border(1.dp, BorderBlueSubtle, shape)
            .clickable(onClick = onAction)
    ) {
        Image(
            painter = painterResource(id = bgRes),
            contentDescription = banner.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            PureWhite.copy(alpha = 0.20f),
                            PureWhite.copy(alpha = 0.92f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            GlassStatusPill(label = banner.badge, statusType = banner.bannerType)
            Column {
                Text(
                    text = banner.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = banner.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TransactionRowCard(tx: WalletTransaction) {
    val isCredit = tx.direction == "CREDIT"
    val accent = if (isCredit) ElectricBlue else DeepBlack
    val dateStr = remember(tx.createdAt) {
        tx.createdAt?.let {
            SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(it.toDate())
        } ?: "Just now"
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        accentGlow = if (isCredit) ElectricBlue else BorderGrey,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = DeepBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${tx.type.replace('_', ' ')} • $dateStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGrey
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "${if (isCredit) "+" else "-"}${tx.amountCoins}",
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = accent
            )
        }
    }
}

@Composable
private fun NotificationsDialog(
    notifications: List<UserNotification>,
    onDismiss: () -> Unit,
    onMarkRead: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        titleContentColor = DeepBlack,
        textContentColor = DarkGrey,
        title = { Text("Notifications (${notifications.size})", fontWeight = FontWeight.Bold) },
        text = {
            if (notifications.isEmpty()) {
                Text("No personal notifications yet. Task approvals, ad verifications, and payout updates appear here.")
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(320.dp)
                ) {
                    items(notifications, key = { it.id }) { notif ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentGlow = if (notif.read) BorderGrey else ElectricBlue,
                            contentPadding = PaddingValues(12.dp),
                            onClick = { if (!notif.read) onMarkRead(notif.id) }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = notif.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = DeepBlack,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!notif.read) {
                                        GlassStatusPill(label = "NEW", statusType = "ACTIVE")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Read",
                                            tint = MutedGrey,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = notif.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkGrey
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ElectricBlue, fontWeight = FontWeight.Bold)
            }
        }
    )
}
