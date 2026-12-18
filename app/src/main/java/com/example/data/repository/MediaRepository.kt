package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.MediaCaptureDao
import com.example.data.local.MediaCaptureEntity
import com.example.data.local.MediaCaptureType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaRepository(
  private val context: Context,
  private val mediaCaptureDao: MediaCaptureDao,
) {
  val captures: Flow<List<MediaCaptureEntity>> = mediaCaptureDao.observeAllCaptures()

  private val snapshotsDir: File
    get() = File(context.filesDir, "snapshots").apply { if (!exists()) mkdirs() }

  private val recordingsDir: File
    get() = File(context.filesDir, "recordings").apply { if (!exists()) mkdirs() }

  suspend fun saveSnapshot(
    cameraId: Long,
    cameraName: String,
    bitmap: Bitmap,
    isMotionTriggered: Boolean = false,
  ): MediaCaptureEntity = withContext(Dispatchers.IO) {
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
    val safeName = cameraName.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
    val prefix = if (isMotionTriggered) "MOT" else "SNAP"
    val file = File(snapshotsDir, "${prefix}_${safeName}_${timestamp}.jpg")
    FileOutputStream(file).use { out ->
      bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
    }
    val type = if (isMotionTriggered) MediaCaptureType.MOTION_SNAPSHOT else MediaCaptureType.SNAPSHOT
    val entity = MediaCaptureEntity(
      cameraId = cameraId,
      cameraName = cameraName,
      mediaType = type.name,
      filePath = file.absolutePath,
      thumbnailPath = file.absolutePath,
      frameCount = 1,
      durationMs = 0L,
      fileSizeBytes = file.length(),
    )
    val insertedId = mediaCaptureDao.insertCapture(entity)
    entity.copy(id = insertedId)
  }

  fun createClipDirectory(cameraName: String): File {
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val safeName = cameraName.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
    return File(recordingsDir, "CLIP_${safeName}_${timestamp}").apply { mkdirs() }
  }

  suspend fun saveClipFrame(clipDir: File, frameIndex: Int, bitmap: Bitmap): Long =
    withContext(Dispatchers.IO) {
      val frameFile = File(clipDir, String.format(Locale.US, "frame_%05d.jpg", frameIndex))
      FileOutputStream(frameFile).use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
      }
      frameFile.length()
    }

  suspend fun finalizeClip(
    cameraId: Long,
    cameraName: String,
    clipDir: File,
    frameCount: Int,
    durationMs: Long,
    totalBytes: Long,
  ): MediaCaptureEntity? = withContext(Dispatchers.IO) {
    if (frameCount <= 0) {
      clipDir.deleteRecursively()
      return@withContext null
    }
    val firstFrame = File(clipDir, String.format(Locale.US, "frame_%05d.jpg", 0))
    val thumbPath = if (firstFrame.exists()) firstFrame.absolutePath else ""
    val entity = MediaCaptureEntity(
      cameraId = cameraId,
      cameraName = cameraName,
      mediaType = MediaCaptureType.MJPEG_CLIP.name,
      filePath = clipDir.absolutePath,
      thumbnailPath = thumbPath,
      frameCount = frameCount,
      durationMs = durationMs,
      fileSizeBytes = totalBytes,
    )
    val insertedId = mediaCaptureDao.insertCapture(entity)
    entity.copy(id = insertedId)
  }

  suspend fun listClipFrames(clipPath: String): List<File> = withContext(Dispatchers.IO) {
    val dir = File(clipPath)
    if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
    dir.listFiles { file -> file.extension.equals("jpg", ignoreCase = true) }
      ?.sortedBy { it.name }
      ?: emptyList()
  }

  suspend fun deleteCapture(capture: MediaCaptureEntity) = withContext(Dispatchers.IO) {
    val target = File(capture.filePath)
    if (target.exists()) {
      if (target.isDirectory) target.deleteRecursively() else target.delete()
    }
    mediaCaptureDao.deleteCaptureById(capture.id)
  }

  fun getShareUri(filePath: String): Uri? {
    val target = File(filePath)
    val fileToShare = if (target.isDirectory) {
      target.listFiles()?.sortedBy { it.name }?.firstOrNull() ?: return null
    } else {
      target
    }
    if (!fileToShare.exists()) return null
    return FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      fileToShare,
    )
  }
}
