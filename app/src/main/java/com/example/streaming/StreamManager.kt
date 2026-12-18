package com.example.streaming

import android.graphics.Bitmap
import android.view.TextureView
import com.example.data.local.CameraEntity
import com.example.data.model.CameraProtocol
import com.example.data.preferences.MonitorSettings
import com.example.data.repository.MediaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class StreamStatus {
  IDLE,
  CONNECTING,
  LIVE,
  ERROR,
}

data class CameraFeedRuntime(
  val status: StreamStatus = StreamStatus.IDLE,
  val latestBitmap: Bitmap? = null,
  val fps: Float = 0f,
  val kbps: Int = 0,
  val resolution: String = "--",
  val motionLevel: Float = 0f,
  val isMotionTriggered: Boolean = false,
  val isRecording: Boolean = false,
  val recordFrameCount: Int = 0,
  val recordDurationMs: Long = 0L,
  val errorMessage: String? = null,
)

private class ActiveRecordingSession(
  val clipDir: File,
  val startTimeMs: Long,
  var frameCount: Int = 0,
  var totalBytes: Long = 0L,
  var lastFrameSavedMs: Long = 0L,
)

class StreamManager(
  private val scope: CoroutineScope,
  private val mjpegClient: MjpegStreamClient,
  private val mediaRepository: MediaRepository,
) {
  private val _feedStates = MutableStateFlow<Map<Long, CameraFeedRuntime>>(emptyMap())
  val feedStates: StateFlow<Map<Long, CameraFeedRuntime>> = _feedStates.asStateFlow()

  private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
  val events: SharedFlow<String> = _events.asSharedFlow()

  private val activeJobs = ConcurrentHashMap<Long, Job>()
  private val activeCameras = ConcurrentHashMap<Long, CameraEntity>()
  private val motionDetectors = ConcurrentHashMap<Long, MotionDetector>()
  private val recordingSessions = ConcurrentHashMap<Long, ActiveRecordingSession>()
  private val textureViews = ConcurrentHashMap<Long, TextureView>()

  @Volatile
  private var settings: MonitorSettings = MonitorSettings()

  fun updateSettings(newSettings: MonitorSettings) {
    settings = newSettings
  }

  fun registerTextureView(cameraId: Long, textureView: TextureView?) {
    if (textureView == null) {
      textureViews.remove(cameraId)
    } else {
      textureViews[cameraId] = textureView
    }
  }

  fun updateExoPlayerRuntime(
    cameraId: Long,
    status: StreamStatus,
    resolution: String? = null,
    errorMessage: String? = null,
  ) {
    _feedStates.update { map ->
      val current = map[cameraId] ?: CameraFeedRuntime()
      map + (
        cameraId to current.copy(
          status = status,
          resolution = resolution ?: current.resolution,
          errorMessage = errorMessage,
        )
      )
    }
  }

  fun syncActiveCameras(cameras: List<CameraEntity>) {
    val desiredIds = cameras.map { it.id }.toSet()
    val removedIds = activeCameras.keys.filter { it !in desiredIds }
    removedIds.forEach { stopStream(it) }

    cameras.forEach { cam ->
      val prev = activeCameras[cam.id]
      activeCameras[cam.id] = cam
      val resolvedProtocol = CameraProtocol.inferFromUrl(
        cam.streamUrl,
        CameraProtocol.fromName(cam.protocol),
      )
      if (resolvedProtocol == CameraProtocol.RTSP || resolvedProtocol == CameraProtocol.HLS) {
        // ExoPlayer composable handles RTSP/HLS surface lifecycle; stop any old MJPEG job
        activeJobs.remove(cam.id)?.cancel()
      } else {
        if (prev == null || prev.streamUrl != cam.streamUrl || prev.protocol != cam.protocol ||
          prev.username != cam.username || prev.password != cam.password ||
          activeJobs[cam.id]?.isActive != true
        ) {
          startMjpegStream(cam, resolvedProtocol)
        }
      }
    }
  }

  fun reconnectCamera(camera: CameraEntity) {
    activeCameras[camera.id] = camera
    val resolvedProtocol = CameraProtocol.inferFromUrl(
      camera.streamUrl,
      CameraProtocol.fromName(camera.protocol),
    )
    if (resolvedProtocol == CameraProtocol.MJPEG || resolvedProtocol == CameraProtocol.JPEG_SNAPSHOT) {
      startMjpegStream(camera, resolvedProtocol)
    } else {
      updateExoPlayerRuntime(camera.id, StreamStatus.CONNECTING, errorMessage = null)
    }
  }

  private fun startMjpegStream(camera: CameraEntity, protocol: CameraProtocol) {
    activeJobs.remove(camera.id)?.cancel()
    val detector = motionDetectors.getOrPut(camera.id) { MotionDetector() }
    detector.reset()

    _feedStates.update { map ->
      map + (camera.id to (map[camera.id] ?: CameraFeedRuntime()).copy(
        status = StreamStatus.CONNECTING,
        errorMessage = null,
      ))
    }

    val job = scope.launch(Dispatchers.IO) {
      var frameCounter = 0
      var bytesAccumulator = 0L
      var windowStartMs = System.currentTimeMillis()
      var currentFps = 0f
      var currentKbps = 0

      while (true) {
        try {
          val flow = if (protocol == CameraProtocol.JPEG_SNAPSHOT) {
            mjpegClient.pollJpegSnapshots(camera.streamUrl, camera.username, camera.password)
          } else {
            mjpegClient.streamMjpeg(camera.streamUrl, camera.username, camera.password)
          }

          flow.collect { frame ->
            val camLatest = activeCameras[camera.id] ?: camera
            frameCounter++
            bytesAccumulator += frame.byteSize
            val now = System.currentTimeMillis()
            val elapsed = now - windowStartMs
            if (elapsed >= 1000L) {
              currentFps = (frameCounter * 1000f) / elapsed
              currentKbps = ((bytesAccumulator * 8L) / elapsed).toInt()
              frameCounter = 0
              bytesAccumulator = 0L
              windowStartMs = now
            }

            val motionEval = if (camLatest.motionArmed) {
              detector.evaluate(frame.bitmap, settings.motionSensitivity)
            } else {
              MotionDetector.MotionEvaluation(0f, triggered = false, shouldCaptureAlert = false)
            }

            if (motionEval.shouldCaptureAlert) {
              if (settings.motionAlertSound) {
                MotionDetector.playAlertTone()
              }
              if (settings.autoSnapshotOnMotion) {
                mediaRepository.saveSnapshot(
                  cameraId = camLatest.id,
                  cameraName = camLatest.name,
                  bitmap = frame.bitmap,
                  isMotionTriggered = true,
                )
                _events.tryEmit("Motion detected on ${camLatest.name} — snapshot saved")
              } else {
                _events.tryEmit("Motion detected on ${camLatest.name}")
              }
            }

            val recSession = recordingSessions[camera.id]
            if (recSession != null && now - recSession.lastFrameSavedMs >= 120L) {
              val savedBytes = mediaRepository.saveClipFrame(
                recSession.clipDir,
                recSession.frameCount,
                frame.bitmap,
              )
              recSession.frameCount++
              recSession.totalBytes += savedBytes
              recSession.lastFrameSavedMs = now
            }

            val activeRec = recordingSessions[camera.id]
            _feedStates.update { map ->
              map + (
                camera.id to CameraFeedRuntime(
                  status = StreamStatus.LIVE,
                  latestBitmap = frame.bitmap,
                  fps = currentFps,
                  kbps = currentKbps,
                  resolution = "${frame.bitmap.width}×${frame.bitmap.height}",
                  motionLevel = motionEval.normalizedMotion,
                  isMotionTriggered = motionEval.triggered,
                  isRecording = activeRec != null,
                  recordFrameCount = activeRec?.frameCount ?: 0,
                  recordDurationMs = activeRec?.let { now - it.startTimeMs } ?: 0L,
                  errorMessage = null,
                )
              )
            }
          }
          // Stream ended cleanly -> brief pause and retry
          delay(1500L)
        } catch (t: Throwable) {
          if (t is kotlinx.coroutines.CancellationException) throw t
          _feedStates.update { map ->
            val current = map[camera.id] ?: CameraFeedRuntime()
            map + (
              camera.id to current.copy(
                status = StreamStatus.ERROR,
                fps = 0f,
                kbps = 0,
                errorMessage = t.message ?: "Unable to connect to camera",
              )
            )
          }
          delay(3500L)
        }
      }
    }
    activeJobs[camera.id] = job
  }

  fun captureSnapshot(camera: CameraEntity) {
    scope.launch {
      val bitmap = getCurrentFrameBitmap(camera.id)
      if (bitmap == null) {
        _events.tryEmit("No live video frame available yet")
        return@launch
      }
      mediaRepository.saveSnapshot(
        cameraId = camera.id,
        cameraName = camera.name,
        bitmap = bitmap,
        isMotionTriggered = false,
      )
      _events.tryEmit("Snapshot saved for ${camera.name}")
    }
  }

  fun toggleRecording(camera: CameraEntity) {
    val existing = recordingSessions.remove(camera.id)
    if (existing != null) {
      scope.launch {
        val duration = System.currentTimeMillis() - existing.startTimeMs
        val clip = mediaRepository.finalizeClip(
          cameraId = camera.id,
          cameraName = camera.name,
          clipDir = existing.clipDir,
          frameCount = existing.frameCount,
          durationMs = duration,
          totalBytes = existing.totalBytes,
        )
        _feedStates.update { map ->
          val cur = map[camera.id] ?: CameraFeedRuntime()
          map + (camera.id to cur.copy(isRecording = false, recordFrameCount = 0, recordDurationMs = 0L))
        }
        if (clip != null) {
          _events.tryEmit("Saved ${clip.frameCount}-frame clip from ${camera.name}")
        } else {
          _events.tryEmit("Recording stopped (no frames captured)")
        }
      }
      return
    }

    val clipDir = mediaRepository.createClipDirectory(camera.name)
    val session = ActiveRecordingSession(clipDir = clipDir, startTimeMs = System.currentTimeMillis())
    recordingSessions[camera.id] = session
    _feedStates.update { map ->
      val cur = map[camera.id] ?: CameraFeedRuntime()
      map + (camera.id to cur.copy(isRecording = true, recordFrameCount = 0, recordDurationMs = 0L))
    }

    // Also poll TextureView if this camera is RTSP/HLS
    val protocol = CameraProtocol.inferFromUrl(camera.streamUrl, CameraProtocol.fromName(camera.protocol))
    if (protocol == CameraProtocol.RTSP || protocol == CameraProtocol.HLS) {
      scope.launch(Dispatchers.IO) {
        while (recordingSessions[camera.id] === session) {
          val tv = textureViews[camera.id]
          val bmp = tv?.bitmap
          if (bmp != null) {
            val bytes = mediaRepository.saveClipFrame(session.clipDir, session.frameCount, bmp)
            session.frameCount++
            session.totalBytes += bytes
            _feedStates.update { map ->
              val cur = map[camera.id] ?: CameraFeedRuntime()
              map + (
                camera.id to cur.copy(
                  isRecording = true,
                  recordFrameCount = session.frameCount,
                  recordDurationMs = System.currentTimeMillis() - session.startTimeMs,
                )
              )
            }
          }
          delay(200L)
        }
      }
    }
  }

  fun triggerAuxiliaryCommand(camera: CameraEntity) {
    if (camera.auxiliaryCgiUrl.isBlank()) return
    scope.launch {
      val result = mjpegClient.triggerAuxiliaryCgi(
        camera.auxiliaryCgiUrl,
        camera.username,
        camera.password,
      )
      result.onSuccess {
        _events.tryEmit("Sent command to ${camera.name}")
      }.onFailure { err ->
        _events.tryEmit("Command failed: ${err.message}")
      }
    }
  }

  private fun getCurrentFrameBitmap(cameraId: Long): Bitmap? {
    val mjpegBmp = _feedStates.value[cameraId]?.latestBitmap
    if (mjpegBmp != null) return mjpegBmp
    return textureViews[cameraId]?.bitmap
  }

  fun stopStream(cameraId: Long) {
    activeJobs.remove(cameraId)?.cancel()
    activeCameras.remove(cameraId)
    motionDetectors.remove(cameraId)
    recordingSessions.remove(cameraId)
    textureViews.remove(cameraId)
    _feedStates.update { it - cameraId }
  }

  fun releaseAll() {
    activeJobs.values.forEach { it.cancel() }
    activeJobs.clear()
    activeCameras.clear()
    motionDetectors.clear()
    recordingSessions.clear()
    textureViews.clear()
  }
}
