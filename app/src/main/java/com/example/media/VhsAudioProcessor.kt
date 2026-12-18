package com.example.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.model.GenerationLossConfig
import com.example.model.TapeProject
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@UnstableApi
class VhsAudioProcessor(
  private val enabled: Boolean,
  private val intensity: Float,
  private val tapeIntroEnabled: Boolean,
  private val tapeIntroFadeSec: Float,
  private val generationLoss: GenerationLossConfig,
) : BaseAudioProcessor() {

  @Volatile var startTimeOffsetMs: Long = 0L

  private var sampleIndex: Long = 0L
  private var lowPassStateL: Float = 0f
  private var lowPassStateR: Float = 0f
  private var rngState: Int = 0x5A17C31

  override fun onConfigure(
    inputAudioFormat: AudioProcessor.AudioFormat
  ): AudioProcessor.AudioFormat {
    if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
      return AudioProcessor.AudioFormat.NOT_SET
    }
    return inputAudioFormat
  }

  override fun onFlush() {
    sampleIndex = 0L
    lowPassStateL = 0f
    lowPassStateR = 0f
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    val remaining = inputBuffer.remaining()
    if (remaining == 0) return

    val outBuffer = replaceOutputBuffer(remaining)
    val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
    val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)

    while (inputBuffer.remaining() >= 2 * channels) {
      val timeSec = (startTimeOffsetMs / 1000f) + (sampleIndex.toFloat() / sampleRate.toFloat())
      val timeMs = (timeSec * 1000f).toLong()

      val genLossFactor =
        if (generationLoss.enabled && generationLoss.durationMs > 0L) {
          val end = generationLoss.startMs + generationLoss.durationMs
          if (timeMs in generationLoss.startMs..end) {
            val fadeIn = ((timeMs - generationLoss.startMs).toFloat() / 250f).coerceIn(0f, 1f)
            val fadeOut = ((end - timeMs).toFloat() / 250f).coerceIn(0f, 1f)
            (fadeIn * fadeOut * generationLoss.intensity * generationLoss.audioLoss).coerceIn(0f, 1f)
          } else 0f
        } else 0f

      val introMix =
        if (tapeIntroEnabled && tapeIntroFadeSec > 0.05f && timeSec < tapeIntroFadeSec) {
          1f - (timeSec / tapeIntroFadeSec).coerceIn(0f, 1f)
        } else 0f

      val insertClunk = computeCassetteInsertSample(timeSec)
      val noise = nextNoise()

      for (ch in 0 until channels) {
        val raw = inputBuffer.short.toFloat() / 32768f
        var processed = raw

        if (enabled) {
          // Analog tape warmth low-pass rolloff
          val alpha = (0.55f - intensity * 0.34f).coerceIn(0.12f, 0.75f)
          if (ch == 0) {
            lowPassStateL += alpha * (processed - lowPassStateL)
            processed = lowPassStateL
          } else {
            lowPassStateR += alpha * (processed - lowPassStateR)
            processed = lowPassStateR
          }
          // Subtle wow/flutter modulation + warm tape saturation
          val flutter = 1f + sin(2.0 * PI * 3.8 * timeSec).toFloat() * (0.04f * intensity)
          processed = tanh((processed * flutter * (1f + intensity * 0.45f)).toDouble()).toFloat()
          // Tape hiss floor
          processed += noise * (0.014f * intensity)
        }

        // Duck music during VHS intro static and blend mechanical tape insert + static
        if (introMix > 0f) {
          val staticSound = noise * 0.16f * introMix
          processed = processed * (1f - introMix * 0.85f) + staticSound + insertClunk
        } else if (tapeIntroEnabled && timeSec < 0.7f) {
          processed += insertClunk
        }

        // Generation loss audio dropout & static crackle
        if (genLossFactor > 0f) {
          val dropoutGate =
            if (sin(timeSec * 29.0) > 0.25) (1f - genLossFactor * 0.88f) else (1f - genLossFactor * 0.45f)
          processed = processed * dropoutGate + noise * (0.14f * genLossFactor)
        }

        val clamped = (processed.coerceIn(-0.98f, 0.98f) * 32767f).toInt().toShort()
        outBuffer.putShort(clamped)
      }
      sampleIndex++
    }
    // Drain any trailing odd bytes safely
    while (inputBuffer.hasRemaining()) {
      outBuffer.put(inputBuffer.get())
    }
    outBuffer.flip()
  }

  private fun computeCassetteInsertSample(t: Float): Float {
    if (!tapeIntroEnabled || t > 0.85f) return 0f
    // Mechanical latch clunk at 0.08s and 0.26s + motor spool whir 0.30..0.75s
    val clunk1 =
      if (t in 0.05f..0.14f) {
        val env = ((0.14f - t) / 0.09f)
        sin(2.0 * PI * 145.0 * t).toFloat() * env * 0.42f
      } else 0f
    val clunk2 =
      if (t in 0.22f..0.33f) {
        val env = ((0.33f - t) / 0.11f)
        sin(2.0 * PI * 110.0 * t).toFloat() * env * 0.50f
      } else 0f
    val whir =
      if (t in 0.28f..0.80f) {
        val env = sin(PI * ((t - 0.28f) / 0.52f)).toFloat()
        sin(2.0 * PI * (240.0 + t * 180.0) * t).toFloat() * env * 0.12f
      } else 0f
    return clunk1 + clunk2 + whir
  }

  private fun nextNoise(): Float {
    rngState = rngState * 1664525 + 1013904223
    return ((rngState shr 16) and 0xFFFF) / 32768f - 1f
  }

  companion object {
    fun fromProject(project: TapeProject): VhsAudioProcessor =
      VhsAudioProcessor(
        enabled = project.vhsAudioEffectEnabled,
        intensity = project.vhsAudioIntensity,
        tapeIntroEnabled = project.tapeIntroEnabled,
        tapeIntroFadeSec = project.tapeIntroFadeSec,
        generationLoss = project.generationLoss,
      )
  }
}

