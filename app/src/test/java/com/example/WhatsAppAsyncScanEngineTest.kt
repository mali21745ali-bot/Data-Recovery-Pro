package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.RecoveryDatabase
import com.example.data.local.RecoveryRepository
import com.example.data.preferences.UserPreferences
import com.example.data.repository.WhatsAppScanRepository
import com.example.data.scanner.WhatsAppRecoveryScanner
import com.example.data.scanner.WhatsAppScanStreamEvent
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.WhatsAppCategory
import com.example.domain.model.WhatsAppCategoryCounts
import com.example.domain.model.WhatsAppScanUiState
import com.example.domain.model.WhatsAppViewMode
import com.example.domain.model.SortOption
import com.example.domain.model.WhatsAppBackupStatus
import com.example.ui.screens.WhatsAppRecoveryScreen
import com.example.ui.theme.DataRecoveryProTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.WhatsAppScanViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WhatsAppAsyncScanEngineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun fileCategorization_supportsAllRequestedMediaAndSkipsUnsupported() {
        // Images: JPG, JPEG, PNG, WEBP, GIF
        listOf("photo.jpg", "photo.JPEG", "sticker.png", "anim.webp", "clip.gif").forEach { name ->
            assertEquals(
                "Expected PHOTO for $name",
                RecoveryCategory.PHOTO,
                WhatsAppRecoveryScanner.classifyWhatsAppMediaFile("", name)
            )
        }

        // Videos: MP4, MKV, 3GP, MOV
        listOf("vid.mp4", "movie.mkv", "legacy.3gp", "clip.mov").forEach { name ->
            assertEquals(
                "Expected VIDEO for $name",
                RecoveryCategory.VIDEO,
                WhatsAppRecoveryScanner.classifyWhatsAppMediaFile("", name)
            )
        }

        // Audio & Voice Notes: MP3, AAC, M4A, OGG, OPUS, WAV
        listOf("song.mp3", "rec.aac", "audio.m4a", "voice.ogg", "PTT-2026-WA0001.opus", "sound.wav").forEach { name ->
            assertEquals(
                "Expected AUDIO for $name",
                RecoveryCategory.AUDIO,
                WhatsAppRecoveryScanner.classifyWhatsAppMediaFile("", name, "WhatsApp/Media/WhatsApp Voice Notes/202601")
            )
        }

        // Documents: PDF, DOC, DOCX, TXT, XLS, XLSX
        listOf("report.pdf", "note.doc", "brief.docx", "readme.txt", "sheet.xls", "budget.xlsx").forEach { name ->
            assertEquals(
                "Expected DOCUMENT for $name",
                RecoveryCategory.DOCUMENT,
                WhatsAppRecoveryScanner.classifyWhatsAppMediaFile("", name)
            )
        }

        // Unsupported / Backup / Metadata-only files must return null safely
        listOf("msgstore.db.crypt14", "wa.db", ".nomedia", "cache.tmp", "payload.bin", "app.apk", "unknown.xyz", "   ").forEach { name ->
            assertNull(
                "Expected null for unsupported file $name",
                WhatsAppRecoveryScanner.classifyWhatsAppMediaFile("application/octet-stream", name)
            )
        }
    }

    @Test
    fun recursiveTraversal_duplicatePrevention_andUnsupportedSkip_workOnBackgroundThread() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rootA = File(context.cacheDir, "wa_async_a_${System.nanoTime()}").apply { mkdirs() }
        val rootB = File(context.cacheDir, "wa_async_b_${System.nanoTime()}").apply { mkdirs() }
        try {
            // Deeply nested folders
            val sentImgDir = File(rootA, "WhatsApp/Media/WhatsApp Images/Sent").apply { mkdirs() }
            val voiceDir = File(rootA, "WhatsApp/Media/WhatsApp Voice Notes/202648").apply { mkdirs() }
            val docsDir = File(rootA, "WhatsApp/Media/WhatsApp Documents/Private").apply { mkdirs() }
            val videoDir = File(rootA, "WhatsApp/Media/WhatsApp Video").apply { mkdirs() }
            val dupDir = File(rootB, "WhatsApp/Media/WhatsApp Images").apply { mkdirs() }

            val fixedTime = 1_760_000_000_000L
            File(sentImgDir, "IMG-WA-01.webp").apply {
                writeBytes(ByteArray(5000) { 0x11 })
                setLastModified(fixedTime)
            }
            // Identical duplicate across second root (same name, size, category, timestamp)
            File(dupDir, "IMG-WA-01.webp").apply {
                writeBytes(ByteArray(5000) { 0x11 })
                setLastModified(fixedTime)
            }
            File(voiceDir, "PTT-WA-02.opus").writeBytes(ByteArray(4600) { 0x22 })
            File(docsDir, "Report-WA-03.xlsx").writeBytes(ByteArray(4900) { 0x33 })
            File(videoDir, "VID-WA-04.3gp").writeBytes(ByteArray(6000) { 0x44 })

            // Unsupported / skipped files inside folders
            File(sentImgDir, ".nomedia").writeBytes(ByteArray(4500))
            File(docsDir, "temp_junk.tmp").writeBytes(ByteArray(5000))
            File(docsDir, "msgstore.db.crypt15").writeBytes(ByteArray(8192))

            val scanner = WhatsAppRecoveryScanner(context, customSearchRoots = listOf(rootA, rootB))
            val repo = WhatsAppScanRepository(scanner)

            var completedEvent: WhatsAppScanStreamEvent.Completed? = null

            repo.scanWhatsAppMedia(UserPreferences(), hasStoragePermission = true).collect { event ->
                when (event) {
                    is WhatsAppScanStreamEvent.Progress -> {
                        assertTrue(event.progress.isIndeterminate)
                    }
                    is WhatsAppScanStreamEvent.Completed -> {
                        completedEvent = event
                    }
                }
            }

            val result = requireNotNull(completedEvent?.result)
            assertEquals(4, result.files.size) // duplicate IMG-WA-01.webp & 3 unsupported files excluded
            assertEquals(1, result.foundImages)
            assertEquals(1, result.foundVideos)
            assertEquals(1, result.foundAudio)
            assertEquals(1, result.foundDocuments)
            assertTrue(result.skippedUnsupportedOrInvalid >= 3)
            assertFalse(result.wasCancelled)
        } finally {
            rootA.deleteRecursively()
            rootB.deleteRecursively()
        }
    }

    @Test
    fun emptyDirectories_andPermissionErrors_areHandledGracefullyInEnglishAndUrdu() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val emptyRoot = File(context.cacheDir, "wa_empty_${System.nanoTime()}").apply { mkdirs() }
        try {
            // 1. Empty directory scan finishes cleanly with 0 files
            val emptyScanner = WhatsAppRecoveryScanner(context, customSearchRoots = listOf(emptyRoot))
            var emptyCompleted: WhatsAppScanStreamEvent.Completed? = null
            emptyScanner.scanWhatsAppMedia(UserPreferences(), hasStoragePermission = true).collect { event ->
                if (event is WhatsAppScanStreamEvent.Completed) emptyCompleted = event
            }
            val emptyFinal = requireNotNull(emptyCompleted)
            assertEquals(0, emptyFinal.files.size)
            assertNull(emptyFinal.result.errorMessage)

            // 2. Permission denied without storage permission or SAF folders (English)
            val noPermScanner = WhatsAppRecoveryScanner(context, customSearchRoots = emptyList())
            var enPermCompleted: WhatsAppScanStreamEvent.Completed? = null
            noPermScanner.scanWhatsAppMedia(UserPreferences(languageCode = "en"), hasStoragePermission = false).collect { event ->
                if (event is WhatsAppScanStreamEvent.Completed) enPermCompleted = event
            }
            val enPermFinal = requireNotNull(enPermCompleted)
            assertTrue(enPermFinal.result.hadPermissionError)
            assertTrue(
                enPermFinal.result.errorMessage?.contains("Storage permission", ignoreCase = true) == true
            )

            // 3. Permission denied in Urdu localization
            val urContext = com.example.util.LocaleHelper.createLocalizedContext(context, "ur")
            var urPermCompleted: WhatsAppScanStreamEvent.Completed? = null
            noPermScanner.scanWhatsAppMedia(
                prefs = UserPreferences(languageCode = "ur"),
                hasStoragePermission = false,
                localizedContext = urContext
            ).collect { event ->
                if (event is WhatsAppScanStreamEvent.Completed) urPermCompleted = event
            }
            val urPermFinal = requireNotNull(urPermCompleted)
            assertTrue(urPermFinal.result.hadPermissionError)
            assertTrue(urPermFinal.result.errorMessage?.contains("اسٹوریج") == true)
        } finally {
            emptyRoot.deleteRecursively()
        }
    }

    @Test
    fun largeFolderHandling_throttlesProgressAndRunsOffMainThread() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val largeRoot = File(context.cacheDir, "wa_large_${System.nanoTime()}").apply { mkdirs() }
        try {
            val mediaDir = File(largeRoot, "WhatsApp/Media/WhatsApp Images").apply { mkdirs() }
            // Create 300 valid image files + 50 unsupported files
            repeat(300) { idx ->
                File(mediaDir, "IMG-2026-WA${idx.toString().padStart(4, '0')}.jpg")
                    .writeBytes(ByteArray(4200) { (idx % 127).toByte() })
            }
            repeat(50) { idx ->
                File(mediaDir, "junk_$idx.tmp").writeBytes(ByteArray(4200))
            }

            var scannedOnNonMainThread = false
            val scanner = WhatsAppRecoveryScanner(context, customSearchRoots = listOf(largeRoot))
            var progressCount = 0
            var finalFilesCount = 0

            val job = launch(Dispatchers.Default) {
                scannedOnNonMainThread = !Looper.getMainLooper().isCurrentThread
                scanner.scanWhatsAppMedia(UserPreferences(), hasStoragePermission = true).collect { event ->
                    when (event) {
                        is WhatsAppScanStreamEvent.Progress -> progressCount++
                        is WhatsAppScanStreamEvent.Completed -> finalFilesCount = event.files.size
                    }
                }
            }
            job.join()

            assertTrue(scannedOnNonMainThread)
            assertEquals(300, finalFilesCount)
            // Throttled progress must be substantially lower than 350 individual entry emissions
            assertTrue("Expected throttled progressCount < 100, got $progressCount", progressCount in 2..99)
        } finally {
            largeRoot.deleteRecursively()
        }
    }

    @Test
    fun viewModelCancellation_preventsDuplicateJobs_andPreservesDiscoveredFiles() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val largeRoot = File(app.cacheDir, "wa_cancel_${System.nanoTime()}").apply { mkdirs() }
        try {
            val imgDir = File(largeRoot, "WhatsApp/Media/WhatsApp Images").apply { mkdirs() }
            repeat(120) { idx ->
                File(imgDir, "IMG-CANCEL-$idx.jpg").writeBytes(ByteArray(4500) { idx.toByte() })
            }

            val db = Room.inMemoryDatabaseBuilder(app, RecoveryDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            val recoveryRepo = RecoveryRepository(db.recoveryDao())
            val testDispatcher = kotlinx.coroutines.test.StandardTestDispatcher(testScheduler)
            val scanner = WhatsAppRecoveryScanner(
                app,
                customSearchRoots = listOf(largeRoot),
                ioDispatcher = testDispatcher
            )
            val scanRepo = WhatsAppScanRepository(scanner, recoveryRepo, ioDispatcher = testDispatcher)
            val vm = WhatsAppScanViewModel(app, scanRepo, mainDispatcher = testDispatcher)

            // 1. Start scan: queued asynchronously without blocking caller, rejects duplicate concurrent start
            val started = vm.startScan(UserPreferences(), hasStoragePermission = true, forceRestart = false)
            assertTrue(started)
            assertTrue(vm.uiState.value.isScanning)
            assertFalse("Async scan must not block caller synchronously to completion", vm.uiState.value.isCompleted)

            val duplicateStarted = vm.startScan(UserPreferences(), hasStoragePermission = true, forceRestart = false)
            assertFalse("Duplicate concurrent scan should be prevented", duplicateStarted)

            // 2. Cancel before completion -> prompt cancellation, non-scanning state, preserved results
            vm.cancelScan()
            testScheduler.advanceUntilIdle()

            val stateAfterCancel = vm.uiState.value
            assertFalse(stateAfterCancel.isScanning)
            assertTrue(stateAfterCancel.isCancelled || stateAfterCancel.isCompleted)
            assertEquals(stateAfterCancel.results.size, vm.scanResults.first().size)

            // 3. After cancellation completes, a fresh forceRestart scan succeeds and discovers all 120 files
            val restarted = vm.startScan(UserPreferences(), hasStoragePermission = true, forceRestart = true)
            assertTrue(restarted)
            testScheduler.advanceUntilIdle()

            val stateAfterComplete = vm.uiState.value
            assertFalse(stateAfterComplete.isScanning)
            assertTrue(stateAfterComplete.isCompleted)
            assertFalse(stateAfterComplete.isCancelled)
            assertEquals(120, stateAfterComplete.foundImages)
            assertEquals(120, vm.scanResults.first().size)

            db.close()
        } finally {
            largeRoot.deleteRecursively()
        }
    }

    @Test
    fun uiIntegration_displaysLiveCountsStartCancelAndViewResults() {
        var scanStartedCount = 0
        var scanCancelledCount = 0

        composeTestRule.setContent {
            DataRecoveryProTheme(themeMode = ThemeMode.DARK) {
                WhatsAppRecoveryScreen(
                    files = listOf(
                        com.example.domain.model.RecoverableFile(
                            id = "wa_1",
                            name = "IMG-2026-WA0001.jpg",
                            uriString = "file:///tmp/IMG-2026-WA0001.jpg",
                            category = RecoveryCategory.PHOTO,
                            mimeType = "image/jpeg",
                            extension = "jpg",
                            sizeBytes = 5000L,
                            dateModifiedSeconds = 1_760_000_000L,
                            sourceType = com.example.domain.model.FileSourceType.APP_CACHE,
                            displayPath = "WhatsApp/WhatsApp Images"
                        )
                    ),
                    counts = WhatsAppCategoryCounts(photos = 1, videos = 2, audio = 3, documents = 4),
                    selectedCategory = WhatsAppCategory.MEDIA_ALL,
                    sortOption = SortOption.DATE_DESC,
                    searchQuery = "",
                    viewMode = WhatsAppViewMode.LIST,
                    selectedIds = emptySet(),
                    scanState = com.example.domain.model.WhatsAppScanState(
                        isScanning = false,
                        hasScanned = true,
                        filesExamined = 25
                    ),
                    scanUiState = WhatsAppScanUiState(
                        isScanning = false,
                        isCompleted = true,
                        scannedFiles = 25,
                        foundImages = 1,
                        foundVideos = 2,
                        foundAudio = 3,
                        foundDocuments = 4,
                        progressMessage = "Scanned 25 entries • Found 10 media file(s)."
                    ),
                    backups = emptyList(),
                    backupStatus = WhatsAppBackupStatus.NOT_FOUND,
                    hasStoragePermission = true,
                    linkedWhatsAppSafCount = 1,
                    errorMessage = null,
                    destinationLabel = "Downloads/DataRecoveryPro",
                    showDestinationDialog = false,
                    conflictingFileNames = emptyList(),
                    onSelectCategory = {},
                    onSelectSort = {},
                    onSearchQueryChange = {},
                    onToggleViewMode = {},
                    onScanWhatsApp = { scanStartedCount++ },
                    onCancelScan = { scanCancelledCount++ },
                    onCheckBackups = {},
                    onSelectWhatsAppFolder = {},
                    onRequestStoragePermission = {},
                    onToggleFileSelection = {},
                    onSelectAll = {},
                    onDeselectAll = {},
                    onPreviewFile = {},
                    onRecoverSelected = {},
                    onExportBackupCopy = {},
                    onDismissError = {},
                    onConfirmCurrentDestination = {},
                    onPickSafDestinationForRecovery = {},
                    onResolveConflict = {},
                    onDismissDialogs = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Verify live scan progress card, status badge, counts, Start Scan, and View Results
        composeTestRule.onNodeWithTag("wa_scan_progress_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wa_scan_status_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Scan Complete").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wa_scan_counts_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wa_stat_scanned").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wa_stat_images").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wa_stat_videos").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wa_stat_audio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wa_stat_docs").assertIsDisplayed()

        composeTestRule.onNodeWithTag("whatsapp_scan_button").assertIsDisplayed().performClick()
        assertEquals(1, scanStartedCount)

        composeTestRule.onNodeWithTag("wa_view_results_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("whatsapp_media_lazy_column")
            .performScrollToNode(hasText("IMG-2026-WA0001.jpg"))
        composeTestRule.onNodeWithText("IMG-2026-WA0001.jpg").assertIsDisplayed()
        assertEquals(0, scanCancelledCount)
    }

    @Test
    fun uiIntegration_activeScanShowsIndeterminateProgressAndCancelButton() {
        var scanCancelledCount = 0
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            DataRecoveryProTheme(themeMode = ThemeMode.DARK) {
                WhatsAppRecoveryScreen(
                    files = emptyList(),
                    counts = WhatsAppCategoryCounts(photos = 3, videos = 1, audio = 2, documents = 0),
                    selectedCategory = WhatsAppCategory.MEDIA_ALL,
                    sortOption = SortOption.DATE_DESC,
                    searchQuery = "",
                    viewMode = WhatsAppViewMode.LIST,
                    selectedIds = emptySet(),
                    scanState = com.example.domain.model.WhatsAppScanState(
                        isScanning = true,
                        hasScanned = false,
                        filesExamined = 50,
                        currentSourceLabel = "WhatsApp Images"
                    ),
                    scanUiState = WhatsAppScanUiState(
                        isScanning = true,
                        isCompleted = false,
                        scannedFiles = 50,
                        foundImages = 3,
                        foundVideos = 1,
                        foundAudio = 2,
                        foundDocuments = 0,
                        currentFolder = "WhatsApp Images",
                        progressMessage = "Scanning WhatsApp media (50 entries)...",
                        totalEntries = null
                    ),
                    backups = emptyList(),
                    backupStatus = WhatsAppBackupStatus.NOT_FOUND,
                    hasStoragePermission = true,
                    linkedWhatsAppSafCount = 1,
                    errorMessage = null,
                    destinationLabel = "Downloads/DataRecoveryPro",
                    showDestinationDialog = false,
                    conflictingFileNames = emptyList(),
                    onSelectCategory = {},
                    onSelectSort = {},
                    onSearchQueryChange = {},
                    onToggleViewMode = {},
                    onScanWhatsApp = {},
                    onCancelScan = { scanCancelledCount++ },
                    onCheckBackups = {},
                    onSelectWhatsAppFolder = {},
                    onRequestStoragePermission = {},
                    onToggleFileSelection = {},
                    onSelectAll = {},
                    onDeselectAll = {},
                    onPreviewFile = {},
                    onRecoverSelected = {},
                    onExportBackupCopy = {},
                    onDismissError = {},
                    onConfirmCurrentDestination = {},
                    onPickSafDestinationForRecovery = {},
                    onResolveConflict = {},
                    onDismissDialogs = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithTag("wa_scan_progress_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wa_current_folder_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wa_cancel_scan_button").assertIsDisplayed().performClick()
        assertEquals(1, scanCancelledCount)
    }
}
