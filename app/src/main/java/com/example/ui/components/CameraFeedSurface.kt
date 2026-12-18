package com.example.ui.components

import android.net.Uri
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import com.example.R
import com.example.data.local.CameraEntity
import com.example.data.model.CameraProtocol
import com.example.data.model.NightFilterMode
import com.example.streaming.CameraFeedRuntime
import com.example.streaming.StreamStatus
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AmberTelemetry
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.SignalTeal
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CameraFeedTile(
  camera: CameraEntity,
  runtime: CameraFeedRuntime,
  isSelected: Boolean,
  showOsd: Boolean,
  enableGestures: Boolean,
  onSelect: () -> Unit,
  onOpenFullscreen: () -> Unit,
  onReconnect: () -> Unit,
  onRegisterTextureView: (Long, TextureView?) -> Unit,
  onExoRuntimeUpdate: (Long, StreamStatus, String?, String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor by animateColorAsState(
    targetValue = when {
      runtime.isMotionTriggered -> AlertCrimson
      isSelected -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.outline
    },
    label = "tileBorderColor",
  )

  var scale by remember(camera.id) { mutableFloatStateOf(1f) }
  var offset by remember(camera.id) { mutableStateOf(Offset.Zero) }

  var liveClock by remember { mutableStateOf("") }
  LaunchedEffect(showOsd) {
    if (showOsd) {
      val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
      while (true) {
        liveClock = fmt.format(Date())
        delay(1000L)
      }
    }
  }

  val colorFilter = remember(camera.nightFilter) {
    nightFilterColorFilter(NightFilterMode.fromName(camera.nightFilter))
  }

  val resolvedProtocol = remember(camera.streamUrl, camera.protocol) {
    CameraProtocol.inferFromUrl(camera.streamUrl, CameraProtocol.fromName(camera.protocol))
  }

  Surface(
    modifier = modifier
      .clip(MaterialTheme.shapes.medium)
      .border(
        width = if (isSelected || runtime.isMotionTriggered) 2.dp else 1.dp,
        color = borderColor,
        shape = MaterialTheme.shapes.medium,
      )
      .clickable(onClick = onSelect)
      .testTag("camera_tile_${camera.id}"),
    color = Color(0xFF060B13),
    shape = MaterialTheme.shapes.medium,
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .then(
          if (enableGestures) {
            Modifier
              .pointerInput(camera.id) {
                detectTapGestures(
                  onDoubleTap = {
                    if (scale > 1.05f) {
                      scale = 1f
                      offset = Offset.Zero
                    } else {
                      scale = 2.2f
                    }
                  },
                )
              }
              .pointerInput(camera.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                  val newScale = (scale * zoom).coerceIn(1f, 4f)
                  scale = newScale
                  offset = if (newScale <= 1.02f) {
                    Offset.Zero
                  } else {
                    Offset(
                      x = (offset.x + pan.x).coerceIn(-600f, 600f),
                      y = (offset.y + pan.y).coerceIn(-600f, 600f),
                    )
                  }
                }
              }
          } else {
            Modifier
          },
        ),
    ) {
      val videoTransformModifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          scaleX = scale * (if (camera.flipHorizontal) -1f else 1f)
          scaleY = scale * (if (camera.flipVertical) -1f else 1f)
          rotationZ = camera.rotationDegrees.toFloat()
          translationX = offset.x
          translationY = offset.y
        }

      if (resolvedProtocol == CameraProtocol.RTSP || resolvedProtocol == CameraProtocol.HLS) {
        ExoRtspHlsSurface(
          camera = camera,
          protocol = resolvedProtocol,
          onRegisterTextureView = onRegisterTextureView,
          onExoRuntimeUpdate = onExoRuntimeUpdate,
          modifier = videoTransformModifier,
        )
      } else {
        val bmp = runtime.latestBitmap
        if (bmp != null) {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = camera.name,
            contentScale = ContentScale.Fit,
            colorFilter = colorFilter,
            modifier = videoTransformModifier,
          )
        }
      }

      // Connecting / Error Overlay
      if (runtime.status == StreamStatus.CONNECTING && runtime.latestBitmap == null) {
        Column(
          modifier = Modifier
            .align(Alignment.Center)
            .padding(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(32.dp),
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 3.dp,
          )
          Spacer(Modifier.height(10.dp))
          Text(
            text = stringResource(R.string.status_connecting),
            style = MonoTelemetryStyle,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      } else if (runtime.status == StreamStatus.ERROR && runtime.latestBitmap == null) {
        Column(
          modifier = Modifier
            .align(Alignment.Center)
            .padding(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            imageVector = Icons.Default.VideocamOff,
            contentDescription = null,
            tint = AlertCrimson,
            modifier = Modifier.size(32.dp),
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text = runtime.errorMessage ?: stringResource(R.string.status_offline),
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFCBD5E1),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(Modifier.height(6.dp))
          TextButton(onClick = onReconnect) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.action_reconnect))
          }
        }
      }

      // Top HUD Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.TopStart)
          .background(Color(0x88070D17))
          .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          val dotColor = when (runtime.status) {
            StreamStatus.LIVE -> SignalTeal
            StreamStatus.CONNECTING -> AmberTelemetry
            StreamStatus.ERROR -> AlertCrimson
            StreamStatus.IDLE -> Color.Gray
          }
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(dotColor),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = camera.name,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (runtime.isRecording) {
            Spacer(Modifier.width(8.dp))
            Surface(
              color = AlertCrimson,
              shape = RoundedCornerShape(4.dp),
            ) {
              Text(
                text = "REC ${runtime.recordFrameCount}f",
                style = MonoTelemetryStyle,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
              )
            }
          }
          if (runtime.isMotionTriggered) {
            Spacer(Modifier.width(6.dp))
            Surface(
              color = AmberTelemetry,
              shape = RoundedCornerShape(4.dp),
            ) {
              Text(
                text = stringResource(R.string.status_motion),
                style = MonoTelemetryStyle,
                color = Color.Black,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
              )
            }
          }
        }

        IconButton(
          onClick = onOpenFullscreen,
          modifier = Modifier.testTag("fullscreen_btn_${camera.id}"),
        ) {
          Icon(
            imageVector = Icons.Default.Fullscreen,
            contentDescription = stringResource(R.string.action_fullscreen),
            tint = Color.White,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      // Bottom OSD Telemetry
      if (showOsd) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomStart)
            .background(Color(0x88070D17))
            .padding(horizontal = 10.dp, vertical = 5.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val telemetryText = if (resolvedProtocol == CameraProtocol.RTSP || resolvedProtocol == CameraProtocol.HLS) {
            "${resolvedProtocol.name} • ${runtime.resolution}"
          } else {
            String.format(
              Locale.US,
              "%.1f FPS • %d kbps • %s",
              runtime.fps,
              runtime.kbps,
              runtime.resolution,
            )
          }
          Text(
            text = telemetryText,
            style = MonoTelemetryStyle,
            color = Color(0xFF94A3B8),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = liveClock,
            style = MonoTelemetryStyle,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@OptIn(UnstableApi::class)
@Composable
private fun ExoRtspHlsSurface(
  camera: CameraEntity,
  protocol: CameraProtocol,
  onRegisterTextureView: (Long, TextureView?) -> Unit,
  onExoRuntimeUpdate: (Long, StreamStatus, String?, String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val effectiveUri = remember(camera.streamUrl, camera.username, camera.password) {
    injectRtspCredentials(camera.streamUrl, camera.username, camera.password)
  }

  val player = remember(camera.id, effectiveUri, protocol) {
    ExoPlayer.Builder(context).build().apply {
      playWhenReady = true
      val mediaItem = MediaItem.fromUri(Uri.parse(effectiveUri))
      if (protocol == CameraProtocol.RTSP) {
        val rtspSource = RtspMediaSource.Factory()
          .setForceUseRtpTcp(false)
          .setTimeoutMs(4500L)
          .createMediaSource(mediaItem)
        setMediaSource(rtspSource)
      } else {
        setMediaItem(mediaItem)
      }
      prepare()
    }
  }

  DisposableEffect(player, camera.id) {
    onExoRuntimeUpdate(camera.id, StreamStatus.CONNECTING, null, null)
    val listener = object : Player.Listener {
      override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
          Player.STATE_BUFFERING -> onExoRuntimeUpdate(camera.id, StreamStatus.CONNECTING, null, null)
          Player.STATE_READY -> onExoRuntimeUpdate(camera.id, StreamStatus.LIVE, null, null)
          Player.STATE_ENDED -> onExoRuntimeUpdate(camera.id, StreamStatus.ERROR, null, "Stream ended")
          Player.STATE_IDLE -> Unit
        }
      }

      override fun onVideoSizeChanged(videoSize: VideoSize) {
        if (videoSize.width > 0 && videoSize.height > 0) {
          onExoRuntimeUpdate(
            camera.id,
            StreamStatus.LIVE,
            "${videoSize.width}×${videoSize.height}",
            null,
          )
        }
      }

      override fun onPlayerError(error: PlaybackException) {
        onExoRuntimeUpdate(
          camera.id,
          StreamStatus.ERROR,
          null,
          error.localizedMessage ?: "RTSP/HLS playback failed",
        )
      }
    }
    player.addListener(listener)
    onDispose {
      player.removeListener(listener)
      player.clearVideoTextureView(null)
      onRegisterTextureView(camera.id, null)
      player.release()
    }
  }

  AndroidView(
    modifier = modifier,
    factory = { ctx ->
      TextureView(ctx).apply {
        layoutParams = ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
        player.setVideoTextureView(this)
        onRegisterTextureView(camera.id, this)
      }
    },
    update = { tv ->
      player.setVideoTextureView(tv)
      onRegisterTextureView(camera.id, tv)
    },
  )
}

private fun injectRtspCredentials(url: String, username: String, password: String): String {
  val trimmed = url.trim()
  if (username.isBlank() || trimmed.contains("@")) return trimmed
  val schemeSep = trimmed.indexOf("://")
  if (schemeSep <= 0) return trimmed
  val scheme = trimmed.substring(0, schemeSep + 3)
  val rest = trimmed.substring(schemeSep + 3)
  val encUser = Uri.encode(username)
  val encPass = Uri.encode(password)
  return "$scheme$encUser:$encPass@$rest"
}

private fun nightFilterColorFilter(mode: NightFilterMode): ColorFilter? {
  return when (mode) {
    NightFilterMode.NONE -> null
    NightFilterMode.NIGHT_BOOST -> {
      val matrix = ColorMatrix(
        floatArrayOf(
          1.35f, 0f, 0f, 0f, 35f,
          0f, 1.45f, 0f, 0f, 45f,
          0f, 0f, 1.35f, 0f, 35f,
          0f, 0f, 0f, 1f, 0f,
        ),
      )
      ColorFilter.colorMatrix(matrix)
    }
    NightFilterMode.MONOCHROME -> {
      val matrix = ColorMatrix().apply { setToSaturation(0f) }
      ColorFilter.colorMatrix(matrix)
    }
    NightFilterMode.HIGH_CONTRAST -> {
      val c = 1.45f
      val t = (-0.5f * c + 0.5f) * 255f
      val matrix = ColorMatrix(
        floatArrayOf(
          c, 0f, 0f, 0f, t,
          0f, c, 0f, 0f, t,
          0f, 0f, c, 0f, t,
          0f, 0f, 0f, 1f, 0f,
        ),
      )
      ColorFilter.colorMatrix(matrix)
    }
  }
}
