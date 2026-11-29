package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.RecoverableFile
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.ResultSourceFilter
import com.example.domain.model.SortOption
import com.example.ui.components.GradientActionButton
import com.example.ui.components.PremiumGradientCard
import com.example.ui.components.RecoveryFileCard
import com.example.ui.theme.RecoveryTheme
import com.example.util.Formatters

@Composable
fun RecoveryResultsScreen(
    files: List<RecoverableFile>,
    selectedIds: Set<String>,
    filterCategory: RecoveryCategory,
    sortOption: SortOption,
    onFilterChange: (RecoveryCategory) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onPreviewFile: (RecoverableFile) -> Unit,
    onRecoverSelected: () -> Unit,
    onGoToScan: () -> Unit,
    resultSourceFilter: ResultSourceFilter = ResultSourceFilter.ALL,
    onSourceFilterChange: (ResultSourceFilter) -> Unit = {},
    hasStoragePermission: Boolean = true,
    onRequestStoragePermission: () -> Unit = {},
    onAddSafFolder: () -> Unit = {},
    onScanAllStorage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val selectedFiles = remember(files, selectedIds) {
        files.filter { it.id in selectedIds }
    }
    val allVisibleSelected = files.isNotEmpty() && files.all { it.id in selectedIds }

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
            // Header + Select All + Sort
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.results_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.primaryText
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { if (allVisibleSelected) onDeselectAll() else onSelectAll() },
                        enabled = files.isNotEmpty(),
                        modifier = Modifier.testTag("select_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = null,
                            tint = colors.electricBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (allVisibleSelected) {
                                stringResource(R.string.results_deselect_all)
                            } else {
                                stringResource(R.string.results_select_all)
                            },
                            color = colors.electricBlue
                        )
                    }

                    Box {
                        OutlinedButton(
                            onClick = { sortMenuExpanded = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.border),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = stringResource(R.string.results_sort),
                                tint = colors.primaryText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.results_sort),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primaryText
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.results_sort_date_desc)) },
                                onClick = {
                                    sortMenuExpanded = false
                                    onSortChange(SortOption.DATE_DESC)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.results_sort_size_desc)) },
                                onClick = {
                                    sortMenuExpanded = false
                                    onSortChange(SortOption.SIZE_DESC)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.results_sort_name_asc)) },
                                onClick = {
                                    sortMenuExpanded = false
                                    onSortChange(SortOption.NAME_ASC)
                                }
                            )
                        }
                    }
                }
            }

            // Category Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filterChips = listOf(
                    RecoveryCategory.ALL to stringResource(R.string.category_all),
                    RecoveryCategory.PHOTO to stringResource(R.string.category_photos),
                    RecoveryCategory.VIDEO to stringResource(R.string.category_videos),
                    RecoveryCategory.DOCUMENT to stringResource(R.string.category_documents),
                    RecoveryCategory.AUDIO to stringResource(R.string.category_audio)
                )
                filterChips.forEach { (cat, label) ->
                    FilterChip(
                        selected = filterCategory == cat,
                        onClick = { onFilterChange(cat) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.primaryBlue,
                            selectedLabelColor = Color.White,
                            containerColor = colors.cardBackground,
                            labelColor = colors.secondaryText
                        ),
                        modifier = Modifier.testTag("filter_chip_${cat.name}")
                    )
                }
            }

            // Source Filter Chips Row (Trash/Deleted, Cache/Hidden, Active Media)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val sourceChips = listOf(
                    ResultSourceFilter.ALL to stringResource(R.string.results_source_all),
                    ResultSourceFilter.DELETED_TRASH to stringResource(R.string.results_source_deleted),
                    ResultSourceFilter.CACHE_HIDDEN to stringResource(R.string.results_source_cache),
                    ResultSourceFilter.ACTIVE_MEDIA to stringResource(R.string.results_source_active)
                )
                sourceChips.forEach { (source, label) ->
                    FilterChip(
                        selected = resultSourceFilter == source,
                        onClick = { onSourceFilterChange(source) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.deepPurple,
                            selectedLabelColor = Color.White,
                            containerColor = colors.cardBackground,
                            labelColor = colors.secondaryText
                        ),
                        modifier = Modifier.testTag("source_chip_${source.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (files.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PremiumGradientCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = colors.electricBlue,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.results_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.results_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            if (!hasStoragePermission) {
                                GradientActionButton(
                                    text = stringResource(R.string.results_empty_grant_permission_cta),
                                    icon = Icons.Default.Shield,
                                    onClick = onRequestStoragePermission,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("results_empty_grant_button")
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                            GradientActionButton(
                                text = stringResource(R.string.nav_scan),
                                isSecondary = !hasStoragePermission,
                                onClick = onGoToScan,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("results_empty_scan_button")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onAddSafFolder,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("results_empty_saf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CreateNewFolder,
                                    contentDescription = null,
                                    tint = colors.electricBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.results_empty_select_saf_cta),
                                    color = colors.primaryText
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(
                                onClick = onScanAllStorage,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("results_empty_scan_all_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.results_empty_scan_all_cta),
                                    color = colors.electricBlue
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(files, key = { it.id }) { file ->
                        RecoveryFileCard(
                            file = file,
                            isSelected = file.id in selectedIds,
                            onToggleSelect = { onToggleSelect(file.id) },
                            onPreview = { onPreviewFile(file) }
                        )
                    }
                }
            }

            // Bottom Recover Bar
            if (selectedIds.isNotEmpty()) {
                val totalSelectedBytes = selectedFiles.sumOf { it.sizeBytes }
                Surface(
                    color = colors.secondaryBackground,
                    border = BorderStroke(1.dp, colors.border),
                    tonalElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.results_selected_summary,
                                selectedIds.size,
                                Formatters.formatBytes(totalSelectedBytes)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.secondaryText
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        GradientActionButton(
                            text = stringResource(R.string.results_recover_selected, selectedIds.size),
                            icon = Icons.Default.Restore,
                            onClick = onRecoverSelected,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recover_selected_button")
                        )
                    }
                }
            }
        }
    }
}
