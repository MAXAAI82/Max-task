package com.example.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.CyanBadgeBorder
import com.example.ui.theme.CyanBadgeFill
import com.example.ui.theme.CyanBadgeText
import com.example.ui.theme.CyanGlowEnd
import com.example.ui.theme.CyanGlowStart
import com.example.ui.theme.CyanHighlight
import com.example.ui.theme.CyanIconContainer
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavBarBorder
import com.example.ui.theme.NavBarNavy
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TelegramBlue

/**
 * Official MAX TASK deep dark-navy vertical gradient canvas:
 * #07131C (top) -> #0C1E2B (middle) -> #081620 (bottom)
 * with subtle cyan atmospheric glow for crisp 120fps GPU rendering.
 */
@Composable
fun GlassWaterBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaxTaskTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to colors.canvasTop,
                        0.5f to colors.canvasMid,
                        1.0f to colors.canvasBottom
                    )
                )
                val w = size.width
                val h = size.height
                if (w > 1f && h > 1f && colors.isDark) {
                    val topCenterGlow = Offset(w * 0.5f, h * 0.06f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CyanGlowStart.copy(alpha = 0.11f),
                                Color.Transparent
                            ),
                            center = topCenterGlow,
                            radius = w * 0.80f
                        ),
                        center = topCenterGlow,
                        radius = w * 0.80f
                    )
                    val lowerGlow = Offset(w * 0.85f, h * 0.78f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CyanGlowEnd.copy(alpha = 0.07f),
                                Color.Transparent
                            ),
                            center = lowerGlow,
                            radius = w * 0.65f
                        ),
                        center = lowerGlow,
                        radius = w * 0.65f
                    )
                }
            },
        content = content
    )
}

/**
 * Dark slate-navy surface card (#102332) with 18.dp rounded corners and subtle 1.dp
 * translucent cyan border (#1E3D52).
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    elevated: Boolean = false,
    accentGlow: Color = BorderGrey,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaxTaskTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    val isCyanAccent = accentGlow == ElectricBlue || accentGlow == TelegramBlue ||
        accentGlow == RoyalBlue || accentGlow == SkyBlueSoft ||
        accentGlow == CyanHighlight || accentGlow == CyanGlowStart || accentGlow == CyanBadgeBorder
    val isAlertAccent = (accentGlow == DeepBlack && !colors.isDark) ||
        accentGlow == colors.statusNegativeFg
    val isWarningAccent = accentGlow == colors.statusWarningFg
    val isPositiveAccent = accentGlow == colors.statusPositiveFg
    val borderColor = when {
        isAlertAccent -> colors.statusNegativeFg.copy(alpha = 0.55f)
        isWarningAccent -> colors.statusWarningFg.copy(alpha = 0.55f)
        isPositiveAccent -> colors.statusPositiveFg.copy(alpha = 0.50f)
        isCyanAccent -> if (colors.isDark) CyanBadgeBorder.copy(alpha = 0.52f) else colors.accentBorder
        elevated -> colors.borderStrong
        else -> colors.border
    }
    val containerColor = if (elevated) colors.cardElevated else colors.cardSurface

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = modifier.graphicsLayer {
                this.shape = shape
                clip = true
            }
        ) {
            Box(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = modifier.graphicsLayer {
                this.shape = shape
                clip = true
            }
        ) {
            Box(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

/**
 * Official MAX TASK Primary Accent Button:
 * Bright cyan-to-sky-blue horizontal gradient (#36E2FF -> #1CB5E0),
 * bold dark-navy (#06141E) text & icons, pill or 16.dp rounded corners, and soft cyan glow.
 */
