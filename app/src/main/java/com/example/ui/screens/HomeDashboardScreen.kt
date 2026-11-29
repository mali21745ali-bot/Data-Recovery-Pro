package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RecoveryRecordEntity
import com.example.data.local.ScanSessionEntity
import com.example.domain.model.CategoryCounts
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.ScanType
import com.example.ui.components.GradientActionButton
import com.example.ui.components.PremiumGradientCard
import com.example.ui.components.RecoveryCategoryCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.RecoveryTheme
import com.example.util.Formatters

@Composable
fun HomeDashboardScreen(
    hasStoragePermission: Boolean,
    linkedSafFolderCount: Int,
    categoryCounts: CategoryCounts,
    recentScans: List<ScanSessionEntity>,
    recentRecoveries: List<RecoveryRecordEntity>,
    onStartQuickScan: (RecoveryCategory) -> Unit,
    onStartDeepScan: (RecoveryCategory) -> Unit,
    onRequestStoragePermission: () -> Unit,
    onAddSafFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenWhatsAppRecovery: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundAtmosphereBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .testTag("home_lazy_column"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Branding Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_recovery_logo_1795919382282),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .shadow(10.dp, CircleShape, ambientColor = colors.glowBlue)
                            .clip(CircleShape)
                            .border(
                                1.5.dp,
                                Brush.linearGradient(listOf(colors.electricBlue, colors.violet)),
                                CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.electricBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = colors.cardBackground,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.nav_settings),
                                tint = colors.primaryText
                            )
                        }
                    }
                }
            }

            // Storage Access Status Card
            item {
                val statusOk = hasStoragePermission || linkedSafFolderCount > 0
                PremiumGradientCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_storage_status_card"),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusPillBadge(
                            text = when {
                                hasStoragePermission -> stringResource(R.string.storage_status_granted)
                                linkedSafFolderCount > 0 -> stringResource(R.string.storage_status_saf_ready)
                                else -> stringResource(R.string.storage_status_limited)
                            },
                            accentColor = if (statusOk) colors.success else colors.warning,
                            icon = if (statusOk) Icons.Default.CheckCircle else Icons.Default.WarningAmber
                        )
                        if (linkedSafFolderCount > 0) {
                            Text(
                                text = stringResource(R.string.storage_saf_linked_count, linkedSafFolderCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.electricBlue
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (hasStoragePermission) {
                            stringResource(R.string.storage_banner_title_granted)
                        } else {
                            stringResource(R.string.storage_banner_title_limited)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (hasStoragePermission) {
                            stringResource(R.string.storage_banner_subtitle_granted)
                        } else {
                            stringResource(R.string.storage_banner_subtitle_limited)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!hasStoragePermission) {
                            GradientActionButton(
                                text = stringResource(R.string.action_grant),
                                icon = Icons.Default.Shield,
                                onClick = onRequestStoragePermission,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("grant_permission_button")
                            )
                        }
                        OutlinedButton(
                            onClick = onAddSafFolder,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, colors.electricBlue.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("add_saf_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = null,
                                tint = colors.electricBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.storage_add_saf_folder),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Large 3D Quick Scan Card
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn() + slideInVertically { it / 6 }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                16.dp,
                                RoundedCornerShape(24.dp),
                                ambientColor = colors.glowBlue,
                                spotColor = colors.glowPurple
                            )
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.primaryGradient)
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.28f),
                                RoundedCornerShape(24.dp)
                            )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_scan_shield_banner_1795919382970),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .alpha(0.24f)
                        )
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.18f))
                                        .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.home_quick_scan_title),
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = stringResource(R.string.home_quick_scan_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Surface(
                                onClick = { onStartQuickScan(RecoveryCategory.ALL) },
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("home_quick_scan_button")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = colors.deepPurple,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.home_quick_scan_cta),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(0xFF17213B)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Large Deep Scan Card
            item {
                PremiumGradientCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(listOf(colors.deepPurple, colors.violet))
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ManageSearch,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.home_deep_scan_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.primaryText
                            )
                            Text(
                                text = stringResource(R.string.home_deep_scan_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    GradientActionButton(
                        text = stringResource(R.string.home_deep_scan_cta),
                        icon = Icons.AutoMirrored.Filled.ManageSearch,
                        onClick = { onStartDeepScan(RecoveryCategory.ALL) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_deep_scan_button")
                    )
                }
            }

            // Recovery Categories 2x2 Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.home_categories_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RecoveryCategoryCard(
                            title = stringResource(R.string.category_photos),
                            countText = stringResource(R.string.home_files_count_format, categoryCounts.photos),
                            icon = Icons.Default.Image,
                            gradientStart = colors.photoStart,
                            gradientEnd = colors.photoEnd,
                            onClick = { onStartQuickScan(RecoveryCategory.PHOTO) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("category_card_photos")
                        )
                        RecoveryCategoryCard(
                            title = stringResource(R.string.category_videos),
                            countText = stringResource(R.string.home_files_count_format, categoryCounts.videos),
                            icon = Icons.Default.VideoFile,
                            gradientStart = colors.videoStart,
                            gradientEnd = colors.videoEnd,
                            onClick = { onStartQuickScan(RecoveryCategory.VIDEO) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("category_card_videos")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RecoveryCategoryCard(
                            title = stringResource(R.string.category_documents),
                            countText = stringResource(R.string.home_files_count_format, categoryCounts.documents),
                            icon = Icons.Default.Description,
                            gradientStart = colors.documentStart,
                            gradientEnd = colors.documentEnd,
                            onClick = { onStartQuickScan(RecoveryCategory.DOCUMENT) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("category_card_documents")
                        )
                        RecoveryCategoryCard(
                            title = stringResource(R.string.category_audio),
                            countText = stringResource(R.string.home_files_count_format, categoryCounts.audio),
                            icon = Icons.Default.AudioFile,
                            gradientStart = colors.audioStart,
                            gradientEnd = colors.audioEnd,
                            onClick = { onStartQuickScan(RecoveryCategory.AUDIO) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("category_card_audio")
                        )
                    }
                }
            }

            // Premium 3D WhatsApp Recovery Card (Blue & Purple with subtle WhatsApp Green accent)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            14.dp,
                            RoundedCornerShape(22.dp),
                            ambientColor = colors.whatsAppGreenGlow,
                            spotColor = colors.glowPurple
                        )
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.cardBackground,
                                    colors.secondaryBackground
                                )
                            )
                        )
                        .border(
                            1.5.dp,
                            Brush.linearGradient(
                                listOf(
                                    colors.whatsAppGreen.copy(alpha = 0.72f),
                                    colors.electricBlue.copy(alpha = 0.55f),
                                    colors.deepPurple.copy(alpha = 0.65f)
                                )
                            ),
                            RoundedCornerShape(22.dp)
                        )
                        .clickable { onOpenWhatsAppRecovery() }
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .shadow(8.dp, RoundedCornerShape(16.dp), ambientColor = colors.whatsAppGreenGlow)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(colors.primaryBlue, colors.whatsAppGreen)
                                        )
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Forum,
                                    contentDescription = stringResource(R.string.whatsapp_card_title),
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.whatsapp_card_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    StatusPillBadge(
                                        text = stringResource(R.string.whatsapp_card_badge),
                                        accentColor = colors.whatsAppGreen,
                                        icon = Icons.Default.CheckCircle
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.whatsapp_card_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            onClick = onOpenWhatsAppRecovery,
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, colors.whatsAppGreen.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            colors.primaryBlue.copy(alpha = 0.9f),
                                            colors.deepPurple.copy(alpha = 0.9f)
                                        )
                                    )
                                )
                                .testTag("home_whatsapp_recovery_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Forum,
                                    contentDescription = null,
                                    tint = colors.whatsAppGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.whatsapp_card_cta),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Recent Scans Section
            item {
                PremiumGradientCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.home_recent_scans_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                        TextButton(onClick = onOpenHistory) {
                            Text(
                                text = stringResource(R.string.home_view_all),
                                color = colors.electricBlue
                            )
                        }
                    }
                    if (recentScans.isEmpty()) {
                        Text(
                            text = stringResource(R.string.home_no_recent_scans),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recentScans.take(3).forEach { session ->
                                val isWhatsApp = session.categoryFilter.equals("WHATSAPP", ignoreCase = true)
                                val isDeep = session.scanType == ScanType.DEEP.name
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.secondaryBackground.copy(alpha = 0.7f))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isWhatsApp -> Icons.Default.Forum
                                            isDeep -> Icons.AutoMirrored.Filled.ManageSearch
                                            else -> Icons.Default.Bolt
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            isWhatsApp -> colors.whatsAppGreen
                                            isDeep -> colors.violet
                                            else -> colors.electricBlue
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = when {
                                                isWhatsApp -> stringResource(R.string.history_scan_whatsapp_label)
                                                isDeep -> stringResource(R.string.history_scan_deep_label)
                                                else -> stringResource(R.string.history_scan_quick_label)
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.primaryText
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.history_scan_summary,
                                                session.filesExamined,
                                                session.totalFound
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                    Text(
                                        text = Formatters.formatTimestampMillis(session.completedAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recovery History Summary Section
            item {
                PremiumGradientCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.home_recovery_history_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                        TextButton(onClick = onOpenHistory) {
                            Text(
                                text = stringResource(R.string.home_view_all),
                                color = colors.electricBlue
                            )
                        }
                    }
                    if (recentRecoveries.isEmpty()) {
                        Text(
                            text = stringResource(R.string.home_no_recovery_history),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recentRecoveries.take(3).forEach { record ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.secondaryBackground.copy(alpha = 0.7f))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        tint = if (record.status == "SUCCESS") colors.success else colors.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = record.fileName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${Formatters.formatBytes(record.sizeBytes)} • ${record.destinationDisplayPath}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
