package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.local.MediaCaptureEntity
import com.example.data.local.MediaCaptureType
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AmberTelemetry
import com.example.ui.theme.MonoTelemetryStyle
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class VaultFilter(val label: String) {
  ALL("All"),
  SNAPSHOTS("Snapshots"),
  CLIPS("Motion Clips"),
}

@Composable
fun VaultScreen(
  captures: List<MediaCaptureEntity>,
  onDeleteCapture: (MediaCaptureEntity) -> Unit,
  onLoadClipFrames: suspend (String) -> List<File>,
  onGetShareUri: (String) -> android.net.Uri?,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var filter by remember { mutableStateOf(VaultFilter.ALL) }
  var previewCapture by remember { mutableStateOf<MediaCaptureEntity?>(null) }

  val filtered = remember(captures, filter) {
    when (filter) {
      VaultFilter.ALL -> captures
      VaultFilter.SNAPSHOTS -> captures.filter {
        it.mediaType == MediaCaptureType.SNAPSHOT.name ||
          it.mediaType == MediaCaptureType.MOTION_SNAPSHOT.name
      }
      VaultFilter.CLIPS -> captures.filter { it.mediaType == MediaCaptureType.MJPEG_CLIP.name }
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = stringResource(R.string.vault_title),
        style = MaterialTheme.typography.headlineSmall,
      )
      Text(
        text = "${filtered.size} item${if (filtered.size == 1) "" else "s"}",
        style = MonoTelemetryStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Spacer(Modifier.height(10.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      VaultFilter.entries.forEach { item ->
        FilterChip(
          selected = filter == item,
          onClick = { filter = item },
          label = { Text(item.label) },
        )
      }
    }

    Spacer(Modifier.height(12.dp))

    if (filtered.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
          modifier = Modifier
            .widthIn(max = 420.dp)
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            imageVector = Icons.Default.PhotoLibrary,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(52.dp),
          )
          Spacer(Modifier.height(12.dp))
          Text(
            text = stringResource(R.string.vault_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(6.dp))
          Text(
            text = stringResource(R.string.vault_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
    } else {
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 210.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        items(filtered, key = { it.id }) { capture ->
          VaultCaptureCard(
            capture = capture,
            onOpen = { previewCapture = capture },
            onShare = {
              onGetShareUri(capture.filePath)?.let { uri ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "image/jpeg"
                  putExtra(Intent.EXTRA_STREAM, uri)
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Capture"))
              }
            },
            onDelete = { onDeleteCapture(capture) },
          )
        }
      }
    }
  }

  previewCapture?.let { capture ->
    CapturePreviewDialog(
      capture = capture,
      onDismiss = { previewCapture = null },
      onLoadClipFrames = onLoadClipFrames,
      onDelete = {
        onDeleteCapture(capture)
        previewCapture = null
      },
      onShare = {
        onGetShareUri(capture.filePath)?.let { uri ->
          val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          }
          context.startActivity(Intent.createChooser(shareIntent, "Share Capture"))
        }
      },
    )
  }
}

@Composable
private fun VaultCaptureCard(
  capture: MediaCaptureEntity,
  onOpen: () -> Unit,
  onShare: () -> Unit,
  onDelete: () -> Unit,
) {
  val type = MediaCaptureType.fromName(capture.mediaType)
  val formattedDate = remember(capture.createdAt) {
    SimpleDateFormat("MMM dd, HH:mm:ss", Locale.US).format(Date(capture.createdAt))
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onOpen)
      .testTag("capture_card_${capture.id}"),
  ) {
    Column {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 10f)
          .background(Color(0xFF060B13)),
      ) {
        if (capture.thumbnailPath.isNotBlank()) {
          Image(
            painter = rememberAsyncImagePainter(model = File(capture.thumbnailPath)),
            contentDescription = capture.cameraName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        Surface(
          color = when (type) {
            MediaCaptureType.MOTION_SNAPSHOT -> AmberTelemetry
            MediaCaptureType.MJPEG_CLIP -> AlertCrimson
            MediaCaptureType.SNAPSHOT -> Color(0xAA0B1320)
          },
          shape = RoundedCornerShape(6.dp),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(8.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (type == MediaCaptureType.MJPEG_CLIP) {
              Icon(
                Icons.Default.VideoLibrary,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp),
              )
            }
            Text(
              text = if (type == MediaCaptureType.MJPEG_CLIP) {
                "${capture.frameCount} frames"
              } else {
                type.label
              },
              style = MonoTelemetryStyle,
              color = if (type == MediaCaptureType.MOTION_SNAPSHOT) Color.Black else Color.White,
            )
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = capture.cameraName,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "$formattedDate • ${formatBytes(capture.fileSizeBytes)}",
            style = MonoTelemetryStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onShare) {
          Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share))
        }
        IconButton(onClick = onDelete) {
          Icon(
            Icons.Default.Delete,
            contentDescription = stringResource(R.string.action_delete),
            tint = AlertCrimson,
          )
        }
      }
    }
  }
}

