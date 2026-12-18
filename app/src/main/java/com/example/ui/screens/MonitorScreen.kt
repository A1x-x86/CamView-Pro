package com.example.ui.screens

import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CameraEntity
import com.example.data.model.NightFilterMode
import com.example.data.preferences.MonitorSettings
import com.example.streaming.CameraFeedRuntime
import com.example.streaming.StreamStatus
import com.example.ui.components.AddEditCameraDialog
import com.example.ui.components.CameraFeedTile
import com.example.ui.theme.AlertCrimson

@Composable
fun MonitorScreen(
  cameras: List<CameraEntity>,
  feedStates: Map<Long, CameraFeedRuntime>,
  selectedCameraId: Long?,
  fullscreenCameraId: Long?,
  settings: MonitorSettings,
  onSelectCamera: (Long) -> Unit,
  onOpenFullscreen: (Long) -> Unit,
  onCloseFullscreen: () -> Unit,
  onSaveCamera: (
    existingId: Long,
    name: String,
    streamUrl: String,
    protocol: com.example.data.model.CameraProtocol,
    username: String,
    password: String,
    auxiliaryCgiUrl: String,
  ) -> Unit,
  onDeleteCamera: (Long) -> Unit,
  onToggleFlipH: (CameraEntity) -> Unit,
  onToggleFlipV: (CameraEntity) -> Unit,
  onRotate90: (CameraEntity) -> Unit,
  onCycleNightFilter: (CameraEntity) -> Unit,
  onToggleMotionArmed: (CameraEntity) -> Unit,
  onCaptureSnapshot: (CameraEntity) -> Unit,
  onToggleRecording: (CameraEntity) -> Unit,
  onReconnect: (CameraEntity) -> Unit,
  onTriggerAuxCgi: (CameraEntity) -> Unit,
  onToggleQuadLayout: (Boolean) -> Unit,
  onToggleKeepScreenOn: (Boolean) -> Unit,
  onNavigateToDiscover: () -> Unit,
  onRegisterTextureView: (Long, TextureView?) -> Unit,
  onExoRuntimeUpdate: (Long, StreamStatus, String?, String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAddDialog by remember { mutableStateOf(false) }
  var editingCamera by remember { mutableStateOf<CameraEntity?>(null) }

  val fullscreenCam = cameras.firstOrNull { it.id == fullscreenCameraId }
  if (fullscreenCam != null) {
    BackHandler { onCloseFullscreen() }
    FullscreenCameraOverlay(
      camera = fullscreenCam,
      runtime = feedStates[fullscreenCam.id] ?: CameraFeedRuntime(),
      showOsd = settings.showOsdOverlay,
      onExit = onCloseFullscreen,
      onSnapshot = { onCaptureSnapshot(fullscreenCam) },
      onToggleRecord = { onToggleRecording(fullscreenCam) },
      onToggleMotion = { onToggleMotionArmed(fullscreenCam) },
      onCycleNightFilter = { onCycleNightFilter(fullscreenCam) },
      onRotate = { onRotate90(fullscreenCam) },
      onReconnect = { onReconnect(fullscreenCam) },
      onRegisterTextureView = onRegisterTextureView,
      onExoRuntimeUpdate = onExoRuntimeUpdate,
    )
    return
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    // Top Monitor Header Bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.monitor_title),
          style = MaterialTheme.typography.headlineSmall,
        )
        Text(
          text = "${cameras.size} camera${if (cameras.size == 1) "" else "s"} configured",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (cameras.isNotEmpty()) {
          FilledTonalIconToggleButton(
            checked = settings.keepScreenOn,
            onCheckedChange = onToggleKeepScreenOn,
            modifier = Modifier.testTag("keep_screen_on_toggle"),
          ) {
            Icon(
              imageVector = Icons.Default.ScreenLockPortrait,
              contentDescription = stringResource(R.string.setting_keep_screen_on),
              modifier = Modifier.size(20.dp),
            )
          }

          FilledTonalIconToggleButton(
            checked = settings.quadLayout,
            onCheckedChange = onToggleQuadLayout,
            modifier = Modifier.testTag("layout_mode_toggle"),
          ) {
            Icon(
              imageVector = if (settings.quadLayout) Icons.Default.GridView else Icons.Default.ViewAgenda,
              contentDescription = if (settings.quadLayout) {
                stringResource(R.string.layout_quad)
              } else {
                stringResource(R.string.layout_single)
              },
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Button(
          onClick = { showAddDialog = true },
          modifier = Modifier.testTag("add_camera_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.action_add_camera))
        }
      }
    }

    Spacer(Modifier.height(12.dp))

    if (cameras.isEmpty()) {
      EmptyCamerasState(
        onScanWifi = onNavigateToDiscover,
        onAddCamera = { showAddDialog = true },
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState()),
      )
    } else {
      val selectedCamera = cameras.firstOrNull { it.id == selectedCameraId } ?: cameras.first()
      val selectedRuntime = feedStates[selectedCamera.id] ?: CameraFeedRuntime()

      BoxWithConstraints(modifier = Modifier.weight(1f)) {
        val isWide = maxWidth >= 680.dp
        if (settings.quadLayout && cameras.size > 1) {
          val columns = if (isWide) 2 else 1
          LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            items(cameras, key = { it.id }) { cam ->
              CameraFeedTile(
                camera = cam,
                runtime = feedStates[cam.id] ?: CameraFeedRuntime(),
                isSelected = cam.id == selectedCamera.id,
                showOsd = settings.showOsdOverlay,
                enableGestures = false,
                onSelect = { onSelectCamera(cam.id) },
                onOpenFullscreen = { onOpenFullscreen(cam.id) },
                onReconnect = { onReconnect(cam) },
                onRegisterTextureView = onRegisterTextureView,
                onExoRuntimeUpdate = onExoRuntimeUpdate,
                modifier = Modifier
                  .fillMaxWidth()
                  .aspectRatio(16f / 10f),
              )
            }
          }
        } else {
          Column(modifier = Modifier.fillMaxSize()) {
            if (cameras.size > 1) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState())
                  .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                cameras.forEach { cam ->
                  FilterChip(
                    selected = cam.id == selectedCamera.id,
                    onClick = { onSelectCamera(cam.id) },
                    label = { Text(cam.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                  )
                }
              }
            }

            CameraFeedTile(
              camera = selectedCamera,
              runtime = selectedRuntime,
              isSelected = true,
              showOsd = settings.showOsdOverlay,
              enableGestures = true,
              onSelect = { },
              onOpenFullscreen = { onOpenFullscreen(selectedCamera.id) },
              onReconnect = { onReconnect(selectedCamera) },
              onRegisterTextureView = onRegisterTextureView,
              onExoRuntimeUpdate = onExoRuntimeUpdate,
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            )
          }
        }
      }

      Spacer(Modifier.height(10.dp))

      // Active Camera Control Dock
      CameraControlDock(
        camera = selectedCamera,
        runtime = selectedRuntime,
        onSnapshot = { onCaptureSnapshot(selectedCamera) },
        onToggleRecord = { onToggleRecording(selectedCamera) },
        onToggleMotion = { onToggleMotionArmed(selectedCamera) },
        onFlipH = { onToggleFlipH(selectedCamera) },
        onFlipV = { onToggleFlipV(selectedCamera) },
        onRotate = { onRotate90(selectedCamera) },
        onCycleNightFilter = { onCycleNightFilter(selectedCamera) },
        onReconnect = { onReconnect(selectedCamera) },
        onTriggerAuxCgi = { onTriggerAuxCgi(selectedCamera) },
        onEdit = { editingCamera = selectedCamera },
        onDelete = { onDeleteCamera(selectedCamera.id) },
      )
    }
  }

  if (showAddDialog) {
    AddEditCameraDialog(
      onDismiss = { showAddDialog = false },
      onSave = { existingId, name, url, protocol, user, pass, cgi ->
        onSaveCamera(existingId, name, url, protocol, user, pass, cgi)
        showAddDialog = false
      },
    )
  }

  editingCamera?.let { camToEdit ->
    AddEditCameraDialog(
      initialCamera = camToEdit,
      onDismiss = { editingCamera = null },
      onSave = { existingId, name, url, protocol, user, pass, cgi ->
        onSaveCamera(existingId, name, url, protocol, user, pass, cgi)
        editingCamera = null
      },
    )
  }
}

