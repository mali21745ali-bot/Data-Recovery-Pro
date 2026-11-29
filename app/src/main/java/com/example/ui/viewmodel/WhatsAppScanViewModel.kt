package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.RecoveryDatabase
import com.example.data.local.RecoveryRepository
import com.example.data.preferences.UserPreferences
import com.example.data.repository.WhatsAppScanRepository
import com.example.data.scanner.WhatsAppRecoveryScanner
import com.example.data.scanner.WhatsAppScanStreamEvent
import com.example.domain.model.RecoverableFile
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.WhatsAppScanProgress
import com.example.domain.model.WhatsAppScanResult
import com.example.domain.model.WhatsAppScanUiState
import com.example.util.LocaleHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class WhatsAppScanUiEvent {
    data class Completed(val result: WhatsAppScanResult) : WhatsAppScanUiEvent()
    data class Cancelled(val preservedCount: Int) : WhatsAppScanUiEvent()
    data class Error(val message: String) : WhatsAppScanUiEvent()
}

class WhatsAppScanViewModel(
    application: Application,
    private val repository: WhatsAppScanRepository,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(WhatsAppScanUiState())
    val uiState: StateFlow<WhatsAppScanUiState> = _uiState.asStateFlow()

    private val _scanProgress = MutableStateFlow(WhatsAppScanProgress())
    val scanProgress: StateFlow<WhatsAppScanProgress> = _scanProgress.asStateFlow()

    private val _scanResults = MutableStateFlow<List<RecoverableFile>>(emptyList())
    val scanResults: StateFlow<List<RecoverableFile>> = _scanResults.asStateFlow()

    private val _scanEvents = MutableSharedFlow<WhatsAppScanUiEvent>(extraBufferCapacity = 8)
    val scanEvents: SharedFlow<WhatsAppScanUiEvent> = _scanEvents.asSharedFlow()

    private var activeScanJob: Job? = null
    private var lastLanguageCode: String = "system"

    fun startScan(
        prefs: UserPreferences = UserPreferences(),
        hasStoragePermission: Boolean = true,
        forceRestart: Boolean = false
    ): Boolean {
        if (activeScanJob?.isActive == true) {
            if (!forceRestart) return false
            activeScanJob?.cancel()
        }

        lastLanguageCode = prefs.languageCode
        val localizedCtx: Context = LocaleHelper.createLocalizedContext(getApplication(), prefs.languageCode)
        val startedAt = System.currentTimeMillis()
        _scanProgress.value = WhatsAppScanProgress(
            scannedEntries = 0,
            totalEntries = null,
            progressMessage = localizedCtx.getString(R.string.whatsapp_scan_status_scanning)
        )
        _uiState.value = WhatsAppScanUiState(
            isScanning = true,
            isCompleted = false,
            isCancelled = false,
            scannedFiles = 0,
            progressMessage = localizedCtx.getString(R.string.whatsapp_scan_status_scanning),
            totalEntries = null
        )

        val job = viewModelScope.launch(mainDispatcher) {
            var latestFiles = emptyList<RecoverableFile>()
            var latestScanned = 0
            var latestImages = 0
            var latestVideos = 0
            var latestAudio = 0
            var latestDocs = 0
            var latestFolder = ""

            try {
                repository.scanWhatsAppMedia(
                    prefs = prefs,
                    hasStoragePermission = hasStoragePermission,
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

                            _scanProgress.value = event.progress
                            _scanResults.value = event.latestFiles
                            _uiState.value = WhatsAppScanUiState(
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
                            _scanProgress.value = WhatsAppScanProgress(
                                scannedEntries = event.result.scannedEntries,
                                totalEntries = event.result.scannedEntries.coerceAtLeast(1),
                                foundImages = event.result.foundImages,
                                foundVideos = event.result.foundVideos,
                                foundAudio = event.result.foundAudio,
                                foundDocuments = event.result.foundDocuments,
                                currentFolder = "",
                                progressMessage = summaryMsg
                            )
                            _scanResults.value = event.files
                            _uiState.value = WhatsAppScanUiState(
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
                            repository.recordWhatsAppScanSession(
                                startedAtMs = startedAt,
                                filesExamined = event.result.scannedEntries,
                                files = event.files,
                                wasCancelled = false
                            )
                            _scanEvents.tryEmit(WhatsAppScanUiEvent.Completed(event.result))
                            event.result.errorMessage?.let { msg ->
                                _scanEvents.tryEmit(WhatsAppScanUiEvent.Error(msg))
                            }
                        }
                    }
                }
            } catch (_: CancellationException) {
                val preserved = latestFiles.ifEmpty { _scanResults.value }
                val imgCount = if (preserved.isNotEmpty()) preserved.count { it.category == RecoveryCategory.PHOTO } else latestImages
                val vidCount = if (preserved.isNotEmpty()) preserved.count { it.category == RecoveryCategory.VIDEO } else latestVideos
                val audCount = if (preserved.isNotEmpty()) preserved.count { it.category == RecoveryCategory.AUDIO } else latestAudio
                val docCount = if (preserved.isNotEmpty()) preserved.count { it.category == RecoveryCategory.DOCUMENT } else latestDocs
                val cancelMsg = localizedCtx.getString(R.string.whatsapp_progress_cancelled_preserved, preserved.size)

                _scanResults.value = preserved
                _scanProgress.value = WhatsAppScanProgress(
                    scannedEntries = latestScanned,
                    totalEntries = null,
                    foundImages = imgCount,
                    foundVideos = vidCount,
                    foundAudio = audCount,
                    foundDocuments = docCount,
                    currentFolder = latestFolder,
                    progressMessage = cancelMsg
                )
                _uiState.value = WhatsAppScanUiState(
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
                        repository.recordWhatsAppScanSession(
                            startedAtMs = startedAt,
                            filesExamined = latestScanned,
                            files = preserved,
                            wasCancelled = true
                        )
                    }
                }
                _scanEvents.tryEmit(WhatsAppScanUiEvent.Cancelled(preserved.size))
            } catch (e: Exception) {
                val errMsg = localizedCtx.getString(
                    R.string.whatsapp_error_unexpected,
                    e.localizedMessage ?: "Unknown error"
                )
                _uiState.value = _uiState.value.copy(
                    isScanning = false,
                    isCompleted = false,
                    errorMessage = errMsg
                )
                _scanEvents.tryEmit(WhatsAppScanUiEvent.Error(errMsg))
            }
        }
        activeScanJob = job
        return true
    }

    fun cancelScan() {
        val job = activeScanJob ?: return
        activeScanJob = null
        job.cancel()
        val current = _uiState.value
        if (current.isScanning) {
            val preserved = _scanResults.value
            val localizedCtx = LocaleHelper.createLocalizedContext(getApplication(), lastLanguageCode)
            val cancelMsg = localizedCtx.getString(R.string.whatsapp_progress_cancelled_preserved, preserved.size)
            _uiState.value = current.copy(
                isScanning = false,
                isCompleted = false,
                isCancelled = true,
                progressMessage = cancelMsg,
                results = preserved
            )
            _scanEvents.tryEmit(WhatsAppScanUiEvent.Cancelled(preserved.size))
        }
    }

    override fun onCleared() {
        activeScanJob?.cancel()
        super.onCleared()
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val db = RecoveryDatabase.getInstance(application)
            val recoveryRepo = RecoveryRepository(db.recoveryDao())
            val scanner = WhatsAppRecoveryScanner(application)
            val scanRepo = WhatsAppScanRepository(scanner, recoveryRepo)
            return WhatsAppScanViewModel(application, scanRepo) as T
        }
    }
}
