package com.example.ui

import android.app.Application
import android.net.Uri
import android.view.TextureView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.CameraEntity
import com.example.data.local.MediaCaptureEntity
import com.example.data.model.CameraProtocol
import com.example.data.preferences.MonitorPreferencesRepository
import com.example.data.preferences.MonitorSettings
import com.example.data.repository.CameraRepository
import com.example.data.repository.MediaRepository
import com.example.streaming.CameraFeedRuntime
import com.example.streaming.DiscoveredCamera
import com.example.streaming.LanCameraScanner
import com.example.streaming.MjpegStreamClient
import com.example.streaming.ScanProgress
import com.example.streaming.StreamManager
import com.example.streaming.StreamStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class ScanUiState(
  val isScanning: Boolean = false,
  val localIp: String? = null,
  val progress: ScanProgress? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val db = AppDatabase.getInstance(application)
  private val cameraRepository = CameraRepository(db.cameraDao())
  private val mediaRepository = MediaRepository(application, db.mediaCaptureDao())
  private val prefsRepository = MonitorPreferencesRepository(application)
  private val mjpegClient = MjpegStreamClient()
  private val scanner = LanCameraScanner()
  private val streamManager = StreamManager(viewModelScope, mjpegClient, mediaRepository)

  val cameras: StateFlow<List<CameraEntity>> = cameraRepository.cameras
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val captures: StateFlow<List<MediaCaptureEntity>> = mediaRepository.captures
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val settings: StateFlow<MonitorSettings> = prefsRepository.settingsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonitorSettings())

  val feedStates: StateFlow<Map<Long, CameraFeedRuntime>> = streamManager.feedStates
  val events: SharedFlow<String> = streamManager.events

  private val _selectedCameraId = MutableStateFlow<Long?>(null)
  val selectedCameraId: StateFlow<Long?> = _selectedCameraId.asStateFlow()

  private val _fullscreenCameraId = MutableStateFlow<Long?>(null)
  val fullscreenCameraId: StateFlow<Long?> = _fullscreenCameraId.asStateFlow()

  private val _scanState = MutableStateFlow(
    ScanUiState(localIp = scanner.detectLocalIpv4Address()),
  )
  val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

  private var scanJob: Job? = null

  init {
    viewModelScope.launch {
      settings.collectLatest { s ->
        streamManager.updateSettings(s)
      }
    }
    viewModelScope.launch {
      cameras.collectLatest { list ->
        streamManager.syncActiveCameras(list)
        val currentSelected = _selectedCameraId.value
        if (list.isEmpty()) {
          _selectedCameraId.value = null
          _fullscreenCameraId.value = null
        } else if (currentSelected == null || list.none { it.id == currentSelected }) {
          _selectedCameraId.value = list.first().id
        }
      }
    }
  }

  fun selectCamera(cameraId: Long) {
    _selectedCameraId.value = cameraId
  }

  fun openFullscreen(cameraId: Long) {
    _selectedCameraId.value = cameraId
    _fullscreenCameraId.value = cameraId
  }

  fun closeFullscreen() {
    _fullscreenCameraId.value = null
  }

  fun saveCamera(
    existingId: Long = 0L,
    name: String,
    streamUrl: String,
    protocol: CameraProtocol,
    username: String,
    password: String,
    auxiliaryCgiUrl: String,
  ) {
    viewModelScope.launch {
      val existing = if (existingId != 0L) cameraRepository.getCamera(existingId) else null
      val entity = existing?.copy(
        name = name.trim(),
        streamUrl = streamUrl.trim(),
        protocol = protocol.name,
        username = username.trim(),
        password = password,
        auxiliaryCgiUrl = auxiliaryCgiUrl.trim(),
      ) ?: CameraEntity(
        name = name.trim(),
        streamUrl = streamUrl.trim(),
        protocol = protocol.name,
        username = username.trim(),
        password = password,
        auxiliaryCgiUrl = auxiliaryCgiUrl.trim(),
        displayOrder = cameras.value.size,
      )
      val savedId = cameraRepository.saveCamera(entity)
      _selectedCameraId.value = savedId
    }
  }

  fun addDiscoveredCamera(discovered: DiscoveredCamera) {
    viewModelScope.launch {
      val alreadyExists = cameras.value.any { it.streamUrl.equals(discovered.suggestedUrl, ignoreCase = true) }
      if (alreadyExists) return@launch
      val count = cameras.value.size + 1
      val entity = CameraEntity(
        name = "Wi-Fi Cam $count (${discovered.ip.substringAfterLast('.')})",
        streamUrl = discovered.suggestedUrl,
        protocol = discovered.protocol.name,
        displayOrder = cameras.value.size,
      )
      val savedId = cameraRepository.saveCamera(entity)
      _selectedCameraId.value = savedId
    }
  }

  fun deleteCamera(cameraId: Long) {
    viewModelScope.launch {
      if (_fullscreenCameraId.value == cameraId) {
        _fullscreenCameraId.value = null
      }
      streamManager.stopStream(cameraId)
      cameraRepository.deleteCamera(cameraId)
    }
  }

  fun toggleFlipHorizontal(camera: CameraEntity) {
    viewModelScope.launch { cameraRepository.toggleFlipHorizontal(camera) }
  }

  fun toggleFlipVertical(camera: CameraEntity) {
    viewModelScope.launch { cameraRepository.toggleFlipVertical(camera) }
  }

  fun rotateClockwise(camera: CameraEntity) {
    viewModelScope.launch { cameraRepository.rotateClockwise(camera) }
  }

  fun cycleNightFilter(camera: CameraEntity) {
    viewModelScope.launch { cameraRepository.cycleNightFilter(camera) }
  }

  fun toggleMotionArmed(camera: CameraEntity) {
    viewModelScope.launch { cameraRepository.toggleMotionArmed(camera) }
  }

  fun captureSnapshot(camera: CameraEntity) = streamManager.captureSnapshot(camera)

  fun toggleRecording(camera: CameraEntity) = streamManager.toggleRecording(camera)

  fun reconnectCamera(camera: CameraEntity) = streamManager.reconnectCamera(camera)

  fun triggerAuxiliaryCommand(camera: CameraEntity) = streamManager.triggerAuxiliaryCommand(camera)

  fun registerTextureView(cameraId: Long, textureView: TextureView?) {
    streamManager.registerTextureView(cameraId, textureView)
  }

  fun updateExoPlayerRuntime(
    cameraId: Long,
    status: StreamStatus,
    resolution: String? = null,
    errorMessage: String? = null,
  ) {
    streamManager.updateExoPlayerRuntime(cameraId, status, resolution, errorMessage)
  }

  fun refreshLocalIp() {
    _scanState.update { it.copy(localIp = scanner.detectLocalIpv4Address()) }
  }

  fun startLanScan() {
    scanJob?.cancel()
    val localIp = scanner.detectLocalIpv4Address()
    _scanState.value = ScanUiState(isScanning = true, localIp = localIp, progress = null)
    scanJob = viewModelScope.launch {
      scanner.scanSubnet().collect { progress ->
        _scanState.update {
          it.copy(
            isScanning = !progress.isFinished,
            localIp = localIp,
            progress = progress,
          )
        }
      }
      _scanState.update { it.copy(isScanning = false) }
    }
  }

  fun probeApGateway() {
    scanJob?.cancel()
    val localIp = scanner.detectLocalIpv4Address()
    _scanState.value = ScanUiState(isScanning = true, localIp = localIp, progress = null)
    scanJob = viewModelScope.launch {
      scanner.probeApGateways().collect { progress ->
        _scanState.update {
          it.copy(
            isScanning = !progress.isFinished,
            localIp = localIp,
            progress = progress,
          )
        }
      }
      _scanState.update { it.copy(isScanning = false) }
    }
  }

  fun stopScan() {
    scanJob?.cancel()
    scanJob = null
    _scanState.update { it.copy(isScanning = false) }
  }

  fun deleteCapture(capture: MediaCaptureEntity) {
    viewModelScope.launch { mediaRepository.deleteCapture(capture) }
  }

  suspend fun loadClipFrames(clipPath: String): List<File> =
    mediaRepository.listClipFrames(clipPath)

  fun getShareUri(filePath: String): Uri? = mediaRepository.getShareUri(filePath)

  fun setKeepScreenOn(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setKeepScreenOn(enabled) }
  }

  fun setMotionAlertSound(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setMotionAlertSound(enabled) }
  }

  fun setAutoSnapshotOnMotion(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setAutoSnapshotOnMotion(enabled) }
  }

  fun setMotionSensitivity(value: Float) {
    viewModelScope.launch { prefsRepository.setMotionSensitivity(value) }
  }

  fun setShowOsdOverlay(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setShowOsdOverlay(enabled) }
  }

  fun setDarkTheme(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setDarkTheme(enabled) }
  }

  fun setQuadLayout(quad: Boolean) {
    viewModelScope.launch { prefsRepository.setQuadLayout(quad) }
  }

  override fun onCleared() {
    super.onCleared()
    scanJob?.cancel()
    streamManager.releaseAll()
  }
}
