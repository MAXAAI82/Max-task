package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.PayoutTier
import com.example.data.model.RedeemRedemption
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.TelegramBlue
import com.example.viewmodel.WalletSuccessEvent
import java.text.SimpleDateFormat
import java.util.Locale

private const val NEAREST_REWARD_COINS = 1_250L

@Composable
fun NextRewardProgressCard(
    currentCoins: Long,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    val targetCoins = NEAREST_REWARD_COINS
    val clampedCoins = currentCoins.coerceAtLeast(0L)
    val rawProgress = (clampedCoins.toFloat() / targetCoins.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "next_reward_progress"
    )
    val percent = (rawProgress * 100f).toInt().coerceIn(0, 100)
    val remaining = (targetCoins - clampedCoins).coerceAtLeast(0L)
    val unlocked = remaining == 0L

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("next_reward_progress_card"),
        accentGlow = if (unlocked) colors.statusPositiveFg else TelegramBlue,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (unlocked) colors.statusPositiveBg else colors.accentTint)
                            .border(
                                1.dp,
                                if (unlocked) colors.statusPositiveFg.copy(alpha = 0.45f) else colors.accentBorder,
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = if (unlocked) Icons.Rounded.Verified else Icons.Rounded.RocketLaunch,
                            contentDescription = "Next reward progress",
                            tint = if (unlocked) colors.statusPositiveFg else colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "NEXT REWARD PROGRESS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                fontSize = 10.sp
                            ),
                            color = colors.textMuted
                        )
                        Text(
                            text = if (unlocked) {
                                "₹10 Redeem Code Unlocked! Ready to withdraw."
                            } else {
                                "%,d coins needed for ₹10 Redeem Code!".format(remaining)
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (unlocked) colors.statusPositiveBg else colors.accentTint)
                        .border(
                            1.dp,
                            if (unlocked) colors.statusPositiveFg.copy(alpha = 0.45f) else colors.accentBorder,
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "$percent%",
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        color = if (unlocked) colors.statusPositiveFg else colors.accent
                    )
                }
            }

            // Sleek Telegram-style progress track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.subtleSurface)
                    .border(1.dp, colors.border, RoundedCornerShape(50))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = animatedProgress.coerceAtLeast(if (clampedCoins > 0L) 0.04f else 0f))
                        .height(9.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                if (unlocked) {
                                    listOf(colors.statusPositiveFg, TelegramBlue)
                                } else {
                                    listOf(TelegramBlue, RoyalBlue)
                                }
                            )
                        )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "%,d / %,d coins".format(clampedCoins, targetCoins),
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = colors.accent
                )
                Text(
                    text = "Nearest: ₹10 Play Code or UPI",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun GooglePlayPrismIcon(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.subtleSurface)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
    ) {
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            val w = this.size.width
            val h = this.size.height
            val left = w * 0.12f
            val right = w * 0.92f
            val top = h * 0.06f
            val bottom = h * 0.94f
            val midY = h * 0.5f
            val splitX = w * 0.62f

            // Blue left triangle
            val bluePath = Path().apply {
                moveTo(left, top)
                lineTo(splitX, midY)
                lineTo(left, bottom)
                close()
            }
            drawPath(bluePath, color = Color(0xFF00C4FF))

            // Green top facet
            val greenPath = Path().apply {
                moveTo(left, top)
                lineTo(right * 0.85f, h * 0.36f)
                lineTo(splitX, midY)
                close()
            }
            drawPath(greenPath, color = Color(0xFF00E676))

            // Red bottom facet
            val redPath = Path().apply {
                moveTo(left, bottom)
                lineTo(splitX, midY)
                lineTo(right * 0.85f, h * 0.64f)
                close()
            }
            drawPath(redPath, color = Color(0xFFFF3D57))

            // Amber right tip
            val yellowPath = Path().apply {
                moveTo(splitX, midY)
                lineTo(right * 0.85f, h * 0.36f)
                lineTo(right, midY)
                lineTo(right * 0.85f, h * 0.64f)
                close()
            }
            drawPath(yellowPath, color = Color(0xFFFFC400))
        }
    }
}