object VhsAudioSynthesizer {
  fun writeSilentVhsBedWav(outputFile: File, durationMs: Long, sampleRate: Int = 44100): File {
    val totalSamples = ((durationMs.coerceAtLeast(1000L) / 1000.0) * sampleRate).toInt()
    val dataSize = totalSamples * 2 // mono 16-bit PCM
    RandomAccessFile(outputFile, "rw").use { raf ->
      raf.setLength(0L)
      val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
      header.put("RIFF".toByteArray())
      header.putInt(36 + dataSize)
      header.put("WAVE".toByteArray())
      header.put("fmt ".toByteArray())
      header.putInt(16)
      header.putShort(1) // PCM
      header.putShort(1) // Mono
      header.putInt(sampleRate)
      header.putInt(sampleRate * 2)
      header.putShort(2)
      header.putShort(16)
      header.put("data".toByteArray())
      header.putInt(dataSize)
      raf.write(header.array())

      val chunkSamples = 4096
      val buffer = ByteBuffer.allocate(chunkSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
      var remaining = totalSamples
      while (remaining > 0) {
        val count = minOf(remaining, chunkSamples)
        buffer.clear()
        for (i in 0 until count) {
          buffer.putShort(0)
        }
        raf.write(buffer.array(), 0, count * 2)
        remaining -= count
      }
    }
    return outputFile
  }
}

class VhsPreviewStaticPlayer {
  private var job: Job? = null
  private var audioTrack: AudioTrack? = null

  fun startIntroStaticPreview(
    scope: CoroutineScope,
    durationSec: Float,
    includeCassetteInsert: Boolean,
  ) {
    stop()
    val sampleRate = 22050
    val minBuf =
      AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
    val track =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
        AudioTrack(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build(),
          AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build(),
          minBuf.coerceAtLeast(2048),
          AudioTrack.MODE_STREAM,
          AudioManager.AUDIO_SESSION_ID_GENERATE,
        )
      } else {
        @Suppress("DEPRECATION")
        AudioTrack(
          AudioManager.STREAM_MUSIC,
          sampleRate,
          AudioFormat.CHANNEL_OUT_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
          minBuf.coerceAtLeast(2048),
          AudioTrack.MODE_STREAM,
        )
      }
    audioTrack = track
    job =
      scope.launch(Dispatchers.IO) {
        runCatching {
          track.play()
          val totalSamples = (durationSec.coerceIn(0.6f, 4.5f) * sampleRate).toInt()
          val chunk = ShortArray(1024)
          var idx = 0
          var rng = 0x13579BDF
          while (isActive && idx < totalSamples) {
            val count = minOf(chunk.size, totalSamples - idx)
            for (i in 0 until count) {
              val t = (idx + i).toFloat() / sampleRate
              rng = rng * 1664525 + 1013904223
              val noise = (((rng shr 16) and 0xFFFF) / 32768f - 1f)
              val fade = 1f - (t / durationSec.coerceAtLeast(0.6f)).coerceIn(0f, 1f)
              var sample = noise * 0.14f * fade
              if (includeCassetteInsert) {
                if (t in 0.04f..0.13f) {
                  sample += sin(2.0 * PI * 145.0 * t).toFloat() * ((0.13f - t) / 0.09f) * 0.4f
                }
                if (t in 0.21f..0.32f) {
                  sample += sin(2.0 * PI * 110.0 * t).toFloat() * ((0.32f - t) / 0.11f) * 0.45f
                }
              }
              chunk[i] = (sample.coerceIn(-0.95f, 0.95f) * 32767f).toInt().toShort()
            }
            track.write(chunk, 0, count)
            idx += count
          }
        }
        stop()
      }
  }

  fun stop() {
    job?.cancel()
    job = null
    runCatching {
      audioTrack?.stop()
      audioTrack?.release()
    }
    audioTrack = null
  }
}
