package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.R
import com.example.domain.model.RecoverableFile
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.RecoveryConflictPolicy
import com.example.domain.model.SortOption
import com.example.domain.model.WhatsAppBackupInfo
import com.example.domain.model.WhatsAppBackupStatus
import com.example.domain.model.WhatsAppCategory
import com.example.domain.model.WhatsAppCategoryCounts
import com.example.domain.model.WhatsAppEncryptionType
import com.example.domain.model.WhatsAppScanState
import com.example.domain.model.WhatsAppScanUiState
import com.example.domain.model.WhatsAppViewMode
import com.example.ui.components.GradientActionButton
import com.example.ui.components.PremiumGradientCard
import com.example.ui.components.RecoveryFileCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.RecoveryTheme
import com.example.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WhatsAppRecoveryScreen(
    files: List<RecoverableFile>,
    counts: WhatsAppCategoryCounts,
    selectedCategory: WhatsAppCategory,
    sortOption: SortOption,
    searchQuery: String,
    viewMode: WhatsAppViewMode,
    selectedIds: Set<String>,
    scanState: WhatsAppScanState,
    scanUiState: WhatsAppScanUiState = WhatsAppScanUiState(
        isScanning = scanState.isScanning,
        isCompleted = scanState.hasScanned && !scanState.wasCancelled,
        isCancelled = scanState.wasCancelled,
        scannedFiles = scanState.filesExamined,
        foundImages = counts.photos,
        foundVideos = counts.videos,
        foundAudio = counts.audio,
        foundDocuments = counts.documents,
        currentFolder = scanState.currentSourceLabel,
        errorMessage = scanState.errorMessage,
        inaccessibleSkipped = scanState.inaccessibleSkipped,
        results = files
    ),
    backups: List<WhatsAppBackupInfo>,
    backupStatus: WhatsAppBackupStatus,
    hasStoragePermission: Boolean,
    linkedWhatsAppSafCount: Int,
    errorMessage: String?,
    destinationLabel: String,
    showDestinationDialog: Boolean,
    conflictingFileNames: List<String>,
    onSelectCategory: (WhatsAppCategory) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleViewMode: () -> Unit,
    onScanWhatsApp: () -> Unit,
    onCancelScan: () -> Unit,
    onCheckBackups: () -> Unit,
    onSelectWhatsAppFolder: () -> Unit,
    onRequestStoragePermission: () -> Unit,
    onToggleFileSelection: (String) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onPreviewFile: (RecoverableFile) -> Unit,
    onRecoverSelected: () -> Unit,
    onExportBackupCopy: (WhatsAppBackupInfo) -> Unit,
    onDismissError: () -> Unit,
    onConfirmCurrentDestination: () -> Unit,
    onPickSafDestinationForRecovery: () -> Unit,
    onResolveConflict: (RecoveryConflictPolicy) -> Unit,
    onDismissDialogs: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Media, 1 = Backups
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showWhatsAppMissingDialog by remember { mutableStateOf(false) }
    val mediaListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (!scanUiState.isCompleted && !scanUiState.isCancelled && !scanUiState.isScanning) {
            onScanWhatsApp()
        } else if (backupStatus == WhatsAppBackupStatus.IDLE) {
            onCheckBackups()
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
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.cardBackground,
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    androidx.compose.material3.IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("whatsapp_back_button")
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.primaryText
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.whatsapp_screen_title),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(colors.whatsAppGreen)
                        )
                    }
                    Text(
                        text = stringResource(R.string.whatsapp_screen_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Tab Switcher (WhatsApp Media / Backup Recovery)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WhatsAppSectionTab(
                    title = stringResource(R.string.whatsapp_tab_media),
                    icon = Icons.Default.PermMedia,
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("whatsapp_tab_media")
                )
                WhatsAppSectionTab(
                    title = stringResource(R.string.whatsapp_tab_backups),
                    icon = Icons.Default.Backup,
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("whatsapp_tab_backups")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == 0) {
                // MEDIA RECOVERY TAB
                LazyColumn(
                    state = mediaListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("whatsapp_media_lazy_column"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Action & SAF Banner Card
                    item {
                        WhatsAppScannerControlCard(
                            scanUiState = scanUiState,
                            visibleFileCount = files.size,
                            hasStoragePermission = hasStoragePermission,
                            linkedWhatsAppSafCount = linkedWhatsAppSafCount,
                            onScanWhatsApp = onScanWhatsApp,
                            onCancelScan = onCancelScan,
                            onSelectWhatsAppFolder = onSelectWhatsAppFolder,
                            onRequestStoragePermission = onRequestStoragePermission,
                            onViewResults = {
                                val targetIndex = if (!(errorMessage ?: scanUiState.errorMessage).isNullOrBlank()) 5 else 4
                                coroutineScope.launch {
                                    mediaListState.animateScrollToItem(targetIndex)
                                }
                            }
                        )
                    }

                    // Helpful Scan or Storage Error Banner
                    val activeError = errorMessage ?: scanUiState.errorMessage
                    if (!activeError.isNullOrBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.warning.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wa_error_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WarningAmber,
                                        contentDescription = null,
                                        tint = colors.warning
                                    )
                                    Text(
                                        text = activeError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.primaryText,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (errorMessage != null) {
                                        IconButton(
                                            onClick = onDismissError,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = stringResource(R.string.action_close),
                                                tint = colors.secondaryText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5 Separate WhatsApp Category Sections
                    item {
                        WhatsAppCategorySectionGrid(
                            counts = counts,
                            selectedCategory = selectedCategory,
                            onSelectCategory = onSelectCategory
                        )
                    }

                    // Search Bar + Grid/List Toggle Row
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.whatsapp_search_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = colors.electricBlue
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { onSearchQueryChange("") },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = stringResource(R.string.action_clear),
                                                tint = colors.secondaryText
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.whatsAppGreen,
                                    unfocusedBorderColor = colors.border,
                                    focusedTextColor = colors.primaryText,
                                    unfocusedTextColor = colors.primaryText,
                                    focusedContainerColor = colors.cardBackground,
                                    unfocusedContainerColor = colors.cardBackground
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wa_search_input")
                            )

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.cardBackground,
                                border = BorderStroke(1.dp, colors.border)
                            ) {
                                IconButton(
                                    onClick = onToggleViewMode,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("wa_view_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (viewMode == WhatsAppViewMode.LIST) {
                                            Icons.Default.GridView
                                        } else {
                                            Icons.AutoMirrored.Filled.ViewList
                                        },
                                        contentDescription = stringResource(
                                            if (viewMode == WhatsAppViewMode.LIST) {
                                                R.string.whatsapp_view_grid
                                            } else {
                                                R.string.whatsapp_view_list
                                            }
                                        ),
                                        tint = colors.electricBlue
                                    )
                                }
                            }
                        }
                    }

                    // Select All + Sort Row
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val allSelected = files.isNotEmpty() && files.all { it.id in selectedIds }
                            TextButton(
                                onClick = { if (allSelected) onDeselectAll() else onSelectAll() },
                                enabled = files.isNotEmpty(),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("wa_select_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SelectAll,
                                    contentDescription = null,
                                    tint = colors.electricBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (allSelected) {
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
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("wa_sort_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = stringResource(R.string.results_sort),
                                        tint = colors.primaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when (sortOption) {
                                            SortOption.DATE_DESC -> stringResource(R.string.results_sort_date_desc)
                                            SortOption.SIZE_DESC -> stringResource(R.string.results_sort_size_desc)
                                            SortOption.NAME_ASC -> stringResource(R.string.results_sort_name_asc)
                                        },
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
                                            onSelectSort(SortOption.DATE_DESC)
                                            sortMenuExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.results_sort_size_desc)) },
                                        onClick = {
                                            onSelectSort(SortOption.SIZE_DESC)
                                            sortMenuExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.results_sort_name_asc)) },
                                        onClick = {
                                            onSelectSort(SortOption.NAME_ASC)
                                            sortMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // File Results or Empty State
                    if (files.isEmpty() && !scanState.isScanning) {
                        item {
                            PremiumGradientCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("whatsapp_empty_media_card"),
                                contentPadding = PaddingValues(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Forum,
                                    contentDescription = null,
                                    tint = colors.whatsAppGreen,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = stringResource(R.string.whatsapp_empty_media_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primaryText
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.whatsapp_empty_media_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                OutlinedButton(
                                    onClick = onSelectWhatsAppFolder,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, colors.whatsAppGreen.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CreateNewFolder,
                                        contentDescription = null,
                                        tint = colors.whatsAppGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.whatsapp_select_folder_button),
                                        color = colors.primaryText
                                    )
                                }
                            }
                        }
                    } else if (viewMode == WhatsAppViewMode.GRID) {
                        val rows = files.chunked(2)
                        items(rows, key = { row -> row.joinToString("_") { it.id } }) { rowFiles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowFiles.forEach { file ->
                                    WhatsAppGridFileCard(
                                        file = file,
                                        isSelected = file.id in selectedIds,
                                        onToggleSelect = { onToggleFileSelection(file.id) },
                                        onPreview = { onPreviewFile(file) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowFiles.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(files, key = { it.id }) { file ->
                            RecoveryFileCard(
                                file = file,
                                isSelected = file.id in selectedIds,
                                onToggleSelect = { onToggleFileSelection(file.id) },
                                onPreview = { onPreviewFile(file) }
                            )
                        }
                    }
                }

                // Bottom Recover Selected Bar
                if (selectedIds.isNotEmpty()) {
                    val selectedFiles = files.filter { it.id in selectedIds }
                    val selectedBytes = selectedFiles.sumOf { it.sizeBytes }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.glassSurface,
                        border = BorderStroke(1.dp, colors.border),
                        shadowElevation = 12.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.results_selected_summary,
                                        selectedIds.size,
                                        Formatters.formatBytes(selectedBytes)
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.primaryText
                                )
                                Text(
                                    text = stringResource(R.string.whatsapp_destination_path_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.whatsAppGreen
                                )
                            }
                            GradientActionButton(
                                text = stringResource(R.string.results_recover_selected, selectedIds.size),
                                icon = Icons.Default.Restore,
                                onClick = onRecoverSelected,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wa_recover_selected_button")
                            )
                        }
                    }
                }
            } else {
                // BACKUP RECOVERY TAB
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("whatsapp_backup_lazy_column"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Local Backup Checker Header Card
                    item {
                        PremiumGradientCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wa_backup_checker_card"),
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(colors.primaryBlue, colors.whatsAppGreen)
                                            )
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    androidx.compose.material3.Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.whatsapp_backup_checker_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.primaryText
                                    )
                                    Text(
                                        text = stringResource(R.string.whatsapp_backup_checker_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GradientActionButton(
                                    text = stringResource(R.string.whatsapp_check_backups_cta),
                                    icon = Icons.Default.Search,
                                    onClick = onCheckBackups,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("wa_check_backups_button")
                                )
                                OutlinedButton(
                                    onClick = onSelectWhatsAppFolder,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, colors.whatsAppGreen.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("wa_backup_saf_button")
                                ) {
                                    androidx.compose.material3.Icon(
                                        imageVector = Icons.Default.CreateNewFolder,
                                        contentDescription = stringResource(R.string.whatsapp_select_folder_button),
                                        tint = colors.whatsAppGreen
                                    )
                                }
                            }
                        }
                    }

                    // Backup Availability Status Card
                    item {
                        PremiumGradientCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wa_backup_status_card"),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.whatsapp_backup_status_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.secondaryText
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            val statusColor = when (backupStatus) {
                                WhatsAppBackupStatus.BACKUP_FOUND,
                                WhatsAppBackupStatus.AVAILABLE_ENCRYPTED -> colors.whatsAppGreen
                                WhatsAppBackupStatus.CHECKING -> colors.electricBlue
                                WhatsAppBackupStatus.UNSUPPORTED_FORMAT -> colors.error
                                WhatsAppBackupStatus.ACCESS_REQUIRED,
                                WhatsAppBackupStatus.NOT_FOUND,
                                WhatsAppBackupStatus.IDLE -> colors.warning
                            }
                            val statusText = when (backupStatus) {
                                WhatsAppBackupStatus.BACKUP_FOUND -> stringResource(R.string.whatsapp_backup_status_found)
                                WhatsAppBackupStatus.AVAILABLE_ENCRYPTED -> stringResource(R.string.whatsapp_backup_status_available)
                                WhatsAppBackupStatus.CHECKING -> stringResource(R.string.whatsapp_scanning_source, "Databases")
                                WhatsAppBackupStatus.ACCESS_REQUIRED -> stringResource(R.string.whatsapp_backup_status_access_required)
                                WhatsAppBackupStatus.UNSUPPORTED_FORMAT -> stringResource(R.string.whatsapp_backup_status_unsupported)
                                WhatsAppBackupStatus.NOT_FOUND, WhatsAppBackupStatus.IDLE -> stringResource(R.string.whatsapp_backup_status_not_found)
                            }
                            StatusPillBadge(
                                text = statusText,
                                accentColor = statusColor,
                                icon = when (backupStatus) {
                                    WhatsAppBackupStatus.BACKUP_FOUND -> Icons.Default.CheckCircle
                                    WhatsAppBackupStatus.AVAILABLE_ENCRYPTED -> Icons.Default.Lock
                                    WhatsAppBackupStatus.CHECKING -> Icons.Default.CloudSync
                                    WhatsAppBackupStatus.UNSUPPORTED_FORMAT -> Icons.Default.ErrorOutline
                                    else -> Icons.Default.WarningAmber
                                }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (backupStatus == WhatsAppBackupStatus.CHECKING) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp)),
                                    color = colors.whatsAppGreen,
                                    trackColor = colors.border
                                )
                            } else {
                                Text(
                                    text = if (backups.isNotEmpty()) {
                                        stringResource(R.string.whatsapp_backup_count_format, backups.size)
                                    } else {
                                        stringResource(R.string.whatsapp_backup_empty_hint)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                        }
                    }

                    // Exact Encrypted Backup Security Notice
                    if (backupStatus == WhatsAppBackupStatus.AVAILABLE_ENCRYPTED ||
                        backups.any {
                            it.encryptionType == WhatsAppEncryptionType.CRYPT15 ||
                                it.encryptionType == WhatsAppEncryptionType.CRYPT14 ||
                                it.encryptionType == WhatsAppEncryptionType.CRYPT12 ||
                                it.encryptionType == WhatsAppEncryptionType.OTHER
                        }
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colors.electricBlue.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, colors.electricBlue.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wa_encrypted_security_notice")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = colors.electricBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.whatsapp_encrypted_security_notice),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.primaryText
                                    )
                                }
                            }
                        }
                    }

                    // Detected Backups List
                    items(backups, key = { it.id }) { backup ->
                        WhatsAppBackupInfoCard(
                            backup = backup,
                            onSaveCopy = { onExportBackupCopy(backup) }
                        )
                    }

                    // Official Restore Guide Card
                    item {
                        PremiumGradientCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wa_official_restore_card"),
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                androidx.compose.material3.Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = colors.electricBlue
                                )
                                Text(
                                    text = stringResource(R.string.whatsapp_official_restore_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primaryText
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.whatsapp_official_restore_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val launchIntent = context.packageManager
                                            .getLaunchIntentForPackage("com.whatsapp")
                                            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        if (launchIntent != null) {
                                            runCatching { context.startActivity(launchIntent) }
                                                .onFailure { showWhatsAppMissingDialog = true }
                                        } else {
                                            showWhatsAppMissingDialog = true
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, colors.whatsAppGreen.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("wa_open_app_button")
                                ) {
                                    androidx.compose.material3.Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Launch,
                                        contentDescription = null,
                                        tint = colors.whatsAppGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.whatsapp_open_whatsapp_app),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val faqIntent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://faq.whatsapp.com/618575946435920")
                                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        runCatching { context.startActivity(faqIntent) }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, colors.electricBlue.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("wa_open_faq_button")
                                ) {
                                    androidx.compose.material3.Icon(
                                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                        contentDescription = null,
                                        tint = colors.electricBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.whatsapp_open_official_faq),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.primaryText,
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

    if (showWhatsAppMissingDialog) {
        AlertDialog(
            onDismissRequest = { showWhatsAppMissingDialog = false },
            containerColor = colors.cardBackground,
            title = {
                Text(
                    text = stringResource(R.string.whatsapp_open_whatsapp_app),
                    color = colors.primaryText
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.whatsapp_not_installed_notice),
                    color = colors.secondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = { showWhatsAppMissingDialog = false }) {
                    Text(stringResource(R.string.action_close), color = colors.electricBlue)
                }
            }
        )
    }

    if (showDestinationDialog) {
        val currentFullLabel = "$destinationLabel/WhatsAppRecovered/"
        AlertDialog(
            onDismissRequest = onDismissDialogs,
            containerColor = colors.cardBackground,
            modifier = Modifier.testTag("wa_destination_dialog"),
            title = {
                Text(
                    text = stringResource(R.string.whatsapp_dest_dialog_title),
                    color = colors.primaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.whatsapp_dest_dialog_body, currentFullLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                    GradientActionButton(
                        text = stringResource(R.string.whatsapp_dest_use_current, currentFullLabel),
                        icon = Icons.Default.FolderCopy,
                        onClick = onConfirmCurrentDestination,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wa_dest_use_current_button")
                    )
                    OutlinedButton(
                        onClick = onPickSafDestinationForRecovery,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.electricBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("wa_dest_pick_saf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreateNewFolder,
                            contentDescription = null,
                            tint = colors.electricBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.whatsapp_dest_pick_saf),
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismissDialogs) {
                    Text(stringResource(R.string.action_cancel), color = colors.secondaryText)
                }
            }
        )
    }

    if (conflictingFileNames.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onDismissDialogs,
            containerColor = colors.cardBackground,
            modifier = Modifier.testTag("wa_conflict_dialog"),
            title = {
                Text(
                    text = stringResource(R.string.whatsapp_conflict_title),
                    color = colors.primaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(
                            R.string.whatsapp_conflict_body,
                            conflictingFileNames.size,
                            conflictingFileNames.first()
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                    GradientActionButton(
                        text = stringResource(R.string.whatsapp_conflict_keep_both),
                        icon = Icons.Default.FolderCopy,
                        onClick = { onResolveConflict(RecoveryConflictPolicy.KEEP_BOTH) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wa_conflict_keep_both_button")
                    )
                    OutlinedButton(
                        onClick = { onResolveConflict(RecoveryConflictPolicy.OVERWRITE) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.warning),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("wa_conflict_overwrite_button")
                    ) {
                        Text(
                            text = stringResource(R.string.whatsapp_conflict_overwrite),
                            color = colors.warning
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismissDialogs) {
                    Text(stringResource(R.string.action_cancel), color = colors.secondaryText)
                }
            }
        )
    }
}

@Composable
private fun WhatsAppSectionTab(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .shadow(
                elevation = if (selected) 10.dp else 2.dp,
                shape = shape,
                ambientColor = if (selected) colors.whatsAppGreenGlow else colors.glowBlue
            ),
        shape = shape,
        color = colors.cardBackground,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            brush = Brush.linearGradient(
                if (selected) listOf(colors.whatsAppGreen, colors.electricBlue) else listOf(colors.border, colors.border)
            )
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            androidx.compose.material3.Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) colors.whatsAppGreen else colors.secondaryText,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.primaryText else colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WhatsAppScannerControlCard(
    scanUiState: WhatsAppScanUiState,
    visibleFileCount: Int,
    hasStoragePermission: Boolean,
    linkedWhatsAppSafCount: Int,
    onScanWhatsApp: () -> Unit,
    onCancelScan: () -> Unit,
    onSelectWhatsAppFolder: () -> Unit,
    onRequestStoragePermission: () -> Unit,
    onViewResults: () -> Unit
) {
    val colors = RecoveryTheme.colors
    PremiumGradientCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wa_scan_progress_card"),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (statusLabel, statusAccent, statusIcon) = when {
                scanUiState.isScanning -> Triple(
                    stringResource(R.string.whatsapp_scan_status_scanning),
                    colors.electricBlue,
                    Icons.Default.CloudSync
                )
                scanUiState.isCancelled -> Triple(
                    stringResource(R.string.whatsapp_scan_status_cancelled),
                    colors.warning,
                    Icons.Default.Cancel
                )
                scanUiState.isCompleted -> Triple(
                    stringResource(R.string.whatsapp_scan_status_completed),
                    colors.whatsAppGreen,
                    Icons.Default.CheckCircle
                )
                else -> Triple(
                    stringResource(R.string.whatsapp_scan_status_ready),
                    colors.whatsAppGreen,
                    Icons.Default.FolderCopy
                )
            }
            StatusPillBadge(
                text = statusLabel,
                accentColor = statusAccent,
                icon = statusIcon,
                modifier = Modifier.testTag("wa_scan_status_badge")
            )
            if (linkedWhatsAppSafCount > 0) {
                Text(
                    text = stringResource(R.string.whatsapp_linked_folders_badge, linkedWhatsAppSafCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.electricBlue
                )
            }
        }

        if (!hasStoragePermission && linkedWhatsAppSafCount == 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.whatsapp_permission_banner_title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.whatsapp_permission_banner_body),
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onRequestStoragePermission,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.electricBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("whatsapp_grant_permission_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = colors.electricBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_grant), color = colors.primaryText)
            }
        }

        if (scanUiState.isScanning) {
            Spacer(modifier = Modifier.height(10.dp))
            val fraction = scanUiState.progressFraction
            if (scanUiState.isIndeterminate || fraction == null) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .testTag("wa_scan_progress_indicator"),
                    color = colors.whatsAppGreen,
                    trackColor = colors.border
                )
            } else {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .testTag("wa_scan_progress_indicator"),
                    color = colors.whatsAppGreen,
                    trackColor = colors.border
                )
            }
            if (scanUiState.currentFolder.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.whatsapp_current_folder_label, scanUiState.currentFolder),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.electricBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("wa_current_folder_text")
                )
            }
        }

        if (scanUiState.progressMessage.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = scanUiState.progressMessage,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                modifier = Modifier.testTag("wa_progress_message_text")
            )
        }

        // Live Scan Telemetry Row (Scanned, Images, Videos, Audio, Documents)
        if (scanUiState.isScanning || scanUiState.isCompleted || scanUiState.isCancelled) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wa_scan_counts_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScanMetricChip(
                    label = stringResource(R.string.whatsapp_stat_scanned),
                    count = scanUiState.scannedFiles,
                    accent = colors.electricBlue,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wa_stat_scanned")
                )
                ScanMetricChip(
                    label = stringResource(R.string.whatsapp_stat_images),
                    count = scanUiState.foundImages,
                    accent = colors.photoStart,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wa_stat_images")
                )
                ScanMetricChip(
                    label = stringResource(R.string.whatsapp_stat_videos),
                    count = scanUiState.foundVideos,
                    accent = colors.videoStart,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wa_stat_videos")
                )
                ScanMetricChip(
                    label = stringResource(R.string.whatsapp_stat_audio),
                    count = scanUiState.foundAudio,
                    accent = colors.audioStart,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wa_stat_audio")
                )
                ScanMetricChip(
                    label = stringResource(R.string.whatsapp_stat_docs),
                    count = scanUiState.foundDocuments,
                    accent = colors.documentStart,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wa_stat_docs")
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (scanUiState.isScanning) {
                OutlinedButton(
                    onClick = onCancelScan,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.error),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("wa_cancel_scan_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Cancel,
                        contentDescription = null,
                        tint = colors.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.whatsapp_scan_cancel),
                        color = colors.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                GradientActionButton(
                    text = stringResource(R.string.whatsapp_start_scan),
                    icon = Icons.Default.Search,
                    onClick = onScanWhatsApp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("whatsapp_scan_button")
                )
            }
            OutlinedButton(
                onClick = onSelectWhatsAppFolder,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.whatsAppGreen.copy(alpha = 0.65f)),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("whatsapp_select_folder_button")
            ) {
                Icon(
                    imageVector = Icons.Default.CreateNewFolder,
                    contentDescription = stringResource(R.string.whatsapp_select_folder_button),
                    tint = colors.whatsAppGreen
                )
            }
        }

        if (!scanUiState.isScanning && visibleFileCount > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onViewResults,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.electricBlue.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("wa_view_results_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = null,
                    tint = colors.electricBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.whatsapp_view_results, visibleFileCount),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primaryText
                )
            }
        }
    }
}

