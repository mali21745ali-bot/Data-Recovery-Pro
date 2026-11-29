package com.example.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.ScanScope
import com.example.domain.model.ScanType
import com.example.ui.components.PremiumBottomNavigation
import com.example.ui.screens.FilePreviewScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.RecoveryProgressScreen
import com.example.ui.screens.RecoveryResultsScreen
import com.example.ui.screens.ScanLauncherScreen
import com.example.ui.screens.ScanningScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WhatsAppRecoveryScreen
import com.example.ui.theme.DataRecoveryProTheme
import com.example.ui.theme.RecoveryTheme
import com.example.ui.viewmodel.RecoveryViewModel
import com.example.util.LocaleHelper

object AppRoutes {
    const val HOME = "home"
    const val SCAN = "scan"
    const val RECOVERY = "recovery"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val SCANNING = "scanning"
    const val PREVIEW = "preview/{fileId}"
    const val RECOVERY_PROGRESS = "recovery_progress"
    const val WHATSAPP_RECOVERY = "whatsapp_recovery"

    fun previewRoute(fileId: String): String = "preview/${Uri.encode(fileId)}"
}

@Composable
fun DataRecoveryApp(viewModel: RecoveryViewModel) {
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val hasPermission by viewModel.hasStoragePermission.collectAsStateWithLifecycle()
    val categoryCounts by viewModel.categoryCounts.collectAsStateWithLifecycle()
    val recentScans by viewModel.recentScanSessions.collectAsStateWithLifecycle()
    val allScans by viewModel.allScanSessions.collectAsStateWithLifecycle()
    val recentRecoveries by viewModel.recentRecoveryRecords.collectAsStateWithLifecycle()
    val allRecoveries by viewModel.allRecoveryRecords.collectAsStateWithLifecycle()
    val scanProgress by viewModel.scanProgress.collectAsStateWithLifecycle()
    val scanScope by viewModel.scanScope.collectAsStateWithLifecycle()
    val filteredResults by viewModel.filteredResults.collectAsStateWithLifecycle()
    val filterCategory by viewModel.filterCategory.collectAsStateWithLifecycle()
    val resultSourceFilter by viewModel.resultSourceFilter.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedFileIds.collectAsStateWithLifecycle()
    val previewState by viewModel.previewState.collectAsStateWithLifecycle()
    val recoveryProgress by viewModel.recoveryProgress.collectAsStateWithLifecycle()
    val lastRecoveredRecords by viewModel.lastRecoveredRecords.collectAsStateWithLifecycle()
    val whatsAppFiles by viewModel.filteredWhatsAppFiles.collectAsStateWithLifecycle()
    val whatsAppCounts by viewModel.whatsAppCounts.collectAsStateWithLifecycle()
    val whatsAppCategory by viewModel.whatsAppCategory.collectAsStateWithLifecycle()
    val whatsAppSortOption by viewModel.whatsAppSortOption.collectAsStateWithLifecycle()
    val whatsAppSearchQuery by viewModel.whatsAppSearchQuery.collectAsStateWithLifecycle()
    val whatsAppViewMode by viewModel.whatsAppViewMode.collectAsStateWithLifecycle()
    val whatsAppSelectedIds by viewModel.whatsAppSelectedIds.collectAsStateWithLifecycle()
    val whatsAppScanState by viewModel.whatsAppScanState.collectAsStateWithLifecycle()
    val whatsAppScanUiState by viewModel.whatsAppScanUiState.collectAsStateWithLifecycle()
    val whatsAppBackups by viewModel.whatsAppBackups.collectAsStateWithLifecycle()
    val whatsAppBackupStatus by viewModel.whatsAppBackupStatus.collectAsStateWithLifecycle()
    val whatsAppErrorMessage by viewModel.whatsAppErrorMessage.collectAsStateWithLifecycle()
    val showWhatsAppDestDialog by viewModel.showWhatsAppDestDialog.collectAsStateWithLifecycle()
    val conflictingFileNames by viewModel.conflictingFileNames.collectAsStateWithLifecycle()
    val navigateToRecoveryProgress by viewModel.navigateToRecoveryProgress.collectAsStateWithLifecycle()

    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, prefs.languageCode) {
        LocaleHelper.createLocalizedContext(baseContext, prefs.languageCode)
    }
    val layoutDirection = if (LocaleHelper.isRtlLanguage(prefs.languageCode)) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }

    val navController = rememberNavController()
    var rescanAfterSafPick by remember { mutableStateOf(false) }
    var rescanAfterPermissionGrant by remember { mutableStateOf(false) }

    val dcimInitialUri = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents",
                    "primary:DCIM"
                )
            }.getOrNull()
        } else null
    }
    val whatsAppInitialUri = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents",
                    "primary:Android/media"
                )
            }.getOrNull()
        } else null
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionAndCounts()
        val shouldRescan = rescanAfterPermissionGrant
        rescanAfterPermissionGrant = false
        if (shouldRescan) {
            viewModel.startScan(ScanType.DEEP, filterCategory, scanScope)
            navController.navigate(AppRoutes.SCANNING)
        }
    }

    val safScanFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        val shouldRescan = rescanAfterSafPick
        rescanAfterSafPick = false
        if (uri != null) {
            try {
                baseContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            if (shouldRescan) {
                viewModel.addLinkedSafFolderAndScan(
                    uri = uri,
                    scanType = ScanType.DEEP,
                    category = filterCategory,
                    scanScope = scanScope
                )
                navController.navigate(AppRoutes.SCANNING)
            } else {
                viewModel.addLinkedSafFolder(uri)
            }
        }
    }

    val safDestinationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                baseContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            viewModel.setRecoveryDestination(uri)
        }
    }

    val safWhatsAppFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                baseContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            viewModel.addLinkedWhatsAppSafFolder(uri)
            viewModel.scanWhatsAppMedia(forceRestart = true)
        }
    }

    val safWhatsAppRecoverDestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                baseContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            viewModel.proceedWhatsAppRecoveryWithDestination(uri)
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
        LocalLayoutDirection provides layoutDirection
    ) {
        DataRecoveryProTheme(themeMode = prefs.themeMode) {
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route

            val bottomNavRoutes = setOf(
                AppRoutes.HOME,
                AppRoutes.SCAN,
                AppRoutes.RECOVERY,
                AppRoutes.HISTORY,
                AppRoutes.SETTINGS
            )
            val showBottomBar = currentRoute in bottomNavRoutes

            val navigateTopLevel: (String) -> Unit = { route ->
                if (currentRoute != route) {
                    if (route == AppRoutes.HOME) {
                        if (!navController.popBackStack(AppRoutes.HOME, inclusive = false)) {
                            navController.navigate(AppRoutes.HOME) {
                                launchSingleTop = true
                            }
                        }
                    } else {
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            }

            val startScanAndNavigate: (ScanType, RecoveryCategory) -> Unit = { type, category ->
                viewModel.startScan(type, category)
                navController.navigate(AppRoutes.SCANNING)
            }

            LaunchedEffect(navigateToRecoveryProgress) {
                if (navigateToRecoveryProgress) {
                    viewModel.consumeNavigateToRecoveryProgress()
                    navController.navigate(AppRoutes.RECOVERY_PROGRESS)
                }
            }

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = RecoveryTheme.colors.mainBackground,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (showBottomBar) {
                        PremiumBottomNavigation(
                            currentRoute = currentRoute,
                            onNavigate = navigateTopLevel
                        )
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    enterTransition = { fadeIn(animationSpec = tween(220)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) }
                ) {
                    composable(AppRoutes.HOME) {
                        HomeDashboardScreen(
                            hasStoragePermission = hasPermission,
                            linkedSafFolderCount = prefs.linkedSafUris.size,
                            categoryCounts = categoryCounts,
                            recentScans = recentScans,
                            recentRecoveries = recentRecoveries,
                            onStartQuickScan = { cat -> startScanAndNavigate(ScanType.QUICK, cat) },
                            onStartDeepScan = { cat -> startScanAndNavigate(ScanType.DEEP, cat) },
                            onRequestStoragePermission = {
                                permissionLauncher.launch(viewModel.requiredMediaPermissions())
                            },
                            onAddSafFolder = { safScanFolderLauncher.launch(null) },
                            onOpenSettings = { navigateTopLevel(AppRoutes.SETTINGS) },
                            onOpenHistory = { navigateTopLevel(AppRoutes.HISTORY) },
                            onOpenWhatsAppRecovery = { navController.navigate(AppRoutes.WHATSAPP_RECOVERY) }
                        )
                    }

                    composable(AppRoutes.SCAN) {
                        ScanLauncherScreen(
                            linkedSafCount = prefs.linkedSafUris.size,
                            onAddSafFolder = {
                                rescanAfterSafPick = false
                                safScanFolderLauncher.launch(null)
                            },
                            onStartScan = startScanAndNavigate,
                            scanScope = scanScope,
                            onSelectScanScope = viewModel::setScanScope
                        )
                    }

                    composable(AppRoutes.SCANNING) {
                        ScanningScreen(
                            scanState = scanProgress,
                            onCancelScan = { viewModel.cancelScan() },
                            onViewResults = {
                                navController.navigate(AppRoutes.RECOVERY) {
                                    popUpTo(AppRoutes.SCANNING) { inclusive = true }
                                }
                            },
                            onNavigateBack = {
                                if (scanProgress.isScanning) viewModel.cancelScan()
                                navController.popBackStack()
                            }
                        )
                    }

                    composable(AppRoutes.RECOVERY) {
                        RecoveryResultsScreen(
                            files = filteredResults,
                            selectedIds = selectedIds,
                            filterCategory = filterCategory,
                            sortOption = sortOption,
                            onFilterChange = viewModel::setFilterCategory,
                            onSortChange = viewModel::setSortOption,
                            onToggleSelect = viewModel::toggleFileSelection,
                            onSelectAll = viewModel::selectAllVisible,
                            onDeselectAll = viewModel::deselectAll,
                            onPreviewFile = { file ->
                                navController.navigate(AppRoutes.previewRoute(file.id))
                            },
                            onRecoverSelected = {
                                if (viewModel.recoverSelectedFiles()) {
                                    navController.navigate(AppRoutes.RECOVERY_PROGRESS)
                                }
                            },
                            onGoToScan = { navigateTopLevel(AppRoutes.SCAN) },
                            resultSourceFilter = resultSourceFilter,
                            onSourceFilterChange = viewModel::setResultSourceFilter,
                            hasStoragePermission = hasPermission,
                            onRequestStoragePermission = {
                                rescanAfterPermissionGrant = true
                                permissionLauncher.launch(viewModel.requiredMediaPermissions())
                            },
                            onAddSafFolder = {
                                rescanAfterSafPick = true
                                safScanFolderLauncher.launch(dcimInitialUri)
                            },
                            onScanAllStorage = {
                                viewModel.startScan(ScanType.DEEP, filterCategory, ScanScope.ALL_STORAGE)
                                navController.navigate(AppRoutes.SCANNING)
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.PREVIEW,
                        arguments = listOf(navArgument("fileId") { type = NavType.StringType })
                    ) { entry ->
                        val encodedId = entry.arguments?.getString("fileId").orEmpty()
                        val fileId = Uri.decode(encodedId)
                        LaunchedEffect(fileId) {
                            viewModel.loadFilePreview(fileId)
                        }
                        FilePreviewScreen(
                            previewState = previewState,
                            onBack = { navController.popBackStack() },
                            onRecoverFile = { file ->
                                if (viewModel.isWhatsAppFile(file.id)) {
                                    viewModel.recoverSingleWhatsAppFile(file)
                                } else {
                                    viewModel.startRecovery(listOf(file))
                                }
                                navController.navigate(AppRoutes.RECOVERY_PROGRESS)
                            }
                        )
                    }

                    composable(AppRoutes.WHATSAPP_RECOVERY) {
                        WhatsAppRecoveryScreen(
                            files = whatsAppFiles,
                            counts = whatsAppCounts,
                            selectedCategory = whatsAppCategory,
                            sortOption = whatsAppSortOption,
                            searchQuery = whatsAppSearchQuery,
                            viewMode = whatsAppViewMode,
                            selectedIds = whatsAppSelectedIds,
                            scanState = whatsAppScanState,
                            scanUiState = whatsAppScanUiState,
                            backups = whatsAppBackups,
                            backupStatus = whatsAppBackupStatus,
                            hasStoragePermission = hasPermission,
                            linkedWhatsAppSafCount = prefs.linkedWhatsAppSafUris.size,
                            errorMessage = whatsAppErrorMessage,
                            destinationLabel = prefs.recoveryDestinationLabel ?: "Downloads/DataRecoveryPro",
                            showDestinationDialog = showWhatsAppDestDialog,
                            conflictingFileNames = conflictingFileNames,
                            onSelectCategory = viewModel::setWhatsAppCategory,
                            onSelectSort = viewModel::setWhatsAppSortOption,
                            onSearchQueryChange = viewModel::setWhatsAppSearchQuery,
                            onToggleViewMode = viewModel::toggleWhatsAppViewMode,
                            onScanWhatsApp = { viewModel.scanWhatsAppMedia() },
                            onCancelScan = viewModel::cancelWhatsAppScan,
                            onCheckBackups = viewModel::checkWhatsAppBackups,
                            onSelectWhatsAppFolder = { safWhatsAppFolderLauncher.launch(whatsAppInitialUri) },
                            onRequestStoragePermission = {
                                permissionLauncher.launch(viewModel.requiredMediaPermissions())
                            },
                            onToggleFileSelection = viewModel::toggleWhatsAppFileSelection,
                            onSelectAll = viewModel::selectAllWhatsAppVisible,
                            onDeselectAll = viewModel::deselectAllWhatsApp,
                            onPreviewFile = { file ->
                                navController.navigate(AppRoutes.previewRoute(file.id))
                            },
                            onRecoverSelected = viewModel::requestRecoverSelectedWhatsApp,
                            onExportBackupCopy = viewModel::requestExportBackupCopy,
                            onDismissError = viewModel::clearWhatsAppError,
                            onConfirmCurrentDestination = { viewModel.proceedWhatsAppRecoveryWithDestination(null) },
                            onPickSafDestinationForRecovery = { safWhatsAppRecoverDestLauncher.launch(null) },
                            onResolveConflict = viewModel::resolveWhatsAppConflict,
                            onDismissDialogs = viewModel::dismissWhatsAppDialogs,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.RECOVERY_PROGRESS) {
                        RecoveryProgressScreen(
                            progressState = recoveryProgress,
                            processedRecords = lastRecoveredRecords,
                            onViewHistory = {
                                navController.navigate(AppRoutes.HISTORY) {
                                    popUpTo(AppRoutes.HOME)
                                    launchSingleTop = true
                                }
                            },
                            onBackToResults = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.HISTORY) {
                        HistoryScreen(
                            recoveryRecords = allRecoveries,
                            scanSessions = allScans,
                            onDeleteRecoveryRecord = viewModel::deleteRecoveryRecord,
                            onDeleteScanSession = viewModel::deleteScanSession,
                            onClearAll = viewModel::clearHistory
                        )
                    }

                    composable(AppRoutes.SETTINGS) {
                        SettingsScreen(
                            preferences = prefs,
                            hasStoragePermission = hasPermission,
                            onSelectTheme = viewModel::setThemeMode,
                            onSelectLanguage = viewModel::setLanguageCode,
                            onToggleIncludeThumbnails = viewModel::setIncludeThumbnails,
                            onToggleIncludeCaches = viewModel::setIncludeHiddenCaches,
                            onToggleSkipTinyFiles = viewModel::setSkipTinyFiles,
                            onPickRecoveryDestination = { safDestinationLauncher.launch(null) },
                            onResetRecoveryDestination = { viewModel.setRecoveryDestination(null) },
                            onRequestStoragePermission = {
                                permissionLauncher.launch(viewModel.requiredMediaPermissions())
                            },
                            onAddSafScanFolder = { safScanFolderLauncher.launch(null) },
                            onOpenHistory = { navigateTopLevel(AppRoutes.HISTORY) }
                        )
                    }
                }
            }
        }
    }
}
