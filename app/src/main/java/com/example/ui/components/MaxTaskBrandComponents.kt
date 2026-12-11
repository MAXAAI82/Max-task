package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyanBadgeBorder
import com.example.ui.theme.CyanBadgeFill
import com.example.ui.theme.CyanBadgeText
import com.example.ui.theme.CyanBorderSubtle
import com.example.ui.theme.CyanGlowStart
import com.example.ui.theme.CyanHighlight
import com.example.ui.theme.CyanIconContainer
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.LogoCyanEnd
import com.example.ui.theme.LogoCyanStart
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavBarBorder
import com.example.ui.theme.NavBarNavy
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PureWhite

/**
 * Reusable official MAX TASK brand logo matching the website identity:
 * - Rounded-square (22.dp radius in hero mode) cyan gradient emblem (#38E4FF -> #1A9FE0)
 * - Soft cyan ambient halo glow
 * - Bold dark-navy (#06141E) "M" centered inside
 * - Paired with bold white "MAX TASK" title underneath (or inline when compact = true)
 */
@Composable
fun MaxTaskBrandLogo(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    iconSize: Dp = if (compact) 34.dp else 84.dp,
    cornerRadius: Dp = if (compact) 10.dp else 22.dp,
    showTitle: Boolean = true,
    subtitle: String? = null
) {
    val iconShape = RoundedCornerShape(cornerRadius)
    val emblem: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(iconSize)
                .drawBehind {
                    val glowRadius = size.maxDimension * if (compact) 0.72f else 0.92f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CyanGlowStart.copy(alpha = if (compact) 0.28f else 0.36f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = glowRadius
                        ),
                        radius = glowRadius,
                        center = center
                    )
                }
                .clip(iconShape)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(LogoCyanStart, LogoCyanEnd),
                        start = Offset.Zero,
                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                    ),
                    shape = iconShape
                )
                .border(
                    width = if (compact) 1.dp else 1.5.dp,
                    color = PureWhite.copy(alpha = 0.35f),
                    shape = iconShape
                )
        ) {
            Text(
                text = "M",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 19.sp else (iconSize.value * 0.54f).sp,
                color = DeepNavyInk,
                maxLines = 1
            )
        }
    }

    if (compact) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            emblem()
            if (showTitle) {
                Column {
                    Text(
                        text = "MAX TASK",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        letterSpacing = 0.8.sp,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaxTaskTheme.colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            emblem()
            if (showTitle) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "MAX TASK",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 30.sp,
                    letterSpacing = 2.2.sp,
                    color = PureWhite,
                    maxLines = 1
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaxTaskTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Translucent cyan pill badge (#112E42 fill, #29C5F6 border, #38DCFF text)
 * matching the official "New v1.1 Update Live!" website pill style.
 */
@Composable
fun MaxTaskBadgeChip(
    text: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = Icons.Rounded.AutoAwesome
) {
    val shape = RoundedCornerShape(50)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(shape)
            .background(CyanBadgeFill)
            .border(1.dp, CyanBadgeBorder, shape)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = CyanBadgeText,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            ),
            color = CyanBadgeText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Circular dark-cyan icon badge (#0D2B3E container with #32D4FF icon)
 * matching the Features cards on the official MAX TASK website.
 */
@Composable
fun CyanFeatureIconBadge(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    tint: Color = CyanHighlight
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(CyanIconContainer)
            .border(1.dp, CyanBadgeBorder.copy(alpha = 0.45f), CircleShape)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Consistent top header bar across Home, Tasks, Ads, Wallet, and Profile:
 * - Mini MaxTaskBrandLogo on the left (supports 7-tap Secret Admin Vault entry)
 * - Glowing cyan pill badge showing the user's live coin balance on the right
 */
@Composable
fun MaxTaskTopHeaderBar(
    coinBalance: Long,
    onLogoTap: () -> Unit,
    onBalanceClick: () -> Unit,
    modifier: Modifier = Modifier,
    unreadNotifications: Int = 0,
    onNotificationsClick: (() -> Unit)? = null
) {
    val pillShape = RoundedCornerShape(50)
    Surface(
        color = NavBarNavy.copy(alpha = 0.92f),
        border = BorderStroke(0.dp, Color.Transparent),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onLogoTap)
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                        .testTag("max_task_logo_button")
                ) {
                    MaxTaskBrandLogo(compact = true)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onNotificationsClick != null) {
                        Box {
                            IconButton(
                                onClick = onNotificationsClick,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(CyanIconContainer)
                                    .border(1.dp, CyanBorderSubtle, CircleShape)
                                    .testTag("home_notifications_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = "Notifications",
                                    tint = CyanHighlight,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            if (unreadNotifications > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(CyanGlowStart),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = unreadNotifications.coerceAtMost(9).toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = DeepNavyInk
                                    )
                                }
                            }
                        }
                    }

                    // Glowing cyan live coin balance pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            CyanGlowStart.copy(alpha = 0.24f),
                                            Color.Transparent
                                        ),
                                        center = center,
                                        radius = size.width * 0.65f
                                    ),
                                    radius = size.width * 0.65f,
                                    center = center
                                )
                            }
                            .clip(pillShape)
                            .background(CyanBadgeFill)
                            .border(1.dp, CyanBadgeBorder, pillShape)
                            .clickable(onClick = onBalanceClick)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("top_bar_coin_pill")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Coin balance",
                            tint = CyanHighlight,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "%,d".format(coinBalance),
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = CyanBadgeText,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "COINS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = CyanBadgeText.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(NavBarBorder)
            )
        }
    }
}
