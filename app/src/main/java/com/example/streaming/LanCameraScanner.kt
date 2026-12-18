package com.example.streaming

import com.example.data.model.CameraProtocol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class DiscoveredCamera(
  val ip: String,
  val port: Int,
  val suggestedUrl: String,
  val protocol: CameraProtocol,
  val serviceLabel: String,
)

data class ScanProgress(
  val subnetLabel: String,
  val scannedHosts: Int,
  val totalHosts: Int,
  val foundCameras: List<DiscoveredCamera>,
  val isFinished: Boolean,
)

class LanCameraScanner {
  private val probeClient = OkHttpClient.Builder()
    .connectTimeout(900, TimeUnit.MILLISECONDS)
    .readTimeout(1200, TimeUnit.MILLISECONDS)
    .build()

  private val cameraPorts = listOf(80, 81, 554, 8080, 8081, 8554, 4747)
  private val apGateways = listOf("192.168.4.1", "192.168.1.1", "192.168.10.1", "192.168.43.1")
  private val httpPaths = listOf("/stream", "/video", "/mjpeg", "/shot.jpg", "/capture", "/?action=stream", "/")

  fun detectLocalIpv4Address(): String? {
    return try {
      val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
      while (interfaces.hasMoreElements()) {
        val ni = interfaces.nextElement()
        if (!ni.isUp || ni.isLoopback) continue
        val addrs = ni.inetAddresses
        while (addrs.hasMoreElements()) {
          val addr = addrs.nextElement()
          if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
            return addr.hostAddress
          }
        }
      }
      null
    } catch (_: Throwable) {
      null
    }
  }

  fun scanSubnet(): Flow<ScanProgress> = channelFlow {
    val localIp = detectLocalIpv4Address()
    val prefix = localIp?.substringBeforeLast('.') ?: "192.168.1"
    val targets = (1..254).map { "$prefix.$it" }.filter { it != localIp }
    val total = targets.size
    val completed = AtomicInteger(0)
    val discovered = mutableListOf<DiscoveredCamera>()
    val semaphore = Semaphore(28)

    send(
      ScanProgress(
        subnetLabel = "$prefix.0/24",
        scannedHosts = 0,
        totalHosts = total,
        foundCameras = emptyList(),
        isFinished = false,
      ),
    )

    coroutineScope {
      targets.map { ip ->
        async(Dispatchers.IO) {
          semaphore.withPermit {
            val found = probeHost(ip)
            val done = completed.incrementAndGet()
            if (found.isNotEmpty()) {
              synchronized(discovered) {
                discovered.addAll(found)
              }
            }
            if (found.isNotEmpty() || done % 8 == 0 || done == total) {
              val snapshot = synchronized(discovered) { discovered.toList() }
              trySend(
                ScanProgress(
                  subnetLabel = "$prefix.0/24",
                  scannedHosts = done,
                  totalHosts = total,
                  foundCameras = snapshot,
                  isFinished = done == total,
                ),
              )
            }
          }
        }
      }.awaitAll()
    }
  }.flowOn(Dispatchers.IO)

  fun probeApGateways(): Flow<ScanProgress> = channelFlow {
    val localIp = detectLocalIpv4Address()
    val gatewayCandidate = localIp?.let { "${it.substringBeforeLast('.')}.1" }
    val targets = (listOfNotNull(gatewayCandidate) + apGateways).distinct()
    val discovered = mutableListOf<DiscoveredCamera>()
    val completed = AtomicInteger(0)

    send(
      ScanProgress(
        subnetLabel = "AP Gateways",
        scannedHosts = 0,
        totalHosts = targets.size,
        foundCameras = emptyList(),
        isFinished = false,
      ),
    )

    coroutineScope {
      targets.map { ip ->
        async(Dispatchers.IO) {
          val found = probeHost(ip, timeoutMs = 450)
          val done = completed.incrementAndGet()
          if (found.isNotEmpty()) {
            synchronized(discovered) { discovered.addAll(found) }
          }
          val snapshot = synchronized(discovered) { discovered.toList() }
          trySend(
            ScanProgress(
              subnetLabel = "AP Gateways",
              scannedHosts = done,
              totalHosts = targets.size,
              foundCameras = snapshot,
              isFinished = done == targets.size,
            ),
          )
        }
      }.awaitAll()
    }
  }.flowOn(Dispatchers.IO)

  private fun probeHost(ip: String, timeoutMs: Int = 260): List<DiscoveredCamera> {
    val results = mutableListOf<DiscoveredCamera>()
    for (port in cameraPorts) {
      if (!isPortOpen(ip, port, timeoutMs)) continue
      if (port == 554 || port == 8554) {
        results.add(
          DiscoveredCamera(
            ip = ip,
            port = port,
            suggestedUrl = "rtsp://$ip:$port/stream1",
            protocol = CameraProtocol.RTSP,
            serviceLabel = "RTSP Media Port ($port)",
          ),
        )
      } else {
        val detected = probeHttpCameraEndpoint(ip, port)
        results.add(
          detected ?: DiscoveredCamera(
            ip = ip,
            port = port,
            suggestedUrl = if (port == 81) "http://$ip:81/stream" else "http://$ip:$port/video",
            protocol = CameraProtocol.MJPEG,
            serviceLabel = "HTTP Camera Port ($port)",
          ),
        )
      }
    }
    return results
  }

  private fun isPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
    return try {
      Socket().use { socket ->
        socket.connect(InetSocketAddress(ip, port), timeoutMs)
        true
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Throwable) {
      false
    }
  }

  private fun probeHttpCameraEndpoint(ip: String, port: Int): DiscoveredCamera? {
    for (path in httpPaths) {
      val url = if (port == 80) "http://$ip$path" else "http://$ip:$port$path"
      try {
        val request = Request.Builder().url(url).get().build()
        probeClient.newCall(request).execute().use { resp ->
          val contentType = resp.header("Content-Type")?.lowercase().orEmpty()
          if (resp.isSuccessful) {
            if (contentType.contains("multipart/x-mixed-replace")) {
              return DiscoveredCamera(ip, port, url, CameraProtocol.MJPEG, "MJPEG Stream ($path)")
            }
            if (contentType.contains("image/jpeg") || contentType.contains("image/jpg")) {
              return DiscoveredCamera(ip, port, url, CameraProtocol.JPEG_SNAPSHOT, "JPEG Endpoint ($path)")
            }
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Throwable) {
        // Try next path
      }
    }
    return null
  }
}
