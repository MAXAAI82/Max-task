package com.example.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BorderBlueSubtle
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.BorderGreyStrong
import com.example.ui.theme.DarkGrey
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassShadowBlue
import com.example.ui.theme.GlassShadowNeutral
import com.example.ui.theme.GlassWhiteBottom
import com.example.ui.theme.GlassWhiteMid
import com.example.ui.theme.GlassWhiteTop
import com.example.ui.theme.IceBlueBorder
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedGrey
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.StatusNegativeBg
import com.example.ui.theme.StatusNegativeFg
import com.example.ui.theme.StatusNeutralBg
import com.example.ui.theme.StatusNeutralFg
import com.example.ui.theme.StatusPositiveBg
import com.example.ui.theme.StatusPositiveFg
import com.example.ui.theme.SurfaceGrey
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated 3D light liquid-glass backdrop on a Pure White & Soft White canvas with
 * soft Electric Blue volumetric light halos, undulating glass waves, and crystal prisms.
 */
@Composable
fun GlassWaterBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "glass_water_bg")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val orbDrift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_drift"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            // 1. Clean Pure White -> Soft White vertical studio base
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        PureWhite,
                        SoftWhite,
                        PureWhite,
                        SoftWhite
                    )
                )
            )

            // 2. Subtle Electric Blue volumetric glass light halos
            val orb1Center = Offset(
                x = w * (0.16f + 0.16f * orbDrift),
                y = h * (0.12f + 0.05f * sin(wavePhase))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ElectricBlue.copy(alpha = 0.11f),
                        SkyBlueSoft.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = orb1Center,
                    radius = w * 0.62f
                ),
                center = orb1Center,
                radius = w * 0.62f
            )

            val orb2Center = Offset(
                x = w * (0.86f - 0.14f * orbDrift),
                y = h * (0.38f + 0.07f * cos(wavePhase))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SkyBlueSoft.copy(alpha = 0.10f),
                        ElectricBlue.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = orb2Center,
                    radius = w * 0.58f
                ),
                center = orb2Center,
                radius = w * 0.58f
            )

            val orb3Center = Offset(
                x = w * (0.36f + 0.20f * (1f - orbDrift)),
                y = h * (0.84f - 0.05f * sin(wavePhase))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ElectricBlue.copy(alpha = 0.09f),
                        IceBlueTint.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = orb3Center,
                    radius = w * 0.56f
                ),
                center = orb3Center,
                radius = w * 0.56f
            )

            // 3. Layered translucent electric-blue liquid glass wave ribbons
            val waveConfigs = listOf(
                Triple(0.24f, 0.022f, ElectricBlue.copy(alpha = 0.12f)),
                Triple(0.54f, 0.028f, SkyBlueSoft.copy(alpha = 0.14f)),
                Triple(0.79f, 0.024f, RoyalBlue.copy(alpha = 0.10f))
            )
            waveConfigs.forEachIndexed { idx, (yRatio, ampRatio, strokeColor) ->
                val path = Path()
                val baseY = h * yRatio
                val amp = h * ampRatio
                val freq = 1.6f + idx * 0.45f
                val step = (w / 28f).coerceAtLeast(16f)
                path.moveTo(0f, baseY)
                var x = 0f
                while (x <= w + step) {
                    val nx = x / w
                    val y = baseY +
                        sin(nx * freq * PI.toFloat() * 2f + wavePhase + idx * 1.4f) * amp +
                        cos(nx * 3.1f - wavePhase * 0.7f) * (amp * 0.35f)
                    path.lineTo(x, y)
                    x += step
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            strokeColor,
                            ElectricBlue.copy(alpha = 0.16f),
                            SkyBlueSoft.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    ),
                    style = Stroke(width = 2.0f, cap = StrokeCap.Round)
                )
            }

            // 4. Floating 3D frosted white & blue crystal prisms
            val crystals = listOf(
                Triple(0.14f, 0.20f, 18f),
                Triple(0.84f, 0.17f, 22f),
                Triple(0.76f, 0.64f, 16f),
                Triple(0.19f, 0.72f, 20f),
                Triple(0.52f, 0.48f, 12f)
            )
            crystals.forEachIndexed { i, (cxRatio, cyRatio, radius) ->
                val driftY = sin(wavePhase + i * 1.25f) * 16f
                val driftX = cos(wavePhase * 0.7f + i) * 9f
                val cx = w * cxRatio + driftX
                val cy = h * cyRatio + driftY
                val diamond = Path().apply {
                    moveTo(cx, cy - radius)
                    lineTo(cx + radius * 0.72f, cy)
                    lineTo(cx, cy + radius)
                    lineTo(cx - radius * 0.72f, cy)
                    close()
                }
                drawPath(
                    path = diamond,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            PureWhite.copy(alpha = 0.85f),
                            IceBlueTint.copy(alpha = 0.65f)
                        ),
                        start = Offset(cx - radius, cy - radius),
                        end = Offset(cx + radius, cy + radius)
                    )
                )
                drawPath(
                    path = diamond,
                    color = ElectricBlue.copy(alpha = 0.22f),
                    style = Stroke(width = 1.2f)
                )
            }
        }
        content()
    }
}

