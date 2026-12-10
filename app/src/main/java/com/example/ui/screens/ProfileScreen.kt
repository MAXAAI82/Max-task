package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AppSettings
import com.example.data.model.ReferralRecord
import com.example.data.model.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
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
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    settings: AppSettings,
    referrals: List<ReferralRecord>,
    myReferralClaim: ReferralRecord?,
    actionBusy: Boolean,
    onUpdateDisplayName: (String) -> Unit,
    onApplyReferralCode: (String) -> Unit,
    onCopyCode: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var showEditNameDialog by remember { mutableStateOf(false) }
    var inviteCodeInput by remember { mutableStateOf("") }

    val successfulReferrals = remember(referrals) { referrals.count { it.status == "CREDITED" } }
    val myCode = profile?.referralCode.orEmpty().ifBlank { "LOADING" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header") {
            Text(
                text = "Profile & Referrals",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = DeepBlack
            )
        }

        // User Profile Glass Card
        item(key = "profile_card") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                accentGlow = ElectricBlue
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(IceBlueTint)
                            .border(1.5.dp, ElectricBlue, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!profile?.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.photoUrl,
                                contentDescription = "User avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = (profile?.displayName?.firstOrNull()?.uppercaseChar() ?: 'M').toString(),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElectricBlue
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName?.ifBlank { "MaxTask Member" } ?: "Loading...",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = DeepBlack
                        )
                        Text(
                            text = profile?.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkGrey
                        )
                        Spacer(Modifier.height(6.dp))
                        GlassStatusPill(
                            label = if (profile?.accountBlocked == true) "BLOCKED" else "GOOGLE VERIFIED",
                            statusType = if (profile?.accountBlocked == true) "BLOCKED" else "VERIFIED"
                        )
                    }
                    IconButton(
                        onClick = { showEditNameDialog = true },
                        modifier = Modifier.testTag("edit_display_name_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit display name",
                            tint = ElectricBlue
                        )
                    }
                }
            }
        }

        // Complete Referral Program Hub
        item(key = "referral_hub") {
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = null,
                                tint = ElectricBlue,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Referral Program",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = DeepBlack
                            )
                        }
                        GlassStatusPill(
                            label = "+${settings.referralBonusCoins} COINS",
                            statusType = if (settings.referralsEnabled) "ACTIVE" else "DISABLED"
                        )
                    }

                    Text(
                        text = settings.referralConditionText,
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkGrey
                    )

                    // Unique Code Display Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SoftWhite)
                            .border(1.dp, BorderBlueSubtle, RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "YOUR UNIQUE CODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedGrey
                                )
                                Text(
                                    text = myCode,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    color = ElectricBlue
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = {
                                        if (myCode != "LOADING") {
                                            clipboard.setText(AnnotatedString(myCode))
                                            onCopyCode(myCode)
                                        }
                                    },
                                    modifier = Modifier.testTag("copy_referral_code_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy referral code",
                                        tint = ElectricBlue
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (myCode != "LOADING") {
                                            val shareText =
                                                "Join Max Task and earn verified rewards! Use my referral code $myCode after signing in: https://maxtask.app/invite/$myCode"
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "Max Task Referral Invite")
                                                putExtra(Intent.EXTRA_TEXT, shareText)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share Referral Link"))
                                        }
                                    },
                                    modifier = Modifier.testTag("share_referral_link_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share referral link",
                                        tint = DeepBlack
                                    )
                                }
                            }
                        }
                    }

                    // Referral KPI Stats Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReferralStatTile("Invited", "${referrals.size}", DeepBlack, Modifier.weight(1f))
                        ReferralStatTile("Verified", "$successfulReferrals", ElectricBlue, Modifier.weight(1f))
                        ReferralStatTile("Earned", "${profile?.totalReferralEarnings ?: 0L}", ElectricBlue, Modifier.weight(1f))
                    }
                }
            }
        }

        // Apply a Friend's Referral Code (One-time anti-abuse guard)
        item(key = "apply_referral_card") {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = BorderGrey) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Have an Invite Code?",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DeepBlack
                    )
                    if (myReferralClaim != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Applied code: ${myReferralClaim.referralCode}",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = ElectricBlue
                            )
                            GlassStatusPill(
                                label = myReferralClaim.status,
                                statusType = myReferralClaim.status
                            )
                        }
                    } else {
                        GlassTextField(
                            value = inviteCodeInput,
                            onValueChange = { inviteCodeInput = it.uppercase() },
                            label = "Enter Friend's Referral Code",
                            placeholder = "e.g. MX7K2P9Q",
                            testTagName = "apply_referral_input"
                        )
                        GlassPrimaryButton(
                            text = if (settings.referralsEnabled) "Apply Referral Code" else "Referrals Disabled",
                            icon = Icons.Rounded.GroupAdd,
                            enabled = settings.referralsEnabled && inviteCodeInput.trim().length >= 6 && !actionBusy,
                            loading = actionBusy,
                            testTagName = "apply_referral_button",
                            onClick = {
                                onApplyReferralCode(inviteCodeInput.trim())
                                inviteCodeInput = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Referral History
        item(key = "referral_history_header") {
            GlassSectionHeader(
                title = "Referral Earning History",
                subtitle = "Max ${settings.maxReferralRewards} rewarded invites"
            )
        }

        if (referrals.isEmpty()) {
            item(key = "referral_history_empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.GroupAdd,
                    title = "No Referrals Yet",
                    message = "Share your unique referral code above to invite friends and earn bonus coins."
                )
            }
        } else {
            items(referrals, key = { it.id }) { ref ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    accentGlow = if (ref.status == "CREDITED") ElectricBlue else BorderGrey
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ref.referredUserName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = DeepBlack
                            )
                            Text(
                                text = "Code: ${ref.referralCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedGrey
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "+${ref.bonusCoins} COINS",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (ref.status == "CREDITED") ElectricBlue else DeepBlack
                            )
                            Spacer(Modifier.height(4.dp))
                            GlassStatusPill(label = ref.status, statusType = ref.status)
                        }
                    }
                }
            }
        }

        // Sign Out Action
        item(key = "sign_out_section") {
            GlassSecondaryButton(
                text = "Sign Out of Max Task",
                icon = Icons.AutoMirrored.Rounded.Logout,
                accentColor = DeepBlack,
                testTagName = "sign_out_button",
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showEditNameDialog) {
        var nameInput by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = PureWhite,
            title = { Text("Update Display Name", color = DeepBlack, fontWeight = FontWeight.Bold) },
            text = {
                GlassTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = "Display Name",
                    testTagName = "edit_name_dialog_input"
                )
            },
            confirmButton = {
                TextButton(
                    enabled = nameInput.trim().isNotBlank(),
                    onClick = {
                        onUpdateDisplayName(nameInput.trim())
                        showEditNameDialog = false
                    }
                ) {
                    Text("Save", color = ElectricBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = DarkGrey)
                }
            }
        )
    }
}

@Composable
private fun ReferralStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SoftWhite)
            .border(1.dp, BorderGrey, RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DarkGrey
        )
    }
}
