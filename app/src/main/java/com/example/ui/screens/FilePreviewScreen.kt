package com.example.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.R
import com.example.domain.model.RecoverableFile
import com.example.domain.model.RecoveryCategory
import com.example.ui.components.GradientActionButton
import com.example.ui.components.PremiumGradientCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.RecoveryTheme
import com.example.ui.viewmodel.FilePreviewMetadata
import com.example.util.Formatters

@Composable
fun FilePreviewScreen(
    previewState: FilePreviewMetadata,
    onBack: () -> Unit,
    onRecoverFile: (RecoverableFile) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val context = LocalContext.current
    val file = previewState.file

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundAtmosphereBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preview_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = colors.primaryText
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.preview_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText
                )
            }

            if (file == null) {
                PremiumGradientCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.preview_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.secondaryText
                    )
                }
                return@Column
            }

            // Visual / Media Preview Container
            PremiumGradientCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                when (file.category) {
                    RecoveryCategory.PHOTO -> {
                        val painter = rememberAsyncImagePainter(
                            model = ImageRequest.Builder(context)
                                .data(Uri.parse(file.uriString))
                                .crossfade(true)
                                .build()
                        )
                        Image(
                            painter = painter,
                            contentDescription = file.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.secondaryBackground)
                        )
                    }

                    RecoveryCategory.VIDEO -> {
                        VideoPreviewPlayer(
                            uriString = file.uriString,
                            fallbackBitmap = previewState.videoBitmap
                        )
                    }

                    RecoveryCategory.AUDIO -> {
                        AudioPreviewPlayer(file = file)
                    }

                    RecoveryCategory.DOCUMENT, RecoveryCategory.ALL -> {
                        DocumentPreviewBlock(previewState = previewState, file = file)
                    }
                }
            }

            // Eligibility Banner
            if (previewState.isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = colors.electricBlue,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = stringResource(R.string.preview_eligibility),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryText
                    )
                }
            } else {
                StatusPillBadge(
                    text = if (previewState.isReadable) {
                        stringResource(R.string.preview_eligible_ready)
                    } else {
                        stringResource(R.string.preview_eligible_unavailable)
                    },
                    accentColor = if (previewState.isReadable) colors.success else colors.error,
                    icon = if (previewState.isReadable) Icons.Default.CheckCircle else Icons.Default.ErrorOutline
                )
            }

            // Metadata Card
            PremiumGradientCard(modifier = Modifier.fillMaxWidth()) {
                MetadataRow(stringResource(R.string.preview_file_name), file.name)
                HorizontalDivider(color = colors.border.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))
                MetadataRow(stringResource(R.string.preview_file_size), Formatters.formatBytes(file.sizeBytes))
                HorizontalDivider(color = colors.border.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))
                MetadataRow(stringResource(R.string.preview_format), "${file.extension.uppercase().ifBlank { "FILE" }} (${file.mimeType})")
                HorizontalDivider(color = colors.border.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))
                MetadataRow(stringResource(R.string.preview_source), "${file.sourceType.name} • ${file.displayPath}")
                HorizontalDivider(color = colors.border.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))
                MetadataRow(stringResource(R.string.preview_modified_date), Formatters.formatTimestampSeconds(file.dateModifiedSeconds))

                val details = buildString {
                    if (file.width > 0 && file.height > 0) {
                        append("${file.width} × ${file.height} px")
                    }
                    if (file.durationMs > 0L) {
                        if (isNotEmpty()) append(" • ")
                        append(Formatters.formatDurationMs(file.durationMs))
                    }
                    if (previewState.pdfPageCount > 0) {
                        if (isNotEmpty()) append(" • ")
                        append("${previewState.pdfPageCount} pages")
                    }
                }
                if (details.isNotEmpty()) {
                    HorizontalDivider(color = colors.border.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))
                    MetadataRow(stringResource(R.string.preview_dimensions), details)
                }
            }

            GradientActionButton(
                text = stringResource(R.string.preview_recover_this),
                icon = Icons.Default.Restore,
                enabled = previewState.isReadable,
                onClick = { onRecoverFile(file) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preview_recover_button")
            )
        }
    }
}

@Composable
private fun VideoPreviewPlayer(
    uriString: String,
    fallbackBitmap: android.graphics.Bitmap?
) {
    val colors = RecoveryTheme.colors
    var isPlaying by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (hasError) {
                if (fallbackBitmap != null) {
                    Image(
                        bitmap = fallbackBitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = stringResource(R.string.preview_video_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(Uri.parse(uriString))
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                            }
                            setOnCompletionListener {
                                isPlaying = false
                            }
                            setOnErrorListener { _, _, _ ->
                                hasError = true
                                isPlaying = false
                                true
                            }
                            videoViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        GradientActionButton(
            text = if (isPlaying) stringResource(R.string.preview_pause) else stringResource(R.string.preview_play),
            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            enabled = !hasError,
            onClick = {
                val vv = videoViewRef ?: return@GradientActionButton
                if (vv.isPlaying) {
                    vv.pause()
                    isPlaying = false
                } else {
                    vv.start()
                    isPlaying = true
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AudioPreviewPlayer(file: RecoverableFile) {
    val colors = RecoveryTheme.colors
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf(false) }

    val mediaPlayer = remember(file.uriString) {
        MediaPlayer().apply {
            try {
                setDataSource(context, Uri.parse(file.uriString))
                prepare()
                setOnCompletionListener { isPlaying = false }
            } catch (_: Exception) {
                playerError = true
            }
        }
    }

    DisposableEffect(mediaPlayer) {
        onDispose {
            try {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            } catch (_: Exception) {
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.primaryGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.AudioFile,
                contentDescription = stringResource(R.string.preview_audio_track),
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.preview_audio_track),
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText
            )
            Text(
                text = "${file.name} • ${Formatters.formatDurationMs(file.durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            enabled = !playerError,
            onClick = {
                try {
                    if (mediaPlayer.isPlaying) {
                        mediaPlayer.pause()
                        isPlaying = false
                    } else {
                        mediaPlayer.start()
                        isPlaying = true
                    }
                } catch (_: Exception) {
                    playerError = true
                }
            },
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) stringResource(R.string.preview_pause) else stringResource(R.string.preview_play),
                tint = colors.electricBlue,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun DocumentPreviewBlock(
    previewState: FilePreviewMetadata,
    file: RecoverableFile
) {
    val colors = RecoveryTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = colors.electricBlue,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.preview_document_info),
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText
            )
        }
        if (previewState.pdfBitmap != null) {
            Image(
                bitmap = previewState.pdfBitmap.asImageBitmap(),
                contentDescription = file.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
            )
        } else if (!previewState.textSnippet.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.secondaryBackground)
                    .padding(12.dp)
            ) {
                Text(
                    text = previewState.textSnippet,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText,
                    maxLines = 12,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = "${file.extension.uppercase().ifBlank { "DOC" }} • ${Formatters.formatBytes(file.sizeBytes)}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText
            )
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    val colors = RecoveryTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText,
            modifier = Modifier.weight(0.42f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.primaryText,
            modifier = Modifier.weight(0.58f)
        )
    }
}