@Composable
fun GlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    testTagName: String = "glass_primary_button",
    gradientColors: List<Color> = listOf(CyanGlowStart, CyanGlowEnd),
    pillShape: Boolean = false
) {
    val colors = MaxTaskTheme.colors
    val cornerDp = if (pillShape) 26.dp else 16.dp
    val shape = if (pillShape) RoundedCornerShape(50) else RoundedCornerShape(16.dp)
    val isInteractive = enabled && !loading
    val isBrightGradient = (gradientColors.firstOrNull()?.luminance() ?: 0.5f) > 0.42f
    val activeContentColor = if (isBrightGradient) DeepNavyInk else PureWhite

    Box(
        modifier = modifier
            .drawBehind {
                if (isInteractive && isBrightGradient) {
                    val glowPad = 4.dp.toPx()
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                CyanGlowStart.copy(alpha = 0.30f),
                                CyanGlowEnd.copy(alpha = 0.24f)
                            )
                        ),
                        topLeft = Offset(-glowPad / 2f, 2.dp.toPx()),
                        size = size.copy(
                            width = size.width + glowPad,
                            height = size.height + glowPad
                        ),
                        cornerRadius = CornerRadius(cornerDp.toPx() + 4.dp.toPx())
                    )
                }
            }
    ) {
        Button(
            onClick = onClick,
            enabled = isInteractive,
            shape = shape,
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                contentColor = activeContentColor,
                disabledContentColor = colors.textMuted
            ),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .height(50.dp)
                .graphicsLayer {
                    this.shape = shape
                    clip = true
                }
                .testTag(testTagName)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = if (isInteractive) {
                                gradientColors
                            } else {
                                listOf(colors.subtleSurface, colors.border)
                            }
                        ),
                        shape = shape
                    )
                    .border(
                        width = 1.dp,
                        color = if (isInteractive) {
                            if (isBrightGradient) PureWhite.copy(alpha = 0.35f) else colors.accentBorder
                        } else {
                            colors.border
                        },
                        shape = shape
                    )
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = activeContentColor,
                        strokeWidth = 2.4.dp
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isInteractive) activeContentColor else colors.textMuted,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (isInteractive) activeContentColor else colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GlassSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accentColor: Color = CyanBadgeText,
    testTagName: String = "glass_secondary_button"
) {
    val colors = MaxTaskTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val isNeutralAccent = accentColor == DeepBlack || accentColor == colors.textPrimary
    val isDangerAccent = accentColor == colors.statusNegativeFg
    val containerFill = when {
        isDangerAccent -> colors.statusNegativeBg
        isNeutralAccent -> colors.subtleSurface
        else -> colors.badgeFill
    }
    val borderStrokeColor = when {
        isDangerAccent -> colors.statusNegativeFg.copy(alpha = 0.45f)
        isNeutralAccent -> colors.borderStrong
        else -> colors.badgeBorder.copy(alpha = 0.7f)
    }
    val fgColor = when {
        !enabled -> colors.textMuted
        isDangerAccent -> colors.statusNegativeFg
        isNeutralAccent -> colors.textPrimary
        else -> if (colors.isDark) CyanBadgeText else accentColor
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = containerFill,
        border = BorderStroke(1.dp, borderStrokeColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Sleek pill search bar (`RoundedCornerShape(50)`) in dark-navy input tone with subtle cyan border.
 */
@Composable
fun TelegramSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTagName: String = "telegram_search_bar"
) {
    val colors = MaxTaskTheme.colors
    val shape = RoundedCornerShape(50)
    Surface(
        shape = shape,
        color = colors.inputSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun GlassStatusPill(
    label: String,
    statusType: String,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    val (fg, bg, border) = when (statusType.uppercase()) {
        "APPROVED", "CREDITED", "VERIFIED", "PAID", "CREDIT" ->
            Triple(colors.statusPositiveFg, colors.statusPositiveBg, colors.statusPositiveFg.copy(alpha = 0.45f))
        "ACTIVE", "DAILY", "SOCIAL", "PROCESSING" ->
            Triple(colors.badgeText, colors.badgeFill, colors.badgeBorder)
        "REJECTED", "BLOCKED", "DEBIT", "DISABLED", "EXPIRED", "DEPLETED" ->
            Triple(colors.statusNegativeFg, colors.statusNegativeBg, colors.statusNegativeFg.copy(alpha = 0.45f))
        "PENDING", "PENDING_VERIFICATION", "FEATURED", "SPECIAL" ->
            Triple(colors.statusWarningFg, colors.statusWarningBg, colors.statusWarningFg.copy(alpha = 0.45f))
        else ->
            Triple(colors.badgeText, colors.badgeFill, colors.badgeBorder)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    maxLines: Int = 1,
    testTagName: String = "glass_text_field"
) {
    val colors = MaxTaskTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = colors.textSecondary) },
        placeholder = if (placeholder.isNotBlank()) {
            { Text(placeholder, color = colors.textMuted) }
        } else null,
        singleLine = singleLine,
        maxLines = maxLines,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.border,
            focusedContainerColor = colors.inputSurface,
            unfocusedContainerColor = colors.inputSurface,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedLabelColor = colors.accent,
            unfocusedLabelColor = colors.textSecondary,
            cursorColor = colors.accent
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTagName)
    )
}

@Composable
fun GlassSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun GlassEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CyanFeatureIconBadge(
                icon = icon,
                contentDescription = title,
                size = 54.dp,
                iconSize = 26.dp
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun GlassLoadingView(
    label: String = "Syncing Max Task Cloud...",
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            color = colors.accent,
            trackColor = colors.subtleSurface,
            strokeWidth = 3.dp,
            modifier = Modifier.size(38.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
    }
}

/**
 * Smooth 120fps tabular coin counter using AnimatedContent number roll
 * highlighted in bright cyan (#32D4FF) by default.
 */
@Composable
fun CoinValueText(
    coins: Long,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = " COINS",
    fontSizeSp: Int = 28,
    color: Color = Color.Unspecified
) {
    val resolvedColor = if (color == Color.Unspecified) MaxTaskTheme.colors.accent else color
    AnimatedContent(
        targetState = coins,
        transitionSpec = {
            val slideIn = slideInVertically(
                animationSpec = tween(180, easing = FastOutSlowInEasing)
            ) { height -> if (targetState >= initialState) height / 2 else -height / 2 } +
                fadeIn(animationSpec = tween(160))
            val slideOut = slideOutVertically(
                animationSpec = tween(180, easing = FastOutSlowInEasing)
            ) { height -> if (targetState >= initialState) -height / 2 else height / 2 } +
                fadeOut(animationSpec = tween(140))
            slideIn togetherWith slideOut
        },
        label = "coin_balance_roll",
        modifier = modifier
    ) { animatedCoins ->
        Text(
            text = "$prefix${"%,d".format(animatedCoins)}$suffix",
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = fontSizeSp.sp,
            color = resolvedColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OfflineStatusBanner(isOnline: Boolean, modifier: Modifier = Modifier) {
    val colors = MaxTaskTheme.colors
    if (!isOnline) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.statusNegativeBg)
                .border(1.dp, colors.statusNegativeFg.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = "Offline",
                tint = colors.statusNegativeFg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Offline — check internet connection to sync rewards",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary
            )
        }
    }
}

/**
 * Observes live Android network connectivity state cleanly via ConnectivityManager.
 */
@Composable
fun rememberIsOnline(): State<Boolean> {
    val context = LocalContext.current
    val isOnlineState = remember { mutableStateOf(checkCurrentOnline(context)) }
    DisposableEffect(context) {
        val cm = runCatching {
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }.getOrNull()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnlineState.value = true
            }

            override fun onLost(network: Network) {
                isOnlineState.value = checkCurrentOnline(context)
            }
        }
        if (cm != null) {
            try {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(request, callback)
            } catch (_: Throwable) {
                isOnlineState.value = true
            }
        } else {
            isOnlineState.value = true
        }
        onDispose {
            if (cm != null) {
                try {
                    cm.unregisterNetworkCallback(callback)
                } catch (_: Throwable) {
                    // ignore
                }
            }
        }
    }
    return isOnlineState
}

