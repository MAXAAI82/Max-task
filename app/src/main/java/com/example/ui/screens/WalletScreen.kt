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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Send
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdClaim
import com.example.data.model.AppSettings
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.CoinValueText
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
import com.example.ui.theme.BorderBlueSubtle
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.DarkGrey
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedGrey
import com.example.ui.theme.SoftWhite
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun WalletScreen(
    profile: UserProfile?,
    settings: AppSettings,
    submissions: List<TaskSubmission>,
    adClaims: List<AdClaim>,
    withdrawals: List<WithdrawalRequest>,
    transactions: List<WalletTransaction>,
    actionBusy: Boolean,
    onRequestWithdrawal: (upiId: String, amountText: String) -> Unit
) {
    var upiId by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }

    val available = profile?.availableBalance ?: 0L
    val totalEarned = profile?.totalEarned ?: 0L
    val pendingRewards = remember(submissions, adClaims) {
        submissions.filter { it.status == "PENDING" }.sumOf { it.rewardCoins } +
            adClaims.filter { it.status == "PENDING_VERIFICATION" }.sumOf { it.rewardCoins }
    }

    val upiValid = remember(upiId) {
        upiId.trim().matches(Regex("^[a-zA-Z0-9._\\-]+@[a-zA-Z0-9]+$"))
    }
    val parsedAmount = amountText.trim().toLongOrNull() ?: 0L
    val canSubmit = settings.withdrawalsEnabled &&
        profile?.accountBlocked != true &&
        upiValid &&
        parsedAmount >= settings.minWithdrawalCoins &&
        parsedAmount <= available &&
        !actionBusy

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
                    text = "Backend-protected balances and UPI payout ledger",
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
                    Text(
                        text = "AVAILABLE BALANCE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ElectricBlue
                    )
                    Spacer(Modifier.height(6.dp))
                    CoinValueText(coins = available, fontSizeSp = 34, color = DeepBlack)
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WalletStatBox(
                            label = "Total Earnings",
                            value = "$totalEarned",
                            accent = ElectricBlue,
                            modifier = Modifier.weight(1f)
                        )
                        WalletStatBox(
                            label = "Pending Rewards",
                            value = "$pendingRewards",
                            accent = DeepBlack,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // UPI Withdrawal Request Form
        item(key = "withdrawal_form") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = BorderGrey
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
                            text = "UPI Withdrawal Request",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = DeepBlack
                        )
                        GlassStatusPill(
                            label = "MIN ${settings.minWithdrawalCoins}",
                            statusType = if (settings.withdrawalsEnabled) "ACTIVE" else "DISABLED"
                        )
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
                        placeholder = "Minimum ${settings.minWithdrawalCoins} coins",
                        testTagName = "withdrawal_amount_input"
                    )

                    // Quick Fill Chips
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val presets = listOf(
                            "Min" to settings.minWithdrawalCoins,
                            "50%" to (available / 2L).coerceAtLeast(settings.minWithdrawalCoins),
                            "Max" to available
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

                    if (upiId.isNotBlank() && !upiValid) {
                        Text(
                            text = "Enter a valid UPI handle (e.g. username@okicici or mobile@ybl).",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = DeepBlack
                        )
                    } else if (parsedAmount > available) {
                        Text(
                            text = "Amount exceeds your available balance ($available coins).",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = DeepBlack
                        )
                    }

                    GlassPrimaryButton(
                        text = if (settings.withdrawalsEnabled) "Submit Withdrawal Request" else "Withdrawals Paused",
                        icon = Icons.Rounded.Send,
                        enabled = canSubmit,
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

        // Withdrawal History
        item(key = "withdrawal_history_header") {
            GlassSectionHeader(
                title = "Withdrawal History",
                subtitle = "${withdrawals.size} UPI payout requests"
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
                val dateStr = remember(wd.createdAt) {
                    wd.createdAt?.let {
                        SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
                    } ?: "Just now"
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    accentGlow = if (wd.status == "APPROVED") ElectricBlue else BorderGrey
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = wd.upiId,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = DeepBlack
                                )
                                Text(
                                    text = dateStr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedGrey
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${wd.amountCoins} COINS",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = ElectricBlue
                                )
                                Spacer(Modifier.height(4.dp))
                                GlassStatusPill(label = wd.status, statusType = wd.status)
                            }
                        }
                        if (!wd.adminNote.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Admin: ${wd.adminNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkGrey
                            )
                        }
                    }
                }
            }
        }

        // Transaction History
        item(key = "tx_history_header") {
            GlassSectionHeader(
                title = "Transaction Ledger",
                subtitle = "Immutable backend audit log"
            )
        }

        if (transactions.isEmpty()) {
            item(key = "tx_history_empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "Ledger Empty",
                    message = "All approved task rewards, verified ad payouts, referral bonuses, and withdrawals will appear here."
                )
            }
        } else {
            items(transactions, key = { it.id }) { tx ->
                TransactionRowCard(tx)
            }
        }
    }
}

@Composable
private fun WalletStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SoftWhite)
            .border(1.dp, BorderGrey, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DarkGrey
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "$value COINS",
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = accent
        )
    }
}
