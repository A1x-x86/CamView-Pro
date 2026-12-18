package com.example.data.model

enum class CameraProtocol(val displayName: String) {
  AUTO("Auto Detect"),
  MJPEG("HTTP MJPEG"),
  JPEG_SNAPSHOT("HTTP JPEG Poll"),
  RTSP("RTSP (H.264/AAC)"),
  HLS("HLS (.m3u8)");

  companion object {
    fun fromName(name: String): CameraProtocol =
      entries.firstOrNull { it.name == name } ?: AUTO

    fun inferFromUrl(url: String, configured: CameraProtocol): CameraProtocol {
      if (configured != AUTO) return configured
      val lower = url.trim().lowercase()
      return when {
        lower.startsWith("rtsp://") || lower.startsWith("rtsps://") -> RTSP
        lower.contains(".m3u8") -> HLS
        lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.contains("/capture") || lower.contains("/shot.jpg") || lower.contains("/snapshot") -> JPEG_SNAPSHOT
        else -> MJPEG
      }
    }
  }
}

enum class NightFilterMode(val displayName: String) {
  NONE("Natural"),
  NIGHT_BOOST("Night Boost"),
  MONOCHROME("IR Mono"),
  HIGH_CONTRAST("High Contrast");

  companion object {
    fun fromName(name: String): NightFilterMode =
      entries.firstOrNull { it.name == name } ?: NONE
  }
}

data class CameraPreset(
  val label: String,
  val defaultUrl: String,
  val protocol: CameraProtocol,
  val note: String,
)

object CameraPresets {
  val all = listOf(
    CameraPreset(
      label = "Mini Wi-Fi Cam (AP)",
      defaultUrl = "http://192.168.4.1:81/stream",
      protocol = CameraProtocol.MJPEG,
      note = "A9 / ESP32-CAM AP hotspot mode",
    ),
    CameraPreset(
      label = "ESP32-CAM LAN",
      defaultUrl = "http://192.168.1.100:81/stream",
      protocol = CameraProtocol.MJPEG,
      note = "Standard Arduino / ESPHome MJPEG stream",
    ),
    CameraPreset(
      label = "IP Webcam App",
      defaultUrl = "http://192.168.1.100:8080/video",
      protocol = CameraProtocol.MJPEG,
      note = "Android IP Webcam / DroidCam HTTP stream",
    ),
    CameraPreset(
      label = "RTSP Security Cam",
      defaultUrl = "rtsp://192.168.1.100:554/stream1",
      protocol = CameraProtocol.RTSP,
      note = "ONVIF / CCTV / V380 RTSP feed",
    ),
    CameraPreset(
      label = "JPEG Snapshot Poll",
      defaultUrl = "http://192.168.1.100/capture",
      protocol = CameraProtocol.JPEG_SNAPSHOT,
      note = "Single-frame JPEG refresh",
    ),
  )
}
