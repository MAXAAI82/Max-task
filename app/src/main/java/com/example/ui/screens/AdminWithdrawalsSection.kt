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
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Send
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

private data class PendingLegacyAction(
    val request: WithdrawalRequest,
    val nextStatus: String
)

private data class PendingRejectAction(
    val request: WithdrawalRequest
)

@Composable
fun AdminWithdrawalsSection(
    withdrawals: List<WithdrawalRequest>,
    busy: Boolean,
    onUpdateWithdrawalStatus: (WithdrawalRequest, String, String, String?) -> Unit,
    onFulfillPayoutRequest: (WithdrawalRequest, String, String?, String?, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var typeFilter by remember { mutableStateOf("ALL") } // ALL, REDEEM_CODE, UPI
    var statusFilter by remember { mutableStateOf("ALL") } // ALL, PENDING, COMPLETED, REJECTED
    var pendingLegacyAction by remember { mutableStateOf<PendingLegacyAction?>(null) }
    var pendingRejectAction by remember { mutableStateOf<PendingRejectAction?>(null) }

    val pendingCount = withdrawals.count { it.status == "PENDING" }
    val redeemPendingCount = withdrawals.count { it.status == "PENDING" && it.isRedeemCode }
    val completedList = withdrawals.filter { it.status == "COMPLETED" || it.status == "PAID" }
    val paidTotalCoins = completedList.sumOf { it.effectiveCoins }
    val rejectedCount = withdrawals.count { it.status == "REJECTED" }

    val filtered = remember(withdrawals, typeFilter, statusFilter) {
        withdrawals.filter { wd ->
            val matchesType = when (typeFilter) {
                "REDEEM_CODE" -> wd.isRedeemCode
                "UPI" -> !wd.isRedeemCode
                else -> true
            }
            val matchesStatus = when (statusFilter) {
                "ALL" -> true
                "COMPLETED" -> wd.status == "COMPLETED" || wd.status == "PAID"
                else -> wd.status == statusFilter
            }
            matchesType && matchesStatus
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // KPI Summary
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PayoutKpiBox("Pending", "$pendingCount ($redeemPendingCount Codes)", ElectricBlue, Modifier.weight(1f))
            PayoutKpiBox("Completed", "${completedList.size}", DeepBlack, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PayoutKpiBox("Paid Coins", "%,d".format(paidTotalCoins), ElectricBlue, Modifier.weight(1f))
            PayoutKpiBox("Rejected", "$rejectedCount", DeepBlack, Modifier.weight(1f))
        }

        // Payout Fulfillment Notice
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentGlow = BorderBlueSubtle,
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "Payout fulfillment guide",
                    tint = ElectricBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "For Google Play Redeem Codes: paste the 16-digit code and tap Approve & Send Code so it appears directly in the user's Wallet History. For UPI Cash: transfer manually, optionally enter UTR, and tap Mark Paid. Reject & Refund restores reserved coins once.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
            }
        }

        // Type Filter Ribbon: ALL | Redeem Codes | UPI Cash
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "ALL" to "All Types",
                "REDEEM_CODE" to "Redeem Codes",
                "UPI" to "UPI Cash"
            ).forEach { (id, label) ->
                val selected = typeFilter == id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) DeepBlack else PureWhite)
                        .border(1.dp, if (selected) DeepBlack else BorderGrey, RoundedCornerShape(50))
                        .clickable { typeFilter = id }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .testTag("admin_payout_type_$id")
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

        // Status Filter Ribbon
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("ALL", "PENDING", "COMPLETED", "REJECTED"), key = { it }) { filter ->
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
                title = "No Payout Requests",
                message = "User Google Play Redeem Code and UPI Cash withdrawal requests will appear here."
            )
        } else {
            filtered.forEach { wd ->
                AdminPayoutRequestCard(
                    wd = wd,
                    busy = busy,
                    onCopyText = { label, text ->
                        clipboard.setText(AnnotatedString(text))
                        onNotify("Copied $label: $text")
                    },
                    onApproveAndSendCode = { code ->
                        onFulfillPayoutRequest(
                            wd,
                            "COMPLETED",
                            code,
                            null,
                            "Google Play Redeem Code delivered"
                        )
                    },
                    onMarkUpiPaid = { utr ->
                        onFulfillPayoutRequest(
                            wd,
                            "COMPLETED",
                            null,
                            utr.takeIf { it.isNotBlank() },
                            if (utr.isNotBlank()) "UPI Cash sent (UTR: $utr)" else "UPI Cash paid"
                        )
                    },
                    onRequestReject = { pendingRejectAction = PendingRejectAction(wd) },
                    onLegacyAction = { nextStatus -> pendingLegacyAction = PendingLegacyAction(wd, nextStatus) }
                )
            }
        }
    }

    pendingRejectAction?.let { reject ->
        AdminRejectPayoutDialog(
            request = reject.request,
            busy = busy,
            onDismiss = { pendingRejectAction = null },
            onConfirm = { note ->
                if (reject.request.sourceCollection == "withdrawals") {
                    onUpdateWithdrawalStatus(reject.request, "REJECTED", note, null)
                } else {
                    onFulfillPayoutRequest(reject.request, "REJECTED", null, null, note)
                }
                pendingRejectAction = null
            }
        )
    }

    pendingLegacyAction?.let { action ->
        AdminLegacyWithdrawalActionDialog(
            action = action,
            busy = busy,
            onDismiss = { pendingLegacyAction = null },
            onConfirm = { note, paymentRef ->
                onUpdateWithdrawalStatus(action.request, action.nextStatus, note, paymentRef)
                pendingLegacyAction = null
            }
        )
    }
}

