package com.example.streaming

import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioManager
import android.media.ToneGenerator
import kotlin.math.abs

class MotionDetector {
  private val gridCols = 24
  private val gridRows = 18
  private var previousLuma: IntArray? = null
  private var lastAlertTimeMs: Long = 0L

  data class MotionEvaluation(
    val normalizedMotion: Float,
    val triggered: Boolean,
    val shouldCaptureAlert: Boolean,
  )

  fun evaluate(
    bitmap: Bitmap,
    sensitivity: Float,
    cooldownMs: Long = 5000L,
  ): MotionEvaluation {
    val width = bitmap.width
    val height = bitmap.height
    if (width < gridCols || height < gridRows) {
      return MotionEvaluation(0f, triggered = false, shouldCaptureAlert = false)
    }

    val currentLuma = IntArray(gridCols * gridRows)
    val stepX = width / gridCols
    val stepY = height / gridRows
    var idx = 0
    for (row in 0 until gridRows) {
      val y = (row * stepY + stepY / 2).coerceIn(0, height - 1)
      for (col in 0 until gridCols) {
        val x = (col * stepX + stepX / 2).coerceIn(0, width - 1)
        val pixel = bitmap.getPixel(x, y)
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        currentLuma[idx++] = (r * 30 + g * 59 + b * 11) / 100
      }
    }

    val prev = previousLuma
    previousLuma = currentLuma
    if (prev == null) {
      return MotionEvaluation(0f, triggered = false, shouldCaptureAlert = false)
    }

    var changedCells = 0
    val pixelDeltaThreshold = (42 - (sensitivity * 26)).toInt().coerceIn(10, 45)
    for (i in currentLuma.indices) {
      if (abs(currentLuma[i] - prev[i]) > pixelDeltaThreshold) {
        changedCells++
      }
    }

    val ratio = changedCells.toFloat() / currentLuma.size.toFloat()
    val triggerThreshold = (0.28f - (sensitivity * 0.22f)).coerceIn(0.03f, 0.28f)
    val triggered = ratio >= triggerThreshold
    val now = System.currentTimeMillis()
    val canCapture = triggered && (now - lastAlertTimeMs >= cooldownMs)
    if (canCapture) {
      lastAlertTimeMs = now
    }

    return MotionEvaluation(
      normalizedMotion = (ratio / triggerThreshold).coerceIn(0f, 1.5f),
      triggered = triggered,
      shouldCaptureAlert = canCapture,
    )
  }

  fun reset() {
    previousLuma = null
  }

  companion object {
    fun playAlertTone() {
      try {
        val toneGen = ToneGenerator(AudioManager.STREAM_ALARM, 70)
        toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 260)
      } catch (_: Throwable) {
        // Ignore audio hardware restrictions
      }
    }
  }
}