@Composable
private fun CameraControlDock(
  camera: CameraEntity,
  runtime: CameraFeedRuntime,
  onSnapshot: () -> Unit,
  onToggleRecord: () -> Unit,
  onToggleMotion: () -> Unit,
  onFlipH: () -> Unit,
  onFlipV: () -> Unit,
  onRotate: () -> Unit,
  onCycleNightFilter: () -> Unit,
  onReconnect: () -> Unit,
  onTriggerAuxCgi: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val nightMode = NightFilterMode.fromName(camera.nightFilter)

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = camera.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = camera.streamUrl,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row {
          IconButton(onClick = onReconnect, modifier = Modifier.testTag("reconnect_camera_btn")) {
            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.action_reconnect))
          }
          IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_camera_btn")) {
            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit_camera))
          }
          IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_camera_btn")) {
            Icon(
              Icons.Default.Delete,
              contentDescription = stringResource(R.string.action_delete_camera),
              tint = AlertCrimson,
            )
          }
        }
      }

      Spacer(Modifier.height(8.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        DockActionChip(
          icon = Icons.Default.CameraAlt,
          label = stringResource(R.string.action_snapshot),
          active = false,
          onClick = onSnapshot,
          testTag = "snapshot_btn",
        )
        DockActionChip(
          icon = if (runtime.isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
          label = if (runtime.isRecording) {
            stringResource(R.string.action_stop_record)
          } else {
            stringResource(R.string.action_record)
          },
          active = runtime.isRecording,
          activeColor = AlertCrimson,
          onClick = onToggleRecord,
          testTag = "record_btn",
        )
        DockActionChip(
          icon = if (camera.motionArmed) Icons.Default.NotificationsActive else Icons.Outlined.NotificationsOff,
          label = stringResource(R.string.action_motion_arm),
          active = camera.motionArmed,
          onClick = onToggleMotion,
          testTag = "motion_arm_btn",
        )
        DockActionChip(
          icon = Icons.Default.NightlightRound,
          label = nightMode.displayName,
          active = nightMode != NightFilterMode.NONE,
          onClick = onCycleNightFilter,
          testTag = "night_filter_btn",
        )
        DockActionChip(
          icon = Icons.Default.Flip,
          label = stringResource(R.string.action_flip_h),
          active = camera.flipHorizontal,
          onClick = onFlipH,
          testTag = "flip_h_btn",
        )
        DockActionChip(
          icon = Icons.Default.Flip,
          label = stringResource(R.string.action_flip_v),
          active = camera.flipVertical,
          onClick = onFlipV,
          testTag = "flip_v_btn",
        )
        DockActionChip(
          icon = Icons.Default.RotateRight,
          label = "${camera.rotationDegrees}°",
          active = camera.rotationDegrees != 0,
          onClick = onRotate,
          testTag = "rotate_btn",
        )
        if (camera.auxiliaryCgiUrl.isNotBlank()) {
          DockActionChip(
            icon = Icons.Default.Bolt,
            label = stringResource(R.string.action_auxiliary_cgi),
            active = false,
            onClick = onTriggerAuxCgi,
            testTag = "aux_cgi_btn",
          )
        }
      }
    }
  }
}

