package com.example.data.repository

import com.example.data.local.CameraDao
import com.example.data.local.CameraEntity
import com.example.data.model.NightFilterMode
import kotlinx.coroutines.flow.Flow

class CameraRepository(private val cameraDao: CameraDao) {
  val cameras: Flow<List<CameraEntity>> = cameraDao.observeAllCameras()

  suspend fun getCamera(id: Long): CameraEntity? = cameraDao.getCameraById(id)

  suspend fun saveCamera(camera: CameraEntity): Long {
    return if (camera.id == 0L) {
      cameraDao.insertCamera(camera)
    } else {
      cameraDao.updateCamera(camera)
      camera.id
    }
  }

  suspend fun deleteCamera(id: Long) = cameraDao.deleteCameraById(id)

  suspend fun toggleFlipHorizontal(camera: CameraEntity) {
    cameraDao.updateCamera(camera.copy(flipHorizontal = !camera.flipHorizontal))
  }

  suspend fun toggleFlipVertical(camera: CameraEntity) {
    cameraDao.updateCamera(camera.copy(flipVertical = !camera.flipVertical))
  }

  suspend fun rotateClockwise(camera: CameraEntity) {
    val next = (camera.rotationDegrees + 90) % 360
    cameraDao.updateCamera(camera.copy(rotationDegrees = next))
  }

  suspend fun cycleNightFilter(camera: CameraEntity) {
    val modes = NightFilterMode.entries
    val current = NightFilterMode.fromName(camera.nightFilter)
    val next = modes[(modes.indexOf(current) + 1) % modes.size]
    cameraDao.updateCamera(camera.copy(nightFilter = next.name))
  }

  suspend fun toggleMotionArmed(camera: CameraEntity) {
    cameraDao.updateCamera(camera.copy(motionArmed = !camera.motionArmed))
  }
}
