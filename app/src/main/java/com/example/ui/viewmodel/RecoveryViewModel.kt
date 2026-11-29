package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.RecoveryDatabase
import com.example.data.local.RecoveryRecordEntity
import com.example.data.local.RecoveryRepository
import com.example.data.local.ScanSessionEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.WhatsAppScanRepository
import com.example.data.scanner.RecoveryStreamEvent
import com.example.data.scanner.ScanStreamEvent
import com.example.data.scanner.StorageRecoveryEngine
import com.example.data.scanner.WhatsAppRecoveryScanner
import com.example.data.scanner.WhatsAppScanStreamEvent
import com.example.domain.model.CategoryCounts
import com.example.domain.model.FileSourceType
import com.example.domain.model.RecoverableFile
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.RecoveryConflictPolicy
import com.example.domain.model.RecoveryProgressState
import com.example.domain.model.ResultSourceFilter
import com.example.domain.model.ScanProgressState
import com.example.domain.model.ScanScope
import com.example.domain.model.ScanType
import com.example.domain.model.SortOption
import com.example.domain.model.WhatsAppBackupInfo
import com.example.domain.model.WhatsAppBackupStatus
import com.example.domain.model.WhatsAppCategory
import com.example.domain.model.WhatsAppCategoryCounts
import com.example.domain.model.WhatsAppScanState
import com.example.domain.model.WhatsAppScanUiState
import com.example.domain.model.WhatsAppViewMode
import com.example.ui.theme.ThemeMode
import com.example.util.Formatters
import com.example.util.LocaleHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FilePreviewMetadata(
    val file: RecoverableFile? = null,
    val isReadable: Boolean = false,
    val isLoading: Boolean = false,
    val textSnippet: String? = null,
    val pdfBitmap: Bitmap? = null,
    val pdfPageCount: Int = 0,
    val videoBitmap: Bitmap? = null
)

