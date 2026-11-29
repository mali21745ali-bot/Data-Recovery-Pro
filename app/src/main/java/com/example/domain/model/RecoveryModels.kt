package com.example.domain.model

enum class RecoveryCategory {
    ALL,
    PHOTO,
    VIDEO,
    DOCUMENT,
    AUDIO
}

enum class ScanType {
    QUICK,
    DEEP
}

enum class ScanScope {
    DELETED_AND_CACHED,
    ALL_STORAGE
}

enum class ResultSourceFilter {
    ALL,
    DELETED_TRASH,
    CACHE_HIDDEN,
    ACTIVE_MEDIA
}

enum class FileSourceType {
    MEDIASTORE,
    MEDIASTORE_TRASH,
    SAF_TREE,
    APP_CACHE
}

enum class SortOption {
    DATE_DESC,
    SIZE_DESC,
    NAME_ASC
}

data class RecoverableFile(
    val id: String,
    val name: String,
    val uriString: String,
    val category: RecoveryCategory,
    val mimeType: String,
    val extension: String,
    val sizeBytes: Long,
    val dateModifiedSeconds: Long,
    val sourceType: FileSourceType,
    val isTrashed: Boolean = false,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val displayPath: String = ""
) {
    val isDeletedOrCachedArtifact: Boolean
        get() = isTrashed ||
            sourceType == FileSourceType.MEDIASTORE_TRASH ||
            sourceType == FileSourceType.APP_CACHE ||
            name.contains(".trashed", ignoreCase = true) ||
            displayPath.contains(".trash", ignoreCase = true) ||
            displayPath.contains("/trash", ignoreCase = true) ||
            displayPath.equals("trash", ignoreCase = true) ||
            displayPath.contains("recycle", ignoreCase = true) ||
            displayPath.contains(".thumbnail", ignoreCase = true) ||
            displayPath.contains(".statuses", ignoreCase = true) ||
            displayPath.contains(".shared", ignoreCase = true) ||
            displayPath.contains("cache", ignoreCase = true)
}

data class CategoryCounts(
    val photos: Int = 0,
    val videos: Int = 0,
    val documents: Int = 0,
    val audio: Int = 0
) {
    val total: Int get() = photos + videos + documents + audio
}

data class ScanProgressState(
    val isScanning: Boolean = false,
    val isCompleted: Boolean = false,
    val wasCancelled: Boolean = false,
    val scanType: ScanType = ScanType.QUICK,
    val targetCategory: RecoveryCategory = RecoveryCategory.ALL,
    val progressFraction: Float = 0f,
    val filesExamined: Int = 0,
    val photosFound: Int = 0,
    val videosFound: Int = 0,
    val documentsFound: Int = 0,
    val audioFound: Int = 0,
    val currentSourceLabel: String = ""
) {
    val totalFound: Int get() = photosFound + videosFound + documentsFound + audioFound
}

data class RecoveryProgressState(
    val isRecovering: Boolean = false,
    val isFinished: Boolean = false,
    val totalCount: Int = 0,
    val processedCount: Int = 0,
    val successCount: Int = 0,
    val failedCount: Int = 0,
    val currentFileName: String = "",
    val destinationLabel: String = ""
) {
    val progressFraction: Float
        get() = if (totalCount <= 0) 0f else (processedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
}

enum class WhatsAppCategory {
    MEDIA_ALL,
    PHOTOS,
    VIDEOS,
    AUDIO,
    DOCUMENTS;

    fun toRecoveryCategory(): RecoveryCategory = when (this) {
        MEDIA_ALL -> RecoveryCategory.ALL
        PHOTOS -> RecoveryCategory.PHOTO
        VIDEOS -> RecoveryCategory.VIDEO
        AUDIO -> RecoveryCategory.AUDIO
        DOCUMENTS -> RecoveryCategory.DOCUMENT
    }
}

enum class WhatsAppEncryptionType {
    CRYPT15,
    CRYPT14,
    CRYPT12,
    PLAIN_BACKUP,
    UNSUPPORTED,
    OTHER
}

enum class WhatsAppBackupStatus {
    IDLE,
    CHECKING,
    BACKUP_FOUND,
    AVAILABLE_ENCRYPTED,
    NOT_FOUND,
    ACCESS_REQUIRED,
    UNSUPPORTED_FORMAT
}

enum class WhatsAppViewMode {
    LIST,
    GRID
}

enum class RecoveryConflictPolicy {
    ASK,
    KEEP_BOTH,
    OVERWRITE
}

enum class HistorySourceFilter {
    ALL,
    WHATSAPP,
    GENERAL
}

data class WhatsAppBackupInfo(
    val id: String,
    val fileName: String,
    val uriString: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val encryptionType: WhatsAppEncryptionType,
    val sourceLabel: String,
    val displayPath: String = ""
)

data class WhatsAppCategoryCounts(
    val photos: Int = 0,
    val videos: Int = 0,
    val audio: Int = 0,
    val documents: Int = 0
) {
    val total: Int get() = photos + videos + audio + documents
}

data class WhatsAppScanState(
    val isScanning: Boolean = false,
    val hasScanned: Boolean = false,
    val wasCancelled: Boolean = false,
    val filesExamined: Int = 0,
    val currentSourceLabel: String = "",
    val inaccessibleSkipped: Int = 0,
    val errorMessage: String? = null
)

