package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.RestorePage
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.RecoveryTheme
import com.example.ui.theme.ThemeMode

@Composable
fun PremiumGradientCard(
    modifier: Modifier = Modifier,
    useGradientFill: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = RecoveryTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cardScale"
    )

    val shape = RoundedCornerShape(22.dp)
    val shadowColor = if (colors.isDark) colors.glowBlue else Color(0x26286DEB)

    val cardModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .shadow(
            elevation = if (useGradientFill) 14.dp else 8.dp,
            shape = shape,
            ambientColor = shadowColor,
            spotColor = if (colors.isDark) colors.glowPurple else shadowColor
        )
        .clip(shape)
        .then(
            if (useGradientFill) {
                Modifier.background(
                    Brush.linearGradient(
                        colors = listOf(colors.primaryBlue, colors.deepPurple)
                    )
                )
            } else {
                Modifier.background(colors.cardBackground)
            }
        )
        .border(
            BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = if (useGradientFill) {
                        listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.08f))
                    } else {
                        listOf(
                            colors.electricBlue.copy(alpha = if (colors.isDark) 0.35f else 0.25f),
                            colors.border
                        )
                    }
                )
            ),
            shape = shape
        )
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onClick
                )
            } else Modifier
        )

    Box(modifier = cardModifier) {
        // Subtle 3D top glass highlight
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (useGradientFill) 0.14f else if (colors.isDark) 0.06f else 0.55f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun GradientActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isSecondary: Boolean = false
) {
    val colors = RecoveryTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "btnScale"
    )
    val shape = RoundedCornerShape(16.dp)

    val bgBrush = when {
        !enabled -> Brush.linearGradient(
            listOf(colors.border.copy(alpha = 0.7f), colors.border.copy(alpha = 0.5f))
        )
        isSecondary -> Brush.linearGradient(
            listOf(colors.cardBackground, colors.secondaryBackground)
        )
        else -> Brush.linearGradient(
            listOf(colors.electricBlue, colors.deepPurple)
        )
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (enabled && !isSecondary) 10.dp else 2.dp,
                shape = shape,
                ambientColor = colors.glowBlue,
                spotColor = colors.glowPurple
            )
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = if (isSecondary) colors.border else Color.White.copy(alpha = 0.22f),
                shape = shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSecondary) colors.primaryText else Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    !enabled -> colors.secondaryText
                    isSecondary -> colors.primaryText
                    else -> Color.White
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RecoveryCategoryCard(
    title: String,
    countText: String,
    icon: ImageVector,
    gradientStart: Color,
    gradientEnd: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    PremiumGradientCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .shadow(8.dp, RoundedCornerShape(14.dp), ambientColor = gradientStart.copy(alpha = 0.45f))
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(gradientStart, gradientEnd)))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = countText,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun PremiumProgressIndicator(
    progress: Float,
    isAnimating: Boolean,
    centerTitle: String,
    centerSubtitle: String,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp
) {
    val colors = RecoveryTheme.colors
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "ringProgress"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "ringSpin")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.glowBlue.copy(alpha = 0.35f),
                                colors.glowPurple.copy(alpha = 0.15f),
                                Color.Transparent
                            )
                        )
                    )
                }
        ) {
            val strokePx = 14.dp.toPx()
            val inset = strokePx / 2f + 10.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            // Outer subtle track
            drawArc(
                color = colors.border.copy(alpha = 0.45f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Active blue-purple progress sweep
            val sweep = (animatedProgress * 360f).coerceAtLeast(if (isAnimating) 18f else 0f)
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        colors.electricBlue,
                        colors.primaryBlue,
                        colors.deepPurple,
                        colors.violet,
                        colors.electricBlue
                    )
                ),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            if (isAnimating) {
                drawArc(
                    brush = Brush.linearGradient(
                        listOf(colors.electricBlue.copy(alpha = 0.55f), Color.Transparent)
                    ),
                    startAngle = orbitAngle,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(inset - 9.dp.toPx(), inset - 9.dp.toPx()),
                    size = Size(arcSize.width + 18.dp.toPx(), arcSize.height + 18.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.labelMedium,
                color = colors.secondaryText
            )
        }
    }
}

@Composable
fun ThemeSelector(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val options = listOf(
        Triple(ThemeMode.DARK, stringResource(R.string.settings_theme_dark), Icons.Default.DarkMode),
        Triple(ThemeMode.LIGHT, stringResource(R.string.settings_theme_light), Icons.Default.LightMode),
        Triple(ThemeMode.SYSTEM, stringResource(R.string.settings_theme_system), Icons.Default.SettingsBrightness)
    )

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            options.forEach { (mode, label, icon) ->
                val isSelected = selectedMode == mode
                val borderColor by animateColorAsState(
                    if (isSelected) colors.electricBlue else colors.border,
                    label = "themeBorder"
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("theme_option_${mode.storageKey}"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) colors.primaryBlue.copy(alpha = 0.14f) else colors.cardBackground,
                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
                    onClick = { onSelectMode(mode) }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        Brush.linearGradient(listOf(colors.electricBlue, colors.deepPurple))
                                    } else {
                                        Brush.linearGradient(listOf(colors.secondaryBackground, colors.secondaryBackground))
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isSelected) Color.White else colors.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) colors.primaryText else colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Live Blue-Purple Theme Preview Card
        PremiumGradientCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_preview_card"),
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_theme_preview_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.settings_theme_preview_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        colors.primaryBlue,
                        colors.electricBlue,
                        colors.deepPurple,
                        colors.violet
                    ).forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                        )
                    }
                }
            }
        }
    }
}

data class BottomNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun PremiumBottomNavigation(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val items = remember {
        listOf(
            BottomNavItem("home", R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            BottomNavItem("scan", R.string.nav_scan, Icons.Filled.Radar, Icons.Outlined.Radar, "nav_scan"),
            BottomNavItem("recovery", R.string.nav_recovery, Icons.Filled.RestorePage, Icons.Outlined.RestorePage, "nav_recovery"),
            BottomNavItem("history", R.string.nav_history, Icons.Filled.History, Icons.Outlined.History, "nav_history"),
            BottomNavItem("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        val dockShape = RoundedCornerShape(26.dp)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 18.dp,
                    shape = dockShape,
                    ambientColor = colors.glowBlue,
                    spotColor = colors.glowPurple
                ),
            shape = dockShape,
            color = colors.glassSurface,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        colors.electricBlue.copy(alpha = if (colors.isDark) 0.45f else 0.30f),
                        colors.deepPurple.copy(alpha = if (colors.isDark) 0.38f else 0.24f)
                    )
                )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val selected = currentRoute == item.route
                    val label = stringResource(item.labelRes)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onNavigate(item.route) }
                            .padding(vertical = 4.dp)
                            .testTag(item.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .then(
                                    if (selected) {
                                        Modifier
                                            .shadow(10.dp, RoundedCornerShape(14.dp), ambientColor = colors.glowBlue, spotColor = colors.glowPurple)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                Brush.linearGradient(listOf(colors.electricBlue, colors.deepPurple))
                                            )
                                            .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
                                    } else {
                                        Modifier.clip(RoundedCornerShape(14.dp))
                                    }
                                )
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = label,
                                tint = if (selected) Color.White else colors.secondaryText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) colors.electricBlue else colors.secondaryText,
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
fun StatusPillBadge(
    text: String,
    accentColor: Color,
    icon: ImageVector = Icons.Default.CheckCircle,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
