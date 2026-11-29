package com.example.data.repository

import android.content.Context
import com.example.data.local.RecoveryRepository
import com.example.data.local.ScanSessionEntity
import com.example.data.preferences.UserPreferences
import com.example.data.scanner.WhatsAppBackupScanResult
import com.example.data.scanner.WhatsAppRecoveryScanner
import com.example.data.scanner.WhatsAppScanStreamEvent
import com.example.domain.model.RecoverableFile
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.ScanType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class WhatsAppScanRepository(
    private val scanner: WhatsAppRecoveryScanner,
    private val recoveryRepository: RecoveryRepository? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    fun scanWhatsAppMedia(
        prefs: UserPreferences,
        hasStoragePermission: Boolean = true,
        localizedContext: Context? = null
    ): Flow<WhatsAppScanStreamEvent> {
        val baseFlow = if (localizedContext != null) {
            scanner.scanWhatsAppMedia(
                prefs = prefs,
                hasStoragePermission = hasStoragePermission,
                localizedContext = localizedContext
            )
        } else {
            scanner.scanWhatsAppMedia(
                prefs = prefs,
                hasStoragePermission = hasStoragePermission
            )
        }
        return baseFlow.flowOn(ioDispatcher)
    }

    suspend fun inspectWhatsAppBackups(
        prefs: UserPreferences,
        hasStoragePermission: Boolean
    ): WhatsAppBackupScanResult = withContext(ioDispatcher) {
        scanner.inspectWhatsAppBackups(
            prefs = prefs,
            hasStoragePermission = hasStoragePermission
        )
    }

    suspend fun recordWhatsAppScanSession(
        startedAtMs: Long,
        filesExamined: Int,
        files: List<RecoverableFile>,
        wasCancelled: Boolean
    ) {
        val repo = recoveryRepository ?: return
        withContext(ioDispatcher) {
            repo.recordScanSession(
                ScanSessionEntity(
                    scanType = ScanType.QUICK.name,
                    categoryFilter = "WHATSAPP",
                    startedAt = startedAtMs,
                    completedAt = System.currentTimeMillis(),
                    filesExamined = filesExamined,
                    photosFound = files.count { it.category == RecoveryCategory.PHOTO },
                    videosFound = files.count { it.category == RecoveryCategory.VIDEO },
                    documentsFound = files.count { it.category == RecoveryCategory.DOCUMENT },
                    audioFound = files.count { it.category == RecoveryCategory.AUDIO },
                    totalBytesFound = files.sumOf { it.sizeBytes },
                    wasCancelled = wasCancelled
                )
            )
        }
    }

    fun classifyFile(
        mimeType: String,
        fileName: String,
        relativePath: String = ""
    ): RecoveryCategory? = WhatsAppRecoveryScanner.classifyWhatsAppMediaFile(
        mime = mimeType,
        name = fileName,
        path = relativePath
    )
}