class RecoveryViewModel(
    application: Application,
    private val prefsRepository: UserPreferencesRepository,
    private val recoveryRepository: RecoveryRepository,
    private val engine: StorageRecoveryEngine,
    private val whatsAppScanner: WhatsAppRecoveryScanner = WhatsAppRecoveryScanner(application),
    private val whatsAppScanRepository: WhatsAppScanRepository = WhatsAppScanRepository(whatsAppScanner, recoveryRepository)
) : AndroidViewModel(application) {

    val userPreferences: StateFlow<UserPreferences> = prefsRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UserPreferences()
        )

    val recentScanSessions: StateFlow<List<ScanSessionEntity>> = recoveryRepository.recentScanSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allScanSessions: StateFlow<List<ScanSessionEntity>> = recoveryRepository.allScanSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentRecoveryRecords: StateFlow<List<RecoveryRecordEntity>> = recoveryRepository.recentRecoveryRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRecoveryRecords: StateFlow<List<RecoveryRecordEntity>> = recoveryRepository.allRecoveryRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _hasStoragePermission = MutableStateFlow(engine.hasStorageReadPermission())
    val hasStoragePermission: StateFlow<Boolean> = _hasStoragePermission.asStateFlow()

    private val _categoryCounts = MutableStateFlow(CategoryCounts())
    val categoryCounts: StateFlow<CategoryCounts> = _categoryCounts.asStateFlow()

    private val _scanProgress = MutableStateFlow(ScanProgressState())
    val scanProgress: StateFlow<ScanProgressState> = _scanProgress.asStateFlow()

    private val _scannedFiles = MutableStateFlow<List<RecoverableFile>>(emptyList())
    private val _filterCategory = MutableStateFlow(RecoveryCategory.ALL)
    val filterCategory: StateFlow<RecoveryCategory> = _filterCategory.asStateFlow()

    private val _scanScope = MutableStateFlow(ScanScope.DELETED_AND_CACHED)
    val scanScope: StateFlow<ScanScope> = _scanScope.asStateFlow()

    private val _resultSourceFilter = MutableStateFlow(ResultSourceFilter.ALL)
    val resultSourceFilter: StateFlow<ResultSourceFilter> = _resultSourceFilter.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.DATE_DESC)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _selectedFileIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedFileIds: StateFlow<Set<String>> = _selectedFileIds.asStateFlow()

    val filteredResults: StateFlow<List<RecoverableFile>> = combine(
        _scannedFiles,
        _filterCategory,
        _resultSourceFilter,
        _sortOption
    ) { files, filter, sourceFilter, sort ->
        val categoryFiltered = if (filter == RecoveryCategory.ALL) {
            files
        } else {
            files.filter { it.category == filter }
        }
        val sourceFiltered = when (sourceFilter) {
            ResultSourceFilter.ALL -> categoryFiltered
            ResultSourceFilter.DELETED_TRASH -> categoryFiltered.filter {
                it.isTrashed ||
                    it.sourceType == FileSourceType.MEDIASTORE_TRASH ||
                    it.name.contains(".trashed", ignoreCase = true)
            }
            ResultSourceFilter.CACHE_HIDDEN -> categoryFiltered.filter {
                !it.isTrashed &&
                    it.sourceType != FileSourceType.MEDIASTORE_TRASH &&
                    (it.sourceType == FileSourceType.APP_CACHE || it.isDeletedOrCachedArtifact)
            }
            ResultSourceFilter.ACTIVE_MEDIA -> categoryFiltered.filter {
                !it.isDeletedOrCachedArtifact
            }
        }
        when (sort) {
            SortOption.DATE_DESC -> sourceFiltered.sortedWith(
                compareBy<RecoverableFile>(
                    {
                        when {
                            it.isTrashed || it.sourceType == FileSourceType.MEDIASTORE_TRASH -> 0
                            it.sourceType == FileSourceType.APP_CACHE || it.isDeletedOrCachedArtifact -> 1
                            it.sourceType == FileSourceType.SAF_TREE -> 2
                            else -> 3
                        }
                    },
                    { -it.dateModifiedSeconds }
                )
            )
            SortOption.SIZE_DESC -> sourceFiltered.sortedByDescending { it.sizeBytes }
            SortOption.NAME_ASC -> sourceFiltered.sortedBy { it.name.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _recoveryProgress = MutableStateFlow(RecoveryProgressState())
    val recoveryProgress: StateFlow<RecoveryProgressState> = _recoveryProgress.asStateFlow()

    private val _lastRecoveredRecords = MutableStateFlow<List<RecoveryRecordEntity>>(emptyList())
    val lastRecoveredRecords: StateFlow<List<RecoveryRecordEntity>> = _lastRecoveredRecords.asStateFlow()

    private val _previewState = MutableStateFlow(FilePreviewMetadata())
    val previewState: StateFlow<FilePreviewMetadata> = _previewState.asStateFlow()

    // WhatsApp Recovery Module State
    private val _whatsAppFiles = MutableStateFlow<List<RecoverableFile>>(emptyList())
    private val _whatsAppCategory = MutableStateFlow(WhatsAppCategory.MEDIA_ALL)
    val whatsAppCategory: StateFlow<WhatsAppCategory> = _whatsAppCategory.asStateFlow()

    private val _whatsAppSortOption = MutableStateFlow(SortOption.DATE_DESC)
    val whatsAppSortOption: StateFlow<SortOption> = _whatsAppSortOption.asStateFlow()

    private val _whatsAppSearchQuery = MutableStateFlow("")
    val whatsAppSearchQuery: StateFlow<String> = _whatsAppSearchQuery.asStateFlow()

    private val _whatsAppViewMode = MutableStateFlow(WhatsAppViewMode.LIST)
    val whatsAppViewMode: StateFlow<WhatsAppViewMode> = _whatsAppViewMode.asStateFlow()

    private val _whatsAppSelectedIds = MutableStateFlow<Set<String>>(emptySet())
    val whatsAppSelectedIds: StateFlow<Set<String>> = _whatsAppSelectedIds.asStateFlow()

    private val _whatsAppScanUiState = MutableStateFlow(WhatsAppScanUiState())
    val whatsAppScanUiState: StateFlow<WhatsAppScanUiState> = _whatsAppScanUiState.asStateFlow()

    val whatsAppScanState: StateFlow<WhatsAppScanState> = _whatsAppScanUiState
        .map { it.toLegacyScanState() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, WhatsAppScanState())

    private val _whatsAppBackups = MutableStateFlow<List<WhatsAppBackupInfo>>(emptyList())
    val whatsAppBackups: StateFlow<List<WhatsAppBackupInfo>> = _whatsAppBackups.asStateFlow()

    private val _whatsAppBackupStatus = MutableStateFlow(WhatsAppBackupStatus.IDLE)
    val whatsAppBackupStatus: StateFlow<WhatsAppBackupStatus> = _whatsAppBackupStatus.asStateFlow()

    private val _whatsAppErrorMessage = MutableStateFlow<String?>(null)
    val whatsAppErrorMessage: StateFlow<String?> = _whatsAppErrorMessage.asStateFlow()

    private val _pendingWhatsAppRecoveryFiles = MutableStateFlow<List<RecoverableFile>>(emptyList())
    private val _showWhatsAppDestDialog = MutableStateFlow(false)
    val showWhatsAppDestDialog: StateFlow<Boolean> = _showWhatsAppDestDialog.asStateFlow()

    private val _conflictingFileNames = MutableStateFlow<List<String>>(emptyList())
    val conflictingFileNames: StateFlow<List<String>> = _conflictingFileNames.asStateFlow()

    private val _pendingDestinationTreeUri = MutableStateFlow<String?>(null)
    private val _pendingDestinationLabel = MutableStateFlow<String?>(null)

    private val _navigateToRecoveryProgress = MutableStateFlow(false)
    val navigateToRecoveryProgress: StateFlow<Boolean> = _navigateToRecoveryProgress.asStateFlow()

    val whatsAppCounts: StateFlow<WhatsAppCategoryCounts> = _whatsAppFiles
        .map { files ->
            WhatsAppCategoryCounts(
                photos = files.count { it.category == RecoveryCategory.PHOTO },
                videos = files.count { it.category == RecoveryCategory.VIDEO },
                audio = files.count { it.category == RecoveryCategory.AUDIO },
                documents = files.count { it.category == RecoveryCategory.DOCUMENT }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WhatsAppCategoryCounts())

    val filteredWhatsAppFiles: StateFlow<List<RecoverableFile>> = combine(
        _whatsAppFiles,
        _whatsAppCategory,
        _whatsAppSortOption,
        _whatsAppSearchQuery
    ) { files, category, sort, query ->
        val trimmed = query.trim()
        val filtered = files.filter { file ->
            WhatsAppRecoveryScanner.matchesWhatsAppCategory(file, category) &&
                (trimmed.isEmpty() || file.name.contains(trimmed, ignoreCase = true))
        }
        when (sort) {
            SortOption.DATE_DESC -> filtered.sortedByDescending { it.dateModifiedSeconds }
            SortOption.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            SortOption.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeScanJob: Job? = null
    private var activeRecoveryJob: Job? = null
    private var activeWhatsAppScanJob: Job? = null

    init {
        refreshPermissionAndCounts()
    }

    fun requiredMediaPermissions(): Array<String> = engine.requiredMediaPermissions().toTypedArray()

    fun refreshPermissionAndCounts() {
        _hasStoragePermission.value = engine.hasStorageReadPermission()
        viewModelScope.launch {
            val counts = engine.queryRealCategoryCounts()
            if (counts.total > 0 || _scannedFiles.value.isEmpty()) {
                _categoryCounts.value = counts
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefsRepository.setThemeMode(mode)
        }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch {
            prefsRepository.setLanguageCode(code)
        }
    }

    fun setIncludeThumbnails(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setIncludeThumbnails(enabled)
        }
    }

    fun setIncludeHiddenCaches(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setIncludeHiddenCaches(enabled)
        }
    }

    fun setSkipTinyFiles(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setSkipTinyFiles(enabled)
        }
    }

    fun setRecoveryDestination(uri: Uri?) {
        viewModelScope.launch {
            if (uri == null) {
                prefsRepository.setRecoveryDestination(null, null)
            } else {
                val label = Formatters.extractSafFolderLabel(uri)
                prefsRepository.setRecoveryDestination(uri.toString(), label)
            }
        }
    }

    fun addLinkedSafFolder(uri: Uri) {
        viewModelScope.launch {
            prefsRepository.addLinkedSafUri(uri.toString())
        }
    }

    fun addLinkedSafFolderAndScan(
        uri: Uri,
        scanType: ScanType = ScanType.DEEP,
        category: RecoveryCategory = _filterCategory.value,
        scanScope: ScanScope = _scanScope.value
    ) {
        viewModelScope.launch {
            prefsRepository.addLinkedSafUri(uri.toString())
            val updatedPrefs = userPreferences.value.copy(
                linkedSafUris = userPreferences.value.linkedSafUris + uri.toString()
            )
            startScanInternal(
                scanType = scanType,
                category = category,
                scanScope = scanScope,
                prefsSnapshot = updatedPrefs
            )
        }
    }

    fun removeLinkedSafFolder(uriString: String) {
        viewModelScope.launch {
            prefsRepository.removeLinkedSafUri(uriString)
        }
    }

    fun addLinkedWhatsAppSafFolder(uri: Uri) {
        viewModelScope.launch {
            prefsRepository.addLinkedWhatsAppSafUri(uri.toString())
        }
    }

    fun removeLinkedWhatsAppSafFolder(uriString: String) {
        viewModelScope.launch {
            prefsRepository.removeLinkedWhatsAppSafUri(uriString)
        }
    }

    fun setScanScope(scope: ScanScope) {
        _scanScope.value = scope
    }

    fun setResultSourceFilter(filter: ResultSourceFilter) {
        _resultSourceFilter.value = filter
    }

    fun startScan(
        scanType: ScanType,
        category: RecoveryCategory,
        scanScope: ScanScope = _scanScope.value
    ) {
        startScanInternal(
            scanType = scanType,
            category = category,
            scanScope = scanScope,
            prefsSnapshot = userPreferences.value
        )
    }

    private fun startScanInternal(
        scanType: ScanType,
        category: RecoveryCategory,
        scanScope: ScanScope,
        prefsSnapshot: UserPreferences
    ) {
        activeScanJob?.cancel()
        _scanScope.value = scanScope
        _selectedFileIds.value = emptySet()
        _filterCategory.value = category
        _resultSourceFilter.value = ResultSourceFilter.ALL
        _scannedFiles.value = emptyList()
        val startedAt = System.currentTimeMillis()

        _scanProgress.value = ScanProgressState(
            isScanning = true,
            scanType = scanType,
            targetCategory = category,
            progressFraction = 0.02f
        )

        activeScanJob = viewModelScope.launch {
            var latestProgress = _scanProgress.value
            val accumulated = mutableListOf<RecoverableFile>()

            try {
                engine.scanStorage(
                    scanType = scanType,
                    targetCategory = category,
                    prefs = prefsSnapshot,
                    scanScope = scanScope
                ).collect { event ->
                    when (event) {
                        is ScanStreamEvent.Progress -> {
                            latestProgress = event.progress
                            _scanProgress.value = event.progress
                            if (event.latestBatch.isNotEmpty()) {
                                accumulated.addAll(event.latestBatch)
                                _scannedFiles.value = accumulated.toList()
                            }
                        }
                        is ScanStreamEvent.Completed -> {
                            latestProgress = event.progress
                            _scanProgress.value = event.progress
                            _scannedFiles.value = event.results
                            updateCountsFromScan(event.results, category)
                            recoveryRepository.recordScanSession(
                                ScanSessionEntity(
                                    scanType = scanType.name,
                                    categoryFilter = category.name,
                                    startedAt = startedAt,
                                    completedAt = System.currentTimeMillis(),
                                    filesExamined = event.progress.filesExamined,
                                    photosFound = event.progress.photosFound,
                                    videosFound = event.progress.videosFound,
                                    documentsFound = event.progress.documentsFound,
                                    audioFound = event.progress.audioFound,
                                    totalBytesFound = event.results.sumOf { it.sizeBytes },
                                    wasCancelled = false
                                )
                            )
                        }
                    }
                }
            } catch (_: CancellationException) {
                val cancelledState = latestProgress.copy(
                    isScanning = false,
                    isCompleted = false,
                    wasCancelled = true
                )
                _scanProgress.value = cancelledState
                recoveryRepository.recordScanSession(
                    ScanSessionEntity(
                        scanType = scanType.name,
                        categoryFilter = category.name,
                        startedAt = startedAt,
                        completedAt = System.currentTimeMillis(),
                        filesExamined = cancelledState.filesExamined,
                        photosFound = cancelledState.photosFound,
                        videosFound = cancelledState.videosFound,
                        documentsFound = cancelledState.documentsFound,
                        audioFound = cancelledState.audioFound,
                        totalBytesFound = accumulated.sumOf { it.sizeBytes },
                        wasCancelled = true
                    )
                )
            }
        }
    }

    fun cancelScan() {
        activeScanJob?.cancel()
        activeScanJob = null
    }

    private fun updateCountsFromScan(results: List<RecoverableFile>, targetCategory: RecoveryCategory) {
        if (targetCategory == RecoveryCategory.ALL) {
            _categoryCounts.value = CategoryCounts(
                photos = results.count { it.category == RecoveryCategory.PHOTO },
                videos = results.count { it.category == RecoveryCategory.VIDEO },
                documents = results.count { it.category == RecoveryCategory.DOCUMENT },
                audio = results.count { it.category == RecoveryCategory.AUDIO }
            )
        } else {
            val current = _categoryCounts.value
            _categoryCounts.value = when (targetCategory) {
                RecoveryCategory.PHOTO -> current.copy(photos = results.size)
                RecoveryCategory.VIDEO -> current.copy(videos = results.size)
                RecoveryCategory.DOCUMENT -> current.copy(documents = results.size)
                RecoveryCategory.AUDIO -> current.copy(audio = results.size)
                RecoveryCategory.ALL -> current
            }
        }
    }

    fun setFilterCategory(category: RecoveryCategory) {
        _filterCategory.value = category
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
    }

    fun toggleFileSelection(fileId: String) {
        _selectedFileIds.update { current ->
            if (fileId in current) current - fileId else current + fileId
        }
    }

    fun selectAllVisible() {
        val visibleIds = filteredResults.value.map { it.id }.toSet()
        _selectedFileIds.update { it + visibleIds }
    }

    fun deselectAll() {
        _selectedFileIds.value = emptySet()
    }

    fun loadFilePreview(fileId: String) {
        val file = _scannedFiles.value.firstOrNull { it.id == fileId }
            ?: _whatsAppFiles.value.firstOrNull { it.id == fileId }
        if (file == null) {
            _previewState.value = FilePreviewMetadata(file = null, isLoading = false)
            return
        }
        _previewState.value = FilePreviewMetadata(file = file, isLoading = true)
        viewModelScope.launch {
            val readable = engine.isStreamReadable(file.uriString)
            var snippet: String? = null
            var pdfPair: Pair<Bitmap, Int>? = null
            var videoBitmap: Bitmap? = null

            if (readable) {
                when (file.category) {
                    RecoveryCategory.DOCUMENT -> {
                        if (file.extension.equals("pdf", ignoreCase = true)) {
                            pdfPair = engine.loadPdfFirstPageBitmap(file.uriString)
                        } else {
                            snippet = engine.loadDocumentPreviewSnippet(file.uriString, file.extension)
                        }
                    }
                    RecoveryCategory.VIDEO -> {
                        videoBitmap = engine.loadVideoThumbnail(file.uriString)
                    }
                    else -> Unit
                }
            }

            _previewState.value = FilePreviewMetadata(
                file = file,
                isReadable = readable,
                isLoading = false,
                textSnippet = snippet,
                pdfBitmap = pdfPair?.first,
                pdfPageCount = pdfPair?.second ?: 0,
                videoBitmap = videoBitmap
            )
        }
    }

    fun isWhatsAppFile(fileId: String): Boolean = _whatsAppFiles.value.any { it.id == fileId }

    fun setWhatsAppCategory(category: WhatsAppCategory) {
        _whatsAppCategory.value = category
    }

    fun setWhatsAppSortOption(option: SortOption) {
        _whatsAppSortOption.value = option
    }

    fun setWhatsAppSearchQuery(query: String) {
        _whatsAppSearchQuery.value = query
    }

    fun toggleWhatsAppViewMode() {
        _whatsAppViewMode.update { current ->
            if (current == WhatsAppViewMode.LIST) WhatsAppViewMode.GRID else WhatsAppViewMode.LIST
        }
    }

    fun clearWhatsAppError() {
        _whatsAppErrorMessage.value = null
    }

    fun toggleWhatsAppFileSelection(fileId: String) {
        _whatsAppSelectedIds.update { current ->
            if (fileId in current) current - fileId else current + fileId
        }
    }

    fun selectAllWhatsAppVisible() {
        val visibleIds = filteredWhatsAppFiles.value.map { it.id }.toSet()
        _whatsAppSelectedIds.update { it + visibleIds }
    }

    fun deselectAllWhatsApp() {
        _whatsAppSelectedIds.value = emptySet()
    }

    fun scanWhatsAppMedia(
        initialCategory: WhatsAppCategory? = null,
        forceRestart: Boolean = false
    ) {
        if (initialCategory != null) {
            _whatsAppCategory.value = initialCategory
        }
        if (activeWhatsAppScanJob?.isActive == true) {
            if (!forceRestart) return
            activeWhatsAppScanJob?.cancel()
        }

        val prefs = userPreferences.value
        val localizedCtx = LocaleHelper.createLocalizedContext(getApplication(), prefs.languageCode)
        _whatsAppSelectedIds.value = emptySet()
        _whatsAppErrorMessage.value = null
        val startedAt = System.currentTimeMillis()
        _whatsAppScanUiState.value = WhatsAppScanUiState(
            isScanning = true,
            isCompleted = false,
            isCancelled = false,
            scannedFiles = 0,
            progressMessage = localizedCtx.getString(R.string.whatsapp_scan_status_scanning),
            totalEntries = null
        )

        activeWhatsAppScanJob = viewModelScope.launch(Dispatchers.Main.immediate) {
            var latestFiles = emptyList<RecoverableFile>()
            var latestScanned = 0
            var latestImages = 0
            var latestVideos = 0
            var latestAudio = 0
            var latestDocs = 0
            var latestFolder = ""

            try {
                whatsAppScanRepository.scanWhatsAppMedia(
                    prefs = prefs,
                    hasStoragePermission = _hasStoragePermission.value,
                    localizedContext = localizedCtx
                ).collect { event ->
                    when (event) {
                        is WhatsAppScanStreamEvent.Progress -> {
                            latestFiles = event.latestFiles
                            latestScanned = event.progress.scannedEntries
                            latestImages = event.progress.foundImages
                            latestVideos = event.progress.foundVideos
                            latestAudio = event.progress.foundAudio
                            latestDocs = event.progress.foundDocuments
                            latestFolder = event.progress.currentFolder

                            _whatsAppFiles.value = event.latestFiles
                            _whatsAppScanUiState.value = WhatsAppScanUiState(
                                isScanning = true,
                                isCompleted = false,
                                isCancelled = false,
                                scannedFiles = event.progress.scannedEntries,
                                foundImages = event.progress.foundImages,
                                foundVideos = event.progress.foundVideos,
                                foundAudio = event.progress.foundAudio,
                                foundDocuments = event.progress.foundDocuments,
                                currentFolder = event.progress.currentFolder,
                                progressMessage = event.progress.progressMessage,
                                totalEntries = event.progress.totalEntries,
                                inaccessibleSkipped = event.state.inaccessibleSkipped,
                                results = event.latestFiles
                            )
                        }
                        is WhatsAppScanStreamEvent.Completed -> {
                            latestFiles = event.files
                            val summaryMsg = localizedCtx.getString(
                                R.string.whatsapp_progress_completed_summary,
                                event.result.scannedEntries,
                                event.files.size
                            )
                            _whatsAppFiles.value = event.files
                            _whatsAppScanUiState.value = WhatsAppScanUiState(
                                isScanning = false,
                                isCompleted = true,
                                isCancelled = false,
                                scannedFiles = event.result.scannedEntries,
                                foundImages = event.result.foundImages,
                                foundVideos = event.result.foundVideos,
                                foundAudio = event.result.foundAudio,
                                foundDocuments = event.result.foundDocuments,
                                currentFolder = "",
                                progressMessage = summaryMsg,
                                errorMessage = event.result.errorMessage,
                                totalEntries = null,
                                inaccessibleSkipped = event.result.inaccessibleDirectories,
                                skippedUnsupportedOrInvalid = event.result.skippedUnsupportedOrInvalid,
                                results = event.files
                            )
                            whatsAppScanRepository.recordWhatsAppScanSession(
                                startedAtMs = startedAt,
                                filesExamined = event.result.scannedEntries,
                                files = event.files,
                                wasCancelled = false
                            )
                        }
                    }
                }
            } catch (_: CancellationException) {
                val preserved = latestFiles.ifEmpty { _whatsAppFiles.value }
                val imgCount = if (preserved.isNotEmpty()) preserved.count { it.category == RecoveryCategory.PHOTO } else latestImages
                val vidCount = if (preserved.isNotEmpty()) preserved.count { it.category == RecoveryCategory.VIDEO } else latestVideos
                val audCount = if (preserved.isNotEmpty()) preserved.count { it.category == RecoveryCategory.AUDIO } else latestAudio
                val docCount = if (preserved.isNotEmpty()) preserved.count { it.category == RecoveryCategory.DOCUMENT } else latestDocs
                val cancelMsg = localizedCtx.getString(R.string.whatsapp_progress_cancelled_preserved, preserved.size)

                _whatsAppFiles.value = preserved
                _whatsAppScanUiState.value = WhatsAppScanUiState(
                    isScanning = false,
                    isCompleted = false,
                    isCancelled = true,
                    scannedFiles = latestScanned,
                    foundImages = imgCount,
                    foundVideos = vidCount,
                    foundAudio = audCount,
                    foundDocuments = docCount,
                    currentFolder = latestFolder,
                    progressMessage = cancelMsg,
                    results = preserved
                )
                runCatching {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                        whatsAppScanRepository.recordWhatsAppScanSession(
                            startedAtMs = startedAt,
                            filesExamined = latestScanned,
                            files = preserved,
                            wasCancelled = true
                        )
                    }
                }
            } catch (e: Exception) {
                val errMsg = localizedCtx.getString(
                    R.string.whatsapp_error_unexpected,
                    e.localizedMessage ?: "Unknown error"
                )
                _whatsAppScanUiState.update { current ->
                    current.copy(
                        isScanning = false,
                        isCompleted = false,
                        errorMessage = errMsg
                    )
                }
            }
        }
        checkWhatsAppBackups()
    }

    fun cancelWhatsAppScan() {
        val job = activeWhatsAppScanJob ?: return
        activeWhatsAppScanJob = null
        job.cancel()
        val current = _whatsAppScanUiState.value
        if (current.isScanning) {
            val preserved = _whatsAppFiles.value
            val localizedCtx = LocaleHelper.createLocalizedContext(
                getApplication(),
                userPreferences.value.languageCode
            )
            val cancelMsg = localizedCtx.getString(
                R.string.whatsapp_progress_cancelled_preserved,
                preserved.size
            )
            _whatsAppScanUiState.value = current.copy(
                isScanning = false,
                isCompleted = false,
                isCancelled = true,
                progressMessage = cancelMsg,
                results = preserved
            )
        }
    }

    fun checkWhatsAppBackups() {
        viewModelScope.launch {
            _whatsAppBackupStatus.value = WhatsAppBackupStatus.CHECKING
            val result = whatsAppScanRepository.inspectWhatsAppBackups(
                prefs = userPreferences.value,
                hasStoragePermission = _hasStoragePermission.value
            )
            _whatsAppBackups.value = result.backups
            _whatsAppBackupStatus.value = result.status
        }
    }

    fun startRecovery(
        filesToRecover: List<RecoverableFile>,
        subFolderName: String? = null,
        customDestinationLabel: String? = null,
        overrideDestinationTreeUriString: String? = null,
        conflictPolicy: RecoveryConflictPolicy = RecoveryConflictPolicy.KEEP_BOTH,
        preserveOriginalFileName: Boolean = false
    ) {
        if (filesToRecover.isEmpty()) return
        activeRecoveryJob?.cancel()
        _lastRecoveredRecords.value = emptyList()

        val prefs = userPreferences.value
        val targetTreeUri = overrideDestinationTreeUriString ?: prefs.recoveryDestinationUri
        val baseLabel = prefs.recoveryDestinationLabel ?: "Downloads/DataRecoveryPro"
        val destLabel = customDestinationLabel ?: baseLabel
        _recoveryProgress.value = RecoveryProgressState(
            isRecovering = true,
            isFinished = false,
            totalCount = filesToRecover.size,
            processedCount = 0,
            successCount = 0,
            failedCount = 0,
            currentFileName = filesToRecover.first().name,
            destinationLabel = destLabel
        )

        activeRecoveryJob = viewModelScope.launch {
            val savedRecords = mutableListOf<RecoveryRecordEntity>()
            engine.recoverFiles(
                files = filesToRecover,
                destinationTreeUriString = targetTreeUri,
                destinationLabel = destLabel,
                subFolderName = subFolderName,
                conflictPolicy = conflictPolicy,
                preserveOriginalFileName = preserveOriginalFileName
            ).collect { event ->
                when (event) {
                    is RecoveryStreamEvent.ItemProcessed -> {
                        recoveryRepository.recordRecovery(event.record)
                        savedRecords.add(event.record)
                        _lastRecoveredRecords.value = savedRecords.toList()
                        _recoveryProgress.value = RecoveryProgressState(
                            isRecovering = event.processedCount < event.totalCount,
                            isFinished = event.processedCount >= event.totalCount,
                            totalCount = event.totalCount,
                            processedCount = event.processedCount,
                            successCount = event.successCount,
                            failedCount = event.failedCount,
                            currentFileName = event.currentFileName,
                            destinationLabel = destLabel
                        )
                    }
                }
            }
            if (subFolderName == WhatsAppRecoveryScanner.WHATSAPP_RECOVERED_SUBFOLDER) {
                _whatsAppSelectedIds.value = emptySet()
            } else {
                _selectedFileIds.value = emptySet()
            }
        }
    }

    fun recoverSelectedFiles(): Boolean {
        val selectedIds = _selectedFileIds.value
        val files = _scannedFiles.value.filter { it.id in selectedIds }
        if (files.isEmpty()) return false
        startRecovery(files)
        return true
    }

    fun requestRecoverSelectedWhatsApp() {
        val selectedIds = _whatsAppSelectedIds.value
        val files = _whatsAppFiles.value.filter { it.id in selectedIds }
        prepareWhatsAppRecovery(files)
    }

    fun requestRecoverSingleWhatsApp(file: RecoverableFile) {
        prepareWhatsAppRecovery(listOf(file))
    }

    fun requestExportBackupCopy(backup: WhatsAppBackupInfo) {
        val copyTarget = WhatsAppRecoveryScanner.backupToRecoverableFile(backup)
        prepareWhatsAppRecovery(listOf(copyTarget))
    }

    private fun prepareWhatsAppRecovery(files: List<RecoverableFile>) {
        if (files.isEmpty()) return
        val prefs = userPreferences.value
        if (!engine.hasSufficientStorage(files, prefs.recoveryDestinationUri)) {
            _whatsAppErrorMessage.value = getApplication<Application>().getString(R.string.whatsapp_error_insufficient_storage)
            return
        }
        _whatsAppErrorMessage.value = null
        _pendingWhatsAppRecoveryFiles.value = files
        _conflictingFileNames.value = emptyList()
        _showWhatsAppDestDialog.value = true
    }

    fun proceedWhatsAppRecoveryWithDestination(customSafUri: Uri? = null) {
        val files = _pendingWhatsAppRecoveryFiles.value
        if (files.isEmpty()) {
            dismissWhatsAppDialogs()
            return
        }
        _showWhatsAppDestDialog.value = false
        val prefs = userPreferences.value
        val treeUriStr = customSafUri?.toString() ?: prefs.recoveryDestinationUri
        val baseLabel = if (customSafUri != null) {
            Formatters.extractSafFolderLabel(customSafUri)
        } else {
            prefs.recoveryDestinationLabel ?: "Downloads/DataRecoveryPro"
        }
        val destLabel = "$baseLabel/WhatsAppRecovered/"
        if (!engine.hasSufficientStorage(files, treeUriStr)) {
            _whatsAppErrorMessage.value = getApplication<Application>().getString(R.string.whatsapp_error_insufficient_storage)
            _pendingWhatsAppRecoveryFiles.value = emptyList()
            return
        }

        viewModelScope.launch {
            val conflicts = engine.findExistingConflicts(
                files = files,
                destinationTreeUriString = treeUriStr,
                subFolderName = WhatsAppRecoveryScanner.WHATSAPP_RECOVERED_SUBFOLDER
            )
            _pendingDestinationTreeUri.value = treeUriStr
            _pendingDestinationLabel.value = destLabel
            if (conflicts.isNotEmpty()) {
                _conflictingFileNames.value = conflicts
            } else {
                _pendingWhatsAppRecoveryFiles.value = emptyList()
                startRecovery(
                    filesToRecover = files,
                    subFolderName = WhatsAppRecoveryScanner.WHATSAPP_RECOVERED_SUBFOLDER,
                    customDestinationLabel = destLabel,
                    overrideDestinationTreeUriString = treeUriStr,
                    conflictPolicy = RecoveryConflictPolicy.KEEP_BOTH,
                    preserveOriginalFileName = true
                )
                _navigateToRecoveryProgress.value = true
            }
        }
    }

    fun resolveWhatsAppConflict(policy: RecoveryConflictPolicy) {
        val files = _pendingWhatsAppRecoveryFiles.value
        val treeUriStr = _pendingDestinationTreeUri.value
        val destLabel = _pendingDestinationLabel.value
            ?: "${userPreferences.value.recoveryDestinationLabel ?: "Downloads/DataRecoveryPro"}/WhatsAppRecovered/"
        dismissWhatsAppDialogs()
        if (files.isEmpty() || policy == RecoveryConflictPolicy.ASK) return
        startRecovery(
            filesToRecover = files,
            subFolderName = WhatsAppRecoveryScanner.WHATSAPP_RECOVERED_SUBFOLDER,
            customDestinationLabel = destLabel,
            overrideDestinationTreeUriString = treeUriStr,
            conflictPolicy = policy,
            preserveOriginalFileName = true
        )
        _navigateToRecoveryProgress.value = true
    }

    fun dismissWhatsAppDialogs() {
        _showWhatsAppDestDialog.value = false
        _conflictingFileNames.value = emptyList()
        _pendingWhatsAppRecoveryFiles.value = emptyList()
        _pendingDestinationTreeUri.value = null
        _pendingDestinationLabel.value = null
    }

    fun consumeNavigateToRecoveryProgress() {
        _navigateToRecoveryProgress.value = false
    }

    fun recoverSelectedWhatsAppFiles(): Boolean {
        val selectedIds = _whatsAppSelectedIds.value
        val files = _whatsAppFiles.value.filter { it.id in selectedIds }
        if (files.isEmpty()) return false
        val baseLabel = userPreferences.value.recoveryDestinationLabel ?: "Downloads/DataRecoveryPro"
        startRecovery(
            filesToRecover = files,
            subFolderName = WhatsAppRecoveryScanner.WHATSAPP_RECOVERED_SUBFOLDER,
            customDestinationLabel = "$baseLabel/WhatsAppRecovered/",
            preserveOriginalFileName = true
        )
        return true
    }

    fun recoverSingleWhatsAppFile(file: RecoverableFile) {
        val baseLabel = userPreferences.value.recoveryDestinationLabel ?: "Downloads/DataRecoveryPro"
        startRecovery(
            filesToRecover = listOf(file),
            subFolderName = WhatsAppRecoveryScanner.WHATSAPP_RECOVERED_SUBFOLDER,
            customDestinationLabel = "$baseLabel/WhatsAppRecovered/",
            preserveOriginalFileName = true
        )
    }

    fun exportWhatsAppBackupCopy(backup: WhatsAppBackupInfo) {
        val copyTarget = WhatsAppRecoveryScanner.backupToRecoverableFile(backup)
        recoverSingleWhatsAppFile(copyTarget)
    }

    fun deleteRecoveryRecord(id: Long) {
        viewModelScope.launch {
            recoveryRepository.deleteRecoveryRecord(id)
        }
    }

    fun deleteScanSession(id: Long) {
        viewModelScope.launch {
            recoveryRepository.deleteScanSession(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            recoveryRepository.clearAllHistory()
        }
    }

    override fun onCleared() {
        activeScanJob?.cancel()
        activeRecoveryJob?.cancel()
        activeWhatsAppScanJob?.cancel()
        super.onCleared()
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val db = RecoveryDatabase.getInstance(application)
            val repo = RecoveryRepository(db.recoveryDao())
            val prefs = UserPreferencesRepository(application)
            val engine = StorageRecoveryEngine(application)
            val whatsAppScanner = WhatsAppRecoveryScanner(application)
            val whatsAppScanRepo = WhatsAppScanRepository(whatsAppScanner, repo)
            return RecoveryViewModel(application, prefs, repo, engine, whatsAppScanner, whatsAppScanRepo) as T
        }
    }
}
