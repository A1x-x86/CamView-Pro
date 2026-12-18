package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.CameraProtocol
import com.example.data.model.NightFilterMode

@Entity(tableName = "cameras")
data class CameraEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val streamUrl: String,
  val protocol: String = CameraProtocol.AUTO.name,
  val username: String = "",
  val password: String = "",
  val auxiliaryCgiUrl: String = "",
  val flipHorizontal: Boolean = false,
  val flipVertical: Boolean = false,
  val rotationDegrees: Int = 0,
  val nightFilter: String = NightFilterMode.NONE.name,
  val motionArmed: Boolean = false,
  val displayOrder: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
)
