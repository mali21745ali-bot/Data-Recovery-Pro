package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RecoveryRecordEntity
import com.example.domain.model.RecoveryProgressState
import com.example.ui.components.GradientActionButton
import com.example.ui.components.PremiumGradientCard
import com.example.ui.components.PremiumProgressIndicator
import com.example.ui.theme.RecoveryTheme
import com.example.util.Formatters

@Composable
fun RecoveryProgressScreen(
    progressState: RecoveryProgressState,
    processedRecords: List<RecoveryRecordEntity>,
    onViewHistory: () -> Unit,
    onBackToResults: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val percent = (progressState.progressFraction * 100f).toInt().coerceIn(0, 100)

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
                .testTag("recovery_progress_lazy_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBackToResults,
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
                        text = stringResource(R.string.progress_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryText
                    )
                }
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PremiumProgressIndicator(
                        progress = progressState.progressFraction,
                        isAnimating = progressState.isRecovering,
                        centerTitle = "$percent%",
                        centerSubtitle = "${progressState.processedCount} / ${progressState.totalCount}",
                        size = 196.dp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AnimatedVisibility(
                        visible = progressState.isFinished,
                        enter = fadeIn() + scaleIn()
                    ) {
                        Text(
                            text = stringResource(R.string.progress_finished),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.success
                        )
                    }
                    if (progressState.isRecovering) {
                        Text(
                            text = stringResource(R.string.progress_recovering),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primaryText
                        )
                        if (progressState.currentFileName.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.progress_current_file, progressState.currentFileName),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.electricBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Verified Success & Failed Counts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PremiumGradientCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = colors.success,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.progress_success_count),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = progressState.successCount.toString(),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.success
                        )
                    }

                    PremiumGradientCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.progress_failed_count),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = progressState.failedCount.toString(),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.error
                        )
                    }
                }
            }

            // Recovery Destination Card
            item {
                PremiumGradientCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = colors.electricBlue,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.progress_destination),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.secondaryText
                            )
                            Text(
                                text = progressState.destinationLabel.ifBlank {
                                    stringResource(R.string.settings_default_destination)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText
                            )
                        }
                    }
                }
            }

            items(processedRecords, key = { "${it.fileName}_${it.recoveredAt}_${it.destinationUri}" }) { record ->
                val ok = record.status == "SUCCESS"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardBackground)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        contentDescription = record.status,
                        tint = if (ok) colors.success else colors.error,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = record.fileName,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (ok) {
                                "${Formatters.formatBytes(record.sizeBytes)} • ${stringResource(R.string.history_status_success)}"
                            } else {
                                record.errorMessage ?: stringResource(R.string.history_status_failed)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ok) colors.secondaryText else colors.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (progressState.isFinished) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GradientActionButton(
                            text = stringResource(R.string.progress_view_history),
                            icon = Icons.Default.History,
                            onClick = onViewHistory,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("progress_view_history_button")
                        )
                        GradientActionButton(
                            text = stringResource(R.string.progress_back_to_results),
                            isSecondary = true,
                            onClick = onBackToResults,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
