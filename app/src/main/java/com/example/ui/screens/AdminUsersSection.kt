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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import com.example.data.model.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
import com.example.ui.components.TelegramSearchBar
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

private val DangerRed = Color(0xFFDC2626)
private val DangerRedBg = Color(0xFFFEF2F2)
private val DangerRedBorder = Color(0xFFFCA5A5)

@Composable
fun AdminUsersSection(
    usersState: UiState<List<UserProfile>>,
    currentAdminUid: String,
    busy: Boolean,
    onToggleUserBlocked: (UserProfile) -> Unit,
    onAdjustWallet: (userId: String, amount: Long, credit: Boolean, reason: String) -> Unit,
    onDeleteUser: (UserProfile) -> Unit,
    onNotify: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var searchQuery by remember { mutableStateOf("") }
    var coinAdjustTarget by remember { mutableStateOf<UserProfile?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<UserProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_users_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Search Bar (Email, Display Name, or UID)
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            accentGlow = ElectricBlue
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Registered Users",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DeepBlack
                    )
                    if (usersState is UiState.Success) {
                        val total = usersState.data.size
                        val blocked = usersState.data.count { it.accountBlocked }
                        Text(
                            text = "$total total • ${total - blocked} active • $blocked blocked",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ElectricBlue
                        )
                    }
                }
                TelegramSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search by email, display name, or UID...",
                    testTagName = "admin_users_search_input"
                )
            }
        }

        when (usersState) {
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
                                .testTag("admin_users_loading_spinner")
                        )
                        Text(
                            text = "Loading users from Firestore...",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = DarkGrey
                        )
                    }
                }
            }

            is UiState.Error -> {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_users_error_card"),
                    accentGlow = DangerRed
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Users load error",
                            tint = DangerRed,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Could Not Load Users",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = DangerRed
                            )
                            Text(
                                text = usersState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = DeepBlack
                            )
                        }
                    }
                }
            }

            is UiState.Success -> {
                val query = searchQuery.trim().lowercase()
                val filteredUsers = remember(usersState.data, query) {
                    if (query.isEmpty()) {
                        usersState.data
                    } else {
                        usersState.data.filter { u ->
                            u.displayName.lowercase().contains(query) ||
                                u.email.lowercase().contains(query) ||
                                u.id.lowercase().contains(query) ||
                                u.userId.lowercase().contains(query)
                        }
                    }
                }

                if (filteredUsers.isEmpty()) {
                    GlassEmptyState(
                        icon = Icons.Rounded.People,
                        title = if (query.isEmpty()) "No Registered Users Found" else "No Matching Users",
                        message = if (query.isEmpty()) {
                            "Registered accounts in the Firestore users collection will appear here automatically."
                        } else {
                            "No user matched \"$searchQuery\". Try searching by email, name, or UID."
                        }
                    )
                } else {
                    filteredUsers.forEach { user ->
                        val isSelfAdmin = user.id == currentAdminUid || user.userId == currentAdminUid
                        AdminUserRowCard(
                            user = user,
                            isSelfAdmin = isSelfAdmin,
                            busy = busy,
                            onCopyUid = { uid ->
                                clipboard.setText(AnnotatedString(uid))
                                onNotify("Copied UID: $uid")
                            },
                            onAdjustCoinsClick = { coinAdjustTarget = user },
                            onToggleBlockClick = { onToggleUserBlocked(user) },
                            onDeleteClick = { deleteConfirmTarget = user }
                        )
                    }
                }
            }
        }
    }

    coinAdjustTarget?.let { target ->
        AdminCoinsAdjustmentDialog(
            user = target,
            busy = busy,
            onDismiss = { coinAdjustTarget = null },
            onConfirm = { amount, isAdd, reason ->
                onAdjustWallet(target.id, amount, isAdd, reason)
                coinAdjustTarget = null
            }
        )
    }

    deleteConfirmTarget?.let { target ->
        AdminDeleteUserConfirmDialog(
            user = target,
            busy = busy,
            onDismiss = { deleteConfirmTarget = null },
            onConfirm = {
                onDeleteUser(target)
                deleteConfirmTarget = null
            }
        )
    }
}

