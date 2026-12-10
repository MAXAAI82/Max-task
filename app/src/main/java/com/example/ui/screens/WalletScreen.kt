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
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Send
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdClaim
import com.example.data.model.AppSettings
import com.example.data.model.RedeemRedemption
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.CoinValueText
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
import com.example.ui.components.TelegramSearchBar
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.VaultBlueEnd
import com.example.ui.theme.VaultNavyMid
import com.example.ui.theme.VaultNavyStart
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
    onRedeemCode: (code: String) -> Unit,
    onRequestWithdrawal: (upiId: String, amountText: String) -> Unit,
    onDismissSuccessEvent: () -> Unit
) {
    val colors = MaxTaskTheme.colors
    val clipboard = LocalClipboardManager.current
    var activeTab by remember { mutableStateOf("UPI") } // UPI, REDEEM, LEDGER
    var ledgerFilter by remember { mutableStateOf("ALL") } // ALL, CREDIT, DEBIT
    var searchQuery by remember { mutableStateOf("") }

    var redeemCodeInput by remember { mutableStateOf("") }
    var upiId by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }

    val available = profile?.availableBalance ?: 0L
    val reserved = profile?.reservedBalance ?: 0L
    val totalEarned = profile?.totalEarned ?: 0L
    val pendingRewards = remember(submissions, adClaims) {
        submissions.filter { it.status == "PENDING" }.sumOf { it.rewardCoins } +
            adClaims.filter { it.status == "PENDING_VERIFICATION" }.sumOf { it.rewardCoins }
    }
    val hasActiveWithdrawal = !profile?.activeWithdrawalId.isNullOrBlank()
    val maxAllowedBySettings = settings.maxWithdrawalCoins.coerceAtLeast(settings.minWithdrawalCoins)
    val maxWithdrawableNow = minOf(available, maxAllowedBySettings)

    val upiValid = remember(upiId) {
        upiId.trim().matches(Regex("^[a-zA-Z0-9._\\-]+@[a-zA-Z0-9]+$"))
    }
    val parsedAmount = amountText.trim().toLongOrNull() ?: 0L
    val canSubmitWithdrawal = settings.withdrawalsEnabled &&
        profile?.accountBlocked != true &&
        !hasActiveWithdrawal &&
        upiValid &&
        parsedAmount >= settings.minWithdrawalCoins &&
        parsedAmount <= maxAllowedBySettings &&
        parsedAmount <= available &&
        !actionBusy

    val cleanedCode = redeemCodeInput.trim().uppercase()
    val codeFormatValid = remember(cleanedCode) {
        cleanedCode.matches(Regex("^[A-Z0-9_-]{3,24}$"))
    }
    val canRedeem = settings.redeemEnabled &&
        profile?.accountBlocked != true &&
        codeFormatValid &&
        !actionBusy

    val q = searchQuery.trim().lowercase()
    val filteredWithdrawals = remember(withdrawals, q) {
        if (q.isEmpty()) withdrawals else withdrawals.filter {
            it.upiId.lowercase().contains(q) ||
                it.status.lowercase().contains(q) ||
                (it.paymentReference?.lowercase()?.contains(q) == true)
        }
    }
    val filteredRedemptions = remember(redemptions, q) {
        if (q.isEmpty()) redemptions else redemptions.filter {
            it.code.lowercase().contains(q)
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wallet_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header", contentType = "header") {
            Column {
                Text(
                    text = "Max Task Wallet",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = "Server-verified balances, redeem codes & UPI payouts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }

        // Telegram-Style Pill Search Bar
        item(key = "wallet_search_bar", contentType = "search") {
            TelegramSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search history, UPI handles, or promo codes...",
                testTagName = "wallet_search_bar"
            )
        }

        // High-Contrast Modern Vault Summary Card
        item(key = "wallet_summary", contentType = "vault_summary") {
            val heroShape = RoundedCornerShape(24.dp)
            Surface(
                shape = heroShape,
                color = Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(TelegramBlue.copy(alpha = 0.65f), RoyalBlue.copy(alpha = 0.35f))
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
                            Brush.linearGradient(listOf(VaultNavyStart, VaultNavyMid, VaultBlueEnd))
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
                            color = PureWhite.copy(alpha = 0.78f)
                        )
                        if (reserved > 0L) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(PureWhite.copy(alpha = 0.16f))
                                    .border(1.dp, SkyBlueSoft.copy(alpha = 0.45f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "$reserved RESERVED",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = PureWhite
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CoinValueText(coins = available, fontSizeSp = 34, color = PureWhite)
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WalletHeroTile(
                            label = "Total Earned",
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

        // Mode Switcher Pills: UPI Withdrawal | Redeem Code | Ledger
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
                    Triple("UPI", "UPI Cash", "wallet_tab_upi"),
                    Triple("REDEEM", "Redeem", "wallet_tab_redeem"),
                    Triple("LEDGER", "Ledger", "wallet_tab_ledger")
                ).forEach { (id, label, tag) ->
                    val selected = activeTab == id
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) TelegramBlue else Color.Transparent)
                            .clickable { activeTab = id }
                            .padding(vertical = 10.dp)
                            .testTag(tag)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (selected) PureWhite else colors.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        when (activeTab) {
            "UPI" -> {
                item(key = "upi_withdrawal_form", contentType = "upi_form") {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        accentGlow = TelegramBlue
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "UPI Cash Withdrawal",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                                GlassStatusPill(
                                    label = if (settings.withdrawalsEnabled) "OPEN" else "PAUSED",
                                    statusType = if (settings.withdrawalsEnabled) "ACTIVE" else "DISABLED"
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.accentTint)
                                    .border(1.dp, colors.accentBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Min: ${settings.minWithdrawalCoins} coins",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.accent
                                )
                                Text(
                                    text = "Max: $maxAllowedBySettings coins",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.subtleSurface)
                                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "Withdrawal Rules",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = settings.withdrawalRulesText.ifBlank {
                                        "Coins are reserved on submission. Payouts are verified and transferred manually via UPI by admin; rejected requests are refunded automatically."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }

                            if (hasActiveWithdrawal) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.statusWarningBg)
                                        .border(1.dp, colors.statusWarningFg.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Active request in progress",
                                        tint = colors.statusWarningFg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "You already have an active UPI withdrawal in progress. Wait until it is Paid or Rejected before submitting another.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = colors.textPrimary
                                    )
                                }
                            }

                            GlassTextField(
                                value = upiId,
                                onValueChange = { upiId = it },
                                label = "UPI ID",
                                placeholder = "yourname@okaxis",
                                testTagName = "withdrawal_upi_input"
                            )

                            GlassTextField(
                                value = amountText,
                                onValueChange = { input ->
                                    if (input.all { it.isDigit() }) amountText = input
                                },
                                label = "Withdrawal Amount (Coins)",
                                placeholder = "${settings.minWithdrawalCoins} – $maxAllowedBySettings coins",
                                testTagName = "withdrawal_amount_input"
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val presets = listOf(
                                    "Min" to settings.minWithdrawalCoins,
                                    "50%" to (maxWithdrawableNow / 2L).coerceAtLeast(settings.minWithdrawalCoins),
                                    "Max" to maxWithdrawableNow
                                )
                                presets.forEach { (label, value) ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(colors.accentTint)
                                            .border(1.dp, colors.accentBorder, RoundedCornerShape(50))
                                            .clickable {
                                                if (value > 0L) amountText = value.toString()
                                            }
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.accent
                                        )
                                    }
                                }
                            }

                            val validationError = when {
                                upiId.isNotBlank() && !upiValid ->
                                    "Enter a valid UPI handle (e.g. username@okicici or mobile@ybl)."
                                parsedAmount > 0L && parsedAmount < settings.minWithdrawalCoins ->
                                    "Minimum withdrawal is ${settings.minWithdrawalCoins} coins."
                                parsedAmount > maxAllowedBySettings ->
                                    "Maximum single withdrawal is $maxAllowedBySettings coins."
                                parsedAmount > available ->
                                    "Amount exceeds your available balance ($available coins)."
                                else -> null
                            }
                            if (validationError != null) {
                                Text(
                                    text = validationError,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = colors.statusNegativeFg
                                )
                            }

                            GlassPrimaryButton(
                                text = when {
                                    !settings.withdrawalsEnabled -> "Withdrawals Paused"
                                    hasActiveWithdrawal -> "Active Request Pending"
                                    else -> "Submit UPI Withdrawal"
                                },
                                icon = Icons.Rounded.Send,
                                enabled = canSubmitWithdrawal,
                                loading = actionBusy,
                                pillShape = true,
                                testTagName = "submit_withdrawal_button",
                                onClick = {
                                    onRequestWithdrawal(upiId.trim(), amountText.trim())
                                    amountText = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item(key = "withdrawal_history_header", contentType = "section_header") {
                    GlassSectionHeader(
                        title = "UPI Withdrawal History",
                        subtitle = "${filteredWithdrawals.size} payout requests"
                    )
                }

                if (filteredWithdrawals.isEmpty()) {
                    item(key = "withdrawal_history_empty", contentType = "empty") {
                        GlassEmptyState(
                            icon = Icons.Rounded.CurrencyRupee,
                            title = if (q.isNotEmpty()) "No Matching Withdrawals" else "No Withdrawal Requests Yet",
                            message = if (q.isNotEmpty()) "Try a different search term." else "Once your available balance reaches ${settings.minWithdrawalCoins} coins, submit a UPI request above."
                        )
                    }
                } else {
                    items(filteredWithdrawals, key = { it.id }, contentType = { "withdrawal" }) { wd ->
                        WithdrawalHistoryCard(wd)
                    }
                }
            }

            "REDEEM" -> {
                item(key = "redeem_code_card", contentType = "redeem_form") {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = true,
                        accentGlow = TelegramBlue
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Redeem,
                                        contentDescription = "Redeem Code",
                                        tint = colors.accent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Redeem Promo Code",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = colors.textPrimary
                                    )
                                }
                                GlassStatusPill(
                                    label = if (settings.redeemEnabled) "ACTIVE" else "PAUSED",
                                    statusType = if (settings.redeemEnabled) "ACTIVE" else "DISABLED"
                                )
                            }

                            Text(
                                text = "Enter an official MAX TASK redeem code to verify and credit coins straight to your wallet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )

                            GlassTextField(
                                value = redeemCodeInput,
                                onValueChange = { raw ->
                                    val filtered = raw.uppercase().filter {
                                        it.isLetterOrDigit() || it == '_' || it == '-'
                                    }.take(24)
                                    redeemCodeInput = filtered
                                },
                                label = "Redeem Code",
                                placeholder = "Enter code (e.g. MAX100)",
                                testTagName = "redeem_code_input"
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassSecondaryButton(
                                    text = "Paste",
                                    icon = Icons.Rounded.ContentPaste,
                                    accentColor = colors.textPrimary,
                                    enabled = !actionBusy,
                                    testTagName = "redeem_paste_button",
                                    onClick = {
                                        val pasted = clipboard.getText()?.text.orEmpty()
                                            .trim()
                                            .uppercase()
                                            .filter { it.isLetterOrDigit() || it == '_' || it == '-' }
                                            .take(24)
                                        if (pasted.isNotBlank()) redeemCodeInput = pasted
                                    },
                                    modifier = Modifier.weight(0.38f)
                                )
                                GlassPrimaryButton(
                                    text = if (settings.redeemEnabled) "Redeem Now" else "Paused",
                                    icon = Icons.Rounded.ConfirmationNumber,
                                    enabled = canRedeem,
                                    loading = actionBusy,
                                    pillShape = true,
                                    testTagName = "redeem_code_submit_button",
                                    onClick = {
                                        onRedeemCode(cleanedCode)
                                        redeemCodeInput = ""
                                    },
                                    modifier = Modifier.weight(0.62f)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.subtleSurface)
                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "Server-side verification enforced • Limit 1 redemption per account per code • Expired or depleted codes are automatically rejected.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                        }
                    }
                }

                item(key = "redeem_history_header", contentType = "section_header") {
                    GlassSectionHeader(
                        title = "Redeem History",
                        subtitle = "${filteredRedemptions.size} codes claimed"
                    )
                }

                if (filteredRedemptions.isEmpty()) {
                    item(key = "redeem_history_empty", contentType = "empty") {
                        GlassEmptyState(
                            icon = Icons.Rounded.ConfirmationNumber,
                            title = if (q.isNotEmpty()) "No Matching Codes" else "No Codes Redeemed Yet",
                            message = if (q.isNotEmpty()) "Try clearing your search query." else "Valid promo codes you claim will appear here with instant coin credit records."
                        )
                    }
                } else {
                    items(filteredRedemptions, key = { it.id }, contentType = { "redemption" }) { item ->
                        RedeemHistoryCard(item)
                    }
                }
            }

            "LEDGER" -> {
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
                                        .background(if (selected) TelegramBlue else colors.cardSurface)
                                        .border(
                                            1.dp,
                                            if (selected) TelegramBlue else colors.border,
                                            RoundedCornerShape(50)
                                        )
                                        .clickable { ledgerFilter = id }
                                        .padding(horizontal = 16.dp, vertical = 7.dp)
                                        .testTag("ledger_filter_$id")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) PureWhite else colors.textSecondary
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
                            message = if (q.isNotEmpty()) "Try searching for another keyword." else "Redeemed codes, approved tasks, verified ad rewards, referral bonuses, and UPI withdrawals appear here."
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
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PureWhite.copy(alpha = 0.10f))
            .border(1.dp, PureWhite.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = PureWhite.copy(alpha = 0.80f),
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
