package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MediaCaptureType(val label: String) {
  SNAPSHOT("Snapshot"),
  MOTION_SNAPSHOT("Motion Alert"),
  MJPEG_CLIP("Motion Clip");

  companion object {
    fun fromName(name: String): MediaCaptureType =
      entries.firstOrNull { it.name == name } ?: SNAPSHOT
  }
}

@Entity(tableName = "media_captures")
data class MediaCaptureEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val cameraId: Long,
  val cameraName: String,
  val mediaType: String,
  val filePath: String,
  val thumbnailPath: String,
  val frameCount: Int = 1,
  val durationMs: Long = 0L,
  val fileSizeBytes: Long = 0L,
  val createdAt: Long = System.currentTimeMillis(),
)
