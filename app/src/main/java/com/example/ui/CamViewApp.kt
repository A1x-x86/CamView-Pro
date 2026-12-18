package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.navigation.DiscoverRoute
import com.example.ui.navigation.MonitorRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.VaultRoute
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.MonitorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultScreen

private data class TopNavItem(
  val route: Any,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

@Composable
fun CamViewApp(
  viewModel: MainViewModel,
  modifier: Modifier = Modifier,
) {
  val cameras by viewModel.cameras.collectAsStateWithLifecycle()
  val captures by viewModel.captures.collectAsStateWithLifecycle()
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val feedStates by viewModel.feedStates.collectAsStateWithLifecycle()
  val selectedCameraId by viewModel.selectedCameraId.collectAsStateWithLifecycle()
  val fullscreenCameraId by viewModel.fullscreenCameraId.collectAsStateWithLifecycle()
  val scanState by viewModel.scanState.collectAsStateWithLifecycle()

  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(Unit) {
    viewModel.events.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  val navItems = remember {
    listOf(
      TopNavItem(MonitorRoute, R.string.nav_monitor, Icons.Filled.Videocam, Icons.Outlined.Videocam),
      TopNavItem(DiscoverRoute, R.string.nav_discover, Icons.Filled.Radar, Icons.Outlined.Radar),
      TopNavItem(VaultRoute, R.string.nav_vault, Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary),
      TopNavItem(SettingsRoute, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings),
    )
  }

  val navigateToRoute: (Any) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  val isFullscreen = fullscreenCameraId != null

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useNavRail && !isFullscreen) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            navItems.forEach { item ->
              val selected = currentDestination?.hasRoute(item.route::class) == true
              val label = stringResource(item.labelRes)
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToRoute(item.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavRail && !isFullscreen) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            navItems.forEach { item ->
              val selected = currentDestination?.hasRoute(item.route::class) == true
              val label = stringResource(item.labelRes)
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToRoute(item.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = MonitorRoute,
          modifier = Modifier
            .weight(1f)
            .fillMaxSize(),
        ) {
          composable<MonitorRoute> {
            MonitorScreen(
              cameras = cameras,
              feedStates = feedStates,
              selectedCameraId = selectedCameraId,
              fullscreenCameraId = fullscreenCameraId,
              settings = settings,
              onSelectCamera = viewModel::selectCamera,
              onOpenFullscreen = viewModel::openFullscreen,
              onCloseFullscreen = viewModel::closeFullscreen,
              onSaveCamera = viewModel::saveCamera,
              onDeleteCamera = viewModel::deleteCamera,
              onToggleFlipH = viewModel::toggleFlipHorizontal,
              onToggleFlipV = viewModel::toggleFlipVertical,
              onRotate90 = viewModel::rotateClockwise,
              onCycleNightFilter = viewModel::cycleNightFilter,
              onToggleMotionArmed = viewModel::toggleMotionArmed,
              onCaptureSnapshot = viewModel::captureSnapshot,
              onToggleRecording = viewModel::toggleRecording,
              onReconnect = viewModel::reconnectCamera,
              onTriggerAuxCgi = viewModel::triggerAuxiliaryCommand,
              onToggleQuadLayout = viewModel::setQuadLayout,
              onToggleKeepScreenOn = viewModel::setKeepScreenOn,
              onNavigateToDiscover = { navigateToRoute(DiscoverRoute) },
              onRegisterTextureView = viewModel::registerTextureView,
              onExoRuntimeUpdate = viewModel::updateExoPlayerRuntime,
            )
          }

          composable<DiscoverRoute> {
            DiscoverScreen(
              scanState = scanState,
              existingCameras = cameras,
              onRefreshIp = viewModel::refreshLocalIp,
              onStartScan = viewModel::startLanScan,
              onProbeAp = viewModel::probeApGateway,
              onStopScan = viewModel::stopScan,
              onAddDiscovered = viewModel::addDiscoveredCamera,
              onOpenMonitor = { navigateToRoute(MonitorRoute) },
            )
          }

          composable<VaultRoute> {
            VaultScreen(
              captures = captures,
              onDeleteCapture = viewModel::deleteCapture,
              onLoadClipFrames = viewModel::loadClipFrames,
              onGetShareUri = viewModel::getShareUri,
            )
          }

          composable<SettingsRoute> {
            SettingsScreen(
              settings = settings,
              onSetKeepScreenOn = viewModel::setKeepScreenOn,
              onSetMotionAlertSound = viewModel::setMotionAlertSound,
              onSetAutoSnapshotOnMotion = viewModel::setAutoSnapshotOnMotion,
              onSetMotionSensitivity = viewModel::setMotionSensitivity,
              onSetShowOsdOverlay = viewModel::setShowOsdOverlay,
              onSetDarkTheme = viewModel::setDarkTheme,
            )
          }
        }
      }
    }
  }
}