@Composable
private fun DockActionChip(
  icon: ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  testTag: String,
  activeColor: Color = MaterialTheme.colorScheme.primary,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = if (active) activeColor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = Modifier
      .height(48.dp)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (active) activeColor else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (active) activeColor else MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun EmptyCamerasState(
  onScanWifi: () -> Unit,
  onAddCamera: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_camera_radar),
        contentDescription = stringResource(R.string.empty_cameras_title),
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxWidth()
          .height(210.dp)
          .clip(MaterialTheme.shapes.large),
      )
      Spacer(Modifier.height(20.dp))
      Text(
        text = stringResource(R.string.empty_cameras_title),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(8.dp))
      Text(
        text = stringResource(R.string.empty_cameras_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(20.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilledTonalButton(
          onClick = onScanWifi,
          modifier = Modifier.testTag("empty_scan_wifi_btn"),
        ) {
          Icon(Icons.Default.WifiFind, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.action_scan_wifi))
        }
        Button(
          onClick = onAddCamera,
          modifier = Modifier.testTag("empty_add_camera_btn"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.action_add_camera))
        }
      }
    }
  }
}

@Composable
private fun FullscreenCameraOverlay(
  camera: CameraEntity,
  runtime: CameraFeedRuntime,
  showOsd: Boolean,
  onExit: () -> Unit,
  onSnapshot: () -> Unit,
  onToggleRecord: () -> Unit,
  onToggleMotion: () -> Unit,
  onCycleNightFilter: () -> Unit,
  onRotate: () -> Unit,
  onReconnect: () -> Unit,
  onRegisterTextureView: (Long, TextureView?) -> Unit,
  onExoRuntimeUpdate: (Long, StreamStatus, String?, String?) -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black),
  ) {
    CameraFeedTile(
      camera = camera,
      runtime = runtime,
      isSelected = true,
      showOsd = showOsd,
      enableGestures = true,
      onSelect = {},
      onOpenFullscreen = onExit,
      onReconnect = onReconnect,
      onRegisterTextureView = onRegisterTextureView,
      onExoRuntimeUpdate = onExoRuntimeUpdate,
      modifier = Modifier.fillMaxSize(),
    )

    Surface(
      color = Color(0xAA0B1320),
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 36.dp, start = 16.dp, end = 16.dp),
    ) {
      Row(
        modifier = Modifier
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onSnapshot) {
          Icon(Icons.Default.CameraAlt, contentDescription = stringResource(R.string.action_snapshot), tint = Color.White)
        }
        IconButton(onClick = onToggleRecord) {
          Icon(
            imageVector = if (runtime.isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
            contentDescription = stringResource(R.string.action_record),
            tint = if (runtime.isRecording) AlertCrimson else Color.White,
          )
        }
        IconButton(onClick = onToggleMotion) {
          Icon(
            imageVector = if (camera.motionArmed) Icons.Default.NotificationsActive else Icons.Outlined.NotificationsOff,
            contentDescription = stringResource(R.string.action_motion_arm),
            tint = if (camera.motionArmed) MaterialTheme.colorScheme.primary else Color.White,
          )
        }
        IconButton(onClick = onCycleNightFilter) {
          Icon(Icons.Default.NightlightRound, contentDescription = stringResource(R.string.action_night_filter), tint = Color.White)
        }
        IconButton(onClick = onRotate) {
          Icon(Icons.Default.RotateRight, contentDescription = stringResource(R.string.action_rotate), tint = Color.White)
        }
        IconButton(onClick = onExit, modifier = Modifier.testTag("exit_fullscreen_btn")) {
          Icon(Icons.Default.CloseFullscreen, contentDescription = "Exit Fullscreen", tint = Color.White)
        }
      }
    }
  }
}
