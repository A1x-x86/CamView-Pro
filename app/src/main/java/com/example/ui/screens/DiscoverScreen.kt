package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CameraEntity
import com.example.streaming.DiscoveredCamera
import com.example.ui.ScanUiState
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.SignalTeal

@Composable
fun DiscoverScreen(
  scanState: ScanUiState,
  existingCameras: List<CameraEntity>,
  onRefreshIp: () -> Unit,
  onStartScan: () -> Unit,
  onProbeAp: () -> Unit,
  onStopScan: () -> Unit,
  onAddDiscovered: (DiscoveredCamera) -> Unit,
  onOpenMonitor: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LaunchedEffect(Unit) {
    onRefreshIp()
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 820.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Text(
          text = stringResource(R.string.discover_title),
          style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = stringResource(R.string.discover_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = MaterialTheme.shapes.large,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = "Tablet IPv4 Interface",
                  style = MaterialTheme.typography.labelLarge,
                )
                Text(
                  text = scanState.localIp ?: "Not connected to Wi-Fi LAN",
                  style = MonoTelemetryStyle,
                  color = MaterialTheme.colorScheme.primary,
                )
              }

              if (scanState.isScanning) {
                OutlinedButton(
                  onClick = onStopScan,
                  modifier = Modifier.testTag("stop_scan_btn"),
                ) {
                  Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(stringResource(R.string.scan_stop))
                }
              } else {
                Button(
                  onClick = onStartScan,
                  modifier = Modifier.testTag("start_scan_btn"),
                ) {
                  Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(stringResource(R.string.scan_start))
                }
              }
            }

            val progress = scanState.progress
            if (scanState.isScanning || progress != null) {
              val fraction = if (progress != null && progress.totalHosts > 0) {
                progress.scannedHosts.toFloat() / progress.totalHosts.toFloat()
              } else {
                0f
              }
              LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth(),
              )
              if (progress != null) {
                Text(
                  text = "${progress.subnetLabel}: ${progress.scannedHosts}/${progress.totalHosts} hosts checked • ${progress.foundCameras.size} found",
                  style = MonoTelemetryStyle,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
          shape = MaterialTheme.shapes.large,
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Default.Router,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(28.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.ap_quick_connect_title),
                style = MaterialTheme.typography.titleSmall,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = stringResource(R.string.ap_quick_connect_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            FilledTonalButton(
              onClick = onProbeAp,
              enabled = !scanState.isScanning,
              modifier = Modifier.testTag("probe_ap_btn"),
            ) {
              Text(stringResource(R.string.probe_ap_gateway))
            }
          }
        }
      }

      val foundList = scanState.progress?.foundCameras.orEmpty()
      if (foundList.isNotEmpty()) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Discovered Camera Endpoints (${foundList.size})",
              style = MaterialTheme.typography.titleMedium,
            )
            FilledTonalButton(onClick = onOpenMonitor) {
              Text(stringResource(R.string.nav_monitor))
            }
          }
        }

        items(foundList, key = { "${it.ip}:${it.port}:${it.suggestedUrl}" }) { discovered ->
          val alreadyAdded = existingCameras.any {
            it.streamUrl.equals(discovered.suggestedUrl, ignoreCase = true)
          }
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = MaterialTheme.shapes.medium,
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small,
              ) {
                Icon(
                  imageVector = Icons.Default.Videocam,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(10.dp),
                )
              }

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${discovered.ip}:${discovered.port} • ${discovered.serviceLabel}",
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text = discovered.suggestedUrl,
                  style = MonoTelemetryStyle,
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              if (alreadyAdded) {
                FilledTonalButton(onClick = onOpenMonitor) {
                  Icon(Icons.Default.Check, contentDescription = null, tint = SignalTeal, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Added")
                }
              } else {
                Button(
                  onClick = { onAddDiscovered(discovered) },
                  modifier = Modifier.testTag("add_discovered_${discovered.ip}_${discovered.port}"),
                ) {
                  Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Add")
                }
              }
            }
          }
        }
      } else if (scanState.progress?.isFinished == true) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = MaterialTheme.shapes.medium,
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Text(
                text = "No open camera ports responded on ${scanState.progress.subnetLabel}.",
                style = MaterialTheme.typography.titleSmall,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = "Verify the camera is powered on and your tablet is connected to the camera's Wi-Fi hotspot or same router, or add its stream URL manually from the Monitor tab.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
