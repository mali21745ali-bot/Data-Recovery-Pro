package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.R
import com.example.domain.model.FileSourceType
import com.example.domain.model.RecoverableFile
import com.example.domain.model.RecoveryCategory
import com.example.ui.theme.RecoveryTheme
import com.example.util.Formatters

@Composable
fun RecoveryFileCard(
    file: RecoverableFile,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val shape = RoundedCornerShape(18.dp)

    val borderBrush = if (isSelected) {
        Brush.linearGradient(listOf(colors.electricBlue, colors.violet))
    } else {
        Brush.linearGradient(listOf(colors.border, colors.border))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(
                BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderBrush),
                shape = shape
            )
            .clickable { onToggleSelect() }
            .testTag("recovery_file_card_${file.id}"),
        shape = shape,
        color = if (isSelected) colors.primaryBlue.copy(alpha = 0.12f) else colors.cardBackground,
        tonalElevation = if (isSelected) 4.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FileThumbnailBox(file = file)

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val extBadge = file.extension.ifBlank { file.category.name }.uppercase()
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.primaryBlue.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = extBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.electricBlue,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = Formatters.formatBytes(file.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Formatters.formatTimestampSeconds(file.dateModifiedSeconds),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    val sourceBadge = when (file.sourceType) {
                        FileSourceType.MEDIASTORE_TRASH -> stringResource(R.string.results_trashed_badge)
                        FileSourceType.APP_CACHE -> stringResource(R.string.results_cache_badge)
                        FileSourceType.SAF_TREE -> stringResource(R.string.results_saf_badge)
                        FileSourceType.MEDIASTORE -> stringResource(R.string.results_mediastore_badge)
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (file.isTrashed) colors.warning.copy(alpha = 0.18f) else colors.deepPurple.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = sourceBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (file.isTrashed) colors.warning else colors.violet,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onPreview,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("preview_button_${file.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = stringResource(R.string.action_preview),
                    tint = colors.electricBlue
                )
            }

            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.primaryBlue,
                    uncheckedColor = colors.secondaryText,
                    checkmarkColor = Color.White
                ),
                modifier = Modifier.testTag("checkbox_${file.id}")
            )
        }
    }
}

@Composable
fun FileThumbnailBox(
    file: RecoverableFile,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val context = LocalContext.current
    val shape = RoundedCornerShape(14.dp)

    val (startColor, endColor, fallbackIcon) = when (file.category) {
        RecoveryCategory.PHOTO -> Triple(colors.photoStart, colors.photoEnd, Icons.Default.Image)
        RecoveryCategory.VIDEO -> Triple(colors.videoStart, colors.videoEnd, Icons.Default.PlayCircle)
        RecoveryCategory.DOCUMENT -> Triple(colors.documentStart, colors.documentEnd, Icons.Default.Description)
        RecoveryCategory.AUDIO -> Triple(colors.audioStart, colors.audioEnd, Icons.Default.AudioFile)
        RecoveryCategory.ALL -> Triple(colors.primaryBlue, colors.deepPurple, Icons.Default.Description)
    }

    Box(
        modifier = modifier
            .size(58.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(startColor, endColor)))
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (file.category == RecoveryCategory.PHOTO) {
            val painter = rememberAsyncImagePainter(
                model = ImageRequest.Builder(context)
                    .data(Uri.parse(file.uriString))
                    .crossfade(true)
                    .build()
            )
            Image(
                painter = painter,
                contentDescription = file.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = file.category.name,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}