@Composable
private fun AdminUserRowCard(
    user: UserProfile,
    isSelfAdmin: Boolean,
    busy: Boolean,
    onCopyUid: (String) -> Unit,
    onAdjustCoinsClick: () -> Unit,
    onToggleBlockClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val uidDisplay = user.id.ifBlank { user.userId }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_user_card_${user.id}"),
        accentGlow = if (user.accountBlocked) DangerRed else BorderGrey
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header: Display Name, Email, Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = user.displayName.ifBlank { "Unnamed User" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DeepBlack,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isSelfAdmin) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(IceBlueTint)
                                    .border(1.dp, BorderBlueSubtle, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "YOU",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
                                    ),
                                    color = ElectricBlue
                                )
                            }
                        }
                    }
                    Text(
                        text = user.email.ifBlank { "No email recorded" },
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkGrey,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                GlassStatusPill(
                    label = if (user.accountBlocked) "BLOCKED" else "ACTIVE",
                    statusType = if (user.accountBlocked) "BLOCKED" else "ACTIVE"
                )
            }

            // UID Pill with one-tap copy
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SoftWhite)
                    .border(1.dp, BorderGrey, RoundedCornerShape(10.dp))
                    .clickable { onCopyUid(uidDisplay) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "UID: $uidDisplay",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = DarkGrey,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy UID",
                    tint = ElectricBlue,
                    modifier = Modifier.size(14.dp)
                )
            }

            // Stats Row: Available Coins + Total Ads Watched
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UserStatChip(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    label = "Available Coins",
                    value = "%,d".format(user.availableBalance),
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
                UserStatChip(
                    icon = Icons.Rounded.PlayCircle,
                    label = "Ads Watched",
                    value = "${user.adsCompletedTotal}",
                    accent = DeepBlack,
                    modifier = Modifier.weight(1f)
                )
            }

            // Action Buttons: + / - Coins, Block/Unblock, Delete User (red)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassPrimaryButton(
                    text = "+ / - Coins",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    enabled = !busy,
                    testTagName = "admin_wallet_${user.id}",
                    onClick = onAdjustCoinsClick,
                    modifier = Modifier.weight(1f)
                )
                GlassSecondaryButton(
                    text = if (user.accountBlocked) "Unblock" else "Block",
                    icon = if (user.accountBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                    accentColor = if (user.accountBlocked) ElectricBlue else DeepBlack,
                    enabled = !busy && !isSelfAdmin,
                    testTagName = "admin_block_${user.id}",
                    onClick = onToggleBlockClick,
                    modifier = Modifier.weight(1f)
                )
            }

            // Delete User (Red Destructive Button)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (!busy && !isSelfAdmin) DangerRedBg else SoftWhite)
                    .border(
                        width = 1.dp,
                        color = if (!busy && !isSelfAdmin) DangerRedBorder else BorderGrey,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable(enabled = !busy && !isSelfAdmin) { onDeleteClick() }
                    .padding(vertical = 11.dp, horizontal = 14.dp)
                    .testTag("admin_delete_user_${user.id}"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = "Delete User",
                        tint = if (!busy && !isSelfAdmin) DangerRed else MutedGrey,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isSelfAdmin) "Active Admin Account (Protected)" else "Delete User",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (!busy && !isSelfAdmin) DangerRed else MutedGrey
                    )
                }
            }
        }
    }
}

@Composable
private fun UserStatChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(IceBlueTint)
            .border(1.dp, BorderBlueSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = DarkGrey,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = accent
            )
        }
    }
}

@Composable
private fun AdminCoinsAdjustmentDialog(
    user: UserProfile,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (amount: Long, isAdd: Boolean, reason: String) -> Unit
) {
    var amountText by remember(user.id) { mutableStateOf("") }
    var reason by remember(user.id) { mutableStateOf("") }
    var isAddCoins by remember(user.id) { mutableStateOf(true) }
    val parsedAmount = amountText.toLongOrNull() ?: 0L
    val exceedsBalance = !isAddCoins && parsedAmount > user.availableBalance

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = "+ / - Coins: ${user.displayName}",
                color = DeepBlack,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current Balance: %,d coins • Ads Watched: %d".format(
                        user.availableBalance,
                        user.adsCompletedTotal
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ElectricBlue
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isAddCoins) ElectricBlue else SoftWhite)
                            .border(1.dp, if (isAddCoins) ElectricBlue else BorderGrey, RoundedCornerShape(10.dp))
                            .clickable { isAddCoins = true }
                            .padding(vertical = 10.dp)
                            .testTag("admin_coins_mode_add"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Add Coins",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isAddCoins) PureWhite else DarkGrey
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (!isAddCoins) DangerRed else SoftWhite)
                            .border(1.dp, if (!isAddCoins) DangerRed else BorderGrey, RoundedCornerShape(10.dp))
                            .clickable { isAddCoins = false }
                            .padding(vertical = 10.dp)
                            .testTag("admin_coins_mode_deduct"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Deduct Coins",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (!isAddCoins) PureWhite else DarkGrey
                        )
                    }
                }
                GlassTextField(
                    value = amountText,
                    onValueChange = { if (it.all(Char::isDigit)) amountText = it.take(8) },
                    label = "Coin Amount *",
                    placeholder = "e.g. 500",
                    testTagName = "admin_coins_amount_input"
                )
                if (exceedsBalance) {
                    Text(
                        text = "Cannot deduct more than user's available balance (%,d coins).".format(user.availableBalance),
                        style = MaterialTheme.typography.labelSmall,
                        color = DangerRed
                    )
                }
                GlassTextField(
                    value = reason,
                    onValueChange = { reason = it.take(120) },
                    label = "Reason (Optional)",
                    placeholder = if (isAddCoins) "e.g. Bonus reward credit" else "e.g. Manual adjustment",
                    testTagName = "admin_coins_reason_input"
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsedAmount > 0L && !exceedsBalance && !busy,
                onClick = {
                    val defaultReason = if (isAddCoins) "Admin added coins" else "Admin deducted coins"
                    onConfirm(parsedAmount, isAddCoins, reason.trim().ifBlank { defaultReason })
                },
                modifier = Modifier.testTag("admin_coins_apply_button")
            ) {
                Text(
                    text = if (isAddCoins) "Add Coins" else "Deduct Coins",
                    color = if (isAddCoins) ElectricBlue else DangerRed,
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
private fun AdminDeleteUserConfirmDialog(
    user: UserProfile,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = "Delete user data permanently?",
                color = DangerRed,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${user.displayName} (${user.email})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )
                Text(
                    text = "UID: ${user.id}",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = DarkGrey
                )
                Text(
                    text = "This permanently deletes the user's Firestore profile document (users/${user.id}) and cleans up their notifications subcollection. This action cannot be undone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = onConfirm,
                modifier = Modifier.testTag("admin_confirm_delete_user_button")
            ) {
                Text("Delete Permanently", color = DangerRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DarkGrey)
            }
        }
    )
}
