package com.example.streaming

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit

data class StreamFrame(
  val bitmap: Bitmap,
  val byteSize: Int,
  val timestampMs: Long = System.currentTimeMillis(),
)

class MjpegStreamClient {
  private val streamClient = OkHttpClient.Builder()
    .connectTimeout(6, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .retryOnConnectionFailure(true)
    .build()

  private val controlClient = OkHttpClient.Builder()
    .connectTimeout(4, TimeUnit.SECONDS)
    .readTimeout(5, TimeUnit.SECONDS)
    .build()

  fun streamMjpeg(
    url: String,
    username: String = "",
    password: String = "",
  ): Flow<StreamFrame> = flow {
    val requestBuilder = Request.Builder()
      .url(url.trim())
      .header("Connection", "Keep-Alive")
      .header("Cache-Control", "no-cache")
    if (username.isNotBlank()) {
      requestBuilder.header("Authorization", Credentials.basic(username, password))
    }

    val response = streamClient.newCall(requestBuilder.build()).execute()
    if (!response.isSuccessful) {
      response.close()
      throw IllegalStateException("HTTP ${response.code}: ${response.message}")
    }

    val body = response.body ?: throw IllegalStateException("Empty stream body")
    val contentType = response.header("Content-Type")?.lowercase().orEmpty()

    if (contentType.contains("image/jpeg") || contentType.contains("image/jpg")) {
      val bytes = body.bytes()
      response.close()
      decodeSafeBitmap(bytes)?.let { bmp ->
        emit(StreamFrame(bmp, bytes.size))
      }
      // Fall back to polling if the endpoint returns single JPEG images
      while (currentCoroutineContext().isActive) {
        delay(180)
        val pollResp = streamClient.newCall(requestBuilder.build()).execute()
        if (pollResp.isSuccessful) {
          val pollBytes = pollResp.body?.bytes()
          pollResp.close()
          if (pollBytes != null && pollBytes.isNotEmpty()) {
            decodeSafeBitmap(pollBytes)?.let { bmp ->
              emit(StreamFrame(bmp, pollBytes.size))
            }
          }
        } else {
          pollResp.close()
        }
      }
      return@flow
    }

    body.byteStream().use { inputStream ->
      readJpegFramesFromStream(inputStream) { jpegBytes ->
        val bmp = decodeSafeBitmap(jpegBytes)
        if (bmp != null) {
          emit(StreamFrame(bmp, jpegBytes.size))
        }
      }
    }
    response.close()
  }.flowOn(Dispatchers.IO)

  fun pollJpegSnapshots(
    url: String,
    username: String = "",
    password: String = "",
    intervalMs: Long = 200L,
  ): Flow<StreamFrame> = flow {
    val requestBuilder = Request.Builder()
      .url(url.trim())
      .header("Cache-Control", "no-cache")
    if (username.isNotBlank()) {
      requestBuilder.header("Authorization", Credentials.basic(username, password))
    }

    while (currentCoroutineContext().isActive) {
      val start = System.currentTimeMillis()
      val response = streamClient.newCall(requestBuilder.build()).execute()
      if (!response.isSuccessful) {
        response.close()
        throw IllegalStateException("HTTP ${response.code}: ${response.message}")
      }
      val bytes = response.body?.bytes()
      response.close()
      if (bytes != null && bytes.isNotEmpty()) {
        decodeSafeBitmap(bytes)?.let { bmp ->
          emit(StreamFrame(bmp, bytes.size))
        }
      }
      val elapsed = System.currentTimeMillis() - start
      val wait = (intervalMs - elapsed).coerceAtLeast(40L)
      delay(wait)
    }
  }.flowOn(Dispatchers.IO)

  suspend fun triggerAuxiliaryCgi(
    url: String,
    username: String = "",
    password: String = "",
  ): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      val builder = Request.Builder().url(url.trim())
      if (username.isNotBlank()) {
        builder.header("Authorization", Credentials.basic(username, password))
      }
      controlClient.newCall(builder.build()).execute().use { resp ->
        if (!resp.isSuccessful) {
          throw IllegalStateException("HTTP ${resp.code}")
        }
        resp.code
      }
    }
  }

  private suspend fun readJpegFramesFromStream(
    input: InputStream,
    onFrame: suspend (ByteArray) -> Unit,
  ) {
    val readBuffer = ByteArray(16 * 1024)
    val frameOut = ByteArrayOutputStream(64 * 1024)
    var inFrame = false
    var prevByte = -1

    while (currentCoroutineContext().isActive) {
      val bytesRead = input.read(readBuffer)
      if (bytesRead == -1) break

      for (i in 0 until bytesRead) {
        val current = readBuffer[i].toInt() and 0xFF
        if (!inFrame) {
          if (prevByte == 0xFF && current == 0xD8) {
            frameOut.reset()
            frameOut.write(0xFF)
            frameOut.write(0xD8)
            inFrame = true
          }
        } else {
          frameOut.write(current)
          if (prevByte == 0xFF && current == 0xD9) {
            onFrame(frameOut.toByteArray())
            inFrame = false
          } else if (frameOut.size() > 4 * 1024 * 1024) {
            // Guard against corrupted unbounded frames on low-RAM Android 5.1 devices
            inFrame = false
            frameOut.reset()
          }
        }
        prevByte = current
      }
    }
  }

  private fun decodeSafeBitmap(bytes: ByteArray): Bitmap? {
    return try {
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: OutOfMemoryError) {
      // Fallback downsampled decode for constrained Android 5.1 tablets
      try {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
      } catch (_: Throwable) {
        null
      }
    }
  }
}