/**
 * White glassmorphism card with subtle shadow, translucent white-frosted surface,
 * and subtle grey or blue-tinted border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    elevated: Boolean = false,
    accentGlow: Color = BorderGrey,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = Brush.linearGradient(
        colors = if (elevated) {
            listOf(
                PureWhite,
                GlassWhiteTop,
                GlassWhiteMid
            )
        } else {
            listOf(
                GlassWhiteTop,
                GlassWhiteMid,
                GlassWhiteBottom
            )
        }
    )
    val isBlueAccent = accentGlow == ElectricBlue || accentGlow == RoyalBlue || accentGlow == SkyBlueSoft
    val borderBrush = Brush.linearGradient(
        colors = if (isBlueAccent || elevated) {
            listOf(
                ElectricBlue.copy(alpha = if (elevated) 0.36f else 0.28f),
                BorderGrey,
                ElectricBlue.copy(alpha = 0.16f)
            )
        } else {
            listOf(
                BorderGrey,
                Color(0xFFF1F5F9),
                BorderGreyStrong.copy(alpha = 0.7f)
            )
        }
    )

    val shadowMod = Modifier.shadow(
        elevation = if (elevated) 12.dp else 5.dp,
        shape = shape,
        ambientColor = if (isBlueAccent || elevated) GlassShadowBlue else GlassShadowNeutral,
        spotColor = if (isBlueAccent || elevated) GlassShadowBlue else GlassShadowNeutral
    )

    val clickMod = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        Modifier.clip(shape)
    }

    Box(
        modifier = modifier
            .then(shadowMod)
            .then(clickMod)
            .background(brush = fillBrush, shape = shape)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Premium Electric Blue button with smooth blue gradient, soft shadow, and 48dp+ touch target.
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
    gradientColors: List<Color> = listOf(ElectricBlue, RoyalBlue)
) {
    val shape = RoundedCornerShape(16.dp)
    val isInteractive = enabled && !loading
    Button(
        onClick = onClick,
        enabled = isInteractive,
        shape = shape,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = PureWhite,
            disabledContentColor = MutedGrey
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(52.dp)
            .then(
                if (isInteractive) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = shape,
                        ambientColor = ElectricBlue.copy(alpha = 0.28f),
                        spotColor = ElectricBlue.copy(alpha = 0.32f)
                    )
                } else Modifier
            )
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
                            listOf(SurfaceGrey, BorderGrey)
                        }
                    ),
                    shape = shape
                )
                .border(
                    width = 1.dp,
                    color = if (isInteractive) SkyBlueSoft.copy(alpha = 0.45f) else BorderGrey,
                    shape = shape
                )
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = PureWhite,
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
                            tint = if (isInteractive) PureWhite else MutedGrey,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isInteractive) PureWhite else MutedGrey,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
    accentColor: Color = ElectricBlue,
    testTagName: String = "glass_secondary_button"
) {
    val shape = RoundedCornerShape(14.dp)
    val isDarkAccent = accentColor == DeepBlack
    val containerFill = if (isDarkAccent) SoftWhite else IceBlueTint
    val borderStrokeColor = if (isDarkAccent) DeepBlack.copy(alpha = 0.35f) else IceBlueBorder
    val fgColor = if (enabled) accentColor else MutedGrey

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
                color = if (enabled) (if (isDarkAccent) DeepBlack else ElectricBlue) else MutedGrey,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassStatusPill(
    label: String,
    statusType: String,
    modifier: Modifier = Modifier
) {
    val (fg, bg, border) = when (statusType.uppercase()) {
        "APPROVED", "CREDITED", "ACTIVE", "CREDIT", "VERIFIED", "DAILY", "SOCIAL", "PAID" ->
            Triple(StatusPositiveFg, StatusPositiveBg, ElectricBlue.copy(alpha = 0.35f))
        "PROCESSING" ->
            Triple(ElectricBlue, IceBlueTint, ElectricBlue.copy(alpha = 0.55f))
        "REJECTED", "BLOCKED", "DEBIT", "DISABLED", "EXPIRED", "DEPLETED" ->
            Triple(StatusNegativeFg, StatusNegativeBg, DeepBlack)
        "PENDING", "PENDING_VERIFICATION", "FEATURED", "SPECIAL" ->
            Triple(StatusNeutralFg, StatusNeutralBg, BorderGreyStrong)
        else ->
            Triple(ElectricBlue, IceBlueTint, BorderBlueSubtle)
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
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = DarkGrey) },
        placeholder = if (placeholder.isNotBlank()) {
            { Text(placeholder, color = MutedGrey) }
        } else null,
        singleLine = singleLine,
        maxLines = maxLines,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ElectricBlue,
            unfocusedBorderColor = BorderGreyStrong,
            focusedContainerColor = PureWhite,
            unfocusedContainerColor = SoftWhite,
            focusedTextColor = DeepBlack,
            unfocusedTextColor = DeepBlack,
            focusedLabelColor = ElectricBlue,
            unfocusedLabelColor = DarkGrey,
            cursorColor = ElectricBlue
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
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = DeepBlack
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ElectricBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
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
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(IceBlueTint)
                    .border(1.dp, BorderBlueSubtle, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = ElectricBlue,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = DeepBlack,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = DarkGrey,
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            color = ElectricBlue,
            trackColor = IceBlueTint,
            strokeWidth = 3.dp,
            modifier = Modifier.size(40.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = DarkGrey
        )
    }
}

@Composable
fun CoinValueText(
    coins: Long,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = " COINS",
    fontSizeSp: Int = 28,
    color: Color = DeepBlack
) {
    Text(
        text = "$prefix${"%,d".format(coins)}$suffix",
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = fontSizeSp.sp,
        color = color,
        modifier = modifier
    )
}

@Composable
fun OfflineStatusBanner(isOnline: Boolean, modifier: Modifier = Modifier) {
    if (!isOnline) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SoftWhite)
                .border(1.dp, DeepBlack.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = "Offline",
                tint = DeepBlack,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Offline — check internet connection to sync rewards",
                style = MaterialTheme.typography.labelMedium,
                color = DeepBlack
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

/**
 * Floating white frosted-glass bottom navigation bar with Electric Blue active icons,
 * Deep Black / Dark Grey inactive items, and mandatory navigationBarsPadding().
 */
data class NavItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

@Composable
fun GlassBottomNavigationBar(
    items: List<NavItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dockShape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 14.dp,
                    shape = dockShape,
                    ambientColor = GlassShadowBlue,
                    spotColor = GlassShadowNeutral
                )
                .clip(dockShape)
                .background(PureWhite.copy(alpha = 0.96f))
                .border(
                    width = 1.dp,
                    color = BorderGrey,
                    shape = dockShape
                )
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = item.id == selectedId
                val pillBg = if (selected) {
                    IceBlueTint
                } else {
                    Color.Transparent
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pillBg)
                        .then(
                            if (selected) {
                                Modifier.border(
                                    1.dp,
                                    BorderBlueSubtle,
                                    RoundedCornerShape(18.dp)
                                )
                            } else Modifier
                        )
                        .clickable { onSelect(item.id) }
                        .padding(vertical = 7.dp)
                        .testTag("nav_tab_${item.id}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label,
                        tint = if (selected) ElectricBlue else DeepBlack.copy(alpha = 0.72f),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) ElectricBlue else DarkGrey,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
