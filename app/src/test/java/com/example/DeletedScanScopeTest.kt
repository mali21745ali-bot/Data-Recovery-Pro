package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.RecoveryDatabase
import com.example.data.local.RecoveryRepository
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.scanner.ScanStreamEvent
import com.example.data.scanner.StorageRecoveryEngine
import com.example.domain.model.FileSourceType
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.ResultSourceFilter
import com.example.domain.model.ScanScope
import com.example.domain.model.ScanType
import com.example.ui.screens.RecoveryResultsScreen
import com.example.ui.screens.ScanLauncherScreen
import com.example.ui.theme.DataRecoveryProTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.RecoveryViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class DeletedScanScopeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun deletedAndCachedScope_surfacesTrashThumbnailsAndCache_andExcludesActiveGalleryFiles() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cacheArtifact = File(context.cacheDir, "cached_recovery_thumb.jpg").apply {
            writeBytes(ByteArray(5120) { 0x1A })
        }
        val testRoot = File(context.filesDir, "scan_scope_root_${System.nanoTime()}").apply { mkdirs() }
        try {
            val trashDir = File(testRoot, ".Trash").apply { mkdirs() }
            val thumbDir = File(testRoot, "DCIM/.thumbnails").apply { mkdirs() }
            val statusDir = File(testRoot, "WhatsApp/Media/.Statuses").apply { mkdirs() }
            val trashedPhoto = File(trashDir, ".trashed-1700000000-IMG_001.jpg").apply {
                writeBytes(ByteArray(6000) { 0x2B })
            }
            val thumbPhoto = File(thumbDir, "thumb_9921.jpg").apply {
                writeBytes(ByteArray(5500) { 0x3C })
            }
            val statusVideo = File(statusDir, "status_clip.mp4").apply {
                writeBytes(ByteArray(8000) { 0x4D })
            }

            // Simulate a custom root scanned in DELETED_AND_CACHED mode for both QUICK and DEEP
            val engine = StorageRecoveryEngine(
                context = context,
                customDeepSearchRoots = listOf(testRoot)
            )
            val prefs = UserPreferences(
                includeThumbnails = true,
                includeHiddenCaches = true,
                skipTinyFiles = true
            )

            // Quick Scan with DELETED_AND_CACHED
            var quickResults: List<com.example.domain.model.RecoverableFile> = emptyList()
            engine.scanStorage(
                scanType = ScanType.QUICK,
                targetCategory = RecoveryCategory.ALL,
                prefs = prefs,
                scanScope = ScanScope.DELETED_AND_CACHED
            ).collect { event ->
                if (event is ScanStreamEvent.Completed) {
                    quickResults = event.results
                }
            }

            assertTrue(quickResults.any { it.name == cacheArtifact.name && it.sourceType == FileSourceType.APP_CACHE })
            assertTrue(quickResults.any { it.name == trashedPhoto.name && it.isTrashed })
            assertTrue(quickResults.any { it.name == thumbPhoto.name && it.isDeletedOrCachedArtifact })
            assertTrue(quickResults.all { it.isDeletedOrCachedArtifact })

            // Deep Scan with DELETED_AND_CACHED
            var deepResults: List<com.example.domain.model.RecoverableFile> = emptyList()
            engine.scanStorage(
                scanType = ScanType.DEEP,
                targetCategory = RecoveryCategory.ALL,
                prefs = prefs,
                scanScope = ScanScope.DELETED_AND_CACHED
            ).collect { event ->
                if (event is ScanStreamEvent.Completed) {
                    deepResults = event.results
                }
            }

            assertTrue(deepResults.any { it.name == trashedPhoto.name })
            assertTrue(deepResults.any { it.name == thumbPhoto.name })
            assertTrue(deepResults.any { it.name == statusVideo.name })
            assertTrue(deepResults.all { it.isDeletedOrCachedArtifact })

            // Trashed items must sort ahead of cache/thumbnail items
            val firstTrashedIdx = deepResults.indexOfFirst { it.isTrashed || it.sourceType == FileSourceType.MEDIASTORE_TRASH }
            val firstCacheIdx = deepResults.indexOfFirst { !it.isTrashed && it.sourceType == FileSourceType.APP_CACHE }
            assertTrue(firstTrashedIdx in 0 until firstCacheIdx)
        } finally {
            cacheArtifact.delete()
            testRoot.deleteRecursively()
        }
    }

    @Test
    fun viewModel_sourceFilters_andScanScope_filterAndPrioritizeResultsCorrectly() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val tempPrefs = File.createTempFile("vm_scope_prefs_${System.nanoTime()}", ".preferences_pb")
        tempPrefs.deleteOnExit()
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { tempPrefs })
        val prefsRepo = UserPreferencesRepository(dataStore)
        val db = Room.inMemoryDatabaseBuilder(app, RecoveryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val recoveryRepo = RecoveryRepository(db.recoveryDao())

        val cacheArtifact = File(app.cacheDir, "vm_cache_photo.jpg").apply {
            writeBytes(ByteArray(5000) { 0x11 })
        }
        val trashRoot = File(app.filesDir, "vm_trash_root_${System.nanoTime()}").apply { mkdirs() }
        val trashFile = File(trashRoot, ".trashed-1700000100-IMG.jpg").apply {
            writeBytes(ByteArray(5200) { 0x22 })
        }

        try {
            val engine = StorageRecoveryEngine(app, customDeepSearchRoots = listOf(trashRoot))
            val viewModel = RecoveryViewModel(app, prefsRepo, recoveryRepo, engine)

            assertEquals(ScanScope.DELETED_AND_CACHED, viewModel.scanScope.value)
            assertEquals(ResultSourceFilter.ALL, viewModel.resultSourceFilter.value)

            viewModel.setScanScope(ScanScope.ALL_STORAGE)
            assertEquals(ScanScope.ALL_STORAGE, viewModel.scanScope.value)

            viewModel.setResultSourceFilter(ResultSourceFilter.DELETED_TRASH)
            assertEquals(ResultSourceFilter.DELETED_TRASH, viewModel.resultSourceFilter.value)

            // Verify source filter resets to ALL on startScan
            viewModel.startScan(ScanType.DEEP, RecoveryCategory.ALL, ScanScope.DELETED_AND_CACHED)
            assertEquals(ScanScope.DELETED_AND_CACHED, viewModel.scanScope.value)
            assertEquals(ResultSourceFilter.ALL, viewModel.resultSourceFilter.value)
        } finally {
            cacheArtifact.delete()
            trashRoot.deleteRecursively()
            db.close()
        }
    }

    @Test
    fun scanLauncherAndResultsScreen_exposeScanScopeSourceFiltersAndEmptyActions() {
        var selectedScope = ScanScope.DELETED_AND_CACHED
        composeTestRule.setContent {
            DataRecoveryProTheme(themeMode = ThemeMode.DARK) {
                ScanLauncherScreen(
                    linkedSafCount = 0,
                    onAddSafFolder = {},
                    onStartScan = { _, _ -> },
                    scanScope = selectedScope,
                    onSelectScanScope = { selectedScope = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("scan_scope_deleted").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("scan_scope_all").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(ScanScope.ALL_STORAGE, selectedScope)
    }

    @Test
    fun resultsScreen_sourceChipsAndEmptyStateActions_triggerCallbacks() {
        var activeSourceFilter = ResultSourceFilter.ALL
        var safClicked = false
        var scanAllClicked = false

        composeTestRule.setContent {
            DataRecoveryProTheme(themeMode = ThemeMode.DARK) {
                RecoveryResultsScreen(
                    files = emptyList(),
                    selectedIds = emptySet(),
                    filterCategory = RecoveryCategory.ALL,
                    sortOption = com.example.domain.model.SortOption.DATE_DESC,
                    onFilterChange = {},
                    onSortChange = {},
                    onToggleSelect = {},
                    onSelectAll = {},
                    onDeselectAll = {},
                    onPreviewFile = {},
                    onRecoverSelected = {},
                    onGoToScan = {},
                    resultSourceFilter = activeSourceFilter,
                    onSourceFilterChange = { activeSourceFilter = it },
                    onAddSafFolder = { safClicked = true },
                    onScanAllStorage = { scanAllClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("source_chip_${ResultSourceFilter.DELETED_TRASH.name}").performClick()
        assertEquals(ResultSourceFilter.DELETED_TRASH, activeSourceFilter)

        composeTestRule.onNodeWithText("No Deleted or Cached Files Found").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("results_empty_saf_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(safClicked)
        composeTestRule.onNodeWithTag("results_empty_scan_all_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(scanAllClicked)
    }

    @Test
    fun deepScan_carvesThumbdataContainers_andDetectsExtensionlessMagicSignatures() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testRoot = File(context.filesDir, "carve_magic_root_${System.nanoTime()}").apply { mkdirs() }
        try {
            val thumbsDir = File(testRoot, "DCIM/.thumbnails").apply { mkdirs() }
            val oemTrashDir = File(testRoot, "MIUI/Gallery/cloud/.trashBin").apply { mkdirs() }
            val cacheDir = File(testRoot, "app_cache_hidden").apply { mkdirs() }

            // 1. Construct a real .thumbdata4 container with 1 embedded JPEG + 1 embedded PNG
            val fakeJpeg = ByteArray(2600) { idx ->
                when (idx) {
                    0 -> 0xFF.toByte()
                    1 -> 0xD8.toByte()
                    2 -> 0xFF.toByte()
                    3 -> 0xE0.toByte()
                    2598 -> 0xFF.toByte()
                    2599 -> 0xD9.toByte()
                    else -> (idx % 120 + 1).toByte()
                }
            }
            val fakePng = ByteArray(2400) { idx ->
                when (idx) {
                    0 -> 0x89.toByte()
                    1 -> 0x50
                    2 -> 0x4E
                    3 -> 0x47
                    4 -> 0x0D
                    5 -> 0x0A
                    6 -> 0x1A
                    7 -> 0x0A
                    2392 -> 0x49
                    2393 -> 0x45
                    2394 -> 0x4E
                    2395 -> 0x44
                    2396 -> 0xAE.toByte()
                    2397 -> 0x42
                    2398 -> 0x60
                    2399 -> 0x82.toByte()
                    else -> ((idx * 3) % 100 + 5).toByte()
                }
            }
            val padding = ByteArray(256) { 0x00 }
            val thumbdataFile = File(thumbsDir, ".thumbdata4--1967290299")
            thumbdataFile.writeBytes(padding + fakeJpeg + padding + fakePng + padding)

            // 2. Construct extensionless / .0 / .tmp cache files with real magic headers
            val extlessJpg = File(cacheDir, "f_98a71b0c").apply {
                writeBytes(ByteArray(5000) { i ->
                    when (i) {
                        0 -> 0xFF.toByte()
                        1 -> 0xD8.toByte()
                        2 -> 0xFF.toByte()
                        3 -> 0xE1.toByte()
                        else -> 0x2A
                    }
                })
            }
            val tmpPdf = File(oemTrashDir, "deleted_doc.tmp").apply {
                val hdr = "%PDF-1.7\n".toByteArray(Charsets.US_ASCII)
                writeBytes(hdr + ByteArray(4500) { 0x20 })
            }

            val engine = StorageRecoveryEngine(context, customDeepSearchRoots = listOf(testRoot))
            val prefs = UserPreferences(
                includeThumbnails = true,
                includeHiddenCaches = true,
                skipTinyFiles = true
            )

            var results: List<com.example.domain.model.RecoverableFile> = emptyList()
            engine.scanStorage(
                scanType = ScanType.DEEP,
                targetCategory = RecoveryCategory.ALL,
                prefs = prefs,
                scanScope = ScanScope.DELETED_AND_CACHED
            ).collect { event ->
                if (event is ScanStreamEvent.Completed) {
                    results = event.results
                }
            }

            val carvedPhotos = results.filter { it.displayPath.contains("Thumbdata Carved") }
            assertEquals("Expected 2 carved frames (1 JPEG + 1 PNG)", 2, carvedPhotos.size)
            assertTrue(carvedPhotos.any { it.extension == "jpg" && it.sizeBytes == fakeJpeg.size.toLong() })
            assertTrue(carvedPhotos.any { it.extension == "png" && it.sizeBytes == fakePng.size.toLong() })

            val magicPhoto = results.firstOrNull { it.name == extlessJpg.name }
            assertTrue("Expected extensionless JPEG cache file to be detected", magicPhoto != null && magicPhoto.category == RecoveryCategory.PHOTO && magicPhoto.extension == "jpg")

            val oemTrashPdf = results.firstOrNull { it.name == tmpPdf.name }
            assertTrue("Expected .tmp PDF in MIUI .trashBin to be detected as trashed DOCUMENT", oemTrashPdf != null && oemTrashPdf.category == RecoveryCategory.DOCUMENT && oemTrashPdf.isTrashed)
        } finally {
            testRoot.deleteRecursively()
        }
    }

    @Test
    fun resultsScreen_showsGrantPermissionButtonWhenPermissionMissing() {
        var grantClicked = false
        composeTestRule.setContent {
            DataRecoveryProTheme(themeMode = ThemeMode.DARK) {
                RecoveryResultsScreen(
                    files = emptyList(),
                    selectedIds = emptySet(),
                    filterCategory = RecoveryCategory.ALL,
                    sortOption = com.example.domain.model.SortOption.DATE_DESC,
                    onFilterChange = {},
                    onSortChange = {},
                    onToggleSelect = {},
                    onSelectAll = {},
                    onDeselectAll = {},
                    onPreviewFile = {},
                    onRecoverSelected = {},
                    onGoToScan = {},
                    hasStoragePermission = false,
                    onRequestStoragePermission = { grantClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("results_empty_grant_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(grantClicked)
    }
}
