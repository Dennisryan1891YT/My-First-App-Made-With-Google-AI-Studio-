package com.example.media

import android.graphics.Bitmap
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.view.Surface
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Fallback H.264 MP4 recorder that captures frames from any preview surface (PreviewView or
 * TextureView) when a device or emulator exposes no hardware CamcorderProfile / EncoderProfiles
 * for hardware MediaRecorder / CameraX VideoCapture.
 */
class FallbackSurfaceVideoRecorder {
  private var recordingJob: Job? = null
  @Volatile private var keepRecording = false

  fun start(
    scope: CoroutineScope,
    captureBitmap: () -> Bitmap?,
    outputFile: File,
    targetWidth: Int? = null,
    targetHeight: Int? = null,
    onStarted: () -> Unit,
    onFinished: (Result<File>) -> Unit,
  ) {
    stop()
    keepRecording = true
    recordingJob =
      scope.launch(Dispatchers.Default) {
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: Surface? = null
        var muxerStarted = false
        var trackIndex = -1

        try {
          var firstBitmap: Bitmap? = null
          for (attempt in 0 until 15) {
            firstBitmap = withContext(Dispatchers.Main) { captureBitmap() }
            if (firstBitmap != null) break
            delay(50L)
          }
          val initialBmp =
            firstBitmap ?: throw IllegalStateException("Camera preview frame unavailable")

          val srcW = initialBmp.width.coerceAtLeast(16)
          val srcH = initialBmp.height.coerceAtLeast(16)
          val isPortrait = srcH > srcW

          val (width, height) =
            if (targetWidth != null && targetHeight != null) {
              val longTarget = maxOf(targetWidth, targetHeight).coerceIn(160, 3840)
              val shortTarget = minOf(targetWidth, targetHeight).coerceIn(144, 2160)
              val rawW = if (isPortrait) shortTarget else longTarget
              val rawH = if (isPortrait) longTarget else shortTarget
              Pair(((rawW / 16) * 16).coerceAtLeast(144), ((rawH / 16) * 16).coerceAtLeast(144))
            } else {
              val scale = minOf(720f / srcW, 720f / srcH, 1f)
              val w = (((srcW * scale).toInt()).coerceAtLeast(160) / 16) * 16
              val h = (((srcH * scale).toInt()).coerceAtLeast(160) / 16) * 16
              Pair(w, h)
            }
          initialBmp.recycle()

          val bitRate =
            when {
              maxOf(width, height) >= 3840 -> 16_000_000
              maxOf(width, height) >= 2560 -> 10_000_000
              maxOf(width, height) >= 1920 -> 6_000_000
              maxOf(width, height) >= 1280 -> 3_500_000
              maxOf(width, height) >= 640 -> 2_000_000
              maxOf(width, height) >= 320 -> 900_000
              else -> 500_000
            }

          val format =
            MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
              setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,
              )
              setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
              setInteger(MediaFormat.KEY_FRAME_RATE, 24)
              setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

          codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
          codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
          inputSurface = codec.createInputSurface()
          codec.start()

          muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
          val bufferInfo = MediaCodec.BufferInfo()
          val startNs = System.nanoTime()
          val lastPtsHolder = longArrayOf(-1L)
          val writtenSamplesHolder = intArrayOf(0)

          withContext(Dispatchers.Main) { onStarted() }

          while (isActive && keepRecording) {
            val bmp: Bitmap? = withContext(Dispatchers.Main) { captureBitmap() }
            if (bmp != null) {
              val canvas = inputSurface.lockCanvas(null)
              try {
                canvas.drawBitmap(
                  bmp,
                  Rect(0, 0, bmp.width, bmp.height),
                  Rect(0, 0, width, height),
                  null,
                )
              } finally {
                inputSurface.unlockCanvasAndPost(canvas)
                bmp.recycle()
              }
            }

            val drained =
              drainEncoder(
                codec = codec,
                muxer = muxer,
                bufferInfo = bufferInfo,
                initialTrackIndex = trackIndex,
                initialMuxerStarted = muxerStarted,
                lastPtsHolder = lastPtsHolder,
                writtenSamplesHolder = writtenSamplesHolder,
                endOfStream = false,
              )
            trackIndex = drained.first
            muxerStarted = drained.second

            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            if (elapsedMs > 180_000L) break
            delay(42L)
          }

          codec.signalEndOfInputStream()
          val finalDrained =
            drainEncoder(
              codec = codec,
              muxer = muxer,
              bufferInfo = bufferInfo,
              initialTrackIndex = trackIndex,
              initialMuxerStarted = muxerStarted,
              lastPtsHolder = lastPtsHolder,
              writtenSamplesHolder = writtenSamplesHolder,
              endOfStream = true,
            )
          muxerStarted = finalDrained.second

          if (!muxerStarted || writtenSamplesHolder[0] == 0) {
            throw IllegalStateException("No video frames were captured")
          }

          runCatching { muxer.stop() }
          muxerStarted = false

          withContext(Dispatchers.Main) { onFinished(Result.success(outputFile)) }
        } catch (t: Throwable) {
          runCatching { if (outputFile.exists()) outputFile.delete() }
          withContext(Dispatchers.Main) { onFinished(Result.failure(t)) }
        } finally {
          runCatching { codec?.stop() }
          runCatching { codec?.release() }
          runCatching { inputSurface?.release() }
          runCatching { if (muxerStarted) muxer?.stop() }
          runCatching { muxer?.release() }
        }
      }
  }

  fun stop() {
    keepRecording = false
  }

  private fun drainEncoder(
    codec: MediaCodec,
    muxer: MediaMuxer,
    bufferInfo: MediaCodec.BufferInfo,
    initialTrackIndex: Int,
    initialMuxerStarted: Boolean,
    lastPtsHolder: LongArray,
    writtenSamplesHolder: IntArray,
    endOfStream: Boolean,
  ): Pair<Int, Boolean> {
    var trackIndex = initialTrackIndex
    var muxerStarted = initialMuxerStarted
    var spin = 0
    while (true) {
      val index = codec.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
      if (index == MediaCodec.INFO_TRY_AGAIN_LATER) {
        if (!endOfStream || ++spin > 25) break
      } else if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
        if (!muxerStarted) {
          trackIndex = muxer.addTrack(codec.outputFormat)
          muxer.start()
          muxerStarted = true
        }
      } else if (index >= 0) {
        val encodedData = codec.getOutputBuffer(index)
        if (encodedData != null && bufferInfo.size > 0 && muxerStarted && trackIndex >= 0) {
          if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
            if (bufferInfo.presentationTimeUs <= lastPtsHolder[0]) {
              bufferInfo.presentationTimeUs = lastPtsHolder[0] + 1_000L
            }
            lastPtsHolder[0] = bufferInfo.presentationTimeUs
            encodedData.position(bufferInfo.offset)
            encodedData.limit(bufferInfo.offset + bufferInfo.size)
            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
            writtenSamplesHolder[0]++
          }
        }
        val eos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
        codec.releaseOutputBuffer(index, false)
        if (eos) break
      }
    }
    return Pair(trackIndex, muxerStarted)
  }
}
