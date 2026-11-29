package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.RecoveryTheme
import com.example.ui.theme.ThemeMode
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PremiumSettingsCard(
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = RecoveryTheme.colors
    val shape = RoundedCornerShape(22.dp)

    val containerBrush = if (colors.isDark) {
        Brush.linearGradient(
            colors = listOf(
                colors.cardBackground,
                colors.secondaryBackground.copy(alpha = 0.94f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                colors.cardBackground,
                colors.lavenderCardTint.copy(alpha = 0.55f)
            )
        )
    }

    val borderBrush = if (isHighlighted) {
        Brush.linearGradient(listOf(colors.electricBlue, colors.violet))
    } else {
        Brush.linearGradient(
            listOf(
                colors.electricBlue.copy(alpha = if (colors.isDark) 0.40f else 0.25f),
                colors.deepPurple.copy(alpha = if (colors.isDark) 0.28f else 0.18f)
            )
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (isHighlighted) 14.dp else 8.dp,
                shape = shape,
                ambientColor = if (colors.isDark) colors.glowBlue else colors.royalBlue.copy(alpha = 0.18f),
                spotColor = if (colors.isDark) colors.glowPurple else colors.deepPurple.copy(alpha = 0.16f)
            )
            .clip(shape)
            .background(containerBrush)
            .border(
                BorderStroke(if (isHighlighted) 1.5.dp else 1.dp, borderBrush),
                shape = shape
            )
    ) {
        // 3D Top specular glass sheen
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.65f),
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
fun ThemeModeCard(
    mode: ThemeMode,
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.95f
            isSelected -> 1.02f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "themeCardScale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(260),
        label = "themeGlow"
    )

    val shape = RoundedCornerShape(20.dp)
    val borderBrush = if (isSelected) {
        Brush.linearGradient(listOf(colors.electricBlue, colors.violet))
    } else {
        Brush.linearGradient(listOf(colors.border, colors.border.copy(alpha = 0.7f)))
    }

    val fillBrush = when {
        isSelected && colors.isDark -> Brush.verticalGradient(
            listOf(colors.primaryBlue.copy(alpha = 0.24f), colors.deepPurple.copy(alpha = 0.20f))
        )
        isSelected && !colors.isDark -> Brush.verticalGradient(
            listOf(colors.electricBlue.copy(alpha = 0.14f), colors.lavenderCardTint)
        )
        colors.isDark -> Brush.verticalGradient(
            listOf(colors.cardBackground, colors.secondaryBackground)
        )
        else -> Brush.verticalGradient(
            listOf(colors.cardBackground, colors.lavenderCardTint.copy(alpha = 0.45f))
        )
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isSelected) 14.dp else 5.dp,
                shape = shape,
                ambientColor = if (isSelected) colors.glowBlue else Color.Transparent,
                spotColor = if (isSelected) colors.glowPurple else Color.Transparent
            )
            .clip(shape)
            .background(fillBrush)
            .border(
                BorderStroke(if (isSelected) 1.75.dp else 1.dp, borderBrush),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(vertical = 14.dp, horizontal = 8.dp)
            .testTag("theme_option_${mode.storageKey}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .drawBehind {
                        if (glowAlpha > 0.01f) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        colors.electricBlue.copy(alpha = 0.42f * glowAlpha),
                                        colors.violet.copy(alpha = 0.24f * glowAlpha),
                                        Color.Transparent
                                    )
                                ),
                                radius = size.minDimension * 0.72f
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                when (mode) {
                    ThemeMode.DARK -> ThreeDMoonIcon(
                        primary = colors.electricBlue,
                        secondary = colors.violet,
                        modifier = Modifier.size(36.dp)
                    )
                    ThemeMode.LIGHT -> ThreeDSunIcon(
                        primary = colors.royalBlue,
                        secondary = colors.violet,
                        modifier = Modifier.size(36.dp)
                    )
                    ThemeMode.SYSTEM -> ThreeDDisplayIcon(
                        primary = colors.electricBlue,
                        secondary = colors.deepPurple,
                        isDark = colors.isDark,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isSelected) colors.primaryText else colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Box(
                modifier = Modifier
                    .height(4.dp)
                    .width(if (isSelected) 28.dp else 12.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) {
                            Brush.horizontalGradient(listOf(colors.electricBlue, colors.violet))
                        } else {
                            Brush.horizontalGradient(listOf(colors.border, colors.border))
                        }
                    )
            )
        }
    }
}

