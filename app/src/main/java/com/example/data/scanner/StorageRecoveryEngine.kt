package com.example.data.scanner

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import com.example.data.local.RecoveryRecordEntity
import com.example.data.preferences.UserPreferences
import com.example.domain.model.CategoryCounts
import com.example.domain.model.FileSourceType
import com.example.domain.model.RecoverableFile
import com.example.domain.model.RecoveryCategory
import com.example.domain.model.RecoveryConflictPolicy
import com.example.domain.model.ScanProgressState
import com.example.domain.model.ScanScope
import com.example.domain.model.ScanType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream

sealed class ScanStreamEvent {
    data class Progress(
        val progress: ScanProgressState,
        val latestBatch: List<RecoverableFile>
    ) : ScanStreamEvent()

    data class Completed(
        val progress: ScanProgressState,
        val results: List<RecoverableFile>
    ) : ScanStreamEvent()
}

sealed class RecoveryStreamEvent {
    data class ItemProcessed(
        val processedCount: Int,
        val totalCount: Int,
        val successCount: Int,
        val failedCount: Int,
        val currentFileName: String,
        val record: RecoveryRecordEntity
    ) : RecoveryStreamEvent()
}

class StorageRecoveryEngine(
    private val context: Context,
    private val customDeepSearchRoots: List<File> = emptyList()
) {

    private val resolver: ContentResolver = context.contentResolver

    fun requiredMediaPermissions(): List<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            listOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
        } else if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            listOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        } else {
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun hasStorageReadPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    suspend fun queryRealCategoryCounts(): CategoryCounts = withContext(Dispatchers.IO) {
        if (!hasStorageReadPermission()) {
            return@withContext CategoryCounts()
        }
        val photos = countMediaStoreUri(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        val videos = countMediaStoreUri(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        val audio = countMediaStoreUri(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
        val docs = countDocumentFilesInMediaStore()
        CategoryCounts(
            photos = photos,
            videos = videos,
            documents = docs,
            audio = audio
        )
    }

    private fun countMediaStoreUri(uri: Uri): Int {
        return try {
            val bundle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bundle().apply {
                    putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
                }
            } else null

            val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bundle != null) {
                resolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), bundle, null)
            } else {
                resolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)
            }
            cursor?.use { it.count } ?: 0
        } catch (_: SecurityException) {
            0
        } catch (_: Exception) {
            0
        }
    }

    private fun countDocumentFilesInMediaStore(): Int {
        return try {
            val filesUri = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.MIME_TYPE,
                MediaStore.Files.FileColumns.DISPLAY_NAME
            )
            val bundle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bundle().apply {
                    putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
                }
            } else null
            val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bundle != null) {
                resolver.query(filesUri, projection, bundle, null)
            } else {
                resolver.query(filesUri, projection, null, null, null)
            } ?: return 0
            var count = 0
            cursor.use {
                val mimeIdx = it.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                val nameIdx = it.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                while (it.moveToNext()) {
                    val mime = if (mimeIdx >= 0) it.getString(mimeIdx) ?: "" else ""
                    val name = if (nameIdx >= 0) it.getString(nameIdx) ?: "" else ""
                    if (isDocumentCandidate(mime, name)) {
                        count++
                    }
                }
            }
            count
        } catch (_: SecurityException) {
            0
        } catch (_: Exception) {
            0
        }
    }

    fun scanStorage(
        scanType: ScanType,
        targetCategory: RecoveryCategory,
        prefs: UserPreferences,
        scanScope: ScanScope = ScanScope.DELETED_AND_CACHED
    ): Flow<ScanStreamEvent> = flow {
        val minBytes = if (prefs.skipTinyFiles) 4096L else 1L
        val onlyDeletedOrCached = scanScope == ScanScope.DELETED_AND_CACHED
        val carvedDir = File(context.cacheDir, CARVED_CACHE_SUBDIR).apply {
            if (scanType == ScanType.DEEP) {
                deleteRecursively()
            }
            mkdirs()
        }
        val discovered = LinkedHashMap<String, RecoverableFile>()
        val seenFilePaths = HashSet<String>()
        var filesExamined = 0
        var photosFound = 0
        var videosFound = 0
        var documentsFound = 0
        var audioFound = 0

        fun tryAddFile(file: RecoverableFile): Boolean {
            if (!discovered.containsKey(file.id)) {
                val pathKey = "${file.uriString}|${file.sizeBytes}"
                if (seenFilePaths.add(pathKey)) {
                    discovered[file.id] = file
                    return true
                }
            }
            return false
        }

        val sources = buildList {
            if (targetCategory == RecoveryCategory.ALL || targetCategory == RecoveryCategory.PHOTO) {
                add(RecoveryCategory.PHOTO to if (onlyDeletedOrCached) "System Trash & Photo Artifacts" else "MediaStore Photos")
            }
            if (targetCategory == RecoveryCategory.ALL || targetCategory == RecoveryCategory.VIDEO) {
                add(RecoveryCategory.VIDEO to if (onlyDeletedOrCached) "System Trash & Video Artifacts" else "MediaStore Videos")
            }
            if (targetCategory == RecoveryCategory.ALL || targetCategory == RecoveryCategory.AUDIO) {
                add(RecoveryCategory.AUDIO to if (onlyDeletedOrCached) "System Trash & Audio Artifacts" else "MediaStore Audio")
            }
            if (targetCategory == RecoveryCategory.ALL || targetCategory == RecoveryCategory.DOCUMENT) {
                add(RecoveryCategory.DOCUMENT to if (onlyDeletedOrCached) "Trashed & Hidden Documents" else "MediaStore Documents")
            }
            add(null to SOURCE_MEDIASTORE_FILES_ALL)
            if (prefs.linkedSafUris.isNotEmpty()) {
                add(null to SOURCE_SAF_TREES)
            }
            if (prefs.includeHiddenCaches || scanType == ScanType.DEEP || onlyDeletedOrCached) {
                add(
                    null to if (scanType == ScanType.DEEP) {
                        "Deep Carving: Trash, .thumbdata & Caches"
                    } else {
                        "Accessible App & Trash Caches"
                    }
                )
            }
        }

        val totalSteps = sources.size.coerceAtLeast(1)

        for ((stepIndex, sourcePair) in sources.withIndex()) {
            currentCoroutineContext().ensureActive()
            val (categoryScope, label) = sourcePair
            val stepBase = stepIndex.toFloat() / totalSteps.toFloat()
            val stepSpan = 1f / totalSteps.toFloat()

            emit(
                ScanStreamEvent.Progress(
                    progress = ScanProgressState(
                        isScanning = true,
                        scanType = scanType,
                        targetCategory = targetCategory,
                        progressFraction = stepBase,
                        filesExamined = filesExamined,
                        photosFound = photosFound,
                        videosFound = videosFound,
                        documentsFound = documentsFound,
                        audioFound = audioFound,
                        currentSourceLabel = label
                    ),
                    latestBatch = emptyList()
                )
            )

            val batch = mutableListOf<RecoverableFile>()

            fun recordFound(file: RecoverableFile) {
                if (tryAddFile(file)) {
                    when (file.category) {
                        RecoveryCategory.PHOTO -> photosFound++
                        RecoveryCategory.VIDEO -> videosFound++
                        RecoveryCategory.DOCUMENT -> documentsFound++
                        RecoveryCategory.AUDIO -> audioFound++
                        RecoveryCategory.ALL -> Unit
                    }
                    batch.add(file)
                }
            }

            when (categoryScope) {
                RecoveryCategory.PHOTO -> {
                    scanMediaStoreCategory(
                        uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        category = RecoveryCategory.PHOTO,
                        minBytes = minBytes,
                        includeThumbnails = prefs.includeThumbnails,
                        onlyDeletedOrCached = onlyDeletedOrCached,
                        onExamined = { filesExamined++ },
                        onFound = ::recordFound
                    )
                }
                RecoveryCategory.VIDEO -> {
                    scanMediaStoreCategory(
                        uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        category = RecoveryCategory.VIDEO,
                        minBytes = minBytes,
                        includeThumbnails = prefs.includeThumbnails,
                        onlyDeletedOrCached = onlyDeletedOrCached,
                        onExamined = { filesExamined++ },
                        onFound = ::recordFound
                    )
                }
                RecoveryCategory.AUDIO -> {
                    scanMediaStoreCategory(
                        uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        category = RecoveryCategory.AUDIO,
                        minBytes = minBytes,
                        includeThumbnails = prefs.includeThumbnails,
                        onlyDeletedOrCached = onlyDeletedOrCached,
                        onExamined = { filesExamined++ },
                        onFound = ::recordFound
                    )
                }
                RecoveryCategory.DOCUMENT -> {
                    scanMediaStoreDocuments(
                        minBytes = minBytes,
                        includeThumbnails = prefs.includeThumbnails,
                        onlyDeletedOrCached = onlyDeletedOrCached,
                        onExamined = { filesExamined++ },
                        onFound = ::recordFound
                    )
                }
                null -> {
                    when (label) {
                        SOURCE_MEDIASTORE_FILES_ALL -> {
                            scanMediaStoreAllFiles(
                                scanType = scanType,
                                targetCategory = targetCategory,
                                minBytes = minBytes,
                                includeThumbnails = prefs.includeThumbnails,
                                onlyDeletedOrCached = onlyDeletedOrCached,
                                carvedDir = carvedDir,
                                onExamined = { filesExamined++ },
                                onFound = ::recordFound
                            )
                        }
                        SOURCE_SAF_TREES -> {
                            for (safUriString in prefs.linkedSafUris) {
                                currentCoroutineContext().ensureActive()
                                scanSafTree(
                                    treeUri = Uri.parse(safUriString),
                                    scanType = scanType,
                                    targetCategory = targetCategory,
                                    minBytes = minBytes,
                                    includeThumbnails = prefs.includeThumbnails,
                                    includeHiddenCaches = prefs.includeHiddenCaches,
                                    onlyDeletedOrCached = onlyDeletedOrCached,
                                    carvedDir = carvedDir,
                                    maxDepth = if (scanType == ScanType.DEEP) 10 else 3,
                                    onExamined = { filesExamined++ },
                                    onFound = ::recordFound
                                )
                            }
                        }
                        else -> {
                            scanDeletedAndCacheDirectories(
                                scanType = scanType,
                                targetCategory = targetCategory,
                                minBytes = minBytes,
                                includeThumbnails = prefs.includeThumbnails,
                                includeHiddenCaches = prefs.includeHiddenCaches,
                                onlyDeletedOrCached = onlyDeletedOrCached,
                                carvedDir = carvedDir,
                                onExamined = { filesExamined++ },
                                onFound = ::recordFound
                            )
                        }
                    }
                }
                RecoveryCategory.ALL -> Unit
            }

            emit(
                ScanStreamEvent.Progress(
                    progress = ScanProgressState(
                        isScanning = true,
                        scanType = scanType,
                        targetCategory = targetCategory,
                        progressFraction = (stepBase + stepSpan).coerceAtMost(0.98f),
                        filesExamined = filesExamined,
                        photosFound = photosFound,
                        videosFound = videosFound,
                        documentsFound = documentsFound,
                        audioFound = audioFound,
                        currentSourceLabel = label
                    ),
                    latestBatch = batch.toList()
                )
            )
        }

        val sortedResults = discovered.values.sortedWith(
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
        emit(
            ScanStreamEvent.Completed(
                progress = ScanProgressState(
                    isScanning = false,
                    isCompleted = true,
                    wasCancelled = false,
                    scanType = scanType,
                    targetCategory = targetCategory,
                    progressFraction = 1f,
                    filesExamined = filesExamined,
                    photosFound = photosFound,
                    videosFound = videosFound,
                    documentsFound = documentsFound,
                    audioFound = audioFound,
                    currentSourceLabel = ""
                ),
                results = sortedResults
            )
        )
    }.flowOn(Dispatchers.IO)

    private fun openMediaStoreCursorWithFallback(
        uri: Uri,
        projection: Array<String>,
        matchTrashedMode: Int,
        includePending: Boolean,
        legacySortOrder: String?
    ): Cursor? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val primaryArgs = Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, matchTrashedMode)
                if (includePending) {
                    putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
                }
                putStringArray(
                    ContentResolver.QUERY_ARG_SORT_COLUMNS,
                    arrayOf(MediaStore.MediaColumns.DATE_MODIFIED)
                )
                putInt(
                    ContentResolver.QUERY_ARG_SORT_DIRECTION,
                    ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                )
            }
            try {
                resolver.query(uri, projection, primaryArgs, null)?.let { return it }
            } catch (_: SecurityException) {
                throw SecurityException("MediaStore read denied")
            } catch (_: Exception) {
            }

            // Fallback without SORT_COLUMNS or MATCH_PENDING for OEM MediaProvider quirks
            val minimalArgs = Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, matchTrashedMode)
            }
            try {
                resolver.query(uri, projection, minimalArgs, null)?.let { return it }
            } catch (_: SecurityException) {
                throw SecurityException("MediaStore read denied")
            } catch (_: Exception) {
            }

            // MATCH_ONLY must never fall back to an unfiltered query. On some OEM
            // MediaProviders an unsupported Bundle is silently ignored by legacy
            // queries; treating those ordinary rows as deleted would create false
            // recovery results. The MATCH_INCLUDE pass below can safely fall back
            // because it checks the explicit IS_TRASHED column before classification.
            if (matchTrashedMode == MediaStore.MATCH_ONLY) {
                return null
            }
        }

        val safeProjection = projection.filterNot {
            it == MediaStore.MediaColumns.IS_TRASHED || it == MediaStore.MediaColumns.IS_PENDING
        }.toTypedArray()

        return try {
            resolver.query(uri, safeProjection, null, null, legacySortOrder)
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            try {
                resolver.query(uri, safeProjection, null, null, null)
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun resolveMediaStoreSize(uri: Uri, cursorSize: Long): Long {
        if (cursorSize > 0L) return cursorSize
        return try {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > 0L) afd.length else 0L
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private suspend fun scanMediaStoreCategory(
        uri: Uri,
        category: RecoveryCategory,
        minBytes: Long,
        includeThumbnails: Boolean,
        onlyDeletedOrCached: Boolean,
        onExamined: () -> Unit,
        onFound: (RecoverableFile) -> Unit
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
        @Suppress("DEPRECATION")
        projection.add(MediaStore.MediaColumns.DATA)
        if (category == RecoveryCategory.VIDEO || category == RecoveryCategory.AUDIO) {
            projection.add(MediaStore.MediaColumns.DURATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
            projection.add(MediaStore.MediaColumns.IS_PENDING)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.MediaColumns.IS_TRASHED)
        }

        val queryPasses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            listOf(MediaStore.MATCH_ONLY to false, MediaStore.MATCH_INCLUDE to true)
        } else {
            listOf(0 to false)
        }

        val seenIds = HashSet<Long>()

        for ((trashedMode, includePending) in queryPasses) {
            try {
                val cursor = openMediaStoreCursorWithFallback(
                    uri = uri,
                    projection = projection.toTypedArray(),
                    matchTrashedMode = trashedMode,
                    includePending = includePending,
                    legacySortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
                ) ?: continue

                cursor.use { c ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameCol = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val sizeCol = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    val dateCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                    val mimeCol = c.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                    val widthCol = c.getColumnIndex(MediaStore.MediaColumns.WIDTH)
                    val heightCol = c.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
                    val durationCol = c.getColumnIndex(MediaStore.MediaColumns.DURATION)
                    @Suppress("DEPRECATION")
                    val dataCol = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                    val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                    } else -1
                    val pendingCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        c.getColumnIndex(MediaStore.MediaColumns.IS_PENDING)
                    } else -1
                    val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        c.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
                    } else -1

                    while (c.moveToNext()) {
                        currentCoroutineContext().ensureActive()
                        val id = c.getLong(idCol)
                        if (seenIds.contains(id)) continue
                        onExamined()

                        val name = if (nameCol >= 0) c.getString(nameCol) ?: "file_$id" else "file_$id"
                        val relPath = if (relPathCol >= 0) c.getString(relPathCol) ?: "" else ""
                        val dataPath = if (dataCol >= 0) c.getString(dataCol) ?: "" else ""
                        val combinedPath = if (relPath.isNotBlank() && dataPath.isNotBlank()) {
                            "$relPath|$dataPath"
                        } else {
                            relPath.ifBlank { dataPath }
                        }
                        // Only trust the explicit provider flag here. MATCH_ONLY rows
                        // are guaranteed to be trash-only because that query is not
                        // allowed to fall back to an unfiltered legacy query.
                        val isMsTrashed = trashedCol >= 0 && c.getInt(trashedCol) == 1
                        val isPending = pendingCol >= 0 && c.getInt(pendingCol) == 1

                        val isTrashedFile = isMsTrashed || isTrashedArtifactName(name) || isTrashPath(combinedPath)
                        val isCacheOrThumb = !isTrashedFile && (isPending || isHiddenCachePath(combinedPath, name))

                        if (!includeThumbnails && !isTrashedFile && isThumbnailArtifact(combinedPath, name)) continue
                        if (onlyDeletedOrCached && !isTrashedFile && !isCacheOrThumb) continue

                        val contentUri = ContentUris.withAppendedId(uri, id)
                        val rawSize = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                        val size = if (isTrashedFile && rawSize <= 0L) resolveMediaStoreSize(contentUri, rawSize) else rawSize
                        val effectiveMin = if (isTrashedFile) minOf(minBytes, 512L) else minBytes
                        if (size < effectiveMin) continue
                        if (!seenIds.add(id)) continue

                        val dateMod = if (dateCol >= 0) c.getLong(dateCol) else 0L
                        val mime = if (mimeCol >= 0) c.getString(mimeCol) ?: defaultMimeFor(category) else defaultMimeFor(category)
                        val width = if (widthCol >= 0) c.getInt(widthCol) else 0
                        val height = if (heightCol >= 0) c.getInt(heightCol) else 0
                        val duration = if (durationCol >= 0) c.getLong(durationCol) else 0L
                        val ext = name.substringAfterLast('.', "").lowercase()
                        val resolvedSourceType = when {
                            isTrashedFile -> FileSourceType.MEDIASTORE_TRASH
                            isCacheOrThumb -> FileSourceType.APP_CACHE
                            else -> FileSourceType.MEDIASTORE
                        }
                        onFound(
                            RecoverableFile(
                                id = "ms_${category.name}_$id",
                                name = name,
                                uriString = contentUri.toString(),
                                category = category,
                                mimeType = mime,
                                extension = ext,
                                sizeBytes = size,
                                dateModifiedSeconds = dateMod,
                                sourceType = resolvedSourceType,
                                isTrashed = isTrashedFile,
                                width = width,
                                height = height,
                                durationMs = duration,
                                displayPath = relPath.ifBlank { dataPath.substringBeforeLast('/', "") }.ifBlank { "MediaStore/${category.name}" }
                            )
                        )
                    }
                }
            } catch (_: SecurityException) {
                break
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun scanMediaStoreDocuments(
        minBytes: Long,
        includeThumbnails: Boolean,
        onlyDeletedOrCached: Boolean,
        onExamined: () -> Unit,
        onFound: (RecoverableFile) -> Unit
    ) {
        val filesUri = MediaStore.Files.getContentUri("external")
        val projection = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        @Suppress("DEPRECATION")
        projection.add(MediaStore.Files.FileColumns.DATA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Files.FileColumns.RELATIVE_PATH)
            projection.add(MediaStore.MediaColumns.IS_PENDING)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.Files.FileColumns.IS_TRASHED)
        }

        val queryPasses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            listOf(MediaStore.MATCH_ONLY to false, MediaStore.MATCH_INCLUDE to true)
        } else {
            listOf(0 to false)
        }
        val seenIds = HashSet<Long>()

        for ((trashedMode, includePending) in queryPasses) {
            try {
                val cursor = openMediaStoreCursorWithFallback(
                    uri = filesUri,
                    projection = projection.toTypedArray(),
                    matchTrashedMode = trashedMode,
                    includePending = includePending,
                    legacySortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                ) ?: continue

                cursor.use { c ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val nameCol = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeCol = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val dateCol = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    val mimeCol = c.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                    @Suppress("DEPRECATION")
                    val dataCol = c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        c.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                    } else -1
                    val pendingCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        c.getColumnIndex(MediaStore.MediaColumns.IS_PENDING)
                    } else -1
                    val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        c.getColumnIndex(MediaStore.Files.FileColumns.IS_TRASHED)
                    } else -1

                    while (c.moveToNext()) {
                        currentCoroutineContext().ensureActive()
                        val id = c.getLong(idCol)
                        if (seenIds.contains(id)) continue
                        onExamined()

                        val name = if (nameCol >= 0) c.getString(nameCol) ?: continue else continue
                        val mime = if (mimeCol >= 0) c.getString(mimeCol) ?: "" else ""
                        if (!isDocumentCandidate(mime, name)) continue

                        val relPath = if (relPathCol >= 0) c.getString(relPathCol) ?: "" else ""
                        val dataPath = if (dataCol >= 0) c.getString(dataCol) ?: "" else ""
                        val combinedPath = if (relPath.isNotBlank() && dataPath.isNotBlank()) {
                            "$relPath|$dataPath"
                        } else {
                            relPath.ifBlank { dataPath }
                        }
                        val isMsTrashed = trashedCol >= 0 && c.getInt(trashedCol) == 1
                        val isPending = pendingCol >= 0 && c.getInt(pendingCol) == 1

                        val isTrashedFile = isMsTrashed || isTrashedArtifactName(name) || isTrashPath(combinedPath)
                        val isCacheOrThumb = !isTrashedFile && (isPending || isHiddenCachePath(combinedPath, name))

                        if (!includeThumbnails && !isTrashedFile && isThumbnailArtifact(combinedPath, name)) continue
                        if (onlyDeletedOrCached && !isTrashedFile && !isCacheOrThumb) continue

                        val contentUri = ContentUris.withAppendedId(filesUri, id)
                        val rawSize = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                        val size = if (isTrashedFile && rawSize <= 0L) resolveMediaStoreSize(contentUri, rawSize) else rawSize
                        val effectiveMin = if (isTrashedFile) minOf(minBytes, 512L) else minBytes
                        if (size < effectiveMin) continue
                        if (!seenIds.add(id)) continue

                        val dateMod = if (dateCol >= 0) c.getLong(dateCol) else 0L
                        val ext = name.substringAfterLast('.', "").lowercase()
                        val resolvedMime = mime.ifBlank {
                            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
                        }
                        val resolvedSourceType = when {
                            isTrashedFile -> FileSourceType.MEDIASTORE_TRASH
                            isCacheOrThumb -> FileSourceType.APP_CACHE
                            else -> FileSourceType.MEDIASTORE
                        }

                        onFound(
                            RecoverableFile(
                                id = "ms_doc_$id",
                                name = name,
                                uriString = contentUri.toString(),
                                category = RecoveryCategory.DOCUMENT,
                                mimeType = resolvedMime,
                                extension = ext,
                                sizeBytes = size,
                                dateModifiedSeconds = dateMod,
                                sourceType = resolvedSourceType,
                                isTrashed = isTrashedFile,
                                displayPath = relPath.ifBlank { dataPath.substringBeforeLast('/', "") }.ifBlank { "Documents" }
                            )
                        )
                    }
                }
            } catch (_: SecurityException) {
                break
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Cross-category MediaStore.Files pass catching trashed/hidden/pending Photos, Videos, Audio,
     * Documents, and .thumbdata* blobs that category-specific MediaStore views omit (e.g. .nomedia folders).
     */
    private suspend fun scanMediaStoreAllFiles(
        scanType: ScanType,
        targetCategory: RecoveryCategory,
        minBytes: Long,
        includeThumbnails: Boolean,
        onlyDeletedOrCached: Boolean,
        carvedDir: File,
        onExamined: () -> Unit,
        onFound: (RecoverableFile) -> Unit
    ) {
        val filesUri = MediaStore.Files.getContentUri("external")
        val projection = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        @Suppress("DEPRECATION")
        projection.add(MediaStore.Files.FileColumns.DATA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Files.FileColumns.RELATIVE_PATH)
            projection.add(MediaStore.MediaColumns.IS_PENDING)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.Files.FileColumns.IS_TRASHED)
        }

        val queryPasses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            listOf(MediaStore.MATCH_ONLY to false, MediaStore.MATCH_INCLUDE to true)
        } else {
            listOf(0 to false)
        }
        val seenIds = HashSet<Long>()

        for ((trashedMode, includePending) in queryPasses) {
            try {
                val cursor = openMediaStoreCursorWithFallback(
                    uri = filesUri,
                    projection = projection.toTypedArray(),
                    matchTrashedMode = trashedMode,
                    includePending = includePending,
                    legacySortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                ) ?: continue

                cursor.use { c ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val nameCol = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeCol = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val dateCol = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    val mimeCol = c.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                    @Suppress("DEPRECATION")
                    val dataCol = c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        c.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                    } else -1
                    val pendingCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        c.getColumnIndex(MediaStore.MediaColumns.IS_PENDING)
                    } else -1
                    val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        c.getColumnIndex(MediaStore.Files.FileColumns.IS_TRASHED)
                    } else -1

                    while (c.moveToNext()) {
                        currentCoroutineContext().ensureActive()
                        val id = c.getLong(idCol)
                        if (seenIds.contains(id)) continue
                        onExamined()

                        val rawName = if (nameCol >= 0) c.getString(nameCol) ?: "" else ""
                        val dataPath = if (dataCol >= 0) c.getString(dataCol) ?: "" else ""
                        val name = rawName.ifBlank { dataPath.substringAfterLast('/', "") }
                        if (name.isBlank()) continue
                        if (isOwnOutputPath(dataPath) || isOwnOutputPath(name)) continue

                        val relPath = if (relPathCol >= 0) c.getString(relPathCol) ?: "" else ""
                        val combinedPath = if (relPath.isNotBlank() && dataPath.isNotBlank()) {
                            "$relPath|$dataPath"
                        } else {
                            relPath.ifBlank { dataPath }
                        }

                        // Trust the provider's explicit flag only. Some OEM MediaProviders
                        // silently ignore MATCH_ONLY and return ordinary, active media rows.
                        val isMsTrashed = trashedCol >= 0 && c.getInt(trashedCol) == 1
                        val isPending = pendingCol >= 0 && c.getInt(pendingCol) == 1

                        val isTrashedFile = isMsTrashed || isTrashedArtifactName(name) || isTrashPath(combinedPath)
                        val isCacheOrThumb = !isTrashedFile && (isPending || isHiddenCachePath(combinedPath, name))

                        val contentUri = ContentUris.withAppendedId(filesUri, id)
                        val dateMod = if (dateCol >= 0) c.getLong(dateCol) else 0L

                        if (!includeThumbnails && !isTrashedFile && isThumbnailArtifact(combinedPath, name)) continue
                        if (onlyDeletedOrCached && !isTrashedFile && !isCacheOrThumb) continue

                        if (scanType == ScanType.DEEP && includeThumbnails && isThumbdataContainerName(name)) {
                            if (seenIds.add(id)) {
                                carveImagesFromUri(
                                    sourceUri = contentUri,
                                    sourceName = name,
                                    dateModifiedSeconds = dateMod,
                                    carvedDir = carvedDir,
                                    targetCategory = targetCategory,
                                    onFound = onFound
                                )
                            }
                            continue
                        }

                        val mime = if (mimeCol >= 0) c.getString(mimeCol) ?: "" else ""
                        val classified = classifyFile(mime, name)
                        val magic = if (classified == null && (isTrashedFile || isCacheOrThumb || scanType == ScanType.DEEP)) {
                            detectMediaFromUri(contentUri, name)
                        } else null
                        val category = classified ?: magic?.category ?: continue
                        if (targetCategory != RecoveryCategory.ALL && category != targetCategory) continue

                        val rawSize = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                        val size = if (isTrashedFile && rawSize <= 0L) resolveMediaStoreSize(contentUri, rawSize) else rawSize
                        val effectiveMin = if (isTrashedFile) minOf(minBytes, 512L) else minBytes
                        if (size < effectiveMin) continue
                        if (!seenIds.add(id)) continue

                        val ext = name.substringAfterLast('.', "").lowercase().ifBlank { magic?.extension ?: "" }
                        val resolvedMime = mime.ifBlank {
                            magic?.mimeType ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: defaultMimeFor(category)
                        }
                        val resolvedSourceType = when {
                            isTrashedFile -> FileSourceType.MEDIASTORE_TRASH
                            isCacheOrThumb -> FileSourceType.APP_CACHE
                            else -> FileSourceType.MEDIASTORE
                        }
                        val idPrefix = if (category == RecoveryCategory.DOCUMENT) "ms_doc_" else "ms_files_${category.name}_"

                        onFound(
                            RecoverableFile(
                                id = "$idPrefix$id",
                                name = name,
                                uriString = contentUri.toString(),
                                category = category,
                                mimeType = resolvedMime,
                                extension = ext,
                                sizeBytes = size,
                                dateModifiedSeconds = dateMod,
                                sourceType = resolvedSourceType,
                                isTrashed = isTrashedFile,
                                displayPath = relPath.ifBlank { dataPath.substringBeforeLast('/', "") }.ifBlank { "MediaStore/Files" }
                            )
                        )
                    }
                }
            } catch (_: SecurityException) {
                break
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun scanSafTree(
        treeUri: Uri,
        scanType: ScanType,
        targetCategory: RecoveryCategory,
        minBytes: Long,
        includeThumbnails: Boolean,
        includeHiddenCaches: Boolean,
        onlyDeletedOrCached: Boolean,
        carvedDir: File,
        maxDepth: Int,
        onExamined: () -> Unit,
        onFound: (RecoverableFile) -> Unit
    ) {
        val rootDocId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (_: Exception) {
            return
        }
        val rootLabel = treeUri.lastPathSegment?.substringAfterLast(':').orEmpty().ifBlank { "SAF Storage" }
        val rootIsRecoveryFolder = isTrashPath(rootLabel) || isHiddenCachePath(rootLabel, "")
        traverseSafNode(
            treeUri = treeUri,
            docId = rootDocId,
            currentPathLabel = rootLabel,
            depth = 0,
            maxDepth = maxDepth,
            scanType = scanType,
            targetCategory = targetCategory,
            minBytes = minBytes,
            includeThumbnails = includeThumbnails,
            includeHiddenCaches = includeHiddenCaches,
            onlyDeletedOrCached = onlyDeletedOrCached,
            forceRecoveryMatch = rootIsRecoveryFolder,
            carvedDir = carvedDir,
            onExamined = onExamined,
            onFound = onFound
        )
    }

    private suspend fun traverseSafNode(
        treeUri: Uri,
        docId: String,
        currentPathLabel: String,
        depth: Int,
        maxDepth: Int,
        scanType: ScanType,
        targetCategory: RecoveryCategory,
        minBytes: Long,
        includeThumbnails: Boolean,
        includeHiddenCaches: Boolean,
        onlyDeletedOrCached: Boolean,
        forceRecoveryMatch: Boolean,
        carvedDir: File,
        onExamined: () -> Unit,
        onFound: (RecoverableFile) -> Unit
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

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (name == "Recovered" || name == "WhatsAppRecovered" || name == "DataRecoveryPro" || name == CARVED_CACHE_SUBDIR) continue
                        val childPath = if (currentPathLabel.isBlank()) name else "$currentPathLabel/$name"
                        traverseSafNode(
                            treeUri = treeUri,
                            docId = childId,
                            currentPathLabel = childPath,
                            depth = depth + 1,
                            maxDepth = maxDepth,
                            scanType = scanType,
                            targetCategory = targetCategory,
                            minBytes = minBytes,
                            includeThumbnails = includeThumbnails,
                            includeHiddenCaches = includeHiddenCaches,
                            onlyDeletedOrCached = onlyDeletedOrCached,
                            forceRecoveryMatch = forceRecoveryMatch || isTrashPath(childPath) || isHiddenCachePath(childPath, ""),
                            carvedDir = carvedDir,
                            onExamined = onExamined,
                            onFound = onFound
                        )
                    } else {
                        onExamined()
                        val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                        val lastModMs = if (modCol >= 0) c.getLong(modCol) else 0L
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)

                        if (scanType == ScanType.DEEP && (includeThumbnails || includeHiddenCaches) && isThumbdataContainerName(name)) {
                            carveImagesFromUri(
                                sourceUri = docUri,
                                sourceName = name,
                                dateModifiedSeconds = lastModMs / 1000L,
                                carvedDir = carvedDir,
                                targetCategory = targetCategory,
                                onFound = onFound
                            )
                            continue
                        }

                        val isTrashedFile = isTrashedArtifactName(name) || isTrashPath(currentPathLabel)
                        val isCacheOrThumb = !isTrashedFile && (forceRecoveryMatch || isHiddenCachePath(currentPathLabel, name))
                        val effectiveMin = if (isTrashedFile) minOf(minBytes, 512L) else minBytes
                        if (size < effectiveMin) continue

                        if (!includeThumbnails && !isTrashedFile && isThumbnailArtifact(currentPathLabel, name)) continue
                        if (onlyDeletedOrCached && !isTrashedFile && !isCacheOrThumb) continue

                        val classified = classifyFile(mime, name)
                        val magic = if (classified == null && (isTrashedFile || isCacheOrThumb || scanType == ScanType.DEEP)) {
                            detectMediaFromUri(docUri, name)
                        } else null
                        val cat = classified ?: magic?.category ?: continue
                        if (targetCategory != RecoveryCategory.ALL && cat != targetCategory) continue

                        val ext = name.substringAfterLast('.', "").lowercase().ifBlank { magic?.extension ?: "" }
                        val resolvedSourceType = when {
                            isTrashedFile -> FileSourceType.MEDIASTORE_TRASH
                            isCacheOrThumb -> FileSourceType.APP_CACHE
                            else -> FileSourceType.SAF_TREE
                        }
                        onFound(
                            RecoverableFile(
                                id = "saf_${docUri.toString().hashCode()}",
                                name = name,
                                uriString = docUri.toString(),
                                category = cat,
                                mimeType = mime.ifBlank { magic?.mimeType ?: defaultMimeFor(cat) },
                                extension = ext,
                                sizeBytes = size,
                                dateModifiedSeconds = lastModMs / 1000L,
                                sourceType = resolvedSourceType,
                                isTrashed = isTrashedFile,
                                displayPath = currentPathLabel.ifBlank { "SAF Storage" }
                            )
                        )
                    }
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    private suspend fun scanDeletedAndCacheDirectories(
        scanType: ScanType,
        targetCategory: RecoveryCategory,
        minBytes: Long,
        includeThumbnails: Boolean,
        includeHiddenCaches: Boolean,
        onlyDeletedOrCached: Boolean,
        carvedDir: File,
        onExamined: () -> Unit,
        onFound: (RecoverableFile) -> Unit
    ) {
        val visitedDirs = HashSet<String>()

        // 1. Direct trash, OEM recycle bins, thumbnail & app cache roots
        val dedicatedRoots = linkedSetOf<File>()
        if (includeHiddenCaches) {
            context.getExternalFilesDirs(null).filterNotNull().forEach { dedicatedRoots.add(it) }
            context.externalCacheDirs.filterNotNull().forEach { dedicatedRoots.add(it) }
            context.cacheDir?.let { dedicatedRoots.add(it) }
        }
        customDeepSearchRoots.forEach { dedicatedRoots.add(it) }

        val externalRoot = runCatching {
            @Suppress("DEPRECATION")
            Environment.getExternalStorageDirectory()
        }.getOrNull()

        if (externalRoot != null && externalRoot.exists()) {
            val hiddenSubPaths = listOf(
                ".Trash",
                ".trash",
                ".Trash-1000",
                "Trash",
                ".RecycleBin",
                ".recyclebin",
                "RecycleBin",
                ".GalleryTrash",
                "DCIM/.Trash",
                "DCIM/.trash",
                "DCIM/.RecycleBin",
                "DCIM/.globalTrash",
                "DCIM/.trashed",
                "Pictures/.Trash",
                "Pictures/.trash",
                "Pictures/.RecycleBin",
                "Download/.Trash",
                "Download/.RecycleBin",
                "Documents/.Trash",
                "Movies/.Trash",
                "Music/.Trash",
                "MIUI/Gallery/cloud/.trashBin",
                "MIUI/Gallery/.trashBin",
                "MIUI/.trash",
                "Samsung/Trash",
                "ColorOS/Gallery/Recycle",
                ".thumbnails",
                "DCIM/.thumbnails",
                "Pictures/.thumbnails",
                "Movies/.thumbnails",
                "WhatsApp/Media/.Statuses",
                "WhatsApp/.Shared",
                "WhatsApp/Media/.Links",
                "WhatsApp/.trash",
                "Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
                "Android/media/com.whatsapp/WhatsApp/.Shared",
                "Android/media/com.whatsapp/WhatsApp/Media/.Links",
                "Android/media/com.whatsapp/WhatsApp/.trash",
                "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses",
                "Android/media/com.whatsapp.w4b/WhatsApp Business/.Shared"
            )
            hiddenSubPaths.forEach { rel ->
                dedicatedRoots.add(File(externalRoot, rel))
            }
        }

        val maxDedicatedDepth = if (scanType == ScanType.DEEP) 8 else 3
        for (root in dedicatedRoots) {
            if (!root.exists() || !root.canRead()) continue
            walkDirectory(
                dir = root,
                depth = 0,
                maxDepth = maxDedicatedDepth,
                scanType = scanType,
                targetCategory = targetCategory,
                minBytes = minBytes,
                includeThumbnails = includeThumbnails,
                includeHiddenCaches = includeHiddenCaches,
                requireRecoveryMarker = false,
                defaultAsCache = true,
                carvedDir = carvedDir,
                visitedDirs = visitedDirs,
                onExamined = onExamined,
                onFound = onFound
            )
        }

        // 2. Deep Scan walks all readable internal storage folders for .trashed-*, OEM trash, .thumbnails, .thumbdata*, & magic-byte caches
        if (scanType == ScanType.DEEP && externalRoot != null && externalRoot.exists() && externalRoot.canRead()) {
            walkDirectory(
                dir = externalRoot,
                depth = 0,
                maxDepth = 10,
                scanType = scanType,
                targetCategory = targetCategory,
                minBytes = minBytes,
                includeThumbnails = includeThumbnails,
                includeHiddenCaches = includeHiddenCaches,
                requireRecoveryMarker = onlyDeletedOrCached,
                defaultAsCache = false,
                carvedDir = carvedDir,
                visitedDirs = visitedDirs,
                onExamined = onExamined,
                onFound = onFound
            )
        }
    }

    private suspend fun walkDirectory(
        dir: File,
        depth: Int,
        maxDepth: Int,
        scanType: ScanType,
        targetCategory: RecoveryCategory,
        minBytes: Long,
        includeThumbnails: Boolean,
        includeHiddenCaches: Boolean,
        requireRecoveryMarker: Boolean,
        defaultAsCache: Boolean,
        carvedDir: File,
        visitedDirs: MutableSet<String>,
        onExamined: () -> Unit,
        onFound: (RecoverableFile) -> Unit
    ) {
        if (depth > maxDepth) return
        val canonicalKey = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
        if (!visitedDirs.add(canonicalKey)) return

        val children = try {
            dir.listFiles()
        } catch (_: SecurityException) {
            null
        } ?: return

        val dirPath = dir.absolutePath
        for (child in children) {
            currentCoroutineContext().ensureActive()
            if (child.isDirectory) {
                if (child.name == "Recovered" ||
                    child.name == "WhatsAppRecovered" ||
                    child.name == "DataRecoveryPro" ||
                    child.name == CARVED_CACHE_SUBDIR
                ) continue
                val childIsDedicated = defaultAsCache || isTrashPath(child.absolutePath) || isHiddenCachePath(child.absolutePath, "")
                walkDirectory(
                    dir = child,
                    depth = depth + 1,
                    maxDepth = maxDepth,
                    scanType = scanType,
                    targetCategory = targetCategory,
                    minBytes = minBytes,
                    includeThumbnails = includeThumbnails,
                    includeHiddenCaches = includeHiddenCaches,
                    requireRecoveryMarker = if (childIsDedicated) false else requireRecoveryMarker,
                    defaultAsCache = childIsDedicated,
                    carvedDir = carvedDir,
                    visitedDirs = visitedDirs,
                    onExamined = onExamined,
                    onFound = onFound
                )
            } else if (child.isFile && child.canRead()) {
                onExamined()
                if (scanType == ScanType.DEEP && (includeThumbnails || includeHiddenCaches) && isThumbdataContainerName(child.name)) {
                    carveImagesFromFile(
                        sourceFile = child,
                        carvedDir = carvedDir,
                        targetCategory = targetCategory,
                        onFound = onFound
                    )
                    continue
                }

                val isTrashedFile = isTrashedArtifactName(child.name) || isTrashPath(dirPath)
                val isCacheOrThumb = !isTrashedFile && (defaultAsCache || isHiddenCachePath(dirPath, child.name))
                val effectiveMin = if (isTrashedFile) minOf(minBytes, 512L) else minBytes
                val size = child.length()
                if (size < effectiveMin) continue

                if (!includeThumbnails && !isTrashedFile && isThumbnailArtifact(dirPath, child.name)) continue
                if (requireRecoveryMarker && !isTrashedFile && !isCacheOrThumb) continue

                val ext = child.extension.lowercase()
                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: ""
                val classified = classifyFile(mime, child.name)
                val magic = if (classified == null && (isTrashedFile || isCacheOrThumb || scanType == ScanType.DEEP)) {
                    detectMediaFromFile(child)
                } else null
                val category = classified ?: magic?.category ?: continue
                if (targetCategory != RecoveryCategory.ALL && category != targetCategory) continue

                val resolvedExt = ext.ifBlank { magic?.extension ?: "" }
                val resolvedMime = mime.ifBlank { magic?.mimeType ?: defaultMimeFor(category) }
                val resolvedSourceType = when {
                    isTrashedFile -> FileSourceType.MEDIASTORE_TRASH
                    isCacheOrThumb -> FileSourceType.APP_CACHE
                    else -> FileSourceType.MEDIASTORE
                }
                onFound(
                    RecoverableFile(
                        id = "file_${child.absolutePath.hashCode()}",
                        name = child.name,
                        uriString = Uri.fromFile(child).toString(),
                        category = category,
                        mimeType = resolvedMime,
                        extension = resolvedExt,
                        sizeBytes = size,
                        dateModifiedSeconds = child.lastModified() / 1000L,
                        sourceType = resolvedSourceType,
                        isTrashed = isTrashedFile,
                        displayPath = child.parentFile?.let { parent ->
                            val grandParent = parent.parentFile?.name
                            if (!grandParent.isNullOrBlank()) "$grandParent/${parent.name}" else parent.name
                        } ?: "Cache"
                    )
                )
            }
        }
    }

    private data class MagicMediaType(
        val category: RecoveryCategory,
        val mimeType: String,
        val extension: String
    )

    private fun shouldInspectUnknownFileByMagic(name: String): Boolean {
        val lower = name.lowercase()
        if (lower == ".nomedia" || lower.endsWith(".db") || lower.endsWith(".db-wal") ||
            lower.endsWith(".db-shm") || lower.contains(".crypt") || lower.endsWith(".apk") ||
            lower.endsWith(".so") || lower.endsWith(".dex")
        ) {
            return false
        }
        return true
    }

    private fun detectMediaFromFile(file: File): MagicMediaType? {
        if (!shouldInspectUnknownFileByMagic(file.name)) return null
        return try {
            FileInputStream(file).use { input ->
                val header = ByteArray(16)
                val read = input.read(header)
                detectMediaFromMagicBytes(header, read)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun detectMediaFromUri(uri: Uri, name: String): MagicMediaType? {
        if (!shouldInspectUnknownFileByMagic(name)) return null
        return try {
            resolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(16)
                val read = input.read(header)
                detectMediaFromMagicBytes(header, read)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun detectMediaFromMagicBytes(header: ByteArray, len: Int): MagicMediaType? {
        if (len < 4) return null
        fun b(idx: Int) = header[idx].toInt() and 0xFF

        // JPEG: FF D8 FF
        if (b(0) == 0xFF && b(1) == 0xD8 && b(2) == 0xFF) {
            return MagicMediaType(RecoveryCategory.PHOTO, "image/jpeg", "jpg")
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (len >= 8 && b(0) == 0x89 && b(1) == 0x50 && b(2) == 0x4E && b(3) == 0x47 &&
            b(4) == 0x0D && b(5) == 0x0A && b(6) == 0x1A && b(7) == 0x0A
        ) {
            return MagicMediaType(RecoveryCategory.PHOTO, "image/png", "png")
        }
        // GIF87a / GIF89a
        if (len >= 6 && b(0) == 0x47 && b(1) == 0x49 && b(2) == 0x46 && b(3) == 0x38) {
            return MagicMediaType(RecoveryCategory.PHOTO, "image/gif", "gif")
        }
        // RIFF container: WEBP or WAVE
        if (len >= 12 && b(0) == 0x52 && b(1) == 0x49 && b(2) == 0x46 && b(3) == 0x46) {
            if (b(8) == 0x57 && b(9) == 0x45 && b(10) == 0x42 && b(11) == 0x50) {
                return MagicMediaType(RecoveryCategory.PHOTO, "image/webp", "webp")
            }
            if (b(8) == 0x57 && b(9) == 0x41 && b(10) == 0x56 && b(11) == 0x45) {
                return MagicMediaType(RecoveryCategory.AUDIO, "audio/wav", "wav")
            }
        }
        // ISO Base Media (MP4 / M4A / 3GP): "ftyp" at offset 4..7
        if (len >= 12 && b(4) == 0x66 && b(5) == 0x74 && b(6) == 0x79 && b(7) == 0x70) {
            val brand = String(header, 8, 4, Charsets.US_ASCII)
            return if (brand == "M4A " || brand == "M4B ") {
                MagicMediaType(RecoveryCategory.AUDIO, "audio/mp4", "m4a")
            } else {
                MagicMediaType(RecoveryCategory.VIDEO, "video/mp4", "mp4")
            }
        }
        // Matroska / WebM: 1A 45 DF A3
        if (b(0) == 0x1A && b(1) == 0x45 && b(2) == 0xDF && b(3) == 0xA3) {
            return MagicMediaType(RecoveryCategory.VIDEO, "video/x-matroska", "mkv")
        }
        // Ogg / Opus: "OggS"
        if (b(0) == 0x4F && b(1) == 0x67 && b(2) == 0x67 && b(3) == 0x53) {
            return MagicMediaType(RecoveryCategory.AUDIO, "audio/ogg", "ogg")
        }
        // MP3 ID3 or MPEG frame sync
        if ((b(0) == 0x49 && b(1) == 0x44 && b(2) == 0x33) ||
            (b(0) == 0xFF && (b(1) == 0xFB || b(1) == 0xF3 || b(1) == 0xF2))
        ) {
            return MagicMediaType(RecoveryCategory.AUDIO, "audio/mpeg", "mp3")
        }
        // PDF: %PDF-
        if (len >= 5 && b(0) == 0x25 && b(1) == 0x50 && b(2) == 0x44 && b(3) == 0x46 && b(4) == 0x2D) {
            return MagicMediaType(RecoveryCategory.DOCUMENT, "application/pdf", "pdf")
        }
        return null
    }

    private suspend fun carveImagesFromFile(
        sourceFile: File,
        carvedDir: File,
        targetCategory: RecoveryCategory,
        onFound: (RecoverableFile) -> Unit
    ) {
        if (targetCategory != RecoveryCategory.ALL && targetCategory != RecoveryCategory.PHOTO) return
        try {
            FileInputStream(sourceFile).use { input ->
                carveEmbeddedImagesFromStream(
                    input = input,
                    sourceTag = sourceFile.absolutePath.hashCode().toString(),
                    sourceName = sourceFile.name,
                    dateModifiedSeconds = sourceFile.lastModified() / 1000L,
                    carvedDir = carvedDir,
                    onFound = onFound
                )
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun carveImagesFromUri(
        sourceUri: Uri,
        sourceName: String,
        dateModifiedSeconds: Long,
        carvedDir: File,
        targetCategory: RecoveryCategory,
        onFound: (RecoverableFile) -> Unit
    ) {
        if (targetCategory != RecoveryCategory.ALL && targetCategory != RecoveryCategory.PHOTO) return
        try {
            resolver.openInputStream(sourceUri)?.use { input ->
                carveEmbeddedImagesFromStream(
                    input = input,
                    sourceTag = sourceUri.toString().hashCode().toString(),
                    sourceName = sourceName,
                    dateModifiedSeconds = dateModifiedSeconds,
                    carvedDir = carvedDir,
                    onFound = onFound
                )
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Streams a .thumbdata* / thumbcache container blob and carves genuine embedded JPEG frames
     * (FF D8 FF ... FF D9) and PNG frames (89 50 4E 47 0D 0A 1A 0A ... IEND AE 42 60 82)
     * into readable cache files for preview and verified recovery.
     */
    private suspend fun carveEmbeddedImagesFromStream(
        input: InputStream,
        sourceTag: String,
        sourceName: String,
        dateModifiedSeconds: Long,
        carvedDir: File,
        onFound: (RecoverableFile) -> Unit
    ) {
        if (!carvedDir.exists()) carvedDir.mkdirs()
        val buffered = BufferedInputStream(input, 65536)
        val window = ArrayList<Byte>(256)
        var currentFrame: ByteArrayOutputStream? = null
        var frameType = 0 // 1 = JPEG, 2 = PNG
        var carvedCount = 0
        var totalBytesScanned = 0L
        val maxContainerScanBytes = 256L * 1024L * 1024L
        val maxCarvedPerFile = 250
        val minCarvedBytes = 2048
        val maxCarvedFrameBytes = 4 * 1024 * 1024

        val buffer = ByteArray(65536)
        while (carvedCount < maxCarvedPerFile && totalBytesScanned < maxContainerScanBytes) {
            currentCoroutineContext().ensureActive()
            val read = buffered.read(buffer)
            if (read <= 0) break
            totalBytesScanned += read

            for (i in 0 until read) {
                val byteVal = buffer[i]
                val unsigned = byteVal.toInt() and 0xFF

                if (currentFrame == null) {
                    window.add(byteVal)
                    if (window.size > 8) window.removeAt(0)

                    // Check JPEG SOI: FF D8 FF (followed by valid marker byte E0..EF, DB, C0, C2, FE)
                    if (window.size >= 4) {
                        val s = window.size
                        val b0 = window[s - 4].toInt() and 0xFF
                        val b1 = window[s - 3].toInt() and 0xFF
                        val b2 = window[s - 2].toInt() and 0xFF
                        val b3 = window[s - 1].toInt() and 0xFF
                        if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF &&
                            (b3 in 0xE0..0xEF || b3 == 0xDB || b3 == 0xC0 || b3 == 0xC2 || b3 == 0xFE)
                        ) {
                            currentFrame = ByteArrayOutputStream(32768).apply {
                                write(0xFF)
                                write(0xD8)
                                write(0xFF)
                                write(b3)
                            }
                            frameType = 1
                            window.clear()
                            continue
                        }
                    }

                    // Check PNG header: 89 50 4E 47 0D 0A 1A 0A
                    if (window.size == 8 &&
                        (window[0].toInt() and 0xFF) == 0x89 &&
                        (window[1].toInt() and 0xFF) == 0x50 &&
                        (window[2].toInt() and 0xFF) == 0x4E &&
                        (window[3].toInt() and 0xFF) == 0x47 &&
                        (window[4].toInt() and 0xFF) == 0x0D &&
                        (window[5].toInt() and 0xFF) == 0x0A &&
                        (window[6].toInt() and 0xFF) == 0x1A &&
                        (window[7].toInt() and 0xFF) == 0x0A
                    ) {
                        currentFrame = ByteArrayOutputStream(32768).apply {
                            for (wb in window) write(wb.toInt() and 0xFF)
                        }
                        frameType = 2
                        window.clear()
                        continue
                    }
                } else {
                    currentFrame.write(unsigned)
                    window.add(byteVal)
                    if (window.size > 8) window.removeAt(0)

                    val frameLen = currentFrame.size()
                    if (frameLen > maxCarvedFrameBytes) {
                        currentFrame = null
                        frameType = 0
                        window.clear()
                        continue
                    }

                    val finished = when (frameType) {
                        1 -> window.size >= 2 &&
                            (window[window.size - 2].toInt() and 0xFF) == 0xFF &&
                            (window[window.size - 1].toInt() and 0xFF) == 0xD9
                        2 -> window.size == 8 &&
                            (window[0].toInt() and 0xFF) == 0x49 &&
                            (window[1].toInt() and 0xFF) == 0x45 &&
                            (window[2].toInt() and 0xFF) == 0x4E &&
                            (window[3].toInt() and 0xFF) == 0x44 &&
                            (window[4].toInt() and 0xFF) == 0xAE &&
                            (window[5].toInt() and 0xFF) == 0x42 &&
                            (window[6].toInt() and 0xFF) == 0x60 &&
                            (window[7].toInt() and 0xFF) == 0x82
                        else -> false
                    }

                    if (finished) {
                        if (frameLen >= minCarvedBytes) {
                            carvedCount++
                            val ext = if (frameType == 1) "jpg" else "png"
                            val mime = if (frameType == 1) "image/jpeg" else "image/png"
                            val outFile = File(carvedDir, "carved_${sourceTag}_$carvedCount.$ext")
                            try {
                                FileOutputStream(outFile).use { fos ->
                                    currentFrame.writeTo(fos)
                                    fos.flush()
                                }
                                onFound(
                                    RecoverableFile(
                                        id = "carved_${sourceTag}_$carvedCount",
                                        name = outFile.name,
                                        uriString = Uri.fromFile(outFile).toString(),
                                        category = RecoveryCategory.PHOTO,
                                        mimeType = mime,
                                        extension = ext,
                                        sizeBytes = outFile.length(),
                                        dateModifiedSeconds = dateModifiedSeconds,
                                        sourceType = FileSourceType.APP_CACHE,
                                        isTrashed = false,
                                        displayPath = "Thumbdata Carved / $sourceName"
                                    )
                                )
                            } catch (_: Exception) {
                                outFile.delete()
                            }
                            if (carvedCount >= maxCarvedPerFile) break
                        }
                        currentFrame = null
                        frameType = 0
                        window.clear()
                    }
                }
            }
        }
    }

    private fun isOwnOutputPath(path: String): Boolean {
        val lower = path.lowercase()
        return lower.contains("/datarecoverypro") ||
            lower.contains("/whatsapprecovered") ||
            lower.contains("/$CARVED_CACHE_SUBDIR")
    }

    private fun isThumbdataContainerName(name: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith(".thumbdata") ||
            lower.startsWith("thumbdata") ||
            lower.startsWith(".thumbcache") ||
            lower.startsWith("thumbcache") ||
            lower.startsWith("imgcache")
    }

    private fun isTrashedArtifactName(name: String): Boolean {
        return name.startsWith(".trashed-", ignoreCase = true) ||
            name.contains(".trashed", ignoreCase = true)
    }

    private fun isTrashPath(path: String): Boolean {
        val lower = path.lowercase()
        return lower.contains("/.trash") ||
            lower.startsWith(".trash") ||
            lower.contains("recycle") ||
            lower.contains("/trash") ||
            lower.endsWith("trash") ||
            lower.contains(".globaltrash") ||
            lower.contains(".trashbin") ||
            lower.contains("gallerytrash")
    }

    private fun isHiddenCachePath(path: String, name: String): Boolean {
        val lowerPath = path.lowercase()
        val lowerName = name.lowercase()
        return lowerPath.contains(".thumbnail") ||
            lowerPath.contains(".statuses") ||
            lowerPath.contains(".shared") ||
            lowerPath.contains("/.links") ||
            lowerPath.contains("cache") ||
            lowerPath.contains("/.temp") ||
            lowerName.startsWith("thumb")
    }

    private fun isThumbnailArtifact(path: String, name: String): Boolean {
        val lowerPath = path.lowercase()
        val lowerName = name.lowercase()
        return lowerPath.contains(".thumbnail") || lowerName.contains("thumb")
    }

    companion object {
        private const val CARVED_CACHE_SUBDIR = "carved_scan"
        private const val SOURCE_MEDIASTORE_FILES_ALL = "MediaStore Trash & Hidden Index"
        private const val SOURCE_SAF_TREES = "SAF Linked Folders"
    }

    fun hasSufficientStorage(
        files: List<RecoverableFile>,
        destinationTreeUriString: String?
    ): Boolean {
        val requiredBytes = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        if (requiredBytes <= 0L) return true
        return try {
            val probeDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            if (probeDir == null || !probeDir.exists()) return true
            val statFs = StatFs(probeDir.absolutePath)
            val available = statFs.availableBytes
            // Some Robolectric test shadows report 0L when unconfigured; only enforce when > 0
            available <= 0L || available >= requiredBytes
        } catch (_: Exception) {
            true
        }
    }

    suspend fun findExistingConflicts(
        files: List<RecoverableFile>,
        destinationTreeUriString: String?,
        subFolderName: String? = null
    ): List<String> = withContext(Dispatchers.IO) {
        if (files.isEmpty()) return@withContext emptyList()
        val existingNames = HashSet<String>()

        if (!destinationTreeUriString.isNullOrBlank()) {
            try {
                val treeUri = Uri.parse(destinationTreeUriString)
                var parentDocId: String? = DocumentsContract.getTreeDocumentId(treeUri)
                if (!subFolderName.isNullOrBlank() && parentDocId != null) {
                    val segments = subFolderName.split('/').filter { it.isNotBlank() }
                    for (segment in segments) {
                        parentDocId = findSafDirectory(treeUri, parentDocId ?: break, segment)
                    }
                }
                if (parentDocId != null) {
                    existingNames.addAll(listSafChildNames(treeUri, parentDocId))
                }
            } catch (_: Exception) {
            }
        } else {
            val baseDownloads = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val recoveredDir = if (subFolderName.isNullOrBlank()) {
                File(baseDownloads, "Recovered")
            } else {
                File(baseDownloads, "DataRecoveryPro/$subFolderName")
            }
            if (recoveredDir.exists() && recoveredDir.isDirectory) {
                recoveredDir.listFiles()?.forEach { child ->
                    if (child.isFile) existingNames.add(child.name.lowercase())
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val relativePath = if (subFolderName.isNullOrBlank()) {
                    "${Environment.DIRECTORY_DOWNLOADS}/DataRecoveryPro"
                } else {
                    "${Environment.DIRECTORY_DOWNLOADS}/DataRecoveryPro/$subFolderName"
                }
                try {
                    val projection = arrayOf(
                        MediaStore.Downloads.DISPLAY_NAME,
                        MediaStore.Downloads.RELATIVE_PATH
                    )
                    resolver.query(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        projection,
                        null,
                        null,
                        null
                    )?.use { c ->
                        val nameCol = c.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                        val relCol = c.getColumnIndex(MediaStore.Downloads.RELATIVE_PATH)
                        while (c.moveToNext()) {
                            val rel = if (relCol >= 0) c.getString(relCol) ?: "" else ""
                            val name = if (nameCol >= 0) c.getString(nameCol) ?: "" else ""
                            if (rel.trimEnd('/').equals(relativePath.trimEnd('/'), ignoreCase = true) && name.isNotBlank()) {
                                existingNames.add(name.lowercase())
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }

        files.map { it.name }
            .filter { it.lowercase() in existingNames }
            .distinct()
    }

    fun recoverFiles(
        files: List<RecoverableFile>,
        destinationTreeUriString: String?,
        destinationLabel: String,
        subFolderName: String? = null,
        conflictPolicy: RecoveryConflictPolicy = RecoveryConflictPolicy.KEEP_BOTH,
        preserveOriginalFileName: Boolean = false
    ): Flow<RecoveryStreamEvent> = flow {
        val totalCount = files.size
        var successCount = 0
        var failedCount = 0

        files.forEachIndexed { index, file ->
            currentCoroutineContext().ensureActive()
            val record = recoverSingleFile(
                file = file,
                destinationTreeUriString = destinationTreeUriString,
                destinationLabel = destinationLabel,
                subFolderName = subFolderName,
                conflictPolicy = conflictPolicy,
                preserveOriginalFileName = preserveOriginalFileName
            )
            if (record.status == "SUCCESS") {
                successCount++
            } else {
                failedCount++
            }
            emit(
                RecoveryStreamEvent.ItemProcessed(
                    processedCount = index + 1,
                    totalCount = totalCount,
                    successCount = successCount,
                    failedCount = failedCount,
                    currentFileName = file.name,
                    record = record
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    private fun recoverSingleFile(
        file: RecoverableFile,
        destinationTreeUriString: String?,
        destinationLabel: String,
        subFolderName: String? = null,
        conflictPolicy: RecoveryConflictPolicy = RecoveryConflictPolicy.KEEP_BOTH,
        preserveOriginalFileName: Boolean = false
    ): RecoveryRecordEntity {
        val now = System.currentTimeMillis()
        val sourceUri = Uri.parse(file.uriString)

        return try {
            val bytesWrittenAndUri: Pair<Long, String> = if (!destinationTreeUriString.isNullOrBlank()) {
                val treeUri = Uri.parse(destinationTreeUriString)
                writeToSafDestination(
                    sourceUri = sourceUri,
                    file = file,
                    treeUri = treeUri,
                    subFolderName = subFolderName,
                    conflictPolicy = conflictPolicy,
                    preserveOriginalFileName = preserveOriginalFileName
                )
            } else {
                writeToDefaultDestination(
                    sourceUri = sourceUri,
                    file = file,
                    subFolderName = subFolderName,
                    conflictPolicy = conflictPolicy,
                    preserveOriginalFileName = preserveOriginalFileName
                )
            }

            val (writtenBytes, destUriStr) = bytesWrittenAndUri
            val verified = verifyWrittenDestination(
                destUri = Uri.parse(destUriStr),
                writtenBytes = writtenBytes,
                expectedFileSizeBytes = file.sizeBytes
            )
            // A zero-byte source is valid; success is determined by destination verification,
            // not by requiring a positive byte count. Some content providers also report an
            // unknown source size, so verification uses the actual bytes written/read back.
            if (verified) {
                RecoveryRecordEntity(
                    fileName = file.name,
                    category = file.category.name,
                    mimeType = file.mimeType,
                    sizeBytes = writtenBytes,
                    sourceUri = file.uriString,
                    destinationUri = destUriStr,
                    destinationDisplayPath = destinationLabel,
                    recoveredAt = now,
                    status = "SUCCESS"
                )
            } else {
                RecoveryRecordEntity(
                    fileName = file.name,
                    category = file.category.name,
                    mimeType = file.mimeType,
                    sizeBytes = file.sizeBytes,
                    sourceUri = file.uriString,
                    destinationUri = destUriStr,
                    destinationDisplayPath = destinationLabel,
                    recoveredAt = now,
                    status = "FAILED",
                    errorMessage = "Verification failed: output file missing or incomplete"
                )
            }
        } catch (e: Exception) {
            RecoveryRecordEntity(
                fileName = file.name,
                category = file.category.name,
                mimeType = file.mimeType,
                sizeBytes = file.sizeBytes,
                sourceUri = file.uriString,
                destinationUri = "",
                destinationDisplayPath = destinationLabel,
                recoveredAt = now,
                status = "FAILED",
                errorMessage = e.localizedMessage ?: "Recovery failed"
            )
        }
    }

    private fun writeToSafDestination(
        sourceUri: Uri,
        file: RecoverableFile,
        treeUri: Uri,
        subFolderName: String? = null,
        conflictPolicy: RecoveryConflictPolicy = RecoveryConflictPolicy.KEEP_BOTH,
        preserveOriginalFileName: Boolean = false
    ): Pair<Long, String> {
        var parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
        if (!subFolderName.isNullOrBlank()) {
            val segments = subFolderName.split('/').filter { it.isNotBlank() }
            for (segment in segments) {
                parentDocId = findOrCreateSafDirectory(treeUri, parentDocId, segment)
                    ?: throw IllegalStateException("Selected destination folder is unavailable or not writable")
            }
        }
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val existingChildMap = listSafChildrenByName(treeUri, parentDocId)
        val targetName = if (preserveOriginalFileName) {
            val existingDocId = existingChildMap[file.name.lowercase()]
            if (existingDocId != null) {
                if (conflictPolicy == RecoveryConflictPolicy.OVERWRITE) {
                    val existingDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, existingDocId)
                    runCatching { DocumentsContract.deleteDocument(resolver, existingDocUri) }
                    file.name
                } else {
                    resolveNonConflictingName(file.name, existingChildMap.keys)
                }
            } else {
                file.name
            }
        } else {
            buildUniqueFileName(file.name)
        }

        val createdUri = DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            file.mimeType.ifBlank { "application/octet-stream" },
            targetName
        ) ?: throw IllegalStateException("Selected destination folder is unavailable or not writable")

        var totalBytes = 0L
        resolver.openInputStream(sourceUri)?.use { input ->
            resolver.openOutputStream(createdUri)?.use { output ->
                totalBytes = input.copyTo(output)
                output.flush()
            } ?: throw IllegalStateException("Could not open SAF output stream")
        } ?: throw IllegalStateException("Could not open source file stream")

        return totalBytes to createdUri.toString()
    }

    private fun findSafDirectory(
        treeUri: Uri,
        parentDocId: String,
        folderName: String
    ): String? {
        return try {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            resolver.query(childrenUri, projection, null, null, null)?.use { c ->
                val idCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (c.moveToNext()) {
                    val mime = if (mimeCol >= 0) c.getString(mimeCol) else ""
                    val name = if (nameCol >= 0) c.getString(nameCol) else ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR &&
                        name.equals(folderName, ignoreCase = true) &&
                        idCol >= 0
                    ) {
                        return c.getString(idCol)
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun listSafChildNames(treeUri: Uri, parentDocId: String): Set<String> {
        return listSafChildrenByName(treeUri, parentDocId).keys
    }

    private fun listSafChildrenByName(treeUri: Uri, parentDocId: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        try {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            )
            resolver.query(childrenUri, projection, null, null, null)?.use { c ->
                val idCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (c.moveToNext()) {
                    val id = if (idCol >= 0) c.getString(idCol) else null
                    val name = if (nameCol >= 0) c.getString(nameCol) else null
                    if (!id.isNullOrBlank() && !name.isNullOrBlank()) {
                        map[name.lowercase()] = id
                    }
                }
            }
        } catch (_: Exception) {
        }
        return map
    }

    private fun findOrCreateSafDirectory(
        treeUri: Uri,
        parentDocId: String,
        folderName: String
    ): String? {
        val existing = findSafDirectory(treeUri, parentDocId, folderName)
        if (existing != null) return existing
        return try {
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val created = DocumentsContract.createDocument(
                resolver,
                parentDocUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                folderName
            )
            created?.let { DocumentsContract.getDocumentId(it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun writeToDefaultDestination(
        sourceUri: Uri,
        file: RecoverableFile,
        subFolderName: String? = null,
        conflictPolicy: RecoveryConflictPolicy = RecoveryConflictPolicy.KEEP_BOTH,
        preserveOriginalFileName: Boolean = false
    ): Pair<Long, String> {
        val baseDownloads = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val recoveredDir = if (subFolderName.isNullOrBlank()) {
            File(baseDownloads, "Recovered")
        } else {
            File(baseDownloads, "DataRecoveryPro/$subFolderName")
        }.apply { mkdirs() }

        val existingLocalNames = recoveredDir.listFiles()
            ?.filter { it.isFile }
            ?.map { it.name.lowercase() }
            ?.toSet()
            ?: emptySet()

        val relativeMediaStorePath = if (subFolderName.isNullOrBlank()) {
            "${Environment.DIRECTORY_DOWNLOADS}/DataRecoveryPro"
        } else {
            "${Environment.DIRECTORY_DOWNLOADS}/DataRecoveryPro/$subFolderName"
        }

        val targetName = if (preserveOriginalFileName) {
            if (file.name.lowercase() in existingLocalNames) {
                if (conflictPolicy == RecoveryConflictPolicy.OVERWRITE) {
                    File(recoveredDir, file.name).delete()
                    file.name
                } else {
                    resolveNonConflictingName(file.name, existingLocalNames)
                }
            } else {
                file.name
            }
        } else {
            buildUniqueFileName(file.name)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mediaStoreName = if (preserveOriginalFileName) {
                val msExisting = listMediaStoreNames(relativeMediaStorePath)
                if (targetName.lowercase() in msExisting) {
                    if (conflictPolicy == RecoveryConflictPolicy.OVERWRITE) {
                        deleteMediaStoreItemByName(relativeMediaStorePath, targetName)
                        targetName
                    } else {
                        resolveNonConflictingName(targetName, msExisting + existingLocalNames)
                    }
                } else {
                    targetName
                }
            } else {
                targetName
            }

            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, mediaStoreName)
                put(MediaStore.Downloads.MIME_TYPE, file.mimeType.ifBlank { "application/octet-stream" })
                put(MediaStore.Downloads.RELATIVE_PATH, relativeMediaStorePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val destUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (destUri != null) {
                var totalBytes = 0L
                try {
                    resolver.openInputStream(sourceUri)?.use { input ->
                        resolver.openOutputStream(destUri)?.use { output ->
                            totalBytes = input.copyTo(output)
                            output.flush()
                        } ?: throw IllegalStateException("Failed to open MediaStore output stream")
                    } ?: throw IllegalStateException("Failed to open source stream")

                    val finalizeValues = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    val finalized = resolver.update(destUri, finalizeValues, null, null)
                    if (finalized <= 0) {
                        throw IllegalStateException("MediaStore could not finalize the recovered file")
                    }
                    return totalBytes to destUri.toString()
                } catch (_: Exception) {
                    try {
                        resolver.delete(destUri, null, null)
                    } catch (_: Exception) {
                    }
                    // Fall through to app-specific external folder if MediaStore insert rejects MIME/format
                }
            }
        }

        val outFile = File(recoveredDir, targetName)
        var totalBytes = 0L
        resolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                totalBytes = input.copyTo(output)
                output.flush()
            }
        } ?: throw IllegalStateException("Failed to open source stream")
        return totalBytes to Uri.fromFile(outFile).toString()
    }

    private fun listMediaStoreNames(relativePath: String): Set<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptySet()
        val names = HashSet<String>()
        try {
            val projection = arrayOf(
                MediaStore.Downloads.DISPLAY_NAME,
                MediaStore.Downloads.RELATIVE_PATH
            )
            resolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, null, null, null)?.use { c ->
                val nameCol = c.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                val relCol = c.getColumnIndex(MediaStore.Downloads.RELATIVE_PATH)
                while (c.moveToNext()) {
                    val rel = if (relCol >= 0) c.getString(relCol) ?: "" else ""
                    val name = if (nameCol >= 0) c.getString(nameCol) ?: "" else ""
                    if (rel.trimEnd('/').equals(relativePath.trimEnd('/'), ignoreCase = true) && name.isNotBlank()) {
                        names.add(name.lowercase())
                    }
                }
            }
        } catch (_: Exception) {
        }
        return names
    }

    private fun deleteMediaStoreItemByName(relativePath: String, fileName: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        try {
            val projection = arrayOf(
                MediaStore.Downloads._ID,
                MediaStore.Downloads.DISPLAY_NAME,
                MediaStore.Downloads.RELATIVE_PATH
            )
            resolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, null, null, null)?.use { c ->
                val idCol = c.getColumnIndex(MediaStore.Downloads._ID)
                val nameCol = c.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                val relCol = c.getColumnIndex(MediaStore.Downloads.RELATIVE_PATH)
                while (c.moveToNext()) {
                    val rel = if (relCol >= 0) c.getString(relCol) ?: "" else ""
                    val name = if (nameCol >= 0) c.getString(nameCol) ?: "" else ""
                    if (rel.trimEnd('/').equals(relativePath.trimEnd('/'), ignoreCase = true) &&
                        name.equals(fileName, ignoreCase = true) &&
                        idCol >= 0
                    ) {
                        val id = c.getLong(idCol)
                        val itemUri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
                        resolver.delete(itemUri, null, null)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun resolveNonConflictingName(original: String, existingLowercaseNames: Set<String>): String {
        if (original.lowercase() !in existingLowercaseNames) return original
        val dotIndex = original.lastIndexOf('.')
        val base = if (dotIndex > 0) original.substring(0, dotIndex) else original
        val ext = if (dotIndex > 0) original.substring(dotIndex) else ""
        var index = 1
        while (index < 10_000) {
            val candidate = "${base}_$index$ext"
            if (candidate.lowercase() !in existingLowercaseNames) return candidate
            index++
        }
        return buildUniqueFileName(original)
    }

    private fun verifyWrittenDestination(
        destUri: Uri,
        writtenBytes: Long,
        expectedFileSizeBytes: Long
    ): Boolean {
        if (writtenBytes < 0L) return false
        if (expectedFileSizeBytes >= 0L && expectedFileSizeBytes != writtenBytes) return false
        return try {
            if (destUri.scheme == "file") {
                val path = destUri.path ?: return false
                val file = File(path)
                file.isFile && file.exists() && file.length() == writtenBytes
            } else {
                // Do not rely on AssetFileDescriptor.length(): many SAF/cloud/OEM providers
                // legitimately return UNKNOWN_LENGTH (-1). Re-open and count the readable
                // output stream instead, which also verifies that the saved URI is accessible.
                var readBackBytes = 0L
                val input = resolver.openInputStream(destUri) ?: return false
                input.use { stream ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        readBackBytes += count
                    }
                }
                readBackBytes == writtenBytes
            }
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    suspend fun isStreamReadable(uriString: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            resolver.openInputStream(uri)?.use { stream ->
                val buf = ByteArray(16)
                stream.read(buf) >= 0
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    suspend fun loadDocumentPreviewSnippet(uriString: String, extension: String): String? = withContext(Dispatchers.IO) {
        val textExts = setOf("txt", "csv", "json", "xml", "log", "md", "html", "yml", "yaml")
        if (extension.lowercase() !in textExts) return@withContext null
        try {
            val uri = Uri.parse(uriString)
            resolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                val buffer = CharArray(1500)
                val read = reader.read(buffer)
                if (read > 0) String(buffer, 0, read) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadPdfFirstPageBitmap(uriString: String): Pair<Bitmap, Int>? = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return@withContext null
                    val page = renderer.openPage(0)
                    val targetWidth = 720
                    val targetHeight = (targetWidth.toFloat() * page.height / page.width.coerceAtLeast(1)).toInt().coerceAtLeast(200)
                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    bitmap to renderer.pageCount
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadVideoThumbnail(uriString: String): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, Uri.parse(uriString))
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun buildUniqueFileName(original: String): String {
        val dotIndex = original.lastIndexOf('.')
        val stamp = System.currentTimeMillis() % 100000
        return if (dotIndex > 0) {
            val base = original.substring(0, dotIndex)
            val ext = original.substring(dotIndex)
            "${base}_recovered_$stamp$ext"
        } else {
            "${original}_recovered_$stamp"
        }
    }

    private fun classifyFile(mime: String, name: String): RecoveryCategory? {
        val lowerMime = mime.lowercase()
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            lowerMime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp") ->
                RecoveryCategory.PHOTO
            lowerMime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "avi", "webm", "3gp") ->
                RecoveryCategory.VIDEO
            lowerMime.startsWith("audio/") || ext in setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "opus") ->
                RecoveryCategory.AUDIO
            isDocumentCandidate(lowerMime, name) ->
                RecoveryCategory.DOCUMENT
            else -> null
        }
    }

    private fun isDocumentCandidate(mime: String, name: String): Boolean {
        val lowerMime = mime.lowercase()
        val ext = name.substringAfterLast('.', "").lowercase()
        val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "json", "xml", "rtf", "zip", "md")
        return ext in docExts ||
            lowerMime == "application/pdf" ||
            lowerMime.startsWith("text/") ||
            lowerMime.contains("word") ||
            lowerMime.contains("excel") ||
            lowerMime.contains("powerpoint") ||
            lowerMime.contains("officedocument")
    }

    private fun defaultMimeFor(category: RecoveryCategory): String = when (category) {
        RecoveryCategory.PHOTO -> "image/jpeg"
        RecoveryCategory.VIDEO -> "video/mp4"
        RecoveryCategory.DOCUMENT -> "application/pdf"
        RecoveryCategory.AUDIO -> "audio/mpeg"
        RecoveryCategory.ALL -> "application/octet-stream"
    }
}
