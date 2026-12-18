package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.MonitorSettings
import com.example.ui.theme.MonoTelemetryStyle
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
  settings: MonitorSettings,
  onSetKeepScreenOn: (Boolean) -> Unit,
  onSetMotionAlertSound: (Boolean) -> Unit,
  onSetAutoSnapshotOnMotion: (Boolean) -> Unit,
  onSetMotionSensitivity: (Float) -> Unit,
  onSetShowOsdOverlay: (Boolean) -> Unit,
  onSetDarkTheme: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text(
          text = stringResource(R.string.settings_title),
          style = MaterialTheme.typography.headlineSmall,
        )
      }

      item {
        SettingSwitchCard(
          title = stringResource(R.string.setting_keep_screen_on),
          description = stringResource(R.string.setting_keep_screen_on_desc),
          checked = settings.keepScreenOn,
          onCheckedChange = onSetKeepScreenOn,
          testTag = "setting_keep_screen_on",
        )
      }

      item {
        SettingSwitchCard(
          title = stringResource(R.string.setting_osd_overlay),
          description = stringResource(R.string.setting_osd_overlay_desc),
          checked = settings.showOsdOverlay,
          onCheckedChange = onSetShowOsdOverlay,
          testTag = "setting_osd_overlay",
        )
      }

      item {
        SettingSwitchCard(
          title = stringResource(R.string.setting_motion_sound),
          description = stringResource(R.string.setting_motion_sound_desc),
          checked = settings.motionAlertSound,
          onCheckedChange = onSetMotionAlertSound,
          testTag = "setting_motion_sound",
        )
      }

      item {
        SettingSwitchCard(
          title = stringResource(R.string.setting_motion_auto_snap),
          description = stringResource(R.string.setting_motion_auto_snap_desc),
          checked = settings.autoSnapshotOnMotion,
          onCheckedChange = onSetAutoSnapshotOnMotion,
          testTag = "setting_motion_auto_snap",
        )
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = MaterialTheme.shapes.large,
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.setting_motion_sensitivity),
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "${(settings.motionSensitivity * 100).roundToInt()}%",
                style = MonoTelemetryStyle,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Spacer(Modifier.height(6.dp))
            Slider(
              value = settings.motionSensitivity,
              onValueChange = onSetMotionSensitivity,
              valueRange = 0.1f..1.0f,
              modifier = Modifier.testTag("setting_motion_sensitivity"),
            )
          }
        }
      }

      item {
        SettingSwitchCard(
          title = stringResource(R.string.setting_dark_theme),
          description = stringResource(R.string.setting_dark_theme_desc),
          checked = settings.darkTheme,
          onCheckedChange = onSetDarkTheme,
          testTag = "setting_dark_theme",
        )
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
          shape = MaterialTheme.shapes.medium,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "Device Runtime Profile",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) • ${Build.MANUFACTURER} ${Build.MODEL}",
              style = MonoTelemetryStyle,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Supports HTTP MJPEG, JPEG polling, RTSP (H.264/AAC), and HLS streams on Android 5.1 (API 22) and newer.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingSwitchCard(
  title: String,
  description: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    shape = MaterialTheme.shapes.large,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(2.dp))
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.testTag(testTag),
      )
    }
  }
}
