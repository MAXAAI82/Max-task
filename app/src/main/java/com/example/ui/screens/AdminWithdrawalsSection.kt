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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UiState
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

private val RejectRed = Color(0xFFDC2626)

@Composable
fun AdminWithdrawalsSection(
    withdrawalsState: UiState<List<WithdrawalRequest>>,
    busy: Boolean,
    onUpdateWithdrawalStatus: (WithdrawalRequest, String, String, String?) -> Unit,
    onFulfillPayoutRequest: (WithdrawalRequest, String, String?, String?, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var typeFilter by remember { mutableStateOf("ALL") } // ALL, REDEEM_CODE, UPI
    var statusFilter by remember { mutableStateOf("ALL") } // ALL, PENDING, APPROVED, REJECTED
    var approveDialogTarget by remember { mutableStateOf<WithdrawalRequest?>(null) }
    var rejectDialogTarget by remember { mutableStateOf<WithdrawalRequest?>(null) }

    when (withdrawalsState) {
        UiState.Loading -> {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = ElectricBlue,
                        strokeWidth = 3.dp,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("admin_withdrawals_loading_spinner")
                    )
                    Text(
                        text = "Loading withdrawal & payout requests...",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = DarkGrey
                    )
                }
            }
            return
        }

        is UiState.Error -> {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_withdrawals_error_card"),
                accentGlow = RejectRed
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "Withdrawals load error",
                        tint = RejectRed,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Could Not Load Withdrawals",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = RejectRed
                        )
                        Text(
                            text = withdrawalsState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = DeepBlack
                        )
                    }
                }
            }
            return
        }

        is UiState.Success -> Unit
    }

    val withdrawals = withdrawalsState.data
    val pendingCount = withdrawals.count { it.status.equals("PENDING", ignoreCase = true) }
    val redeemPendingCount = withdrawals.count { it.status.equals("PENDING", ignoreCase = true) && it.isRedeemCode }
    val approvedList = withdrawals.filter {
        val s = it.status.uppercase()
        s == "APPROVED" || s == "COMPLETED" || s == "PAID"
    }
    val paidTotalCoins = approvedList.sumOf { it.effectiveCoins }
    val rejectedCount = withdrawals.count { it.status.equals("REJECTED", ignoreCase = true) }

    val filtered = remember(withdrawals, typeFilter, statusFilter) {
        withdrawals.filter { wd ->
            val matchesType = when (typeFilter) {
                "REDEEM_CODE" -> wd.isRedeemCode
                "UPI" -> !wd.isRedeemCode
                else -> true
            }
            val s = wd.status.uppercase()
            val matchesStatus = when (statusFilter) {
                "ALL" -> true
                "APPROVED" -> s == "APPROVED" || s == "COMPLETED" || s == "PAID"
                else -> s == statusFilter
            }
            matchesType && matchesStatus
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_withdrawals_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // KPI Summary
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PayoutKpiBox("Pending", "$pendingCount ($redeemPendingCount Codes)", ElectricBlue, Modifier.weight(1f))
            PayoutKpiBox("Approved", "${approvedList.size}", DeepBlack, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PayoutKpiBox("Paid Coins", "%,d".format(paidTotalCoins), ElectricBlue, Modifier.weight(1f))
            PayoutKpiBox("Rejected", "$rejectedCount", RejectRed, Modifier.weight(1f))
        }

        // Payout Fulfillment Guide
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentGlow = BorderBlueSubtle,
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "Withdrawals guide",
                    tint = ElectricBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Tap Approve & Send Code to enter a Google Play Redeem Code or UPI UTR, update status to APPROVED, save lastRedeemCode on the user, and clear reserved balance. Reject & Refund returns coins to availableBalance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
            }
        }

        // Type Filter Ribbon: ALL | Redeem Codes | UPI Cash
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
                listOf(
                    "ALL" to "All Types",
                    "REDEEM_CODE" to "Google Play Codes",
                    "UPI" to "UPI Cash"
                ),
                key = { it.first }
            ) { (id, label) ->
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
                        color = if (selected) PureWhite else DarkGrey,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Status Filter Ribbon: ALL | PENDING | APPROVED | REJECTED
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("ALL", "PENDING", "APPROVED", "REJECTED"), key = { it }) { filter ->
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
                        color = if (selected) PureWhite else DarkGrey,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Requests List
        if (filtered.isEmpty()) {
            GlassEmptyState(
                icon = Icons.Rounded.AccountBalance,
                title = "No Withdrawal Requests",
                message = "User Google Play Redeem Code and UPI Cash withdrawal requests from payout_requests and withdrawals will appear here."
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
                    onOpenApproveDialog = { approveDialogTarget = wd },
                    onOpenRejectDialog = { rejectDialogTarget = wd }
                )
            }
        }
    }

    approveDialogTarget?.let { req ->
        AdminApproveAndSendCodeDialog(
            request = req,
            busy = busy,
            onDismiss = { approveDialogTarget = null },
            onConfirm = { codeOrUtr, adminNote ->
                val isRedeem = req.isRedeemCode
                if (req.sourceCollection == "withdrawals") {
                    onFulfillPayoutRequest(
                        req,
                        "APPROVED",
                        null,
                        codeOrUtr.takeIf { it.isNotBlank() },
                        adminNote
                    )
                } else {
                    onFulfillPayoutRequest(
                        req,
                        "APPROVED",
                        if (isRedeem) codeOrUtr.trim() else null,
                        if (!isRedeem) codeOrUtr.trim().takeIf { it.isNotBlank() } else null,
                        adminNote
                    )
                }
                approveDialogTarget = null
            }
        )
    }

    rejectDialogTarget?.let { req ->
        AdminRejectPayoutDialog(
            request = req,
            busy = busy,
            onDismiss = { rejectDialogTarget = null },
            onConfirm = { note ->
                if (req.sourceCollection == "withdrawals") {
                    onUpdateWithdrawalStatus(req, "REJECTED", note, null)
                } else {
                    onFulfillPayoutRequest(req, "REJECTED", null, null, note)
                }
                rejectDialogTarget = null
            }
        )
    }
}