@Composable
fun UpiCashBadgeIcon(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    listOf(TelegramBlue.copy(alpha = 0.22f), RoyalBlue.copy(alpha = 0.14f))
                )
            )
            .border(1.dp, colors.accentBorder, RoundedCornerShape(12.dp))
    ) {
        Icon(
            imageVector = Icons.Rounded.CurrencyRupee,
            contentDescription = "UPI Cash",
            tint = colors.accent,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

@Composable
fun PayoutTierCard(
    tier: PayoutTier,
    availableCoins: Long,
    withdrawalsEnabled: Boolean,
    hasActiveRequest: Boolean,
    busy: Boolean,
    onWithdrawClick: (PayoutTier) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    val isRedeem = tier.type.equals("REDEEM_CODE", ignoreCase = true)
    val affordable = availableCoins >= tier.coins
    val cardAccent = if (affordable && withdrawalsEnabled && !hasActiveRequest) TelegramBlue else colors.border

    GlassCard(
        modifier = modifier.testTag("payout_tier_card_${tier.id}"),
        accentGlow = cardAccent,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                if (isRedeem) {
                    GooglePlayPrismIcon(size = 40.dp)
                } else {
                    UpiCashBadgeIcon(size = 40.dp)
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (affordable) colors.statusPositiveBg else colors.accentTint
                        )
                        .border(
                            1.dp,
                            if (affordable) colors.statusPositiveFg.copy(alpha = 0.4f) else colors.accentBorder,
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "%,d Coins".format(tier.coins),
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (affordable) colors.statusPositiveFg else colors.accent,
                        maxLines = 1
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tier.tierLabel,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    color = colors.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = if (isRedeem) "Redeem Code" else "UPI Cash",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Full-width electric blue Withdraw button (always clickable so insufficient balance shows exact shortfall)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (!withdrawalsEnabled || hasActiveRequest) {
                            Brush.horizontalGradient(
                                listOf(colors.subtleSurface, colors.subtleSurface)
                            )
                        } else if (affordable) {
                            Brush.horizontalGradient(listOf(TelegramBlue, RoyalBlue))
                        } else {
                            Brush.horizontalGradient(
                                listOf(TelegramBlue.copy(alpha = 0.72f), RoyalBlue.copy(alpha = 0.72f))
                            )
                        }
                    )
                    .border(
                        1.dp,
                        if (!withdrawalsEnabled || hasActiveRequest) colors.border else Color.Transparent,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable(enabled = !busy) { onWithdrawClick(tier) }
                    .testTag("withdraw_btn_${tier.id}")
            ) {
                Text(
                    text = when {
                        !withdrawalsEnabled -> "Paused"
                        hasActiveRequest -> "Pending"
                        else -> "Withdraw"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (!withdrawalsEnabled || hasActiveRequest) colors.textMuted else PureWhite,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun PayoutConfirmDialog(
    tier: PayoutTier,
    defaultEmail: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (upiId: String?, deliveryContact: String?) -> Unit
) {
    val colors = MaxTaskTheme.colors
    val isRedeem = tier.type.equals("REDEEM_CODE", ignoreCase = true)
    var upiInput by remember(tier.id) { mutableStateOf("") }
    var contactInput by remember(tier.id, defaultEmail) { mutableStateOf(defaultEmail) }

    val upiValid = remember(upiInput) {
        upiInput.trim().matches(Regex("^[a-zA-Z0-9._\\-]+@[a-zA-Z0-9]+$"))
    }
    val contactValid = contactInput.trim().length in 3..120
    val canConfirm = !busy && (if (isRedeem) contactValid else upiValid)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isRedeem) {
                    GooglePlayPrismIcon(size = 36.dp)
                } else {
                    UpiCashBadgeIcon(size = 36.dp)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isRedeem) "Withdraw ${tier.tierLabel} Redeem Code" else "Withdraw ${tier.tierLabel} UPI Cash",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "%,d Coins will be reserved".format(tier.coins),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.accent
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.subtleSurface)
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = if (isRedeem) {
                            "Confirm your Email or WhatsApp number below. Once fulfilled, your 16-digit Google Play Redeem Code will also appear directly in your Payout History with a one-tap Copy button."
                        } else {
                            "Enter your verified UPI ID (e.g. name@upi, name@ybl, or name@okaxis). Coins are safely reserved and refunded automatically if rejected."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                if (isRedeem) {
                    GlassTextField(
                        value = contactInput,
                        onValueChange = { contactInput = it.take(120) },
                        label = "Email or WhatsApp for Delivery",
                        placeholder = "you@gmail.com or +91 9876543210",
                        testTagName = "payout_contact_input"
                    )
                } else {
                    GlassTextField(
                        value = upiInput,
                        onValueChange = { upiInput = it.take(100) },
                        label = "UPI ID",
                        placeholder = "name@upi",
                        testTagName = "payout_upi_input"
                    )
                    if (upiInput.isNotBlank() && !upiValid) {
                        Text(
                            text = "Enter a valid UPI ID (e.g. username@okaxis or phone@ybl).",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.statusNegativeFg
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canConfirm,
                onClick = {
                    if (isRedeem) {
                        onConfirm(null, contactInput.trim())
                    } else {
                        onConfirm(upiInput.trim(), null)
                    }
                },
                modifier = Modifier.testTag("confirm_payout_dialog_button")
            ) {
                Text(
                    text = "Confirm Withdraw",
                    color = if (canConfirm) TelegramBlue else colors.textMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun WalletSuccessDialog(
    event: WalletSuccessEvent,
    onDismiss: () -> Unit
) {
    val colors = MaxTaskTheme.colors
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }

    val cardScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.88f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "success_card_scale"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                }
                .testTag("wallet_success_dialog"),
            elevated = true,
            accentGlow = TelegramBlue,
            contentPadding = PaddingValues(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(76.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .background(colors.accentTint)
                            .border(1.5.dp, colors.accentBorder, CircleShape)
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(TelegramBlue, RoyalBlue)))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Success",
                            tint = PureWhite,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                when (event) {
                    is WalletSuccessEvent.CodeRedeemed -> {
                        Text(
                            text = "Code Redeemed!",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "+${event.rewardCoins} COINS",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 28.sp,
                            color = colors.statusPositiveFg
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.subtleSurface)
                                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "CODE: ${event.code}",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = colors.textPrimary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Verified by MAX TASK backend and credited directly to your available wallet balance.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    is WalletSuccessEvent.WithdrawalSubmitted -> {
                        Text(
                            text = "UPI Request Submitted",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "%,d COINS".format(event.amountCoins),
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            color = colors.accent
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.subtleSurface)
                                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "UPI: ${event.upiId}",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = colors.textPrimary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Coins are safely reserved while pending admin verification. Rejected requests are automatically refunded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    is WalletSuccessEvent.PayoutSubmitted -> {
                        val isRedeem = event.type.equals("REDEEM_CODE", ignoreCase = true)
                        Text(
                            text = if (isRedeem) "${event.tierLabel} Redeem Code Requested!" else "${event.tierLabel} UPI Cash Requested!",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "%,d COINS".format(event.coins),
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            color = colors.accent
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.subtleSurface)
                                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isRedeem) "DELIVERY: ${event.destination}" else "UPI: ${event.destination}",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = colors.textPrimary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (isRedeem) {
                                "Coins are reserved. As soon as your request is approved, your 16-digit Google Play Redeem Code will appear inside Payout History with one-tap copy!"
                            } else {
                                "Coins are reserved while our team verifies and transfers your ${event.tierLabel} UPI payout. Rejected requests are refunded automatically."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                GlassPrimaryButton(
                    text = "Done",
                    pillShape = true,
                    testTagName = "wallet_success_done_button",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun WithdrawalHistoryCard(
    wd: WithdrawalRequest,
    onCopyCode: (String) -> Unit = {}
) {
    val colors = MaxTaskTheme.colors
    val clipboard = LocalClipboardManager.current
    val dateStr = remember(wd.createdAt) {
        wd.createdAt?.let {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
        } ?: "Just now"
    }
    val paidDateStr = remember(wd.paidAt) {
        wd.paidAt?.let {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
        }
    }
    val statusNorm = wd.status.uppercase()
    val cardAccent = when (statusNorm) {
        "COMPLETED", "PAID" -> colors.statusPositiveFg
        "APPROVED", "PROCESSING" -> TelegramBlue
        "REJECTED" -> colors.statusNegativeFg
        else -> BorderGrey
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("withdrawal_card_${wd.id}"),
        contentPadding = PaddingValues(14.dp),
        accentGlow = cardAccent
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        Text(
                            text = wd.displayTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subTarget = if (wd.isRedeemCode) {
                            wd.deliveryContact?.takeIf { it.isNotBlank() } ?: wd.userEmail
                        } else {
                            wd.upiId
                        }
                        if (subTarget.isNotBlank()) {
                            Text(
                                text = subTarget,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = dateStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "%,d COINS".format(wd.effectiveCoins),
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = colors.accent
                    )
                    Spacer(Modifier.height(4.dp))
                    GlassStatusPill(
                        label = statusNorm,
                        statusType = if (statusNorm == "COMPLETED") "PAID" else statusNorm
                    )
                }
            }

            // Delivered 16-digit Google Play Redeem Code box with one-tap Copy Code button
            if (wd.isRedeemCode && !wd.redeemCode.isNullOrBlank()) {
                val deliveredCode = wd.redeemCode.trim()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.statusPositiveBg)
                        .border(1.dp, colors.statusPositiveFg.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Redeem,
                                contentDescription = "Google Play Redeem Code",
                                tint = colors.statusPositiveFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "GOOGLE PLAY REDEEM CODE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    fontSize = 10.sp
                                ),
                                color = colors.statusPositiveFg
                            )
                        }
                        if (paidDateStr != null) {
                            Text(
                                text = paidDateStr,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = colors.textMuted
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.cardSurface)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = deliveredCode,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(TelegramBlue)
                                .clickable {
                                    clipboard.setText(AnnotatedString(deliveredCode))
                                    onCopyCode(deliveredCode)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("copy_redeem_code_${wd.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy Code",
                                tint = PureWhite,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Copy Code",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite
                            )
                        }
                    }
                }
            }

            if (statusNorm == "REJECTED") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.statusNegativeBg)
                        .border(1.dp, colors.statusNegativeFg.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (wd.reservedRefunded) {
                            "Rejected — %,d reserved coins refunded to your wallet.".format(wd.effectiveCoins)
                        } else {
                            "Rejected — no funds deducted."
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                }
            }

            if (!wd.paymentReference.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.accentTint)
                        .border(1.dp, colors.accentBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "Payment Reference",
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "UTR / Ref: ${wd.paymentReference}",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colors.textPrimary
                        )
                        if (paidDateStr != null) {
                            Text(
                                text = "Paid on $paidDateStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            if (!wd.adminNote.isNullOrBlank()) {
                Text(
                    text = "Note: ${wd.adminNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun RedeemHistoryCard(item: RedeemRedemption) {
    val colors = MaxTaskTheme.colors
    val dateStr = remember(item.createdAt) {
        item.createdAt?.let {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
        } ?: "Just now"
    }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("redeem_history_${item.id}"),
        contentPadding = PaddingValues(14.dp),
        accentGlow = TelegramBlue
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.accentTint)
                        .border(1.dp, colors.accentBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ConfirmationNumber,
                        contentDescription = "Redeemed code",
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = item.code,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Redeemed $dateStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+${item.rewardCoins} COINS",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = colors.statusPositiveFg
                )
                Spacer(Modifier.height(2.dp))
                GlassStatusPill(label = "CREDITED", statusType = "CREDITED")
            }
        }
    }
}

@Composable
fun WalletStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.subtleSurface)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = accent,
            maxLines = 1
        )
    }
}