@Composable
private fun AdminPayoutRequestCard(
    wd: WithdrawalRequest,
    busy: Boolean,
    onCopyText: (label: String, text: String) -> Unit,
    onApproveAndSendCode: (code: String) -> Unit,
    onMarkUpiPaid: (utr: String) -> Unit,
    onRequestReject: () -> Unit,
    onLegacyAction: (nextStatus: String) -> Unit
) {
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

    var redeemCodeInput by remember(wd.id) { mutableStateOf("") }
    var utrInput by remember(wd.id) { mutableStateOf("") }
    val isLegacy = wd.sourceCollection == "withdrawals"
    val statusNorm = wd.status.uppercase()

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_wd_card_${wd.id}"),
        accentGlow = when (statusNorm) {
            "PENDING", "APPROVED", "PROCESSING", "PAID", "COMPLETED" -> ElectricBlue
            else -> BorderGrey
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header Row: Icon + Type/Tier Title + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (wd.isRedeemCode) {
                        GooglePlayPrismIcon(size = 38.dp)
                    } else {
                        UpiCashBadgeIcon(size = 38.dp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = wd.displayTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = DeepBlack
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (wd.isRedeemCode) IceBlueTint else SoftWhite)
                                    .border(1.dp, if (wd.isRedeemCode) BorderBlueSubtle else BorderGrey, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (wd.isRedeemCode) "PLAY CODE" else "UPI CASH",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
                                    ),
                                    color = if (wd.isRedeemCode) ElectricBlue else DarkGrey
                                )
                            }
                        }
                        Text(
                            text = "${wd.userName} (${wd.userEmail})",
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkGrey
                        )
                    }
                }
                GlassStatusPill(
                    label = statusNorm,
                    statusType = if (statusNorm == "COMPLETED") "PAID" else statusNorm
                )
            }

            // Target destination (Delivery Contact or UPI ID with Copy button)
            val destinationLabel = if (wd.isRedeemCode) "Delivery Contact" else "UPI ID"
            val destinationValue = if (wd.isRedeemCode) {
                wd.deliveryContact?.takeIf { it.isNotBlank() } ?: wd.userEmail
            } else {
                wd.upiId
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SoftWhite)
                    .border(1.dp, BorderGrey, RoundedCornerShape(10.dp))
                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = destinationLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MutedGrey
                    )
                    Text(
                        text = destinationValue,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = DeepBlack
                    )
                }
                IconButton(
                    onClick = { onCopyText(destinationLabel, destinationValue) }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy $destinationLabel",
                        tint = ElectricBlue,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Coins & Timestamp Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "%,d COINS".format(wd.effectiveCoins),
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

            // Delivered Redeem Code display (when COMPLETED)
            if (wd.isRedeemCode && !wd.redeemCode.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(IceBlueTint)
                        .border(1.dp, BorderBlueSubtle, RoundedCornerShape(10.dp))
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Redeem,
                            contentDescription = "Delivered Code",
                            tint = ElectricBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "Code: ${wd.redeemCode}",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = DeepBlack
                            )
                            if (paidStr != null) {
                                Text(
                                    text = "Sent on $paidStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DarkGrey
                                )
                            }
                        }
                    }
                    IconButton(onClick = { onCopyText("Redeem Code", wd.redeemCode) }) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy Redeem Code",
                            tint = ElectricBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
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

            if (statusNorm == "REJECTED" && wd.reservedRefunded) {
                Text(
                    text = "Reserved coins refunded to user wallet",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = DarkGrey
                )
            }

            if (!wd.adminNote.isNullOrBlank()) {
                Text(
                    text = "Note: ${wd.adminNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
            }

            // Admin Fulfillment Controls
            if (!isLegacy && statusNorm == "PENDING") {
                if (wd.isRedeemCode) {
                    // Direct Google Play Redeem Code Fulfillment
                    GlassTextField(
                        value = redeemCodeInput,
                        onValueChange = { redeemCodeInput = it.uppercase().take(64) },
                        label = "Paste 16-Digit Google Play Redeem Code *",
                        placeholder = "e.g. ABCD-EFGH-1234-5678",
                        testTagName = "admin_redeem_code_input_${wd.id}"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPrimaryButton(
                            text = "Approve & Send Code",
                            icon = Icons.Rounded.Send,
                            enabled = !busy && redeemCodeInput.trim().length >= 4,
                            testTagName = "admin_send_code_${wd.id}",
                            onClick = {
                                onApproveAndSendCode(redeemCodeInput.trim())
                                redeemCodeInput = ""
                            },
                            modifier = Modifier.weight(1.25f)
                        )
                        GlassSecondaryButton(
                            text = "Reject",
                            icon = Icons.Rounded.Close,
                            accentColor = DeepBlack,
                            enabled = !busy,
                            testTagName = "admin_reject_wd_${wd.id}",
                            onClick = onRequestReject,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                } else {
                    // Direct UPI Cash Fulfillment
                    GlassTextField(
                        value = utrInput,
                        onValueChange = { utrInput = it.trim().take(64) },
                        label = "UPI UTR / Reference (Optional)",
                        placeholder = "e.g. 434512345678",
                        testTagName = "admin_upi_utr_input_${wd.id}"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPrimaryButton(
                            text = "Mark Paid",
                            icon = Icons.Rounded.Paid,
                            enabled = !busy,
                            testTagName = "admin_paid_wd_${wd.id}",
                            onClick = {
                                onMarkUpiPaid(utrInput.trim())
                                utrInput = ""
                            },
                            modifier = Modifier.weight(1.1f)
                        )
                        GlassSecondaryButton(
                            text = "Reject & Refund",
                            icon = Icons.Rounded.Close,
                            accentColor = DeepBlack,
                            enabled = !busy,
                            testTagName = "admin_reject_wd_${wd.id}",
                            onClick = onRequestReject,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }
            } else if (isLegacy) {
                // Backward compatibility for legacy /withdrawals collection documents
                when (statusNorm) {
                    "PENDING" -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPrimaryButton(
                                text = "Approve",
                                icon = Icons.Rounded.Check,
                                enabled = !busy,
                                testTagName = "admin_approve_wd_${wd.id}",
                                onClick = { onLegacyAction("APPROVED") },
                                modifier = Modifier.weight(1f)
                            )
                            GlassSecondaryButton(
                                text = "Reject & Refund",
                                icon = Icons.Rounded.Close,
                                accentColor = DeepBlack,
                                enabled = !busy,
                                testTagName = "admin_reject_wd_${wd.id}",
                                onClick = onRequestReject,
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
                                onClick = { onLegacyAction("PROCESSING") },
                                modifier = Modifier.weight(1f)
                            )
                            GlassPrimaryButton(
                                text = "Mark Paid",
                                icon = Icons.Rounded.Paid,
                                enabled = !busy,
                                testTagName = "admin_paid_wd_${wd.id}",
                                onClick = { onLegacyAction("PAID") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    "PROCESSING" -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPrimaryButton(
                                text = "Mark Paid (UTR)",
                                icon = Icons.Rounded.Paid,
                                enabled = !busy,
                                testTagName = "admin_paid_proc_wd_${wd.id}",
                                onClick = { onLegacyAction("PAID") },
                                modifier = Modifier.weight(1f)
                            )
                            GlassSecondaryButton(
                                text = "Reject & Refund",
                                icon = Icons.Rounded.Close,
                                accentColor = DeepBlack,
                                enabled = !busy,
                                testTagName = "admin_reject_proc_wd_${wd.id}",
                                onClick = onRequestReject,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminRejectPayoutDialog(
    request: WithdrawalRequest,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (note: String) -> Unit
) {
    var note by remember(request.id) {
        mutableStateOf("Request rejected — %,d reserved coins refunded to wallet".format(request.effectiveCoins))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = "Reject & Refund Payout?",
                color = DeepBlack,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${request.userName} • ${request.displayTitle} (%,d coins)".format(request.effectiveCoins),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ElectricBlue
                )
                Text(
                    text = "Rejecting will automatically return %,d reserved coins back to the user's available wallet balance (exact-once refund).".format(request.effectiveCoins),
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
                GlassTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Rejection Reason",
                    singleLine = false,
                    maxLines = 3,
                    testTagName = "admin_reject_reason_input"
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = { onConfirm(note.trim()) },
                modifier = Modifier.testTag("admin_confirm_reject_button")
            ) {
                Text("Reject & Refund", color = ElectricBlue, fontWeight = FontWeight.Bold)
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
private fun AdminLegacyWithdrawalActionDialog(
    action: PendingLegacyAction,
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = when (action.nextStatus) {
                    "APPROVED" -> "Approve UPI Withdrawal"
                    "PROCESSING" -> "Mark as Processing"
                    else -> "Confirm UPI Payment (Mark Paid)"
                },
                color = DeepBlack,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${action.request.userName} • ${action.request.effectiveCoins} COINS • ${action.request.upiId}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ElectricBlue
                )
                if (isPaidAction) {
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
                onClick = { onConfirm(note.trim(), if (isPaidAction) utrRef.trim() else null) },
                modifier = Modifier.testTag("admin_wd_confirm_button")
            ) {
                Text("Confirm", color = ElectricBlue, fontWeight = FontWeight.Bold)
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
                fontSize = 16.sp,
                color = accent
            )
        }
    }
}
