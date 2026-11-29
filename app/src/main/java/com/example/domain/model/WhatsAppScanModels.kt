package com.example.domain.model

data class WhatsAppScanProgress(
    val scannedEntries: Int = 0,
    val totalEntries: Int? = null,
    val foundImages: Int = 0,
    val foundVideos: Int = 0,
    val foundAudio: Int = 0,
    val foundDocuments: Int = 0,
    val currentFolder: String = "",
    val progressMessage: String = ""
) {
    val totalFound: Int
        get() = foundImages + foundVideos + foundAudio + foundDocuments

    val isIndeterminate: Boolean
        get() = totalEntries == null || totalEntries <= 0

    val fraction: Float?
        get() = totalEntries?.takeIf { it > 0 }?.let { (scannedEntries.toFloat() / it).coerceIn(0f, 1f) }
}

data class WhatsAppScanResult(
    val files: List<RecoverableFile> = emptyList(),
    val scannedEntries: Int = 0,
    val foundImages: Int = 0,
    val foundVideos: Int = 0,
    val foundAudio: Int = 0,
    val foundDocuments: Int = 0,
    val inaccessibleDirectories: Int = 0,
    val skippedUnsupportedOrInvalid: Int = 0,
    val hadPermissionError: Boolean = false,
    val wasCancelled: Boolean = false,
    val errorMessage: String? = null
)

data class WhatsAppScanUiState(
    val isScanning: Boolean = false,
    val isCompleted: Boolean = false,
    val isCancelled: Boolean = false,
    val scannedFiles: Int = 0,
    val foundImages: Int = 0,
    val foundVideos: Int = 0,
    val foundAudio: Int = 0,
    val foundDocuments: Int = 0,
    val currentFolder: String = "",
    val progressMessage: String = "",
    val errorMessage: String? = null,
    val totalEntries: Int? = null,
    val inaccessibleSkipped: Int = 0,
    val skippedUnsupportedOrInvalid: Int = 0,
    val results: List<RecoverableFile> = emptyList()
) {
    val totalFound: Int
        get() = foundImages + foundVideos + foundAudio + foundDocuments

    val isIndeterminate: Boolean
        get() = totalEntries == null || totalEntries <= 0

    val progressFraction: Float?
        get() = totalEntries?.takeIf { it > 0 }?.let { (scannedFiles.toFloat() / it).coerceIn(0f, 1f) }

    fun toLegacyScanState(): WhatsAppScanState = WhatsAppScanState(
        isScanning = isScanning,
        hasScanned = isCompleted || isCancelled,
        wasCancelled = isCancelled,
        filesExamined = scannedFiles,
        currentSourceLabel = currentFolder.ifBlank { progressMessage },
        inaccessibleSkipped = inaccessibleSkipped,
        errorMessage = errorMessage
    )
}