@Composable
private fun CapturePreviewDialog(
  capture: MediaCaptureEntity,
  onDismiss: () -> Unit,
  onLoadClipFrames: suspend (String) -> List<File>,
  onDelete: () -> Unit,
  onShare: () -> Unit,
) {
  val isClip = capture.mediaType == MediaCaptureType.MJPEG_CLIP.name
  var frames by remember(capture.id) { mutableStateOf<List<File>>(emptyList()) }
  var currentIndex by remember(capture.id) { mutableIntStateOf(0) }
  var isPlaying by remember(capture.id) { mutableStateOf(isClip) }

  LaunchedEffect(capture.id) {
    frames = if (isClip) {
      onLoadClipFrames(capture.filePath)
    } else {
      listOf(File(capture.filePath))
    }
  }

  LaunchedEffect(isPlaying, frames) {
    if (isClip && isPlaying && frames.size > 1) {
      while (true) {
        delay(140L)
        currentIndex = (currentIndex + 1) % frames.size
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.background,
      shape = MaterialTheme.shapes.large,
      modifier = Modifier
        .fillMaxWidth(0.92f)
        .padding(12.dp),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(text = capture.cameraName, style = MaterialTheme.typography.titleLarge)
            Text(
              text = MediaCaptureType.fromName(capture.mediaType).label,
              style = MonoTelemetryStyle,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Row {
            IconButton(onClick = onShare) {
              Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share))
            }
            IconButton(onClick = onDelete) {
              Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), tint = AlertCrimson)
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Default.Close, contentDescription = "Close")
            }
          }
        }

        Spacer(Modifier.height(10.dp))

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .background(Color.Black, MaterialTheme.shapes.medium),
          contentAlignment = Alignment.Center,
        ) {
          val activeFile = frames.getOrNull(currentIndex) ?: File(capture.thumbnailPath)
          if (activeFile.exists()) {
            Image(
              painter = rememberAsyncImagePainter(model = activeFile),
              contentDescription = capture.cameraName,
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }

        if (isClip && frames.isNotEmpty()) {
          Spacer(Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            IconButton(onClick = { isPlaying = !isPlaying }) {
              Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
              )
            }
            Slider(
              value = currentIndex.toFloat(),
              onValueChange = {
                isPlaying = false
                currentIndex = it.toInt().coerceIn(0, (frames.size - 1).coerceAtLeast(0))
              },
              valueRange = 0f..(frames.size - 1).coerceAtLeast(1).toFloat(),
              modifier = Modifier.weight(1f),
            )
            Text(
              text = "${currentIndex + 1}/${frames.size}",
              style = MonoTelemetryStyle,
            )
          }
        }
      }
    }
  }
}

private fun formatBytes(bytes: Long): String {
  return when {
    bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
  }
}