@Composable
private fun AdminPayoutRequestCard(
    wd: WithdrawalRequest,
    busy: Boolean,
    onCopyText: (label: String, text: String) -> Unit,
    onOpenApproveDialog: () -> Unit,
    onOpenRejectDialog: () -> Unit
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

    val statusNorm = wd.status.uppercase()
    val rewardTypeLabel = if (wd.isRedeemCode) "Google Play Redeem Code" else "UPI Cash"
    val amountDisplay = when {
        wd.amountInr > 0L -> "₹${wd.amountInr}"
        wd.tierLabel.isNotBlank() -> wd.tierLabel
        else -> "₹—"
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_wd_card_${wd.id}"),
        accentGlow = when (statusNorm) {
            "PENDING", "APPROVED", "COMPLETED", "PAID" -> ElectricBlue
            "REJECTED" -> RejectRed
            else -> BorderGrey
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header Row: Icon + Reward Type + Rupee Amount + Status Pill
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
                                text = "$amountDisplay • $rewardTypeLabel",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = DeepBlack,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${wd.userName} • ${wd.userEmail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkGrey,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "UID: ${wd.userId}",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = MutedGrey,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                GlassStatusPill(
                    label = statusNorm,
                    statusType = when (statusNorm) {
                        "APPROVED", "COMPLETED", "PAID" -> "PAID"
                        else -> statusNorm
                    }
                )
            }

            // Target destination (Delivery Details or UPI ID with Copy button)
            val destinationLabel = if (wd.isRedeemCode) "Delivery Contact / Email" else "UPI ID"
            val destinationValue = if (wd.isRedeemCode) {
                wd.deliveryContact?.takeIf { it.isNotBlank() } ?: wd.userEmail
            } else {
                wd.upiId.ifBlank { wd.deliveryContact.orEmpty() }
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
                        text = destinationValue.ifBlank { "Not specified" },
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = DeepBlack
                    )
                }
                if (destinationValue.isNotBlank()) {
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
            }

            // Coins Deducted, Rupee Amount & Timestamp Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "%,d COINS • %s".format(wd.effectiveCoins, amountDisplay),
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = ElectricBlue
                )
                Text(
                    text = createdStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedGrey
                )
            }

            // Delivered Redeem Code display
            if (!wd.redeemCode.isNullOrBlank()) {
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
                                text = "Redeem Code: ${wd.redeemCode}",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = DeepBlack
                            )
                            if (paidStr != null) {
                                Text(
                                    text = "Approved on $paidStr",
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
                    text = "Reserved coins refunded to user's available wallet balance",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = RejectRed
                )
            }

            if (!wd.adminNote.isNullOrBlank()) {
                Text(
                    text = "Admin Note: ${wd.adminNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
            }

            // Two Admin Action Buttons on every PENDING withdrawal
            if (statusNorm == "PENDING") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPrimaryButton(
                        text = "Approve & Send Code",
                        icon = Icons.Rounded.Send,
                        enabled = !busy,
                        testTagName = "admin_send_code_${wd.id}",
                        onClick = onOpenApproveDialog,
                        modifier = Modifier.weight(1.2f)
                    )
                    GlassSecondaryButton(
                        text = "Reject & Refund",
                        icon = Icons.Rounded.Close,
                        accentColor = RejectRed,
                        enabled = !busy,
                        testTagName = "admin_reject_wd_${wd.id}",
                        onClick = onOpenRejectDialog,
                        modifier = Modifier.weight(0.95f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminApproveAndSendCodeDialog(
    request: WithdrawalRequest,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (codeOrUtr: String, adminNote: String) -> Unit
) {
    val isRedeem = request.isRedeemCode
    var codeOrUtr by remember(request.id) { mutableStateOf("") }
    var adminNote by remember(request.id) {
        mutableStateOf(
            if (isRedeem) "Google Play Redeem Code delivered" else "UPI payout approved & transferred"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = if (isRedeem) "Approve & Send Redeem Code" else "Approve UPI Payout",
                color = DeepBlack,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${request.userName} (${request.userEmail})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )
                Text(
                    text = "${request.displayTitle} • %,d coins reserved".format(request.effectiveCoins),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ElectricBlue
                )
                GlassTextField(
                    value = codeOrUtr,
                    onValueChange = {
                        codeOrUtr = if (isRedeem) it.uppercase().take(64) else it.trim().take(64)
                    },
                    label = if (isRedeem) {
                        "Google Play Redeem Code *"
                    } else {
                        "UPI Transaction UTR / Reference"
                    },
                    placeholder = if (isRedeem) "e.g. ABCD-EFGH-1234-5678" else "e.g. 434512345678",
                    testTagName = "admin_approve_code_input"
                )
                GlassTextField(
                    value = adminNote,
                    onValueChange = { adminNote = it.take(300) },
                    label = "Admin Note (Optional)",
                    singleLine = false,
                    maxLines = 2,
                    testTagName = "admin_approve_note_input"
                )
                Text(
                    text = if (isRedeem) {
                        "Sets status to APPROVED, saves redeemCode on the request and lastRedeemCode on the user, and deducts reservedBalance."
                    } else {
                        "Sets status to APPROVED, saves UTR/Note on the request, and deducts reservedBalance."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = DarkGrey
                )
            }
        },
        confirmButton = {
            val valid = !busy && (!isRedeem || codeOrUtr.trim().length >= 4)
            TextButton(
                enabled = valid,
                onClick = { onConfirm(codeOrUtr.trim(), adminNote.trim()) },
                modifier = Modifier.testTag("admin_confirm_approve_button")
            ) {
                Text("Approve & Send", color = ElectricBlue, fontWeight = FontWeight.Bold)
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
                color = RejectRed,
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
                    text = "Marks status as REJECTED, returns %,d coins back to the user's availableBalance, clears reservedBalance, and records a refund transaction.".format(request.effectiveCoins),
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
                GlassTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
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
                Text("Reject & Refund", color = RejectRed, fontWeight = FontWeight.Bold)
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
