package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RecoveryRecordEntity
import com.example.data.local.ScanSessionEntity
import com.example.domain.model.HistorySourceFilter
import com.example.domain.model.ScanType
import com.example.ui.components.PremiumGradientCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.RecoveryTheme
import com.example.util.Formatters

@Composable
fun HistoryScreen(
    recoveryRecords: List<RecoveryRecordEntity>,
    scanSessions: List<ScanSessionEntity>,
    onDeleteRecoveryRecord: (Long) -> Unit,
    onDeleteScanSession: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) }
    var sourceFilter by remember { mutableStateOf(HistorySourceFilter.ALL) }
    var showClearDialog by remember { mutableStateOf(false) }

    val filteredRecords = remember(recoveryRecords, sourceFilter) {
        when (sourceFilter) {
            HistorySourceFilter.ALL -> recoveryRecords
            HistorySourceFilter.WHATSAPP -> recoveryRecords.filter(::isWhatsAppRecoveryRecord)
            HistorySourceFilter.GENERAL -> recoveryRecords.filterNot(::isWhatsAppRecoveryRecord)
        }
    }
    val filteredSessions = remember(scanSessions, sourceFilter) {
        when (sourceFilter) {
            HistorySourceFilter.ALL -> scanSessions
            HistorySourceFilter.WHATSAPP -> scanSessions.filter(::isWhatsAppScanSession)
            HistorySourceFilter.GENERAL -> scanSessions.filterNot(::isWhatsAppScanSession)
        }
    }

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
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.primaryText
                )
                if (recoveryRecords.isNotEmpty() || scanSessions.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = stringResource(R.string.action_clear),
                            tint = colors.error
                        )
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = colors.secondaryBackground,
                contentColor = colors.electricBlue,
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = colors.electricBlue
                        )
                    }
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.history_tab_recoveries)) },
                    modifier = Modifier.testTag("history_tab_recoveries")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.history_tab_scans)) },
                    modifier = Modifier.testTag("history_tab_scans")
                )
            }

            // Source Filter Row (All / WhatsApp / General)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filterItems = listOf(
                    Triple(HistorySourceFilter.ALL, R.string.history_filter_all, "history_filter_all"),
                    Triple(HistorySourceFilter.WHATSAPP, R.string.history_filter_whatsapp, "history_filter_whatsapp"),
                    Triple(HistorySourceFilter.GENERAL, R.string.history_filter_general, "history_filter_general")
                )
                filterItems.forEach { (filter, labelRes, tag) ->
                    val isSelected = sourceFilter == filter
                    val accent = if (filter == HistorySourceFilter.WHATSAPP) colors.whatsAppGreen else colors.electricBlue
                    FilterChip(
                        selected = isSelected,
                        onClick = { sourceFilter = filter },
                        label = {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.18f),
                            selectedLabelColor = colors.primaryText,
                            containerColor = colors.cardBackground,
                            labelColor = colors.secondaryText
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = colors.border,
                            selectedBorderColor = accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag(tag)
                    )
                }
            }

            if (selectedTab == 0) {
                if (filteredRecords.isEmpty()) {
                    EmptyHistoryCard(message = stringResource(R.string.home_no_recovery_history))
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("history_recoveries_lazy_column"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredRecords, key = { it.id }) { record ->
                            val isSuccess = record.status == "SUCCESS"
                            val isWhatsApp = isWhatsAppRecoveryRecord(record)
                            val ext = record.fileName.substringAfterLast('.', "").uppercase()
                            val fileTypeLabel = if (ext.isNotBlank()) "${record.category} • $ext" else record.category
                            PremiumGradientCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("history_record_card_${record.id}"),
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                        contentDescription = record.status,
                                        tint = if (isSuccess) colors.success else colors.error,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = record.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${Formatters.formatBytes(record.sizeBytes)} • ${record.destinationDisplayPath}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StatusPillBadge(
                                                text = if (isSuccess) stringResource(R.string.history_status_success) else stringResource(R.string.history_status_failed),
                                                accentColor = if (isSuccess) colors.success else colors.error,
                                                icon = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline
                                            )
                                            StatusPillBadge(
                                                text = fileTypeLabel,
                                                accentColor = if (isWhatsApp) colors.whatsAppGreen else colors.electricBlue
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = Formatters.formatTimestampMillis(record.recoveredAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteRecoveryRecord(record.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = colors.secondaryText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (filteredSessions.isEmpty()) {
                    EmptyHistoryCard(message = stringResource(R.string.home_no_recent_scans))
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("history_scans_lazy_column"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredSessions, key = { it.id }) { session ->
                            val isWhatsApp = isWhatsAppScanSession(session)
                            val isDeep = session.scanType == ScanType.DEEP.name
                            PremiumGradientCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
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
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = when {
                                                isWhatsApp -> stringResource(R.string.history_scan_whatsapp_label)
                                                isDeep -> stringResource(R.string.history_scan_deep_label)
                                                else -> stringResource(R.string.history_scan_quick_label)
                                            },
                                            style = MaterialTheme.typography.titleSmall,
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
                                        Text(
                                            text = Formatters.formatTimestampMillis(session.completedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteScanSession(session.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = colors.secondaryText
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

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.history_clear_confirm_title)) },
            text = { Text(stringResource(R.string.history_clear_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAll()
                    }
                ) {
                    Text(stringResource(R.string.action_clear), color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun EmptyHistoryCard(message: String) {
    val colors = RecoveryTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        PremiumGradientCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = colors.electricBlue,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText
                )
            }
        }
    }
}

private fun isWhatsAppRecoveryRecord(record: RecoveryRecordEntity): Boolean {
    return record.destinationDisplayPath.contains("WhatsAppRecovered", ignoreCase = true) ||
        record.sourceUri.contains("whatsapp", ignoreCase = true) ||
        record.category.startsWith("WHATSAPP", ignoreCase = true)
}

private fun isWhatsAppScanSession(session: ScanSessionEntity): Boolean {
    return session.categoryFilter.equals("WHATSAPP", ignoreCase = true)
}
