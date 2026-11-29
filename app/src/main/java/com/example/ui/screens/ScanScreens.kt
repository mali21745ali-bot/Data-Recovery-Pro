package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.ScanProgressState
import com.example.domain.model.ScanScope
import com.example.domain.model.ScanType
import com.example.ui.components.GradientActionButton
import com.example.ui.components.PremiumGradientCard
import com.example.ui.components.PremiumProgressIndicator
import com.example.ui.theme.RecoveryTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanLauncherScreen(
    linkedSafCount: Int,
    onAddSafFolder: () -> Unit,
    onStartScan: (ScanType, RecoveryCategory) -> Unit,
    scanScope: ScanScope = ScanScope.DELETED_AND_CACHED,
    onSelectScanScope: (ScanScope) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    var selectedCategory by remember { mutableStateOf(RecoveryCategory.ALL) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundAtmosphereBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.scan_launcher_title),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.primaryText
            )
            Text(
                text = stringResource(R.string.scan_launcher_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText
            )

            PremiumGradientCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.scan_target_category),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val chips = listOf(
                        RecoveryCategory.ALL to stringResource(R.string.category_all),
                        RecoveryCategory.PHOTO to stringResource(R.string.category_photos),
                        RecoveryCategory.VIDEO to stringResource(R.string.category_videos),
                        RecoveryCategory.DOCUMENT to stringResource(R.string.category_documents),
                        RecoveryCategory.AUDIO to stringResource(R.string.category_audio)
                    )
                    chips.forEach { (cat, label) ->
                        val isSelected = selectedCategory == cat
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = cat },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.primaryBlue,
                                selectedLabelColor = Color.White,
                                containerColor = colors.secondaryBackground,
                                labelColor = colors.secondaryText
                            ),
                            modifier = Modifier.testTag("scan_chip_${cat.name}")
                        )
                    }
                }
            }

            PremiumGradientCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.scan_scope_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = scanScope == ScanScope.DELETED_AND_CACHED,
                        onClick = { onSelectScanScope(ScanScope.DELETED_AND_CACHED) },
                        label = { Text(stringResource(R.string.scan_scope_deleted_only)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.primaryBlue,
                            selectedLabelColor = Color.White,
                            containerColor = colors.secondaryBackground,
                            labelColor = colors.secondaryText
                        ),
                        modifier = Modifier.testTag("scan_scope_deleted")
                    )
                    FilterChip(
                        selected = scanScope == ScanScope.ALL_STORAGE,
                        onClick = { onSelectScanScope(ScanScope.ALL_STORAGE) },
                        label = { Text(stringResource(R.string.scan_scope_all_storage)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.deepPurple,
                            selectedLabelColor = Color.White,
                            containerColor = colors.secondaryBackground,
                            labelColor = colors.secondaryText
                        ),
                        modifier = Modifier.testTag("scan_scope_all")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (scanScope == ScanScope.DELETED_AND_CACHED) {
                        stringResource(R.string.scan_scope_deleted_desc)
                    } else {
                        stringResource(R.string.scan_scope_all_desc)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }

            PremiumGradientCard(
                modifier = Modifier.fillMaxWidth(),
                useGradientFill = true
            ) {
                Text(
                    text = stringResource(R.string.home_quick_scan_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.home_quick_scan_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f)
                )
                Spacer(modifier = Modifier.height(14.dp))
                GradientActionButton(
                    text = stringResource(R.string.home_quick_scan_cta),
                    icon = Icons.Default.Bolt,
                    isSecondary = true,
                    onClick = { onStartScan(ScanType.QUICK, selectedCategory) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("launcher_quick_scan_button")
                )
            }

            PremiumGradientCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.home_deep_scan_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.home_deep_scan_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
                Spacer(modifier = Modifier.height(14.dp))
                GradientActionButton(
                    text = stringResource(R.string.home_deep_scan_cta),
                    icon = Icons.AutoMirrored.Filled.ManageSearch,
                    onClick = { onStartScan(ScanType.DEEP, selectedCategory) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("launcher_deep_scan_button")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onAddSafFolder,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CreateNewFolder,
                        contentDescription = null,
                        tint = colors.electricBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${stringResource(R.string.storage_add_saf_folder)} ($linkedSafCount)",
                        color = colors.primaryText
                    )
                }
            }
        }
    }
}

@Composable
fun ScanningScreen(
    scanState: ScanProgressState,
    onCancelScan: () -> Unit,
    onViewResults: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val percent = (scanState.progressFraction * 100f).toInt().coerceIn(0, 100)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundAtmosphereBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = colors.primaryText
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        scanState.isCompleted -> stringResource(R.string.scan_completed)
                        scanState.wasCancelled -> stringResource(R.string.scan_cancelled)
                        scanState.scanType == ScanType.DEEP -> stringResource(R.string.scan_in_progress_deep)
                        else -> stringResource(R.string.scan_in_progress_quick)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText
                )
            }

            PremiumProgressIndicator(
                progress = scanState.progressFraction,
                isAnimating = scanState.isScanning,
                centerTitle = "$percent%",
                centerSubtitle = "${scanState.filesExamined} ${stringResource(R.string.scan_files_examined)}",
                size = 216.dp,
                modifier = Modifier.testTag("scanning_progress_ring")
            )

            if (scanState.currentSourceLabel.isNotBlank()) {
                Text(
                    text = stringResource(R.string.scan_current_source, scanState.currentSourceLabel),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.electricBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 2x2 Real Counters Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ScanMetricCard(
                    title = stringResource(R.string.scan_images_found),
                    value = scanState.photosFound.toString(),
                    icon = Icons.Default.Image,
                    accent = colors.photoStart,
                    modifier = Modifier.weight(1f)
                )
                ScanMetricCard(
                    title = stringResource(R.string.scan_videos_found),
                    value = scanState.videosFound.toString(),
                    icon = Icons.Default.VideoFile,
                    accent = colors.videoStart,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ScanMetricCard(
                    title = stringResource(R.string.scan_documents_found),
                    value = scanState.documentsFound.toString(),
                    icon = Icons.Default.Description,
                    accent = colors.documentStart,
                    modifier = Modifier.weight(1f)
                )
                ScanMetricCard(
                    title = stringResource(R.string.scan_audio_found),
                    value = scanState.audioFound.toString(),
                    icon = Icons.Default.AudioFile,
                    accent = colors.audioStart,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (scanState.isScanning) {
                GradientActionButton(
                    text = stringResource(R.string.scan_cancel_button),
                    icon = Icons.Default.Close,
                    isSecondary = true,
                    onClick = onCancelScan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cancel_scan_button")
                )
            } else {
                GradientActionButton(
                    text = stringResource(R.string.scan_view_results, scanState.totalFound),
                    icon = Icons.Default.Visibility,
                    onClick = onViewResults,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("view_scan_results_button")
                )
            }
        }
    }
}

@Composable
private fun ScanMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    PremiumGradientCard(
        modifier = modifier,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.primaryText
        )
    }
}