@Composable
fun ThemePreviewCard(
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val swatches = listOf(
        stringResource(R.string.settings_color_electric_blue) to colors.electricBlue,
        stringResource(R.string.settings_color_royal_blue) to colors.royalBlue,
        stringResource(R.string.settings_color_deep_violet) to colors.deepPurple,
        stringResource(R.string.settings_color_purple) to colors.violet
    )

    PremiumSettingsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("theme_preview_card"),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(colors.electricBlue, colors.deepPurple))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_theme_preview_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText
                )
                Text(
                    text = stringResource(R.string.settings_theme_preview_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Mini live 3D gradient bar preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            colors.electricBlue,
                            colors.royalBlue,
                            colors.deepPurple,
                            colors.violet
                        )
                    )
                )
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            swatches.forEach { (label, swatchColor) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            swatchColor.copy(alpha = 0.55f),
                                            Color.Transparent
                                        )
                                    ),
                                    radius = size.minDimension * 0.72f
                                )
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(swatchColor, swatchColor.copy(alpha = 0.78f))
                                )
                            )
                            .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.TopStart
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(5.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.48f))
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguageSelector(
    selectedCode: String,
    onSelectLanguage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val languages = listOf(
        "system" to stringResource(R.string.settings_language_system),
        "en" to stringResource(R.string.settings_language_en),
        "ur" to stringResource(R.string.settings_language_ur)
    )

    PremiumSettingsCard(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(colors.royalBlue, colors.deepPurple))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.settings_language),
                style = MaterialTheme.typography.titleMedium,
                color = colors.primaryText
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            languages.forEach { (code, label) ->
                val isSelected = selectedCode == code
                val shape = RoundedCornerShape(14.dp)
                val borderColor by animateColorAsState(
                    if (isSelected) colors.electricBlue else colors.border,
                    label = "langBorder"
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .shadow(
                            elevation = if (isSelected) 8.dp else 1.dp,
                            shape = shape,
                            ambientColor = if (isSelected) colors.glowBlue else Color.Transparent
                        )
                        .clip(shape)
                        .then(
                            if (isSelected) {
                                Modifier.background(
                                    Brush.linearGradient(listOf(colors.electricBlue, colors.deepPurple))
                                )
                            } else {
                                Modifier.background(colors.secondaryBackground)
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) Color.White.copy(alpha = 0.35f) else borderColor,
                            shape = shape
                        )
                        .clickable { onSelectLanguage(code) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("language_chip_$code"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) Color.White else colors.primaryText,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PremiumToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 2.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "toggleThumbOffset"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(220),
        label = "toggleGlow"
    )
    val stateLabel = if (checked) {
        stringResource(R.string.settings_toggle_on)
    } else {
        stringResource(R.string.settings_toggle_off)
    }

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics { stateDescription = stateLabel }
            .clickable(
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stateLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (checked) colors.electricBlue else colors.secondaryText
        )

        Box(
            modifier = Modifier
                .width(54.dp)
                .height(30.dp)
                .drawBehind {
                    if (glowAlpha > 0.01f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    colors.glowBlue.copy(alpha = 0.5f * glowAlpha),
                                    colors.glowPurple.copy(alpha = 0.65f * glowAlpha)
                                )
                            ),
                            cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                        )
                    }
                }
                .clip(CircleShape)
                .then(
                    if (checked) {
                        Modifier.background(
                            Brush.horizontalGradient(listOf(colors.electricBlue, colors.deepPurple))
                        )
                    } else {
                        Modifier.background(colors.secondaryBackground)
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (checked) colors.violet.copy(alpha = 0.8f) else colors.border,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(24.dp)
                    .shadow(4.dp, CircleShape, ambientColor = colors.glowPurple)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            if (checked) {
                                listOf(Color.White, Color(0xFFE6EEFF))
                            } else {
                                listOf(colors.cardBackground, colors.border)
                            }
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = if (checked) Color.White else colors.secondaryText.copy(alpha = 0.4f),
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
fun RecoveryDestinationCard(
    currentPath: String,
    hasCustomDestination: Boolean,
    onSelectFolder: () -> Unit,
    onResetDestination: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    PremiumSettingsCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .shadow(8.dp, RoundedCornerShape(16.dp), ambientColor = colors.glowBlue)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colors.primaryBlue.copy(alpha = 0.16f),
                                colors.deepPurple.copy(alpha = 0.18f)
                            )
                        )
                    )
                    .border(1.dp, colors.electricBlue.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                ThreeDFolderIcon(
                    primary = colors.electricBlue,
                    secondary = colors.deepPurple,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_recovery_destination),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.settings_current_recovery_path),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.electricBlue
                )
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.secondaryBackground,
                    border = BorderStroke(1.dp, colors.border.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = currentPath,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GradientActionButton(
                text = if (hasCustomDestination) {
                    stringResource(R.string.settings_change_destination)
                } else {
                    stringResource(R.string.action_select_folder)
                },
                icon = if (hasCustomDestination) Icons.Default.SwapHoriz else Icons.Default.CreateNewFolder,
                onClick = onSelectFolder,
                modifier = Modifier
                    .weight(1f)
                    .testTag("pick_destination_button")
            )
            if (hasCustomDestination) {
                OutlinedButton(
                    onClick = onResetDestination,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.secondaryText),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("reset_destination_button")
                ) {
                    Text(
                        text = stringResource(R.string.settings_reset_destination),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ThreeDMoonIcon(
    primary: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.5f)
        val radius = size.minDimension * 0.38f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.35f), Color.Transparent),
                center = center,
                radius = radius * 1.45f
            )
        )

        val moonPath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    center.x - radius,
                    center.y - radius,
                    center.x + radius,
                    center.y + radius
                )
            )
        }
        val cutoutPath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    center.x - radius * 0.22f,
                    center.y - radius * 1.15f,
                    center.x + radius * 1.25f,
                    center.y + radius * 0.38f
                )
            )
        }
        val crescent = Path.combine(
            androidx.compose.ui.graphics.PathOperation.Difference,
            moonPath,
            cutoutPath
        )
        drawPath(
            path = crescent,
            brush = Brush.linearGradient(
                colors = listOf(primary, secondary),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
        // Star sparkle
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = w * 0.055f,
            center = Offset(w * 0.72f, h * 0.28f)
        )
    }
}

