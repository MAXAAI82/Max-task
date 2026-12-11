package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdClaim
import com.example.data.model.AppSettings
import com.example.data.model.PayoutTier
import com.example.data.model.REDEEM_CODE_TIERS
import com.example.data.model.RedeemRedemption
import com.example.data.model.TaskSubmission
import com.example.data.model.UPI_CASH_TIERS
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.CoinValueText
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.TelegramSearchBar
import com.example.ui.theme.CyanBadgeBorder
import com.example.ui.theme.CyanBadgeFill
import com.example.ui.theme.CyanBadgeText
import com.example.ui.theme.CyanBorderSubtle
import com.example.ui.theme.CyanGlowEnd
import com.example.ui.theme.CyanGlowStart
import com.example.ui.theme.CyanHighlight
import com.example.ui.theme.CyanIconContainer
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.NavyCardSurface
import com.example.ui.theme.NavyInputSurface
import com.example.ui.theme.PureWhite
import com.example.viewmodel.WalletSuccessEvent

@Composable
fun WalletScreen(
    profile: UserProfile?,
    settings: AppSettings,
    submissions: List<TaskSubmission>,
    adClaims: List<AdClaim>,
    withdrawals: List<WithdrawalRequest>,
    redemptions: List<RedeemRedemption>,
    transactions: List<WalletTransaction>,
    successEvent: WalletSuccessEvent?,
    actionBusy: Boolean,
    onRequestPayoutTier: (tier: PayoutTier, upiId: String?, deliveryContact: String?) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismissSuccessEvent: () -> Unit
) {
    val colors = MaxTaskTheme.colors
    var activeTab by remember { mutableStateOf("WITHDRAW") } // WITHDRAW, HISTORY, LEDGER
    var ledgerFilter by remember { mutableStateOf("ALL") } // ALL, CREDIT, DEBIT
    var searchQuery by remember { mutableStateOf("") }
    var selectedTierForDialog by remember { mutableStateOf<PayoutTier?>(null) }

    val available = profile?.availableBalance ?: 0L
    val reserved = profile?.reservedBalance ?: 0L
    val totalEarned = profile?.totalEarned ?: 0L
    val pendingRewards = remember(submissions, adClaims) {
        submissions.filter { it.status == "PENDING" }.sumOf { it.rewardCoins } +
            adClaims.filter { it.status == "PENDING_VERIFICATION" }.sumOf { it.rewardCoins }
    }
    val hasActiveWithdrawal = !profile?.activeWithdrawalId.isNullOrBlank()

    val q = searchQuery.trim().lowercase()
    val filteredWithdrawals = remember(withdrawals, q) {
        if (q.isEmpty()) withdrawals else withdrawals.filter {
            it.displayTitle.lowercase().contains(q) ||
                it.upiId.lowercase().contains(q) ||
                it.status.lowercase().contains(q) ||
                (it.redeemCode?.lowercase()?.contains(q) == true) ||
                (it.deliveryContact?.lowercase()?.contains(q) == true) ||
                (it.paymentReference?.lowercase()?.contains(q) == true)
        }
    }
    val filteredTransactions = remember(transactions, ledgerFilter, q) {
        transactions.filter { tx ->
            val matchesDir = when (ledgerFilter) {
                "CREDIT" -> tx.direction.equals("CREDIT", ignoreCase = true)
                "DEBIT" -> tx.direction.equals("DEBIT", ignoreCase = true)
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                tx.title.lowercase().contains(q) ||
                tx.type.lowercase().contains(q)
            matchesDir && matchesQuery
        }
    }

    val handleWithdrawTierTap: (PayoutTier) -> Unit = { tier ->
        when {
            profile?.accountBlocked == true -> {
                onShowMessage("Your account is restricted from withdrawals.")
            }
            !settings.withdrawalsEnabled -> {
                onShowMessage("Withdrawals are temporarily paused by admin.")
            }
            hasActiveWithdrawal -> {
                onShowMessage("You already have a pending payout request. Wait until it is completed or rejected.")
            }
            available < tier.coins -> {
                val shortfall = tier.coins - available
                val kind = if (tier.type == "REDEEM_CODE") "Redeem Code" else "UPI Cash"
                onShowMessage(
                    "Need %,d more coins for %s %s! (You have %,d / %,d coins)".format(
                        shortfall,
                        tier.tierLabel,
                        kind,
                        available,
                        tier.coins
                    )
                )
            }
            else -> {
                selectedTierForDialog = tier
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wallet_screen_list"),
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
                        text = "Max Task Wallet",
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Withdraw coins to Google Play Redeem Codes & UPI Cash",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                GlassStatusPill(
                    label = if (settings.withdrawalsEnabled) "OPEN" else "PAUSED",
                    statusType = if (settings.withdrawalsEnabled) "ACTIVE" else "DISABLED"
                )
            }
        }

        // Official Dark-Navy & Cyan Balance Card
        item(key = "wallet_summary", contentType = "vault_summary") {
            val heroShape = RoundedCornerShape(20.dp)
            Surface(
                shape = heroShape,
                color = Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(CyanBadgeBorder.copy(alpha = 0.75f), CyanBorderSubtle)
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        shape = heroShape
                        clip = true
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(NavyCardElevated, NavyCardSurface, CyanIconContainer))
                        )
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "AVAILABLE BALANCE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = colors.textSecondary
                        )
                        if (reserved > 0L) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(CyanBadgeFill)
                                    .border(1.dp, CyanBadgeBorder, RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "%,d RESERVED".format(reserved),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = CyanBadgeText
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CoinValueText(coins = available, fontSizeSp = 34, color = CyanHighlight)
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WalletHeroTile(
                            label = "Total",
                            value = "%,d".format(totalEarned),
                            modifier = Modifier.weight(1f)
                        )
                        WalletHeroTile(
                            label = "Reserved",
                            value = "%,d".format(reserved),
                            modifier = Modifier.weight(1f)
                        )
                        WalletHeroTile(
                            label = "Pending",
                            value = "%,d".format(pendingRewards),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Next Reward Progress Card (toward nearest ₹10 Redeem Code — 1,250 Coins)
        item(key = "next_reward_progress", contentType = "progress") {
            NextRewardProgressCard(currentCoins = available)
        }

        if (hasActiveWithdrawal) {
            item(key = "active_withdrawal_banner", contentType = "notice") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.statusWarningBg)
                        .border(1.dp, colors.statusWarningFg.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Pending payout request",
                        tint = colors.statusWarningFg,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "You have an active payout request awaiting fulfillment. Once completed or rejected, you can withdraw again.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary
                    )
                }
            }
        }

        // Mode Switcher Pills: Withdraw | Payout History | Ledger
        item(key = "wallet_mode_tabs", contentType = "mode_tabs") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(colors.cardSurface)
                    .border(1.dp, colors.border, RoundedCornerShape(50))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple("WITHDRAW", "Withdraw", "wallet_tab_withdraw"),
                    Triple("HISTORY", "Payout History (${withdrawals.size})", "wallet_tab_history"),
                    Triple("LEDGER", "Ledger", "wallet_tab_ledger")
                ).forEach { (id, label, tag) ->
                    val selected = activeTab == id
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(
                                brush = if (selected) {
                                    Brush.horizontalGradient(listOf(CyanGlowStart, CyanGlowEnd))
                                } else {
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            )
                            .clickable { activeTab = id }
                            .padding(vertical = 10.dp)
                            .testTag(tag)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = if (selected) DeepNavyInk else colors.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        when (activeTab) {
            "WITHDRAW" -> {
                // Section 1: 2x2 Grid for Google Play Redeem Codes
                item(key = "redeem_codes_header", contentType = "section_header") {
                    GlassSectionHeader(
                        title = "Redeem Codes",
                        subtitle = "Google Play gift codes • Delivered directly in History"
                    )
                }

                item(key = "redeem_codes_grid_row_1", contentType = "payout_grid_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        REDEEM_CODE_TIERS.take(2).forEach { tier ->
                            PayoutTierCard(
                                tier = tier,
                                availableCoins = available,
                                withdrawalsEnabled = settings.withdrawalsEnabled,
                                hasActiveRequest = hasActiveWithdrawal,
                                busy = actionBusy,
                                onWithdrawClick = handleWithdrawTierTap,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item(key = "redeem_codes_grid_row_2", contentType = "payout_grid_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        REDEEM_CODE_TIERS.drop(2).take(2).forEach { tier ->
                            PayoutTierCard(
                                tier = tier,
                                availableCoins = available,
                                withdrawalsEnabled = settings.withdrawalsEnabled,
                                hasActiveRequest = hasActiveWithdrawal,
                                busy = actionBusy,
                                onWithdrawClick = handleWithdrawTierTap,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Section 2: 2x2 Grid for UPI Cash
                item(key = "upi_cash_header", contentType = "section_header") {
                    GlassSectionHeader(
                        title = "UPI Cash",
                        subtitle = "Direct UPI bank transfer • Same coin tiers"
                    )
                }

                item(key = "upi_cash_grid_row_1", contentType = "payout_grid_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UPI_CASH_TIERS.take(2).forEach { tier ->
                            PayoutTierCard(
                                tier = tier,
                                availableCoins = available,
                                withdrawalsEnabled = settings.withdrawalsEnabled,
                                hasActiveRequest = hasActiveWithdrawal,
                                busy = actionBusy,
                                onWithdrawClick = handleWithdrawTierTap,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item(key = "upi_cash_grid_row_2", contentType = "payout_grid_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UPI_CASH_TIERS.drop(2).take(2).forEach { tier ->
                            PayoutTierCard(
                                tier = tier,
                                availableCoins = available,
                                withdrawalsEnabled = settings.withdrawalsEnabled,
                                hasActiveRequest = hasActiveWithdrawal,
                                busy = actionBusy,
                                onWithdrawClick = handleWithdrawTierTap,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (withdrawals.isNotEmpty()) {
                    item(key = "recent_payouts_header", contentType = "section_header") {
                        GlassSectionHeader(
                            title = "Recent Payouts",
                            subtitle = "Latest withdrawal requests & delivered codes",
                            actionLabel = "View All",
                            onActionClick = { activeTab = "HISTORY" }
                        )
                    }
                    items(withdrawals.take(3), key = { "recent_${it.id}" }, contentType = { "withdrawal" }) { wd ->
                        WithdrawalHistoryCard(
                            wd = wd,
                            onCopyCode = { code ->
                                onShowMessage("Copied Google Play Redeem Code: $code")
                            }
                        )
                    }
                }
            }

            "HISTORY" -> {
                item(key = "history_search_bar", contentType = "search") {
                    TelegramSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search Redeem Codes, UPI IDs, or status...",
                        testTagName = "wallet_search_bar"
                    )
                }

                item(key = "withdrawal_history_header", contentType = "section_header") {
                    GlassSectionHeader(
                        title = "Payout History",
                        subtitle = "${filteredWithdrawals.size} withdrawal requests"
                    )
                }

                if (filteredWithdrawals.isEmpty()) {
                    item(key = "withdrawal_history_empty", contentType = "empty") {
                        GlassEmptyState(
                            icon = Icons.Rounded.Redeem,
                            title = if (q.isNotEmpty()) "No Matching Payouts" else "No Payouts Yet",
                            message = if (q.isNotEmpty()) {
                                "Try clearing your search query."
                            } else {
                                "Earn 1,250 coins to withdraw your first ₹10 Google Play Redeem Code or UPI Cash payout."
                            }
                        )
                    }
                } else {
                    items(filteredWithdrawals, key = { it.id }, contentType = { "withdrawal" }) { wd ->
                        WithdrawalHistoryCard(
                            wd = wd,
                            onCopyCode = { code ->
                                onShowMessage("Copied Google Play Redeem Code: $code")
                            }
                        )
                    }
                }

                if (redemptions.isNotEmpty()) {
                    item(key = "promo_redemptions_header", contentType = "section_header") {
                        GlassSectionHeader(
                            title = "Bonus Codes Claimed",
                            subtitle = "${redemptions.size} past promo codes"
                        )
                    }
                    items(redemptions, key = { "promo_${it.id}" }, contentType = { "redemption" }) { item ->
                        RedeemHistoryCard(item)
                    }
                }
            }

            "LEDGER" -> {
                item(key = "ledger_search_bar", contentType = "search") {
                    TelegramSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search transactions...",
                        testTagName = "wallet_ledger_search_bar"
                    )
                }

                item(key = "tx_history_header", contentType = "ledger_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassSectionHeader(
                            title = "Transaction Ledger",
                            subtitle = "Immutable backend audit log (${filteredTransactions.size})"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("ALL" to "All", "CREDIT" to "Credits", "DEBIT" to "Debits").forEach { (id, label) ->
                                val selected = ledgerFilter == id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            brush = if (selected) {
                                                Brush.horizontalGradient(listOf(CyanGlowStart, CyanGlowEnd))
                                            } else {
                                                Brush.horizontalGradient(listOf(CyanBadgeFill, CyanBadgeFill))
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) CyanGlowStart else colors.border,
                                            RoundedCornerShape(50)
                                        )
                                        .clickable { ledgerFilter = id }
                                        .padding(horizontal = 16.dp, vertical = 7.dp)
                                        .testTag("ledger_filter_$id")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (selected) DeepNavyInk else CyanBadgeText
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredTransactions.isEmpty()) {
                    item(key = "tx_history_empty", contentType = "empty") {
                        GlassEmptyState(
                            icon = Icons.Rounded.ReceiptLong,
                            title = if (q.isNotEmpty()) "No Matching Transactions" else "Ledger Empty",
                            message = if (q.isNotEmpty()) {
                                "Try searching for another keyword."
                            } else {
                                "Rewarded ads, approved tasks, referral bonuses, and payout withdrawals appear here."
                            }
                        )
                    }
                } else {
                    items(filteredTransactions, key = { it.id }, contentType = { "transaction" }) { tx ->
                        TransactionRowCard(tx)
                    }
                }
            }
        }
    }

    selectedTierForDialog?.let { tier ->
        PayoutConfirmDialog(
            tier = tier,
            defaultEmail = profile?.email.orEmpty(),
            busy = actionBusy,
            onDismiss = { selectedTierForDialog = null },
            onConfirm = { upiId, deliveryContact ->
                onRequestPayoutTier(tier, upiId, deliveryContact)
                selectedTierForDialog = null
            }
        )
    }

    if (successEvent != null) {
        WalletSuccessDialog(
            event = successEvent,
            onDismiss = onDismissSuccessEvent
        )
    }
}

@Composable
private fun WalletHeroTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(NavyInputSurface.copy(alpha = 0.85f))
            .border(1.dp, CyanBorderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = colors.textSecondary,
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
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
