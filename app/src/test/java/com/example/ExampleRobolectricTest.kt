package com.example

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.RecoveryDatabase
import com.example.data.local.RecoveryRepository
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.scanner.RecoveryStreamEvent
import com.example.data.scanner.ScanStreamEvent
import com.example.data.scanner.StorageRecoveryEngine
import com.example.data.scanner.WhatsAppRecoveryScanner
import com.example.data.scanner.WhatsAppScanStreamEvent
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.RecoveryConflictPolicy
import com.example.domain.model.ScanType
import com.example.domain.model.WhatsAppBackupStatus
import com.example.domain.model.WhatsAppCategory
import com.example.domain.model.WhatsAppEncryptionType
import com.example.ui.DataRecoveryApp
import com.example.ui.theme.DarkMainBackground
import com.example.ui.theme.DataRecoveryProTheme
import com.example.ui.theme.LightMainBackground
import com.example.ui.theme.RecoveryTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.RecoveryViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun appName_matchesDataRecoveryPro() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Data Recovery Pro", context.getString(R.string.app_name))
    }

    @Test
    fun darkAndLightThemes_applyExactPaletteColors() {
        var mode by mutableStateOf(ThemeMode.DARK)
        var currentBg = DarkMainBackground

        composeTestRule.setContent {
            DataRecoveryProTheme(themeMode = mode) {
                currentBg = RecoveryTheme.colors.mainBackground
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(DarkMainBackground, currentBg)

        mode = ThemeMode.LIGHT
        composeTestRule.waitForIdle()
        assertEquals(LightMainBackground, currentBg)
    }

    @Test
    fun preferencesRepository_persistsThemeAndLanguage() = runTest {
        val tempFile = File.createTempFile("prefs_test", ".preferences_pb")
        tempFile.deleteOnExit()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFile }
        )
        val repo = UserPreferencesRepository(dataStore)
        repo.setThemeMode(ThemeMode.DARK)
        repo.setLanguageCode("ur")

        val loaded = repo.preferencesFlow.first()
        assertEquals(ThemeMode.DARK, loaded.themeMode)
        assertEquals("ur", loaded.languageCode)
    }

    @Test
    fun realScanAndVerifiedRecovery_endToEnd() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cacheSample = File(context.cacheDir, "sample_recovery_photo.jpg").apply {
            writeBytes(ByteArray(6000) { 0x42 })
        }
        val engine = StorageRecoveryEngine(context)
        val prefs = UserPreferences(
            includeThumbnails = true,
            includeHiddenCaches = true,
            skipTinyFiles = true
        )

        var discoveredCount = 0
        var targetFile: com.example.domain.model.RecoverableFile? = null
        engine.scanStorage(ScanType.DEEP, RecoveryCategory.PHOTO, prefs).collect { event ->
            if (event is ScanStreamEvent.Completed) {
                discoveredCount = event.results.size
                targetFile = event.results.firstOrNull { it.name == "sample_recovery_photo.jpg" }
            }
        }

        assertTrue("Expected at least 1 discovered file, got $discoveredCount", discoveredCount >= 1)
        val fileToRecover = requireNotNull(targetFile)

        var successCount = 0
        var destUri = ""
        engine.recoverFiles(
            files = listOf(fileToRecover),
            destinationTreeUriString = null,
            destinationLabel = "Downloads/DataRecoveryPro"
        ).collect { event ->
            if (event is RecoveryStreamEvent.ItemProcessed) {
                successCount = event.successCount
                destUri = event.record.destinationUri
            }
        }

        assertEquals(1, successCount)
        assertTrue(destUri.isNotBlank())
        if (destUri.startsWith("file://")) {
            val outFile = File(Uri.parse(destUri).path!!)
            assertTrue(outFile.exists() && outFile.length() == 6000L)
            outFile.delete()
        }
        cacheSample.delete()
    }

    @Test
    fun navigation_themeToggle_urduRtl_andDialogs_workInCompose() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val tempFile = File.createTempFile("ui_prefs_${System.nanoTime()}", ".preferences_pb")
        tempFile.deleteOnExit()
        val dataStore = PreferenceDataStoreFactory.create(
            produceFile = { tempFile }
        )
        val prefsRepo = UserPreferencesRepository(dataStore)
        val db = Room.inMemoryDatabaseBuilder(app, RecoveryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val recoveryRepo = RecoveryRepository(db.recoveryDao())
        val engine = StorageRecoveryEngine(app)
        val viewModel = RecoveryViewModel(app, prefsRepo, recoveryRepo, engine)

        composeTestRule.setContent {
            DataRecoveryApp(viewModel = viewModel)
        }
        composeTestRule.waitForIdle()

        // Home screen renders
        composeTestRule.onNodeWithTag("home_storage_status_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_quick_scan_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()

        // Switch Dark -> Light -> System
        composeTestRule.onNodeWithTag("theme_option_dark").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("theme_option_light").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("theme_option_system").performClick()
        composeTestRule.waitForIdle()

        // Verify 3D Theme Preview displays all 4 brand swatches
        composeTestRule.onNodeWithTag("theme_preview_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Electric Blue").assertIsDisplayed()
        composeTestRule.onNodeWithText("Royal Blue").assertIsDisplayed()
        composeTestRule.onNodeWithText("Deep Violet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Purple").assertIsDisplayed()

        // Verify custom 3D toggle switches work
        composeTestRule.onNodeWithTag("toggle_include_thumbs").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Verify About & Support section: App Version, Privacy Policy, Send Feedback, Share App
        composeTestRule.onNodeWithText("About & Support").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_app_version_row").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("v${BuildConfig.VERSION_NAME}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_send_feedback_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_share_app_button").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        val launchedIntent = org.robolectric.Shadows.shadowOf(app).nextStartedActivity
        assertEquals(android.content.Intent.ACTION_CHOOSER, launchedIntent?.action)
        @Suppress("DEPRECATION")
        val targetShareIntent = launchedIntent?.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)
        assertEquals(android.content.Intent.ACTION_SEND, targetShareIntent?.action)
        assertTrue(
            targetShareIntent?.getStringExtra(android.content.Intent.EXTRA_TEXT)
                ?.contains("https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}") == true
        )

        // Open Privacy Policy dialog
        composeTestRule.onNodeWithTag("settings_privacy_row").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.waitForIdle()

        // Switch to Urdu RTL
        composeTestRule.onNodeWithTag("language_chip_ur").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 3000) {
            composeTestRule.onAllNodesWithText("زبان").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("زبان").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("language_chip_ur").performScrollTo().assertIsDisplayed()

        // Navigate across tabs in Urdu RTL
        composeTestRule.onNodeWithTag("nav_history").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("بحال شدہ فائلیں").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_home").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_storage_status_card").assertIsDisplayed()

        db.close()
    }

    @Test
    fun whatsAppScanner_detectsCategoriesAndEncryptedBackups_andSavesToWhatsAppRecovered() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = File(context.cacheDir, "wa_test_root_${System.nanoTime()}").apply { mkdirs() }
        try {
            val waMedia = File(tempRoot, "WhatsApp/Media")
            val imgDir = File(waMedia, "WhatsApp Images").apply { mkdirs() }
            val vidDir = File(waMedia, "WhatsApp Video").apply { mkdirs() }
            val audDir = File(waMedia, "WhatsApp Voice Notes").apply { mkdirs() }
            val docDir = File(waMedia, "WhatsApp Documents").apply { mkdirs() }
            val dbDir = File(tempRoot, "WhatsApp/Databases").apply { mkdirs() }

            val photoFile = File(imgDir, "IMG-2026-WA0001.jpg").apply { writeBytes(ByteArray(5000) { 0x11 }) }
            File(vidDir, "VID-2026-WA0002.mp4").apply { writeBytes(ByteArray(7000) { 0x22 }) }
            File(audDir, "PTT-2026-WA0003.opus").apply { writeBytes(ByteArray(4500) { 0x33 }) }
            File(docDir, "DOC-2026-WA0004.pdf").apply { writeBytes(ByteArray(6000) { 0x44 }) }
            val backupBytes = ByteArray(8192) { 0x55 }
            val backupFile = File(dbDir, "msgstore.db.crypt14").apply { writeBytes(backupBytes) }

            val scanner = WhatsAppRecoveryScanner(context, customSearchRoots = listOf(tempRoot))
            val prefs = UserPreferences(includeThumbnails = true, skipTinyFiles = true)

            var scannedFiles: List<com.example.domain.model.RecoverableFile> = emptyList()
            var examinedCount = -1
            var completedSeen = false
            scanner.scanWhatsAppMedia(prefs).collect { event ->
                when (event) {
                    is WhatsAppScanStreamEvent.Progress -> {
                        examinedCount = event.state.filesExamined
                    }
                    is WhatsAppScanStreamEvent.Completed -> {
                        completedSeen = true
                        examinedCount = event.state.filesExamined
                        scannedFiles = event.files
                    }
                }
            }

            assertEquals(
                "completed=$completedSeen examined=$examinedCount tempRootExists=${tempRoot.exists()} photoSize=${photoFile.length()} path=${tempRoot.absolutePath}",
                4,
                scannedFiles.size
            )
            assertTrue(scannedFiles.any { it.category == RecoveryCategory.PHOTO && it.name == "IMG-2026-WA0001.jpg" })
            assertTrue(scannedFiles.any { it.category == RecoveryCategory.VIDEO && it.name == "VID-2026-WA0002.mp4" })
            assertTrue(scannedFiles.any { it.category == RecoveryCategory.AUDIO && it.name == "PTT-2026-WA0003.opus" })
            assertTrue(scannedFiles.any { it.category == RecoveryCategory.DOCUMENT && it.name == "DOC-2026-WA0004.pdf" })

            val backups = scanner.scanWhatsAppBackups(prefs)
            assertEquals(1, backups.size)
            assertEquals("msgstore.db.crypt14", backups.first().fileName)
            assertEquals(WhatsAppEncryptionType.CRYPT14, backups.first().encryptionType)
            assertEquals(8192L, backups.first().sizeBytes)

            // Recover WhatsApp photo preserving original filename into DataRecoveryPro/WhatsAppRecovered/
            val engine = StorageRecoveryEngine(context)
            val targetPhoto = scannedFiles.first { it.name == photoFile.name }
            var recoveredUri = ""
            var successCount = 0
            engine.recoverFiles(
                files = listOf(targetPhoto),
                destinationTreeUriString = null,
                destinationLabel = "Downloads/DataRecoveryPro/WhatsAppRecovered/",
                subFolderName = WhatsAppRecoveryScanner.WHATSAPP_RECOVERED_SUBFOLDER,
                conflictPolicy = RecoveryConflictPolicy.KEEP_BOTH,
                preserveOriginalFileName = true
            ).collect { event ->
                if (event is RecoveryStreamEvent.ItemProcessed) {
                    successCount = event.successCount
                    recoveredUri = event.record.destinationUri
                }
            }

            assertEquals(1, successCount)
            assertTrue(recoveredUri.isNotBlank())

            // Verify conflict detection detects existing file
            val conflicts = engine.findExistingConflicts(
                files = listOf(targetPhoto),
                destinationTreeUriString = null,
                subFolderName = WhatsAppRecoveryScanner.WHATSAPP_RECOVERED_SUBFOLDER
            )
            assertTrue("Expected conflict for ${photoFile.name}", conflicts.contains(photoFile.name))

            // Recover again with KEEP_BOTH -> creates safe renamed copy without overwriting
            var secondRecoveredUri = ""
            engine.recoverFiles(
                files = listOf(targetPhoto),
                destinationTreeUriString = null,
                destinationLabel = "Downloads/DataRecoveryPro/WhatsAppRecovered/",
                subFolderName = WhatsAppRecoveryScanner.WHATSAPP_RECOVERED_SUBFOLDER,
                conflictPolicy = RecoveryConflictPolicy.KEEP_BOTH,
                preserveOriginalFileName = true
            ).collect { event ->
                if (event is RecoveryStreamEvent.ItemProcessed) {
                    secondRecoveredUri = event.record.destinationUri
                }
            }
            assertTrue(secondRecoveredUri.isNotBlank() && secondRecoveredUri != recoveredUri)

            if (recoveredUri.startsWith("file://")) {
                val outFile = File(Uri.parse(recoveredUri).path!!)
                assertTrue(outFile.exists() && outFile.length() == 5000L)
                assertTrue(outFile.absolutePath.contains("WhatsAppRecovered"))
                outFile.delete()
            }
            if (secondRecoveredUri.startsWith("file://")) {
                File(Uri.parse(secondRecoveredUri).path!!).delete()
            }

            // Original encrypted backup file must remain untouched
            assertTrue(backupFile.readBytes().contentEquals(backupBytes))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun whatsAppBackupChecker_detectsAllStatuses() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferences()

        // 1. Access Required when no storage permission and no SAF folders
        val noAccessScanner = WhatsAppRecoveryScanner(context, customSearchRoots = emptyList())
        val accessRes = noAccessScanner.inspectWhatsAppBackups(prefs, hasStoragePermission = false)
        assertEquals(WhatsAppBackupStatus.ACCESS_REQUIRED, accessRes.status)

        // 2. Backup Found (plain .db)
        val plainRoot = File(context.cacheDir, "wa_plain_${System.nanoTime()}").apply { mkdirs() }
        try {
            File(plainRoot, "msgstore.db").writeBytes(ByteArray(2048) { 0x01 })
            val plainScanner = WhatsAppRecoveryScanner(context, customSearchRoots = listOf(plainRoot))
            val plainRes = plainScanner.inspectWhatsAppBackups(prefs, hasStoragePermission = true)
            assertEquals(WhatsAppBackupStatus.BACKUP_FOUND, plainRes.status)
            assertEquals(WhatsAppEncryptionType.PLAIN_BACKUP, plainRes.backups.first().encryptionType)
        } finally {
            plainRoot.deleteRecursively()
        }

        // 3. Unsupported Format (.crypt9 / .bak)
        val unsupRoot = File(context.cacheDir, "wa_unsup_${System.nanoTime()}").apply { mkdirs() }
        try {
            File(unsupRoot, "msgstore.db.crypt9").writeBytes(ByteArray(2048) { 0x02 })
            val unsupScanner = WhatsAppRecoveryScanner(context, customSearchRoots = listOf(unsupRoot))
            val unsupRes = unsupScanner.inspectWhatsAppBackups(prefs, hasStoragePermission = true)
            assertEquals(WhatsAppBackupStatus.UNSUPPORTED_FORMAT, unsupRes.status)
            assertEquals(WhatsAppEncryptionType.UNSUPPORTED, unsupRes.backups.first().encryptionType)
        } finally {
            unsupRoot.deleteRecursively()
        }

        // 4. Backup Not Found when accessible directory is empty
        val emptyRoot = File(context.cacheDir, "wa_empty_${System.nanoTime()}").apply { mkdirs() }
        try {
            val emptyScanner = WhatsAppRecoveryScanner(context, customSearchRoots = listOf(emptyRoot))
            val emptyRes = emptyScanner.inspectWhatsAppBackups(prefs, hasStoragePermission = true)
            assertEquals(WhatsAppBackupStatus.NOT_FOUND, emptyRes.status)
        } finally {
            emptyRoot.deleteRecursively()
        }
    }

    @Test
    fun whatsAppRecoveryUI_searchGridBackupsRecoveryAndHistoryFilter_work() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val tempRoot = File(app.cacheDir, "wa_ui_root_${System.nanoTime()}").apply { mkdirs() }
        val prefsFile = File.createTempFile("wa_ui_prefs_${System.nanoTime()}", ".preferences_pb")
        prefsFile.deleteOnExit()
        try {
            val imgDir = File(tempRoot, "WhatsApp/Media/WhatsApp Images").apply { mkdirs() }
            val docDir = File(tempRoot, "WhatsApp/Media/WhatsApp Documents").apply { mkdirs() }
            val dbDir = File(tempRoot, "WhatsApp/Databases").apply { mkdirs() }
            File(imgDir, "IMG-2026-WA0099.jpg").apply { writeBytes(ByteArray(5200) { 0x1A }) }
            File(docDir, "Invoice-WA0100.pdf").apply { writeBytes(ByteArray(4800) { 0x2C }) }
            File(dbDir, "msgstore-2026-11-28.1.db.crypt15").apply { writeBytes(ByteArray(4096) { 0x2B }) }

            val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })
            val prefsRepo = UserPreferencesRepository(dataStore)
            val db = Room.inMemoryDatabaseBuilder(app, RecoveryDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            val recoveryRepo = RecoveryRepository(db.recoveryDao())
            val engine = StorageRecoveryEngine(app)
            val scanner = WhatsAppRecoveryScanner(app, customSearchRoots = listOf(tempRoot))
            val viewModel = RecoveryViewModel(app, prefsRepo, recoveryRepo, engine, scanner)

            composeTestRule.setContent {
                DataRecoveryApp(viewModel = viewModel)
            }
            composeTestRule.waitForIdle()

            // Existing categories preserved on Home Dashboard + WhatsApp card present
            composeTestRule.onNodeWithTag("home_lazy_column")
                .performScrollToNode(hasTestTag("category_card_photos"))
            composeTestRule.onNodeWithTag("category_card_photos").assertIsDisplayed()
            composeTestRule.onNodeWithTag("category_card_audio").assertIsDisplayed()

            composeTestRule.onNodeWithTag("home_lazy_column")
                .performScrollToNode(hasTestTag("home_whatsapp_recovery_card"))
            composeTestRule.onNodeWithTag("home_whatsapp_recovery_card").assertIsDisplayed().performClick()

            composeTestRule.waitUntil(timeoutMillis = 3000) {
                composeTestRule.onAllNodesWithText("Scan Complete").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("whatsapp_media_lazy_column")
                .performScrollToNode(hasTestTag("wa_cat_${WhatsAppCategory.PHOTOS.name}"))
            composeTestRule.onNodeWithText("WhatsApp Photos (1)").assertIsDisplayed()
            composeTestRule.onNodeWithTag("whatsapp_media_lazy_column")
                .performScrollToNode(hasText("IMG-2026-WA0099.jpg"))
            composeTestRule.onNodeWithText("IMG-2026-WA0099.jpg").assertIsDisplayed()

            // Search bar filters files by name
            composeTestRule.onNodeWithTag("whatsapp_media_lazy_column")
                .performScrollToNode(hasTestTag("wa_search_input"))
            composeTestRule.onNodeWithTag("wa_search_input").performTextInput("Invoice")
            composeTestRule.waitUntil(timeoutMillis = 3000) {
                composeTestRule.onAllNodesWithText("IMG-2026-WA0099.jpg").fetchSemanticsNodes().isEmpty()
            }
            composeTestRule.onNodeWithTag("whatsapp_media_lazy_column")
                .performScrollToNode(hasText("Invoice-WA0100.pdf"))
            composeTestRule.onNodeWithText("Invoice-WA0100.pdf").assertIsDisplayed()

            // Clear search & switch to Grid view
            viewModel.setWhatsAppSearchQuery("")
            composeTestRule.waitUntil(timeoutMillis = 3000) {
                composeTestRule.onAllNodesWithText("IMG-2026-WA0099.jpg").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("wa_view_toggle_button").performClick()
            composeTestRule.waitForIdle()

            // All 5 WhatsApp category sections displayed
            composeTestRule.onNodeWithTag("whatsapp_media_lazy_column")
                .performScrollToNode(hasTestTag("wa_cat_${WhatsAppCategory.MEDIA_ALL.name}"))
            for (cat in WhatsAppCategory.entries) {
                composeTestRule.onNodeWithTag("wa_cat_${cat.name}").assertIsDisplayed()
            }

            // Filter by Videos shows empty state, then back to Photos shows the photo
            composeTestRule.onNodeWithTag("whatsapp_media_lazy_column")
                .performScrollToNode(hasTestTag("wa_cat_${WhatsAppCategory.VIDEOS.name}"))
            composeTestRule.onNodeWithTag("wa_cat_${WhatsAppCategory.VIDEOS.name}").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("whatsapp_media_lazy_column")
                .performScrollToNode(hasTestTag("whatsapp_empty_media_card"))
            composeTestRule.onNodeWithTag("whatsapp_empty_media_card").assertIsDisplayed()
            composeTestRule.onNodeWithText("No Accessible WhatsApp Media Found Yet").assertIsDisplayed()

            composeTestRule.onNodeWithTag("whatsapp_media_lazy_column")
                .performScrollToNode(hasTestTag("wa_cat_${WhatsAppCategory.PHOTOS.name}"))
            composeTestRule.onNodeWithTag("wa_cat_${WhatsAppCategory.PHOTOS.name}").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("whatsapp_media_lazy_column")
                .performScrollToNode(hasText("IMG-2026-WA0099.jpg"))
            composeTestRule.onNodeWithText("IMG-2026-WA0099.jpg").assertIsDisplayed()

            // Switch to Backup Recovery tab & verify backup inspection + exact encrypted notice + official restore guide
            composeTestRule.onNodeWithTag("whatsapp_tab_backups").performClick()
            composeTestRule.waitUntil(timeoutMillis = 3000) {
                composeTestRule.onAllNodesWithText("Encrypted Backup").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("wa_backup_status_card").assertIsDisplayed()
            composeTestRule.onNodeWithText("Encrypted Backup").assertIsDisplayed()
            composeTestRule.onNodeWithTag("whatsapp_backup_lazy_column")
                .performScrollToNode(hasTestTag("wa_encrypted_security_notice"))
            composeTestRule.onNodeWithText(
                "This WhatsApp backup is encrypted. Use your original WhatsApp account and the official WhatsApp restore process with the required password or encryption key."
            ).assertIsDisplayed()
            composeTestRule.onNodeWithTag("whatsapp_backup_lazy_column")
                .performScrollToNode(hasText("msgstore-2026-11-28.1.db.crypt15"))
            composeTestRule.onNodeWithText("msgstore-2026-11-28.1.db.crypt15").assertIsDisplayed()
            composeTestRule.onNodeWithTag("whatsapp_backup_lazy_column")
                .performScrollToNode(hasTestTag("wa_official_restore_card"))
            composeTestRule.onNodeWithTag("wa_official_restore_card").assertIsDisplayed()

            // Switch back to Media, Select All, open Destination Dialog, and recover into History
            composeTestRule.onNodeWithTag("whatsapp_tab_media").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("whatsapp_media_lazy_column")
                .performScrollToNode(hasTestTag("wa_select_all_button"))
            composeTestRule.onNodeWithTag("wa_select_all_button").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("wa_recover_selected_button").assertIsDisplayed().performClick()
            composeTestRule.waitForIdle()

            // Destination chooser dialog renders and allows confirming current WhatsAppRecovered destination
            composeTestRule.onNodeWithTag("wa_destination_dialog").assertIsDisplayed()
            composeTestRule.onNodeWithTag("wa_dest_use_current_button").performClick()

            // Recovery Progress completes & navigates to History
            composeTestRule.waitUntil(timeoutMillis = 5000) {
                composeTestRule.onAllNodesWithText("Recovery Complete").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("recovery_progress_lazy_column")
                .performScrollToNode(hasTestTag("progress_view_history_button"))
            composeTestRule.onNodeWithTag("progress_view_history_button").performClick()
            composeTestRule.waitForIdle()

            // Verify History WhatsApp Filter displays recovered WhatsApp photo with File Type badge
            composeTestRule.onNodeWithTag("history_filter_whatsapp").performClick()
            composeTestRule.waitUntil(timeoutMillis = 3000) {
                composeTestRule.onAllNodesWithText("IMG-2026-WA0099.jpg").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("history_recoveries_lazy_column")
                .performScrollToNode(hasText("IMG-2026-WA0099.jpg"))
            composeTestRule.onNodeWithText("IMG-2026-WA0099.jpg").assertIsDisplayed()
            composeTestRule.onNodeWithText("PHOTO • JPG").assertIsDisplayed()

            // Switch back to Home cleanly
            composeTestRule.onNodeWithTag("nav_home").performClick()
            composeTestRule.waitUntil(timeoutMillis = 3000) {
                composeTestRule.onAllNodes(hasTestTag("home_lazy_column")).fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.mainClock.advanceTimeBy(300)
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("home_lazy_column")
                .assertIsDisplayed()
                .performScrollToNode(hasTestTag("home_storage_status_card"))
            composeTestRule.onNodeWithTag("home_storage_status_card").assertIsDisplayed()

            db.close()
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
