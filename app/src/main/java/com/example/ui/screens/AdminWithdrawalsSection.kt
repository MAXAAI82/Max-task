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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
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
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import java.text.SimpleDateFormat
import java.util.Locale

private data class PendingPayoutAction(
    val request: WithdrawalRequest,
    val nextStatus: String
)

@Composable
fun AdminWithdrawalsSection(
    withdrawals: List<WithdrawalRequest>,
    busy: Boolean,
    onUpdateWithdrawalStatus: (WithdrawalRequest, String, String, String?) -> Unit,
    onNotify: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var statusFilter by remember { mutableStateOf("ALL") }
    var pendingAction by remember { mutableStateOf<PendingPayoutAction?>(null) }

    val pendingCount = withdrawals.count { it.status == "PENDING" }
    val inProgressCount = withdrawals.count { it.status == "APPROVED" || it.status == "PROCESSING" }
    val paidList = withdrawals.filter { it.status == "PAID" }
    val paidTotalCoins = paidList.sumOf { it.amountCoins }
    val rejectedCount = withdrawals.count { it.status == "REJECTED" }

    val filtered = remember(withdrawals, statusFilter) {
        if (statusFilter == "ALL") withdrawals else withdrawals.filter { it.status == statusFilter }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // KPI Summary
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PayoutKpiBox("Pending", "$pendingCount", ElectricBlue, Modifier.weight(1f))
            PayoutKpiBox("In Progress", "$inProgressCount", DeepBlack, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PayoutKpiBox("Paid (${paidList.size})", "$paidTotalCoins", ElectricBlue, Modifier.weight(1f))
            PayoutKpiBox("Rejected", "$rejectedCount", DeepBlack, Modifier.weight(1f))
        }

        // Honest Manual UPI Payout Verification Notice
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentGlow = BorderBlueSubtle,
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "Manual UPI verification policy",
                    tint = ElectricBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Approving a withdrawal does NOT send UPI funds or mark it Paid automatically. Transfer funds manually via your bank/UPI app or payment provider, then mark Paid with the verified UTR/reference. Rejecting refunds reserved coins to the user once.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
            }
        }

        // Filter Ribbon
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("ALL", "PENDING", "APPROVED", "PROCESSING", "PAID", "REJECTED"), key = { it }) { filter ->
                val selected = statusFilter == filter
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) ElectricBlue else PureWhite)
                        .border(1.dp, if (selected) ElectricBlue else BorderGrey, RoundedCornerShape(50))
                        .clickable { statusFilter = filter }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("admin_wd_filter_$filter")
                ) {
                    Text(
                        text = filter,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) PureWhite else DarkGrey
                    )
                }
            }
        }

        // Requests List
        if (filtered.isEmpty()) {
            GlassEmptyState(
                icon = Icons.Rounded.AccountBalance,
                title = "No Withdrawals in $statusFilter",
                message = "User UPI withdrawal requests and payout history will appear here."
            )
        } else {
            filtered.forEach { wd ->
                val createdStr = remember(wd.createdAt) {
                    wd.createdAt?.let {
                        SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
                    } ?: "Just now"
                }
                val paidStr = remember(wd.paidAt) {
                    wd.paidAt?.let {
                        SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
                    }
                }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_wd_card_${wd.id}"),
                    accentGlow = when (wd.status) {
                        "PENDING", "APPROVED", "PROCESSING", "PAID" -> ElectricBlue
                        else -> BorderGrey
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = wd.upiId,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = DeepBlack
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(wd.upiId))
                                        onNotify("Copied UPI ID: ${wd.upiId}")
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy UPI ID",
                                        tint = ElectricBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            GlassStatusPill(label = wd.status, statusType = wd.status)
                        }

                        Text(
                            text = "${wd.userName} (${wd.userEmail})",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = DeepBlack
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${wd.amountCoins} COINS",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = ElectricBlue
                            )
                            Text(
                                text = createdStr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedGrey
                            )
                        }

                        if (wd.amountReserved && wd.status != "PAID" && wd.status != "REJECTED") {
                            Text(
                                text = "Balance reserved in user escrow",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ElectricBlue
                            )
                        } else if (wd.status == "REJECTED" && wd.reservedRefunded) {
                            Text(
                                text = "Reserved coins refunded to user wallet",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = DarkGrey
                            )
                        }

                        if (!wd.paymentReference.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(IceBlueTint)
                                    .border(1.dp, BorderBlueSubtle, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Verified UTR",
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "UTR: ${wd.paymentReference}" + if (paidStr != null) " • $paidStr" else "",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = DeepBlack
                                )
                            }
                        }

                        if (!wd.adminNote.isNullOrBlank()) {
                            Text(
                                text = "Note: ${wd.adminNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkGrey
                            )
                        }

                        // Multi-stage status controls (Never auto-marks Paid on Approval)
                        when (wd.status) {
                            "PENDING" -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassPrimaryButton(
                                        text = "Approve",
                                        icon = Icons.Rounded.Check,
                                        enabled = !busy,
                                        testTagName = "admin_approve_wd_${wd.id}",
                                        onClick = { pendingAction = PendingPayoutAction(wd, "APPROVED") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    GlassSecondaryButton(
                                        text = "Reject & Refund",
                                        icon = Icons.Rounded.Close,
                                        accentColor = DeepBlack,
                                        enabled = !busy,
                                        testTagName = "admin_reject_wd_${wd.id}",
                                        onClick = { pendingAction = PendingPayoutAction(wd, "REJECTED") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            "APPROVED" -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassSecondaryButton(
                                        text = "Processing",
                                        icon = Icons.Rounded.Sync,
                                        accentColor = ElectricBlue,
                                        enabled = !busy,
                                        testTagName = "admin_processing_wd_${wd.id}",
                                        onClick = { pendingAction = PendingPayoutAction(wd, "PROCESSING") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    GlassPrimaryButton(
                                        text = "Mark Paid",
                                        icon = Icons.Rounded.Paid,
                                        enabled = !busy,
                                        testTagName = "admin_paid_wd_${wd.id}",
                                        onClick = { pendingAction = PendingPayoutAction(wd, "PAID") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                GlassSecondaryButton(
                                    text = "Reject & Refund Coins",
                                    icon = Icons.Rounded.Close,
                                    accentColor = DeepBlack,
                                    enabled = !busy,
                                    testTagName = "admin_reject_approved_wd_${wd.id}",
                                    onClick = { pendingAction = PendingPayoutAction(wd, "REJECTED") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            "PROCESSING" -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassPrimaryButton(
                                        text = "Mark Paid (UTR)",
                                        icon = Icons.Rounded.Paid,
                                        enabled = !busy,
                                        testTagName = "admin_paid_proc_wd_${wd.id}",
                                        onClick = { pendingAction = PendingPayoutAction(wd, "PAID") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    GlassSecondaryButton(
                                        text = "Reject & Refund",
                                        icon = Icons.Rounded.Close,
                                        accentColor = DeepBlack,
                                        enabled = !busy,
                                        testTagName = "admin_reject_proc_wd_${wd.id}",
                                        onClick = { pendingAction = PendingPayoutAction(wd, "REJECTED") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingAction?.let { action ->
        AdminWithdrawalActionDialog(
            action = action,
            busy = busy,
            onDismiss = { pendingAction = null },
            onConfirm = { note, paymentRef ->
                onUpdateWithdrawalStatus(action.request, action.nextStatus, note, paymentRef)
                pendingAction = null
            }
        )
    }
}

@Composable
private fun AdminWithdrawalActionDialog(
    action: PendingPayoutAction,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (note: String, paymentRef: String?) -> Unit
) {
    val isPaidAction = action.nextStatus == "PAID"
    var note by remember(action) {
        mutableStateOf(
            when (action.nextStatus) {
                "APPROVED" -> "Approved — queued for UPI transfer"
                "PROCESSING" -> "UPI payout initiated"
                "PAID" -> "UPI payout completed and verified"
                else -> "Request rejected — reserved coins refunded"
            }
        )
    }
    var utrRef by remember(action) { mutableStateOf("") }

    val title = when (action.nextStatus) {
        "APPROVED" -> "Approve UPI Withdrawal"
        "PROCESSING" -> "Mark as Processing"
        "PAID" -> "Confirm UPI Payment (Mark Paid)"
        else -> "Reject & Refund Withdrawal"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(text = title, color = DeepBlack, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SoftWhite)
                        .border(1.dp, BorderGrey, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Column {
                        Text(
                            text = "${action.request.userName} • ${action.request.amountCoins} COINS",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ElectricBlue
                        )
                        Text(
                            text = "UPI: ${action.request.upiId}",
                            fontFamily = MonoFontFamily,
                            fontSize = 12.sp,
                            color = DeepBlack
                        )
                    }
                }

                if (isPaidAction) {
                    Text(
                        text = "Only mark Paid AFTER completing the real UPI transfer externally and verifying the UTR/reference number.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = DeepBlack
                    )
                    GlassTextField(
                        value = utrRef,
                        onValueChange = { utrRef = it.trim().take(64) },
                        label = "Verified UPI UTR / Reference ID *",
                        placeholder = "e.g. 434512345678",
                        testTagName = "admin_wd_utr_input"
                    )
                }

                GlassTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Admin Note",
                    singleLine = false,
                    maxLines = 3,
                    testTagName = "admin_wd_note_input"
                )
            }
        },
        confirmButton = {
            val canConfirm = !busy && (!isPaidAction || utrRef.trim().length >= 4)
            TextButton(
                enabled = canConfirm,
                onClick = {
                    onConfirm(note.trim(), if (isPaidAction) utrRef.trim() else null)
                },
                modifier = Modifier.testTag("admin_wd_confirm_button")
            ) {
                Text(
                    text = when (action.nextStatus) {
                        "PAID" -> "Confirm Paid"
                        "REJECTED" -> "Reject & Refund"
                        else -> "Confirm"
                    },
                    color = ElectricBlue,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DarkGrey)
            }
        }
    )
}

@Composable
private fun PayoutKpiBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        accentGlow = if (accent == ElectricBlue) ElectricBlue else BorderGrey,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = DarkGrey)
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = accent
            )
        }
    }
}
