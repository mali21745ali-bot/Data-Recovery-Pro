package com.example.data.scanner

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.example.R
import com.example.data.preferences.UserPreferences
import com.example.domain.model.FileSourceType
import com.example.domain.model.RecoverableFile
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.WhatsAppBackupInfo
import com.example.domain.model.WhatsAppBackupStatus
import com.example.domain.model.WhatsAppCategory
import com.example.domain.model.WhatsAppEncryptionType
import com.example.domain.model.WhatsAppScanProgress
import com.example.domain.model.WhatsAppScanResult
import com.example.domain.model.WhatsAppScanState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File

data class WhatsAppBackupScanResult(
    val backups: List<WhatsAppBackupInfo>,
    val status: WhatsAppBackupStatus,
    val hadAccessIssue: Boolean = false
)

sealed class WhatsAppScanStreamEvent {
    data class Progress(
        val state: WhatsAppScanState,
        val latestFiles: List<RecoverableFile>,
        val progress: WhatsAppScanProgress = WhatsAppScanProgress(
            scannedEntries = state.filesExamined,
            totalEntries = null,
            foundImages = latestFiles.count { it.category == RecoveryCategory.PHOTO },
            foundVideos = latestFiles.count { it.category == RecoveryCategory.VIDEO },
            foundAudio = latestFiles.count { it.category == RecoveryCategory.AUDIO },
            foundDocuments = latestFiles.count { it.category == RecoveryCategory.DOCUMENT },
            currentFolder = state.currentSourceLabel,
            progressMessage = state.currentSourceLabel
        )
    ) : WhatsAppScanStreamEvent()

    data class Completed(
        val state: WhatsAppScanState,
        val files: List<RecoverableFile>,
        val result: WhatsAppScanResult = WhatsAppScanResult(
            files = files,
            scannedEntries = state.filesExamined,
            foundImages = files.count { it.category == RecoveryCategory.PHOTO },
            foundVideos = files.count { it.category == RecoveryCategory.VIDEO },
            foundAudio = files.count { it.category == RecoveryCategory.AUDIO },
            foundDocuments = files.count { it.category == RecoveryCategory.DOCUMENT },
            inaccessibleDirectories = state.inaccessibleSkipped,
            wasCancelled = state.wasCancelled,
            errorMessage = state.errorMessage
        )
    ) : WhatsAppScanStreamEvent()
}