@Composable
private fun ThreeDSunIcon(
    primary: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.5f)
        val coreRadius = size.minDimension * 0.23f
        val rayInner = size.minDimension * 0.31f
        val rayOuter = size.minDimension * 0.43f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.35f), Color.Transparent),
                center = center,
                radius = size.minDimension * 0.52f
            )
        )

        for (i in 0 until 8) {
            val angle = Math.toRadians((i * 45).toDouble())
            val start = Offset(
                center.x + (rayInner * cos(angle)).toFloat(),
                center.y + (rayInner * sin(angle)).toFloat()
            )
            val end = Offset(
                center.x + (rayOuter * cos(angle)).toFloat(),
                center.y + (rayOuter * sin(angle)).toFloat()
            )
            drawLine(
                brush = Brush.linearGradient(listOf(primary, secondary)),
                start = start,
                end = end,
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(primary, secondary),
                start = Offset(center.x - coreRadius, center.y - coreRadius),
                end = Offset(center.x + coreRadius, center.y + coreRadius)
            ),
            radius = coreRadius,
            center = center
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.5f),
            radius = coreRadius * 0.36f,
            center = Offset(center.x - coreRadius * 0.28f, center.y - coreRadius * 0.28f)
        )
    }
}

@Composable
private fun ThreeDDisplayIcon(
    primary: Color,
    secondary: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Monitor outer frame
        drawRoundRect(
            brush = Brush.linearGradient(listOf(primary, secondary)),
            topLeft = Offset(w * 0.12f, h * 0.16f),
            size = Size(w * 0.76f, h * 0.52f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        // Split dual-tone screen (dark + light half)
        drawRoundRect(
            color = if (isDark) Color(0xFF0A1228) else Color(0xFFF5F7FF),
            topLeft = Offset(w * 0.19f, h * 0.22f),
            size = Size(w * 0.62f, h * 0.39f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
        drawRoundRect(
            brush = Brush.linearGradient(listOf(primary.copy(alpha = 0.85f), secondary.copy(alpha = 0.85f))),
            topLeft = Offset(w * 0.50f, h * 0.22f),
            size = Size(w * 0.31f, h * 0.39f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        // Stand neck & base
        drawLine(
            brush = Brush.linearGradient(listOf(primary, secondary)),
            start = Offset(w * 0.5f, h * 0.68f),
            end = Offset(w * 0.5f, h * 0.82f),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            brush = Brush.linearGradient(listOf(primary, secondary)),
            start = Offset(w * 0.32f, h * 0.84f),
            end = Offset(w * 0.68f, h * 0.84f),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun ThreeDFolderIcon(
    primary: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Back tab
        val backPath = Path().apply {
            moveTo(w * 0.10f, h * 0.22f)
            lineTo(w * 0.42f, h * 0.22f)
            lineTo(w * 0.50f, h * 0.32f)
            lineTo(w * 0.88f, h * 0.32f)
            lineTo(w * 0.88f, h * 0.78f)
            lineTo(w * 0.10f, h * 0.78f)
            close()
        }
        drawPath(
            path = backPath,
            brush = Brush.linearGradient(listOf(secondary, primary.copy(alpha = 0.85f)))
        )

        // Front beveled flap
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(primary, secondary),
                start = Offset(0f, h * 0.36f),
                end = Offset(w, h * 0.84f)
            ),
            topLeft = Offset(w * 0.08f, h * 0.36f),
            size = Size(w * 0.84f, h * 0.46f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )

        // Specular top edge
        drawRoundRect(
            color = Color.White.copy(alpha = 0.42f),
            topLeft = Offset(w * 0.12f, h * 0.39f),
            size = Size(w * 0.76f, 2.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }
}