@Composable
private fun ScanMetricChip(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryText,
                maxLines = 1
            )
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

@Composable
private fun WhatsAppGridFileCard(
    file: RecoverableFile,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val context = LocalContext.current
    val shape = RoundedCornerShape(16.dp)
    val borderBrush = if (isSelected) {
        Brush.linearGradient(listOf(colors.whatsAppGreen, colors.electricBlue))
    } else {
        Brush.linearGradient(listOf(colors.border, colors.border))
    }

    val (startColor, endColor, fallbackIcon) = when (file.category) {
        RecoveryCategory.PHOTO -> Triple(colors.photoStart, colors.photoEnd, Icons.Default.Image)
        RecoveryCategory.VIDEO -> Triple(colors.videoStart, colors.videoEnd, Icons.Default.PlayCircle)
        RecoveryCategory.DOCUMENT -> Triple(colors.documentStart, colors.documentEnd, Icons.Default.Description)
        RecoveryCategory.AUDIO -> Triple(colors.audioStart, colors.audioEnd, Icons.Default.AudioFile)
        RecoveryCategory.ALL -> Triple(colors.primaryBlue, colors.deepPurple, Icons.Default.Description)
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .border(
                BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderBrush),
                shape = shape
            )
            .clickable { onToggleSelect() }
            .testTag("wa_grid_card_${file.id}"),
        shape = shape,
        color = if (isSelected) colors.whatsAppGreen.copy(alpha = 0.12f) else colors.cardBackground
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(startColor, endColor))),
                contentAlignment = Alignment.Center
            ) {
                if (file.category == RecoveryCategory.PHOTO) {
                    val painter = rememberAsyncImagePainter(
                        model = ImageRequest.Builder(context)
                            .data(Uri.parse(file.uriString))
                            .crossfade(true)
                            .build()
                    )
                    Image(
                        painter = painter,
                        contentDescription = file.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = file.category.name,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = colors.whatsAppGreen,
                        uncheckedColor = Color.White,
                        checkmarkColor = Color.White
                    ),
                    modifier = Modifier.align(Alignment.TopEnd)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = file.name,
                style = MaterialTheme.typography.labelLarge,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${file.extension.uppercase()} • ${Formatters.formatBytes(file.sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onPreview,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = stringResource(R.string.action_preview),
                        tint = colors.electricBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhatsAppCategorySectionGrid(
    counts: WhatsAppCategoryCounts,
    selectedCategory: WhatsAppCategory,
    onSelectCategory: (WhatsAppCategory) -> Unit
) {
    val colors = RecoveryTheme.colors
    val items = listOf(
        Triple(WhatsAppCategory.MEDIA_ALL, R.string.whatsapp_cat_media, counts.total to Icons.Default.PermMedia),
        Triple(WhatsAppCategory.PHOTOS, R.string.whatsapp_cat_photos, counts.photos to Icons.Default.Image),
        Triple(WhatsAppCategory.VIDEOS, R.string.whatsapp_cat_videos, counts.videos to Icons.Default.VideoFile),
        Triple(WhatsAppCategory.AUDIO, R.string.whatsapp_cat_audio, counts.audio to Icons.Default.AudioFile),
        Triple(WhatsAppCategory.DOCUMENTS, R.string.whatsapp_cat_documents, counts.documents to Icons.Default.Description)
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (category, labelRes, countAndIcon) ->
            val (count, icon) = countAndIcon
            val selected = selectedCategory == category
            val label = stringResource(labelRes)
            FilterChip(
                selected = selected,
                onClick = { onSelectCategory(category) },
                label = {
                    Text(
                        text = "$label ($count)",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                leadingIcon = {
                    androidx.compose.material3.Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.whatsAppGreen.copy(alpha = 0.18f),
                    selectedLabelColor = colors.primaryText,
                    selectedLeadingIconColor = colors.whatsAppGreen,
                    containerColor = colors.cardBackground,
                    labelColor = colors.secondaryText,
                    iconColor = colors.electricBlue
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = colors.border,
                    selectedBorderColor = colors.whatsAppGreen
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("wa_cat_${category.name}")
            )
        }
    }
}

@Composable
private fun WhatsAppBackupInfoCard(
    backup: WhatsAppBackupInfo,
    onSaveCopy: () -> Unit
) {
    val colors = RecoveryTheme.colors
    val encryptionLabel = when (backup.encryptionType) {
        WhatsAppEncryptionType.CRYPT15 -> stringResource(R.string.whatsapp_encryption_crypt15)
        WhatsAppEncryptionType.CRYPT14 -> stringResource(R.string.whatsapp_encryption_crypt14)
        WhatsAppEncryptionType.CRYPT12 -> stringResource(R.string.whatsapp_encryption_crypt12)
        WhatsAppEncryptionType.PLAIN_BACKUP -> stringResource(R.string.whatsapp_backup_status_found)
        WhatsAppEncryptionType.UNSUPPORTED -> stringResource(R.string.whatsapp_encryption_unsupported)
        WhatsAppEncryptionType.OTHER -> stringResource(R.string.whatsapp_encryption_other)
    }

    PremiumGradientCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wa_backup_item_${backup.id}"),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(colors.primaryBlue, colors.deepPurple))),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Default.Backup,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = backup.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = encryptionLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.whatsAppGreen
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        BackupMetaRow(
            label = stringResource(R.string.whatsapp_backup_date_label),
            value = Formatters.formatTimestampMillis(backup.lastModifiedMs)
        )
        BackupMetaRow(
            label = stringResource(R.string.whatsapp_backup_size_label),
            value = Formatters.formatBytes(backup.sizeBytes)
        )
        BackupMetaRow(
            label = stringResource(R.string.whatsapp_backup_source_label),
            value = backup.sourceLabel
        )

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSaveCopy,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, colors.whatsAppGreen.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("wa_backup_copy_${backup.id}")
        ) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.FolderCopy,
                contentDescription = null,
                tint = colors.whatsAppGreen,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.whatsapp_backup_copy_button),
                style = MaterialTheme.typography.labelMedium,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BackupMetaRow(label: String, value: String) {
    val colors = RecoveryTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = colors.primaryText
        )
    }
}