class WhatsAppRecoveryScanner(
    private val context: Context,
    private val customSearchRoots: List<File> = emptyList(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val resolver: ContentResolver = context.contentResolver

    companion object {
        const val WHATSAPP_RECOVERED_SUBFOLDER = "WhatsAppRecovered"
        private const val PROGRESS_EMIT_ENTRY_INTERVAL = 25
        private const val PROGRESS_EMIT_TIME_INTERVAL_MS = 120L

        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp")
        private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "3gp", "mov", "avi", "webm")
        private val AUDIO_EXTENSIONS = setOf("mp3", "aac", "m4a", "ogg", "opus", "wav", "flac", "amr")
        private val DOCUMENT_EXTENSIONS = setOf("pdf", "doc", "docx", "txt", "xls", "xlsx", "ppt", "pptx", "csv", "rtf")
        private val UNSUPPORTED_EXTENSIONS = setOf("crypt", "crypt8", "crypt12", "crypt14", "crypt15", "db", "bak", "tmp", "bin", "exe", "apk", "nomedia")

        fun matchesWhatsAppCategory(file: RecoverableFile, category: WhatsAppCategory): Boolean {
            return when (category) {
                WhatsAppCategory.MEDIA_ALL -> true
                WhatsAppCategory.PHOTOS -> file.category == RecoveryCategory.PHOTO
                WhatsAppCategory.VIDEOS -> file.category == RecoveryCategory.VIDEO
                WhatsAppCategory.AUDIO -> file.category == RecoveryCategory.AUDIO
                WhatsAppCategory.DOCUMENTS -> file.category == RecoveryCategory.DOCUMENT
            }
        }

        fun backupToRecoverableFile(backup: WhatsAppBackupInfo): RecoverableFile {
            val ext = backup.fileName.substringAfterLast('.', "crypt14").lowercase()
            return RecoverableFile(
                id = "wa_backup_${backup.id}",
                name = backup.fileName,
                uriString = backup.uriString,
                category = RecoveryCategory.DOCUMENT,
                mimeType = "application/octet-stream",
                extension = ext,
                sizeBytes = backup.sizeBytes,
                dateModifiedSeconds = backup.lastModifiedMs / 1000L,
                sourceType = if (backup.uriString.startsWith("content://")) FileSourceType.SAF_TREE else FileSourceType.APP_CACHE,
                displayPath = backup.displayPath.ifBlank { backup.sourceLabel }
            )
        }

        fun classifyWhatsAppMediaFile(
            mime: String,
            name: String,
            path: String = ""
        ): RecoveryCategory? {
            val trimmedName = name.trim()
            if (trimmedName.isEmpty() || trimmedName.equals(".nomedia", ignoreCase = true)) return null
            if (isBackupFileName(trimmedName)) return null

            val lowerMime = mime.trim().lowercase()
            val lowerPath = path.lowercase()
            val ext = trimmedName.substringAfterLast('.', "").lowercase()

            if (ext in UNSUPPORTED_EXTENSIONS || ext.startsWith("crypt")) {
                return null
            }

            return when {
                ext in IMAGE_EXTENSIONS || (ext.isEmpty() && lowerMime.startsWith("image/")) ||
                    (lowerMime.startsWith("image/") && ext !in UNSUPPORTED_EXTENSIONS) ->
                    RecoveryCategory.PHOTO

                ext in VIDEO_EXTENSIONS || (ext.isEmpty() && lowerMime.startsWith("video/")) ||
                    (lowerMime.startsWith("video/") && ext !in UNSUPPORTED_EXTENSIONS) ->
                    RecoveryCategory.VIDEO

                ext in AUDIO_EXTENSIONS ||
                    (ext.isEmpty() && lowerMime.startsWith("audio/")) ||
                    (lowerMime.startsWith("audio/") && ext !in UNSUPPORTED_EXTENSIONS) ||
                    (lowerPath.contains("voice notes") && ext in setOf("opus", "ogg", "m4a", "aac")) ->
                    RecoveryCategory.AUDIO

                isDocumentExtensionOrMime(lowerMime, ext) ->
                    RecoveryCategory.DOCUMENT

                else -> null
            }
        }

        internal fun isBackupFileName(name: String): Boolean {
            val lower = name.lowercase()
            return lower.endsWith(".crypt12") ||
                lower.endsWith(".crypt14") ||
                lower.endsWith(".crypt15") ||
                lower.endsWith(".crypt8") ||
                lower == "msgstore.db" ||
                lower == "wa.db" ||
                lower == "chatsettingsbackup.db.json" ||
                (lower.startsWith("msgstore") && (lower.contains(".crypt") || lower.endsWith(".db") || lower.endsWith(".bak"))) ||
                (lower.startsWith("wa.db") && lower.contains(".crypt")) ||
                (lower.contains("backup") && (lower.contains(".crypt") || lower.endsWith(".bak")))
        }

        private fun isDocumentExtensionOrMime(lowerMime: String, ext: String): Boolean {
            if (ext in DOCUMENT_EXTENSIONS) return true
            if (ext.isNotEmpty() && ext !in DOCUMENT_EXTENSIONS && lowerMime == "application/octet-stream") {
                return false
            }
            return lowerMime == "application/pdf" ||
                lowerMime == "text/plain" ||
                lowerMime == "application/msword" ||
                lowerMime == "application/vnd.ms-excel" ||
                lowerMime == "application/vnd.ms-powerpoint" ||
                lowerMime.contains("officedocument")
        }
    }

    fun scanWhatsAppMedia(
        prefs: UserPreferences,
        hasStoragePermission: Boolean = true,
        localizedContext: Context = context
    ): Flow<WhatsAppScanStreamEvent> = flow {
        val minBytes = if (prefs.skipTinyFiles) 4096L else 1L
        val discovered = LinkedHashMap<String, RecoverableFile>()
        val seenSignatures = HashSet<String>()
        var examined = 0
        var inaccessibleSkipped = 0
        var skippedUnsupportedOrInvalid = 0
        var hadPermissionError = false
        var currentFolderLabel = ""
        var lastEmitAtMs = 0L
        var lastEmittedExamined = 0

        var foundImages = 0
        var foundVideos = 0
        var foundAudio = 0
        var foundDocuments = 0

        fun addDiscoveredFile(file: RecoverableFile) {
            if (file.sizeBytes < 0L || file.name.isBlank()) {
                skippedUnsupportedOrInvalid++
                return
            }
            if (discovered.containsKey(file.id)) return
            val signature = "${file.name.lowercase()}|${file.sizeBytes}|${file.category.name}|${file.dateModifiedSeconds}"
            if (!seenSignatures.add(signature)) return
            discovered[file.id] = file
            when (file.category) {
                RecoveryCategory.PHOTO -> foundImages++
                RecoveryCategory.VIDEO -> foundVideos++
                RecoveryCategory.AUDIO -> foundAudio++
                RecoveryCategory.DOCUMENT -> foundDocuments++
                RecoveryCategory.ALL -> Unit
            }
        }

        suspend fun emitProgress(force: Boolean, folderLabel: String = currentFolderLabel) {
            currentCoroutineContext().ensureActive()
            currentFolderLabel = folderLabel
            val now = System.currentTimeMillis()
            val entryDelta = examined - lastEmittedExamined
            if (!force && entryDelta < PROGRESS_EMIT_ENTRY_INTERVAL && (now - lastEmitAtMs) < PROGRESS_EMIT_TIME_INTERVAL_MS) {
                return
            }
            lastEmitAtMs = now
            lastEmittedExamined = examined
            val snapshotFiles = discovered.values.sortedByDescending { it.dateModifiedSeconds }
            val progressMsg = localizedContext.getString(R.string.whatsapp_progress_scanning_entries, examined)
            val progress = WhatsAppScanProgress(
                scannedEntries = examined,
                totalEntries = null,
                foundImages = foundImages,
                foundVideos = foundVideos,
                foundAudio = foundAudio,
                foundDocuments = foundDocuments,
                currentFolder = folderLabel,
                progressMessage = progressMsg
            )
            emit(
                WhatsAppScanStreamEvent.Progress(
                    state = WhatsAppScanState(
                        isScanning = true,
                        hasScanned = false,
                        filesExamined = examined,
                        currentSourceLabel = folderLabel,
                        inaccessibleSkipped = inaccessibleSkipped
                    ),
                    latestFiles = snapshotFiles,
                    progress = progress
                )
            )
        }

        var unexpectedErrorMessage: String? = null

        try {
            // 1. MediaStore Images in WhatsApp paths
            emitProgress(force = true, folderLabel = "WhatsApp Images (MediaStore)")
            scanMediaStoreWhatsApp(
                uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                category = RecoveryCategory.PHOTO,
                minBytes = minBytes,
                includeThumbnails = prefs.includeThumbnails,
                onExamined = {
                    examined++
                    emitProgress(force = false)
                },
                onFound = ::addDiscoveredFile,
                onUnsupportedOrInvalid = { skippedUnsupportedOrInvalid++ },
                onAccessIssue = {
                    inaccessibleSkipped++
                    hadPermissionError = true
                }
            )

            // 2. MediaStore Videos in WhatsApp paths
            emitProgress(force = true, folderLabel = "WhatsApp Video (MediaStore)")
            scanMediaStoreWhatsApp(
                uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                category = RecoveryCategory.VIDEO,
                minBytes = minBytes,
                includeThumbnails = prefs.includeThumbnails,
                onExamined = {
                    examined++
                    emitProgress(force = false)
                },
                onFound = ::addDiscoveredFile,
                onUnsupportedOrInvalid = { skippedUnsupportedOrInvalid++ },
                onAccessIssue = {
                    inaccessibleSkipped++
                    hadPermissionError = true
                }
            )

            // 3. MediaStore Audio & Voice Notes in WhatsApp paths
            emitProgress(force = true, folderLabel = "WhatsApp Audio & Voice Notes (MediaStore)")
            scanMediaStoreWhatsApp(
                uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                category = RecoveryCategory.AUDIO,
                minBytes = minBytes,
                includeThumbnails = prefs.includeThumbnails,
                onExamined = {
                    examined++
                    emitProgress(force = false)
                },
                onFound = ::addDiscoveredFile,
                onUnsupportedOrInvalid = { skippedUnsupportedOrInvalid++ },
                onAccessIssue = {
                    inaccessibleSkipped++
                    hadPermissionError = true
                }
            )

            // 4. MediaStore Documents & Voice Notes (.opus) via Files table in WhatsApp paths
            emitProgress(force = true, folderLabel = "WhatsApp Documents & Media Files")
            scanMediaStoreWhatsAppFiles(
                minBytes = minBytes,
                includeThumbnails = prefs.includeThumbnails,
                onExamined = {
                    examined++
                    emitProgress(force = false)
                },
                onFound = ::addDiscoveredFile,
                onUnsupportedOrInvalid = { skippedUnsupportedOrInvalid++ },
                onAccessIssue = {
                    inaccessibleSkipped++
                    hadPermissionError = true
                }
            )

            // 5. User-authorized SAF WhatsApp trees (DocumentFile + ContentResolver)
            val safUris = (prefs.linkedWhatsAppSafUris + prefs.linkedSafUris).distinct()
            if (safUris.isNotEmpty()) {
                for (uriStr in safUris) {
                    currentCoroutineContext().ensureActive()
                    val treeUri = runCatching { Uri.parse(uriStr) }.getOrNull()
                    if (treeUri == null) {
                        inaccessibleSkipped++
                        hadPermissionError = true
                        continue
                    }
                    val treeLabel = treeUri.lastPathSegment?.substringAfterLast(':')?.ifBlank { "SAF Folder" } ?: "SAF Folder"
                    emitProgress(force = true, folderLabel = treeLabel)
                    val forceInclude = uriStr in prefs.linkedWhatsAppSafUris ||
                        uriStr.contains("whatsapp", ignoreCase = true)
                    scanSafTreeForWhatsApp(
                        treeUri = treeUri,
                        requireWhatsAppInPath = !forceInclude,
                        minBytes = minBytes,
                        includeThumbnails = prefs.includeThumbnails,
                        maxDepth = 8,
                        onFolderEntered = { folder -> emitProgress(force = false, folderLabel = folder) },
                        onExamined = {
                            examined++
                            emitProgress(force = false)
                        },
                        onFound = ::addDiscoveredFile,
                        onUnsupportedOrInvalid = { skippedUnsupportedOrInvalid++ },
                        onAccessIssue = {
                            inaccessibleSkipped++
                            hadPermissionError = true
                        }
                    )
                }
            }

            // 6. Accessible local WhatsApp media directories (Android/media/com.whatsapp/..., customSearchRoots)
            emitProgress(force = true, folderLabel = "WhatsApp/Media")
            val localDirs = resolveAccessibleWhatsAppMediaDirs(
                onUnreadable = {
                    inaccessibleSkipped++
                    hadPermissionError = true
                }
            )
            for (dir in localDirs) {
                currentCoroutineContext().ensureActive()
                emitProgress(force = true, folderLabel = dir.name.ifBlank { "WhatsApp" })
                walkWhatsAppMediaDirIterative(
                    rootDir = dir,
                    maxDepth = 8,
                    minBytes = minBytes,
                    includeThumbnails = prefs.includeThumbnails,
                    onFolderEntered = { folder -> emitProgress(force = false, folderLabel = folder) },
                    onExamined = {
                        examined++
                        emitProgress(force = false)
                    },
                    onFound = ::addDiscoveredFile,
                    onUnsupportedOrInvalid = { skippedUnsupportedOrInvalid++ },
                    onAccessIssue = {
                        inaccessibleSkipped++
                        hadPermissionError = true
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            inaccessibleSkipped++
            hadPermissionError = true
            unexpectedErrorMessage = localizedContext.getString(R.string.whatsapp_error_storage_access)
        } catch (e: Exception) {
            unexpectedErrorMessage = localizedContext.getString(
                R.string.whatsapp_error_unexpected,
                e.localizedMessage ?: "I/O error"
            )
        }

        val safUrisCount = (prefs.linkedWhatsAppSafUris + prefs.linkedSafUris).distinct().size
        val scanErrorMessage = when {
            unexpectedErrorMessage != null -> unexpectedErrorMessage
            !hasStoragePermission && safUrisCount == 0 && customSearchRoots.isEmpty() && discovered.isEmpty() ->
                localizedContext.getString(R.string.whatsapp_error_permission_denied)
            hadPermissionError && discovered.isEmpty() ->
                localizedContext.getString(R.string.whatsapp_error_folder_revoked, inaccessibleSkipped.coerceAtLeast(1))
            inaccessibleSkipped > 0 ->
                localizedContext.getString(R.string.whatsapp_error_folder_revoked, inaccessibleSkipped)
            else -> null
        }

        val sorted = discovered.values.sortedByDescending { it.dateModifiedSeconds }
        val result = WhatsAppScanResult(
            files = sorted,
            scannedEntries = examined,
            foundImages = foundImages,
            foundVideos = foundVideos,
            foundAudio = foundAudio,
            foundDocuments = foundDocuments,
            inaccessibleDirectories = inaccessibleSkipped,
            skippedUnsupportedOrInvalid = skippedUnsupportedOrInvalid,
            hadPermissionError = hadPermissionError || (!hasStoragePermission && safUrisCount == 0 && customSearchRoots.isEmpty()),
            wasCancelled = false,
            errorMessage = scanErrorMessage
        )
        emit(
            WhatsAppScanStreamEvent.Completed(
                state = WhatsAppScanState(
                    isScanning = false,
                    hasScanned = true,
                    wasCancelled = false,
                    filesExamined = examined,
                    currentSourceLabel = "",
                    inaccessibleSkipped = inaccessibleSkipped,
                    errorMessage = scanErrorMessage
                ),
                files = sorted,
                result = result
            )
        )
    }.flowOn(ioDispatcher)

    suspend fun scanWhatsAppBackups(prefs: UserPreferences): List<WhatsAppBackupInfo> {
        return inspectWhatsAppBackups(prefs, hasStoragePermission = true).backups
    }

    suspend fun inspectWhatsAppBackups(
        prefs: UserPreferences,
        hasStoragePermission: Boolean
    ): WhatsAppBackupScanResult = withContext(ioDispatcher) {
        val found = LinkedHashMap<String, WhatsAppBackupInfo>()
        var hadAccessIssue = false

        val backupDirs = resolveAccessibleWhatsAppBackupDirs(onUnreadable = { hadAccessIssue = true })
        for (dir in backupDirs) {
            currentCoroutineContext().ensureActive()
            walkBackupDirectory(dir, depth = 0, maxDepth = 4) { backup ->
                found.putIfAbsent(backup.id, backup)
            }
        }

        val safUris = (prefs.linkedWhatsAppSafUris + prefs.linkedSafUris).distinct()
        for (uriStr in safUris) {
            currentCoroutineContext().ensureActive()
            val treeUri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: continue
            scanSafTreeForBackups(
                treeUri = treeUri,
                maxDepth = 4,
                onFound = { backup -> found.putIfAbsent(backup.id, backup) },
                onAccessIssue = { hadAccessIssue = true }
            )
        }

        scanMediaStoreForBackups(
            onFound = { backup -> found.putIfAbsent(backup.id, backup) },
            onAccessIssue = { hadAccessIssue = true }
        )

        val sortedBackups = found.values.sortedByDescending { it.lastModifiedMs }
        val status = when {
            sortedBackups.any {
                it.encryptionType == WhatsAppEncryptionType.CRYPT15 ||
                    it.encryptionType == WhatsAppEncryptionType.CRYPT14 ||
                    it.encryptionType == WhatsAppEncryptionType.CRYPT12 ||
                    it.encryptionType == WhatsAppEncryptionType.OTHER
            } -> WhatsAppBackupStatus.AVAILABLE_ENCRYPTED

            sortedBackups.any { it.encryptionType == WhatsAppEncryptionType.PLAIN_BACKUP } ->
                WhatsAppBackupStatus.BACKUP_FOUND

            sortedBackups.any { it.encryptionType == WhatsAppEncryptionType.UNSUPPORTED } ->
                WhatsAppBackupStatus.UNSUPPORTED_FORMAT

            (!hasStoragePermission && safUris.isEmpty() && customSearchRoots.isEmpty()) || hadAccessIssue ->
                WhatsAppBackupStatus.ACCESS_REQUIRED

            else -> WhatsAppBackupStatus.NOT_FOUND
        }

        WhatsAppBackupScanResult(
            backups = sortedBackups,
            status = status,
            hadAccessIssue = hadAccessIssue
        )
    }

    private suspend fun scanMediaStoreWhatsApp(
        uri: Uri,
        category: RecoveryCategory,
        minBytes: Long,
        includeThumbnails: Boolean,
        onExamined: suspend () -> Unit,
        onFound: (RecoverableFile) -> Unit,
        onUnsupportedOrInvalid: () -> Unit = {},
        onAccessIssue: () -> Unit = {}
    ) {
        val projection = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT
        )
        if (category == RecoveryCategory.VIDEO || category == RecoveryCategory.AUDIO) {
            projection.add(MediaStore.MediaColumns.DURATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            projection.add(MediaStore.MediaColumns.DATA)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.MediaColumns.IS_TRASHED)
        }

        val queryArgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
                putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.MediaColumns.DATE_MODIFIED))
                putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            }
        } else null

        try {
            val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && queryArgs != null) {
                resolver.query(uri, projection.toTypedArray(), queryArgs, null)
            } else {
                resolver.query(
                    uri,
                    projection.toTypedArray(),
                    null,
                    null,
                    "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
                )
            } ?: return

            cursor.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val dateCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeCol = c.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val widthCol = c.getColumnIndex(MediaStore.MediaColumns.WIDTH)
                val heightCol = c.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
                val durationCol = c.getColumnIndex(MediaStore.MediaColumns.DURATION)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    c.getColumnIndex(MediaStore.MediaColumns.DATA)
                }
                val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    c.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
                } else -1

                while (c.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    onExamined()
                    try {
                        val path = if (pathCol >= 0) c.getString(pathCol) ?: "" else ""
                        val name = if (nameCol >= 0) c.getString(nameCol) ?: "" else ""
                        if (!isWhatsAppPath(path, name)) continue
                        if (isExcludedOutputPath(path)) continue

                        val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                        if (size < minBytes) {
                            onUnsupportedOrInvalid()
                            continue
                        }
                        if (!includeThumbnails && isThumbnailFile(name, path)) continue
                        if (name.equals(".nomedia", ignoreCase = true)) {
                            onUnsupportedOrInvalid()
                            continue
                        }

                        val mime = if (mimeCol >= 0) c.getString(mimeCol) ?: defaultMimeFor(category) else defaultMimeFor(category)
                        if (classifyWhatsAppMediaFile(mime, name, path) == null) {
                            onUnsupportedOrInvalid()
                            continue
                        }

                        val id = c.getLong(idCol)
                        val dateMod = if (dateCol >= 0) c.getLong(dateCol) else 0L
                        val width = if (widthCol >= 0) c.getInt(widthCol) else 0
                        val height = if (heightCol >= 0) c.getInt(heightCol) else 0
                        val duration = if (durationCol >= 0) c.getLong(durationCol) else 0L
                        val isTrashed = if (trashedCol >= 0) c.getInt(trashedCol) == 1 else false
                        val contentUri = ContentUris.withAppendedId(uri, id)
                        val ext = name.substringAfterLast('.', "").lowercase()

                        onFound(
                            RecoverableFile(
                                id = "wa_ms_${category.name}_$id",
                                name = name.ifBlank { "whatsapp_$id" },
                                uriString = contentUri.toString(),
                                category = category,
                                mimeType = mime,
                                extension = ext,
                                sizeBytes = size,
                                dateModifiedSeconds = dateMod,
                                sourceType = if (isTrashed) FileSourceType.MEDIASTORE_TRASH else FileSourceType.MEDIASTORE,
                                isTrashed = isTrashed,
                                width = width,
                                height = height,
                                durationMs = duration,
                                displayPath = path.ifBlank { "WhatsApp/${category.name}" }
                            )
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        onUnsupportedOrInvalid()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            onAccessIssue()
        } catch (_: Exception) {
            onAccessIssue()
        }
    }

    private suspend fun scanMediaStoreWhatsAppFiles(
        minBytes: Long,
        includeThumbnails: Boolean,
        onExamined: suspend () -> Unit,
        onFound: (RecoverableFile) -> Unit,
        onUnsupportedOrInvalid: () -> Unit = {},
        onAccessIssue: () -> Unit = {}
    ) {
        val filesUri = MediaStore.Files.getContentUri("external")
        val projection = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Files.FileColumns.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            projection.add(MediaStore.Files.FileColumns.DATA)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.Files.FileColumns.IS_TRASHED)
        }

        val queryArgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
                putStringArray(
                    ContentResolver.QUERY_ARG_SORT_COLUMNS,
                    arrayOf(MediaStore.Files.FileColumns.DATE_MODIFIED)
                )
                putInt(
                    ContentResolver.QUERY_ARG_SORT_DIRECTION,
                    ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                )
            }
        } else null

        try {
            val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && queryArgs != null) {
                resolver.query(filesUri, projection.toTypedArray(), queryArgs, null)
            } else {
                resolver.query(
                    filesUri,
                    projection.toTypedArray(),
                    null,
                    null,
                    "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                )
            } ?: return

            cursor.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val dateCol = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = c.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                }
                val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    c.getColumnIndex(MediaStore.Files.FileColumns.IS_TRASHED)
                } else -1

                while (c.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    onExamined()
                    try {
                        val path = if (pathCol >= 0) c.getString(pathCol) ?: "" else ""
                        val name = if (nameCol >= 0) c.getString(nameCol) ?: continue else continue
                        if (!isWhatsAppPath(path, name)) continue
                        if (isExcludedOutputPath(path)) continue
                        if (isBackupFileName(name) || name.equals(".nomedia", ignoreCase = true)) {
                            onUnsupportedOrInvalid()
                            continue
                        }

                        val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                        if (size < minBytes) {
                            onUnsupportedOrInvalid()
                            continue
                        }
                        if (!includeThumbnails && isThumbnailFile(name, path)) continue

                        val mime = if (mimeCol >= 0) c.getString(mimeCol) ?: "" else ""
                        val category = classifyWhatsAppMediaFile(mime, name, path)
                        if (category == null) {
                            onUnsupportedOrInvalid()
                            continue
                        }
                        val id = c.getLong(idCol)
                        val dateMod = if (dateCol >= 0) c.getLong(dateCol) else 0L
                        val isTrashed = if (trashedCol >= 0) c.getInt(trashedCol) == 1 else false
                        val ext = name.substringAfterLast('.', "").lowercase()
                        val resolvedMime = mime.ifBlank {
                            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: defaultMimeFor(category)
                        }
                        val contentUri = ContentUris.withAppendedId(filesUri, id)

                        onFound(
                            RecoverableFile(
                                id = "wa_ms_${category.name}_$id",
                                name = name,
                                uriString = contentUri.toString(),
                                category = category,
                                mimeType = resolvedMime,
                                extension = ext,
                                sizeBytes = size,
                                dateModifiedSeconds = dateMod,
                                sourceType = if (isTrashed) FileSourceType.MEDIASTORE_TRASH else FileSourceType.MEDIASTORE,
                                isTrashed = isTrashed,
                                displayPath = path.ifBlank { "WhatsApp" }
                            )
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        onUnsupportedOrInvalid()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            onAccessIssue()
        } catch (_: Exception) {
            onAccessIssue()
        }
    }

    private suspend fun scanSafTreeForWhatsApp(
        treeUri: Uri,
        requireWhatsAppInPath: Boolean,
        minBytes: Long,
        includeThumbnails: Boolean,
        maxDepth: Int,
        onFolderEntered: suspend (String) -> Unit,
        onExamined: suspend () -> Unit,
        onFound: (RecoverableFile) -> Unit,
        onUnsupportedOrInvalid: () -> Unit,
        onAccessIssue: () -> Unit
    ) {
        val treeDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
        if (treeDoc != null && (!treeDoc.exists() || !treeDoc.canRead())) {
            onAccessIssue()
            return
        }

        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (rootDocId != null) {
            traverseSafIterative(
                treeUri = treeUri,
                rootDocId = rootDocId,
                rootLabel = treeUri.lastPathSegment?.substringAfterLast(':')?.ifBlank { "SAF" } ?: "SAF",
                maxDepth = maxDepth,
                requireWhatsAppInPath = requireWhatsAppInPath,
                minBytes = minBytes,
                includeThumbnails = includeThumbnails,
                onFolderEntered = onFolderEntered,
                onExamined = onExamined,
                onFound = onFound,
                onUnsupportedOrInvalid = onUnsupportedOrInvalid,
                onAccessIssue = onAccessIssue
            )
        } else if (treeDoc != null) {
            traverseDocumentFileIterative(
                rootDoc = treeDoc,
                maxDepth = maxDepth,
                requireWhatsAppInPath = requireWhatsAppInPath,
                minBytes = minBytes,
                includeThumbnails = includeThumbnails,
                onFolderEntered = onFolderEntered,
                onExamined = onExamined,
                onFound = onFound,
                onUnsupportedOrInvalid = onUnsupportedOrInvalid,
                onAccessIssue = onAccessIssue
            )
        } else {
            onAccessIssue()
        }
    }

    private data class SafQueueItem(
        val docId: String,
        val path: String,
        val depth: Int
    )

    private suspend fun traverseSafIterative(
        treeUri: Uri,
        rootDocId: String,
        rootLabel: String,
        maxDepth: Int,
        requireWhatsAppInPath: Boolean,
        minBytes: Long,
        includeThumbnails: Boolean,
        onFolderEntered: suspend (String) -> Unit,
        onExamined: suspend () -> Unit,
        onFound: (RecoverableFile) -> Unit,
        onUnsupportedOrInvalid: () -> Unit,
        onAccessIssue: () -> Unit
    ) {
        val queue = ArrayDeque<SafQueueItem>()
        val visitedDocIds = HashSet<String>()
        queue.add(SafQueueItem(rootDocId, rootLabel, 0))
        visitedDocIds.add(rootDocId)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        while (queue.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val node = queue.removeFirst()
            if (node.depth > maxDepth) continue
            onFolderEntered(node.path.substringAfterLast('/'))

            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, node.docId)
            try {
                val cursor = resolver.query(childrenUri, projection, null, null, null)
                if (cursor == null) {
                    onAccessIssue()
                    continue
                }
                cursor.use { c ->
                    val idCol = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (c.moveToNext()) {
                        currentCoroutineContext().ensureActive()
                        try {
                            val childId = c.getString(idCol) ?: continue
                            val name = if (nameCol >= 0) c.getString(nameCol) ?: childId else childId
                            val mime = if (mimeCol >= 0) c.getString(mimeCol) ?: "" else ""
                            val childPath = "${node.path}/$name"

                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                if (isExcludedOutputPath(childPath)) continue
                                if (node.depth + 1 <= maxDepth && visitedDocIds.add(childId)) {
                                    queue.add(SafQueueItem(childId, childPath, node.depth + 1))
                                }
                            } else {
                                onExamined()
                                if (requireWhatsAppInPath && !isWhatsAppPath(childPath, name)) continue
                                if (isExcludedOutputPath(childPath)) continue
                                if (isBackupFileName(name) || name.equals(".nomedia", ignoreCase = true)) {
                                    onUnsupportedOrInvalid()
                                    continue
                                }

                                val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                                if (size < minBytes) {
                                    onUnsupportedOrInvalid()
                                    continue
                                }
                                if (!includeThumbnails && isThumbnailFile(name, childPath)) continue

                                val category = classifyWhatsAppMediaFile(mime, name, childPath)
                                if (category == null) {
                                    onUnsupportedOrInvalid()
                                    continue
                                }
                                val lastModMs = if (modCol >= 0) c.getLong(modCol) else 0L
                                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                                val ext = name.substringAfterLast('.', "").lowercase()

                                onFound(
                                    RecoverableFile(
                                        id = "wa_saf_${docUri.toString().hashCode()}",
                                        name = name,
                                        uriString = docUri.toString(),
                                        category = category,
                                        mimeType = mime.ifBlank { defaultMimeFor(category) },
                                        extension = ext,
                                        sizeBytes = size,
                                        dateModifiedSeconds = lastModMs / 1000L,
                                        sourceType = FileSourceType.SAF_TREE,
                                        isTrashed = false,
                                        displayPath = childPath
                                    )
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            onUnsupportedOrInvalid()
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                onAccessIssue()
            } catch (_: Exception) {
                onAccessIssue()
            }
        }
    }

    private data class DocumentQueueItem(
        val doc: DocumentFile,
        val path: String,
        val depth: Int
    )

    private suspend fun traverseDocumentFileIterative(
        rootDoc: DocumentFile,
        maxDepth: Int,
        requireWhatsAppInPath: Boolean,
        minBytes: Long,
        includeThumbnails: Boolean,
        onFolderEntered: suspend (String) -> Unit,
        onExamined: suspend () -> Unit,
        onFound: (RecoverableFile) -> Unit,
        onUnsupportedOrInvalid: () -> Unit,
        onAccessIssue: () -> Unit
    ) {
        val queue = ArrayDeque<DocumentQueueItem>()
        val visitedUris = HashSet<String>()
        val rootName = rootDoc.name ?: "SAF"
        queue.add(DocumentQueueItem(rootDoc, rootName, 0))
        visitedUris.add(rootDoc.uri.toString())

        while (queue.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val node = queue.removeFirst()
            if (node.depth > maxDepth) continue
            if (!node.doc.canRead()) {
                onAccessIssue()
                continue
            }
            onFolderEntered(node.doc.name ?: "SAF")
            val children = runCatching { node.doc.listFiles() }.getOrNull()
            if (children == null) {
                onAccessIssue()
                continue
            }

            for (child in children) {
                currentCoroutineContext().ensureActive()
                try {
                    val name = child.name ?: continue
                    val childPath = "${node.path}/$name"
                    if (child.isDirectory) {
                        if (isExcludedOutputPath(childPath)) continue
                        if (node.depth + 1 <= maxDepth && visitedUris.add(child.uri.toString())) {
                            queue.add(DocumentQueueItem(child, childPath, node.depth + 1))
                        }
                    } else if (child.isFile) {
                        if (!child.canRead()) {
                            onAccessIssue()
                            continue
                        }
                        onExamined()
                        if (requireWhatsAppInPath && !isWhatsAppPath(childPath, name)) continue
                        if (isExcludedOutputPath(childPath)) continue
                        val size = child.length()
                        if (size < minBytes) {
                            onUnsupportedOrInvalid()
                            continue
                        }
                        if (!includeThumbnails && isThumbnailFile(name, childPath)) continue
                        val mime = child.type ?: ""
                        val category = classifyWhatsAppMediaFile(mime, name, childPath)
                        if (category == null) {
                            onUnsupportedOrInvalid()
                            continue
                        }
                        val ext = name.substringAfterLast('.', "").lowercase()
                        onFound(
                            RecoverableFile(
                                id = "wa_saf_${child.uri.toString().hashCode()}",
                                name = name,
                                uriString = child.uri.toString(),
                                category = category,
                                mimeType = mime.ifBlank { defaultMimeFor(category) },
                                extension = ext,
                                sizeBytes = size,
                                dateModifiedSeconds = child.lastModified() / 1000L,
                                sourceType = FileSourceType.SAF_TREE,
                                isTrashed = false,
                                displayPath = childPath
                            )
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    onUnsupportedOrInvalid()
                }
            }
        }
    }

    private data class FileQueueItem(
        val dir: File,
        val depth: Int
    )

    private suspend fun walkWhatsAppMediaDirIterative(
        rootDir: File,
        maxDepth: Int,
        minBytes: Long,
        includeThumbnails: Boolean,
        onFolderEntered: suspend (String) -> Unit,
        onExamined: suspend () -> Unit,
        onFound: (RecoverableFile) -> Unit,
        onUnsupportedOrInvalid: () -> Unit,
        onAccessIssue: () -> Unit
    ) {
        val queue = ArrayDeque<FileQueueItem>()
        val visitedCanonical = HashSet<String>()
        val rootCanonical = runCatching { rootDir.canonicalPath }.getOrDefault(rootDir.absolutePath)
        queue.add(FileQueueItem(rootDir, 0))
        visitedCanonical.add(rootCanonical)

        while (queue.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val item = queue.removeFirst()
            val dir = item.dir
            if (item.depth > maxDepth || !dir.exists()) continue
            if (!dir.canRead()) {
                onAccessIssue()
                continue
            }
            onFolderEntered(dir.name.ifBlank { "WhatsApp" })

            val children = try {
                dir.listFiles()
            } catch (_: SecurityException) {
                onAccessIssue()
                null
            } catch (_: Exception) {
                onAccessIssue()
                null
            }

            if (children == null) {
                onAccessIssue()
                continue
            }

            for (child in children) {
                currentCoroutineContext().ensureActive()
                try {
                    if (child.isDirectory) {
                        if (isExcludedDirectoryName(child.name)) continue
                        if (child.name.equals("Databases", ignoreCase = true) ||
                            child.name.equals("Backups", ignoreCase = true)
                        ) continue
                        val canonical = runCatching { child.canonicalPath }.getOrDefault(child.absolutePath)
                        if (item.depth + 1 <= maxDepth && visitedCanonical.add(canonical)) {
                            queue.add(FileQueueItem(child, item.depth + 1))
                        }
                    } else if (child.isFile) {
                        if (!child.canRead()) {
                            onAccessIssue()
                            continue
                        }
                        onExamined()
                        if (child.name.equals(".nomedia", ignoreCase = true) || isBackupFileName(child.name)) {
                            onUnsupportedOrInvalid()
                            continue
                        }

                        val size = child.length()
                        if (size < minBytes) {
                            onUnsupportedOrInvalid()
                            continue
                        }
                        if (!includeThumbnails && isThumbnailFile(child.name, child.absolutePath)) continue

                        val ext = child.extension.lowercase()
                        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: ""
                        val category = classifyWhatsAppMediaFile(mime, child.name, child.absolutePath)
                        if (category == null) {
                            onUnsupportedOrInvalid()
                            continue
                        }

                        onFound(
                            RecoverableFile(
                                id = "wa_file_${child.absolutePath.hashCode()}",
                                name = child.name,
                                uriString = Uri.fromFile(child).toString(),
                                category = category,
                                mimeType = mime.ifBlank { defaultMimeFor(category) },
                                extension = ext,
                                sizeBytes = size,
                                dateModifiedSeconds = child.lastModified() / 1000L,
                                sourceType = FileSourceType.APP_CACHE,
                                isTrashed = false,
                                displayPath = child.parentFile?.name?.let { "WhatsApp/$it" } ?: "WhatsApp"
                            )
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: SecurityException) {
                    onAccessIssue()
                } catch (_: Exception) {
                    onUnsupportedOrInvalid()
                }
            }
        }
    }

    private suspend fun walkBackupDirectory(
        dir: File,
        depth: Int,
        maxDepth: Int,
        onFound: (WhatsAppBackupInfo) -> Unit
    ) {
        if (depth > maxDepth || !dir.exists() || !dir.canRead()) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            currentCoroutineContext().ensureActive()
            if (child.isDirectory) {
                if (isExcludedDirectoryName(child.name)) continue
                walkBackupDirectory(child, depth + 1, maxDepth, onFound)
            } else if (child.isFile && child.canRead() && isBackupFileName(child.name)) {
                val uriStr = Uri.fromFile(child).toString()
                onFound(
                    WhatsAppBackupInfo(
                        id = "file_${child.absolutePath.hashCode()}",
                        fileName = child.name,
                        uriString = uriStr,
                        sizeBytes = child.length(),
                        lastModifiedMs = child.lastModified(),
                        encryptionType = detectEncryptionType(child.name),
                        sourceLabel = child.parentFile?.name ?: "WhatsApp Databases",
                        displayPath = child.absolutePath
                    )
                )
            }
        }
    }

    private suspend fun scanSafTreeForBackups(
        treeUri: Uri,
        maxDepth: Int,
        onFound: (WhatsAppBackupInfo) -> Unit,
        onAccessIssue: () -> Unit = {}
    ) {
        val rootDocId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (_: Exception) {
            onAccessIssue()
            return
        }
        traverseSafBackupNode(
            treeUri = treeUri,
            docId = rootDocId,
            pathAccumulator = treeUri.lastPathSegment ?: "SAF",
            depth = 0,
            maxDepth = maxDepth,
            onFound = onFound,
            onAccessIssue = onAccessIssue
        )
    }

    private suspend fun traverseSafBackupNode(
        treeUri: Uri,
        docId: String,
        pathAccumulator: String,
        depth: Int,
        maxDepth: Int,
        onFound: (WhatsAppBackupInfo) -> Unit,
        onAccessIssue: () -> Unit = {}
    ) {
        if (depth > maxDepth) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        try {
            resolver.query(childrenUri, projection, null, null, null)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (c.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val childId = c.getString(idCol)
                    val name = if (nameCol >= 0) c.getString(nameCol) ?: childId else childId
                    val mime = if (mimeCol >= 0) c.getString(mimeCol) ?: "" else ""
                    val childPath = "$pathAccumulator/$name"

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (isExcludedOutputPath(childPath)) continue
                        traverseSafBackupNode(treeUri, childId, childPath, depth + 1, maxDepth, onFound, onAccessIssue)
                    } else if (isBackupFileName(name)) {
                        val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                        val modMs = if (modCol >= 0) c.getLong(modCol) else 0L
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                        onFound(
                            WhatsAppBackupInfo(
                                id = "saf_${docUri.toString().hashCode()}",
                                fileName = name,
                                uriString = docUri.toString(),
                                sizeBytes = size,
                                lastModifiedMs = modMs,
                                encryptionType = detectEncryptionType(name),
                                sourceLabel = "SAF Folder",
                                displayPath = childPath
                            )
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            onAccessIssue()
        } catch (_: Exception) {
        }
    }

    private suspend fun scanMediaStoreForBackups(
        onFound: (WhatsAppBackupInfo) -> Unit,
        onAccessIssue: () -> Unit = {}
    ) {
        val filesUri = MediaStore.Files.getContentUri("external")
        val projection = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Files.FileColumns.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            projection.add(MediaStore.Files.FileColumns.DATA)
        }

        try {
            val cursor = resolver.query(
                filesUri,
                projection.toTypedArray(),
                null,
                null,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            ) ?: return

            cursor.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val dateCol = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                }

                while (c.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val name = if (nameCol >= 0) c.getString(nameCol) ?: continue else continue
                    val path = if (pathCol >= 0) c.getString(pathCol) ?: "" else ""
                    if (isExcludedOutputPath(path)) continue
                    if (!isBackupFileName(name)) continue
                    if (!isWhatsAppPath(path, name) && !name.lowercase().startsWith("msgstore")) continue

                    val id = c.getLong(idCol)
                    val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                    val dateSec = if (dateCol >= 0) c.getLong(dateCol) else 0L
                    val contentUri = ContentUris.withAppendedId(filesUri, id)
                    onFound(
                        WhatsAppBackupInfo(
                            id = "ms_backup_$id",
                            fileName = name,
                            uriString = contentUri.toString(),
                            sizeBytes = size,
                            lastModifiedMs = dateSec * 1000L,
                            encryptionType = detectEncryptionType(name),
                            sourceLabel = "MediaStore",
                            displayPath = path.ifBlank { "WhatsApp/Databases" }
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            onAccessIssue()
        } catch (_: Exception) {
        }
    }

    private fun resolveAccessibleWhatsAppMediaDirs(onUnreadable: () -> Unit = {}): List<File> {
        val candidates = linkedSetOf<File>()
        for (customRoot in customSearchRoots) {
            if (customRoot.exists()) {
                if (customRoot.canRead()) candidates.add(customRoot) else onUnreadable()
            }
        }
        @Suppress("DEPRECATION")
        val extRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        if (extRoot != null && extRoot.exists()) {
            listOf(
                File(extRoot, "WhatsApp/Media"),
                File(extRoot, "Android/media/com.whatsapp/WhatsApp/Media"),
                File(extRoot, "WhatsApp Business/Media"),
                File(extRoot, "Android/media/com.whatsapp.w4b/WhatsApp Business/Media")
            ).forEach { dir ->
                if (dir.exists()) {
                    if (dir.canRead()) candidates.add(dir) else onUnreadable()
                }
            }
        }
        return candidates.toList()
    }

    private fun resolveAccessibleWhatsAppBackupDirs(onUnreadable: () -> Unit = {}): List<File> {
        val candidates = linkedSetOf<File>()
        for (customRoot in customSearchRoots) {
            if (customRoot.exists()) {
                if (customRoot.canRead()) candidates.add(customRoot) else onUnreadable()
            }
        }
        @Suppress("DEPRECATION")
        val extRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        if (extRoot != null && extRoot.exists()) {
            listOf(
                File(extRoot, "WhatsApp/Databases"),
                File(extRoot, "WhatsApp/Backups"),
                File(extRoot, "Android/media/com.whatsapp/WhatsApp/Databases"),
                File(extRoot, "Android/media/com.whatsapp/WhatsApp/Backups"),
                File(extRoot, "WhatsApp Business/Databases"),
                File(extRoot, "WhatsApp Business/Backups"),
                File(extRoot, "Android/media/com.whatsapp.w4b/WhatsApp Business/Databases")
            ).forEach { dir ->
                if (dir.exists()) {
                    if (dir.canRead()) candidates.add(dir) else onUnreadable()
                }
            }
        }
        return candidates.toList()
    }

    private fun isWhatsAppPath(path: String, fileName: String): Boolean {
        val lowerPath = path.lowercase()
        val lowerName = fileName.lowercase()
        return lowerPath.contains("whatsapp") ||
            lowerName.startsWith("img-") && lowerName.contains("-wa") ||
            lowerName.startsWith("vid-") && lowerName.contains("-wa") ||
            lowerName.startsWith("aud-") && lowerName.contains("-wa") ||
            lowerName.startsWith("ptt-") && lowerName.contains("-wa") ||
            lowerName.startsWith("doc-") && lowerName.contains("-wa")
    }

    private fun isExcludedDirectoryName(name: String): Boolean {
        return name.equals("WhatsAppRecovered", ignoreCase = true) ||
            name.equals("Recovered", ignoreCase = true)
    }

    private fun isExcludedOutputPath(path: String): Boolean {
        val segments = path.lowercase().split('/', '\\')
        return segments.any { it == "whatsapprecovered" || it == "recovered" }
    }

    private fun isThumbnailFile(name: String, path: String): Boolean {
        return name.contains("thumb", ignoreCase = true) ||
            path.contains(".thumbnails", ignoreCase = true)
    }

    private fun detectEncryptionType(name: String): WhatsAppEncryptionType {
        val lower = name.lowercase()
        return when {
            lower.contains("crypt15") -> WhatsAppEncryptionType.CRYPT15
            lower.contains("crypt14") -> WhatsAppEncryptionType.CRYPT14
            lower.contains("crypt12") -> WhatsAppEncryptionType.CRYPT12
            lower == "msgstore.db" || lower == "wa.db" || lower.endsWith(".db") || lower.endsWith(".json") ->
                WhatsAppEncryptionType.PLAIN_BACKUP
            lower.endsWith(".bak") || lower.endsWith(".crypt") ||
                Regex(".*\\.crypt([1-9]|10|11)$").matches(lower) -> WhatsAppEncryptionType.UNSUPPORTED
            lower.contains(".crypt") -> WhatsAppEncryptionType.OTHER
            else -> WhatsAppEncryptionType.UNSUPPORTED
        }
    }

    private fun defaultMimeFor(category: RecoveryCategory): String = when (category) {
        RecoveryCategory.PHOTO -> "image/jpeg"
        RecoveryCategory.VIDEO -> "video/mp4"
        RecoveryCategory.AUDIO -> "audio/ogg"
        RecoveryCategory.DOCUMENT -> "application/pdf"
        RecoveryCategory.ALL -> "application/octet-stream"
    }
}
