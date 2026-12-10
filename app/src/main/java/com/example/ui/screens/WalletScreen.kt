package com.example.ui.screens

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.BorderBlueSubtle
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.BorderGreyStrong
import com.example.ui.theme.DarkGrey
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.MutedGrey
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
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
    val clipboard = LocalClipboardManager.current
    var activeTab by remember { mutableStateOf("UPI") } // UPI, REDEEM, LEDGER
    var ledgerFilter by remember { mutableStateOf("ALL") } // ALL, CREDIT, DEBIT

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

    val filteredTransactions = remember(transactions, ledgerFilter) {
        when (ledgerFilter) {
            "CREDIT" -> transactions.filter { it.direction.equals("CREDIT", ignoreCase = true) }
            "DEBIT" -> transactions.filter { it.direction.equals("DEBIT", ignoreCase = true) }
            else -> transactions
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wallet_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header") {
            Column {
                Text(
                    text = "Max Task Wallet",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )
                Text(
                    text = "Server-verified balances, redeem codes & UPI payouts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DarkGrey
                )
            }
        }

        // Balance Overview Card
        item(key = "wallet_summary") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                accentGlow = ElectricBlue
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "AVAILABLE BALANCE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElectricBlue
                        )
                        if (reserved > 0L) {
                            GlassStatusPill(label = "$reserved RESERVED", statusType = "PROCESSING")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    CoinValueText(coins = available, fontSizeSp = 34, color = DeepBlack)
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WalletStatTile(
                            label = "Total Earned",
                            value = "$totalEarned",
                            accent = ElectricBlue,
                            modifier = Modifier.weight(1f)
                        )
                        WalletStatTile(
                            label = "Reserved",
                            value = "$reserved",
                            accent = if (reserved > 0L) ElectricBlue else DeepBlack,
                            modifier = Modifier.weight(1f)
                        )
                        WalletStatTile(
                            label = "Pending",
                            value = "$pendingRewards",
                            accent = DeepBlack,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Mode Switcher Pills: UPI Withdrawal | Redeem Code | Ledger
        item(key = "wallet_mode_tabs") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple("UPI", "UPI Cash", "wallet_tab_upi"),
                    Triple("REDEEM", "Redeem Code", "wallet_tab_redeem"),
                    Triple("LEDGER", "Ledger", "wallet_tab_ledger")
                ).forEach { (id, label, tag) ->
                    val selected = activeTab == id
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) ElectricBlue else PureWhite)
                            .border(
                                width = 1.dp,
                                color = if (selected) ElectricBlue else BorderGrey,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { activeTab = id }
                            .padding(vertical = 12.dp)
                            .testTag(tag)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (selected) PureWhite else DeepBlack,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        when (activeTab) {
            "UPI" -> {
                item(key = "upi_withdrawal_form") {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        accentGlow = ElectricBlue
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
                                    color = DeepBlack
                                )
                                GlassStatusPill(
                                    label = if (settings.withdrawalsEnabled) "OPEN" else "PAUSED",
                                    statusType = if (settings.withdrawalsEnabled) "ACTIVE" else "DISABLED"
                                )
                            }

                            // Admin-configured Limits Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(IceBlueTint)
                                    .border(1.dp, BorderBlueSubtle, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Min: ${settings.minWithdrawalCoins} coins",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ElectricBlue
                                )
                                Text(
                                    text = "Max: $maxAllowedBySettings coins",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = DeepBlack
                                )
                            }

                            // Withdrawal Rules & Honest Manual Verification Notice
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SoftWhite)
                                    .border(1.dp, BorderGrey, RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "Withdrawal Rules",
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = settings.withdrawalRulesText.ifBlank {
                                        "Coins are reserved on submission. Payouts are verified and transferred manually via UPI by admin; rejected requests are refunded automatically."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkGrey
                                )
                            }

                            if (hasActiveWithdrawal) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SoftWhite)
                                        .border(1.dp, DeepBlack, RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Active request in progress",
                                        tint = DeepBlack,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "You already have an active UPI withdrawal in progress. Wait until it is Paid or Rejected before submitting another.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = DeepBlack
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

                            // Quick Fill Chips
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val presets = listOf(
                                    "Min" to settings.minWithdrawalCoins,
                                    "50%" to (maxWithdrawableNow / 2L).coerceAtLeast(settings.minWithdrawalCoins),
                                    "Max" to maxWithdrawableNow
                                )
                                presets.forEach { (label, value) ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(IceBlueTint)
                                            .border(1.dp, BorderBlueSubtle, RoundedCornerShape(10.dp))
                                            .clickable {
                                                if (value > 0L) amountText = value.toString()
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = ElectricBlue
                                        )
                                    }
                                }
                            }

                            // Validation Feedback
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
                                    color = DeepBlack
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

                item(key = "withdrawal_history_header") {
                    GlassSectionHeader(
                        title = "UPI Withdrawal History",
                        subtitle = "${withdrawals.size} payout requests"
                    )
                }

                if (withdrawals.isEmpty()) {
                    item(key = "withdrawal_history_empty") {
                        GlassEmptyState(
                            icon = Icons.Rounded.CurrencyRupee,
                            title = "No Withdrawal Requests Yet",
                            message = "Once your available balance reaches ${settings.minWithdrawalCoins} coins, submit a UPI request above."
                        )
                    }
                } else {
                    items(withdrawals, key = { it.id }) { wd ->
                        WithdrawalHistoryCard(wd)
                    }
                }
            }

            "REDEEM" -> {
                item(key = "redeem_code_card") {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = true,
                        accentGlow = ElectricBlue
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
                                        tint = ElectricBlue,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Redeem Promo Code",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = DeepBlack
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
                                color = DarkGrey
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
                                    accentColor = DeepBlack,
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
                                    .background(SoftWhite)
                                    .border(1.dp, BorderGrey, RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "Server-side verification enforced • Limit 1 redemption per account per code • Expired or depleted codes are automatically rejected.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedGrey
                                )
                            }
                        }
                    }
                }

                item(key = "redeem_history_header") {
                    GlassSectionHeader(
                        title = "Redeem History",
                        subtitle = "${redemptions.size} codes claimed"
                    )
                }

                if (redemptions.isEmpty()) {
                    item(key = "redeem_history_empty") {
                        GlassEmptyState(
                            icon = Icons.Rounded.ConfirmationNumber,
                            title = "No Codes Redeemed Yet",
                            message = "Valid promo codes you claim will appear here with instant coin credit records."
                        )
                    }
                } else {
                    items(redemptions, key = { it.id }) { item ->
                        RedeemHistoryCard(item)
                    }
                }
            }

            "LEDGER" -> {
                item(key = "tx_history_header") {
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
                                        .background(if (selected) ElectricBlue else PureWhite)
                                        .border(
                                            1.dp,
                                            if (selected) ElectricBlue else BorderGreyStrong,
                                            RoundedCornerShape(50)
                                        )
                                        .clickable { ledgerFilter = id }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                        .testTag("ledger_filter_$id")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) PureWhite else DarkGrey
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredTransactions.isEmpty()) {
                    item(key = "tx_history_empty") {
                        GlassEmptyState(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "Ledger Empty",
                            message = "Redeemed codes, approved tasks, verified ad rewards, referral bonuses, and UPI withdrawals appear here."
                        )
                    }
                } else {
                    items(filteredTransactions, key = { it.id }) { tx ->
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