private fun checkCurrentOnline(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Throwable) {
        true
    }
}

@Immutable
data class NavItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

/**
 * Sleek dark-navy Bottom Navigation Bar (#091824) with crisp 1.dp top border (#1A3548),
 * glowing cyan active indicator, and mandatory navigationBarsPadding() for zero overlap.
 */
@Composable
fun GlassBottomNavigationBar(
    items: List<NavItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(NavBarNavy)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(NavBarBorder)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = item.id == selectedId
                val itemPillShape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .drawBehind {
                            if (selected) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            CyanGlowStart.copy(alpha = 0.24f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width / 2f, size.height * 0.4f),
                                        radius = size.maxDimension * 0.7f
                                    ),
                                    center = Offset(size.width / 2f, size.height * 0.4f),
                                    radius = size.maxDimension * 0.7f
                                )
                            }
                        }
                        .clip(itemPillShape)
                        .background(if (selected) CyanBadgeFill else Color.Transparent)
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) CyanBadgeBorder.copy(alpha = 0.7f) else Color.Transparent,
                            shape = itemPillShape
                        )
                        .clickable { onSelect(item.id) }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .testTag("nav_tab_${item.id}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(listOf(CyanGlowStart, CyanGlowEnd))
                                )
                        )
                        Spacer(Modifier.height(4.dp))
                    } else {
                        Spacer(Modifier.height(6.5.dp))
                    }
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label,
                        tint = if (selected) CyanHighlight else colors.textSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) CyanBadgeText else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
