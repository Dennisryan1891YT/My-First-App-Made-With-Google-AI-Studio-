package com.example.media

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.model.MediaClipType
import com.example.model.TapeProject
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface ExportState {
  data object Idle : ExportState

  data class Exporting(val progressPercent: Int, val stageLabel: String) : ExportState

  data class Success(val outputUri: Uri, val displayPath: String) : ExportState

  data class Error(val message: String) : ExportState
}

@UnstableApi
class VhsExportManager(
  private val context: Context,
  private val scope: CoroutineScope,
) {
  private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
  val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

  private var activeTransformer: Transformer? = null
  private var progressJob: Job? = null

  fun resetState() {
    _exportState.value = ExportState.Idle
  }

  fun cancelExport() {
    progressJob?.cancel()
    progressJob = null
    activeTransformer?.cancel()
    activeTransformer = null
    _exportState.value = ExportState.Idle
  }

  fun startExport(project: TapeProject) {
    cancelExport()
    _exportState.value = ExportState.Exporting(2, "Preparing VHS master reel...")

    val outHeight = project.exportResolution.height
    val outWidth = project.exportResolution.widthForAspect(project.formatPreset.isWidescreen)
    val fpsInt = project.exportFps.coerceIn(1f, project.formatPreset.maxFps).toInt().coerceAtLeast(1)

    val tempOutFile = File(context.cacheDir, "vhs_export_${System.currentTimeMillis()}.mp4")
    if (tempOutFile.exists()) tempOutFile.delete()

    val blankUri = MediaStorageHelper.createBlankFrameImage(context, outWidth, outHeight)
    val editedVideoItems = mutableListOf<EditedMediaItem>()
    val staticCutTimestamps = mutableListOf<Long>()
    var runningMs = 0L

    if (project.tapeIntroEnabled && project.tapeIntroFadeSec > 0.05f) {
      val introMs = (project.tapeIntroFadeSec * 1000L).toLong().coerceIn(500L, 6000L)
      val introItem =
        MediaItem.Builder().setUri(blankUri).setImageDurationMs(introMs).build()
      editedVideoItems.add(
        EditedMediaItem.Builder(introItem)
          .setFrameRate(fpsInt)
          .setRemoveAudio(true)
          .build()
      )
      runningMs += introMs
    }

    if (project.clips.isEmpty()) {
      val emptyItem = MediaItem.Builder().setUri(blankUri).setImageDurationMs(4000L).build()
      editedVideoItems.add(
        EditedMediaItem.Builder(emptyItem)
          .setFrameRate(fpsInt)
          .setRemoveAudio(true)
          .build()
      )
    } else {
      project.clips.forEachIndexed { index, clip ->
        if (index > 0 && clip.staticCutTransition) {
          staticCutTimestamps.add(runningMs)
        }
        val mediaItem =
          if (clip.type == MediaClipType.PHOTO) {
            MediaItem.Builder()
              .setUri(Uri.parse(clip.uriString))
              .setImageDurationMs(clip.durationMs.coerceIn(500L, 30_000L))
              .build()
          } else {
            MediaItem.fromUri(Uri.parse(clip.uriString))
          }

        val itemBuilder = EditedMediaItem.Builder(mediaItem)
        if (clip.type == MediaClipType.PHOTO) {
          itemBuilder.setFrameRate(fpsInt)
        }
        // If user attached a custom audio track, keep original video audio only when no audio track or let Composition mix
        if (project.audioTrackUri != null && clip.type == MediaClipType.VIDEO) {
          itemBuilder.setRemoveAudio(false)
        }
        editedVideoItems.add(itemBuilder.build())
        runningMs += clip.durationMs.coerceAtLeast(500L)
      }
    }

    val vhsEffect =
      VhsGlEffect(
        VhsEffectParams.fromProject(
          project = project,
          staticCutTimestampsMs = staticCutTimestamps,
        )
      )

    val videoEffects = mutableListOf<Effect>()
    videoEffects.add(
      Presentation.createForWidthAndHeight(
        outWidth,
        outHeight,
        Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP,
      )
    )
    if (project.exportFps in 0.5f..29.98f) {
      videoEffects.add(FrameDropEffect.createDefaultFrameDropEffect(project.exportFps.coerceAtLeast(1f)))
    }
    videoEffects.add(vhsEffect)

    val vhsAudioProcessor = VhsAudioProcessor.fromProject(project)
    val videoSequence = EditedMediaItemSequence(editedVideoItems)

    val sequences = mutableListOf(videoSequence)
    val audioUri = project.audioTrackUri
    if (audioUri != null) {
      val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(audioUri))).build()
      val audioSequence = EditedMediaItemSequence(listOf(audioItem), /* isLooping= */ true)
      sequences.add(audioSequence)
    } else if (project.clips.all { it.type == MediaClipType.PHOTO } && (project.tapeIntroEnabled || project.generationLoss.enabled)) {
      val wavFile = File(context.cacheDir, "vhs_bed_${System.currentTimeMillis()}.wav")
      VhsAudioSynthesizer.writeSilentVhsBedWav(wavFile, project.totalDurationMs())
      val bedItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(wavFile))).build()
      sequences.add(EditedMediaItemSequence(listOf(bedItem)))
    }

    val composition =
      Composition.Builder(sequences)
        .setEffects(Effects(listOf(vhsAudioProcessor), videoEffects))
        .build()

    val mainHandler = Handler(Looper.getMainLooper())
    mainHandler.post {
      val transformer =
        Transformer.Builder(context)
          .setLooper(Looper.getMainLooper())
          .addListener(
            object : Transformer.Listener {
              override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                progressJob?.cancel()
                scope.launch(Dispatchers.IO) {
                  _exportState.value =
                    ExportState.Exporting(96, "Saving to DCIM/VHS Recordings...")
                  runCatching {
                      MediaStorageHelper.saveMp4ToDcimVhsRecordings(
                        context = context,
                        sourceTempFile = tempOutFile,
                        projectFileName = project.sanitizedFileName(),
                      )
                    }
                    .onSuccess { (uri, path) ->
                      tempOutFile.delete()
                      _exportState.value = ExportState.Success(uri, path)
                    }
                    .onFailure { err ->
                      _exportState.value =
                        ExportState.Error(err.message ?: "Failed to save MP4 to DCIM/VHS Recordings")
                    }
                }
              }

              override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException,
              ) {
                progressJob?.cancel()
                tempOutFile.delete()
                _exportState.value =
                  ExportState.Error(
                    exportException.localizedMessage ?: "VHS encoding error (${exportException.errorCodeName})"
                  )
              }
            }
          )
          .build()

      activeTransformer = transformer
      transformer.start(composition, tempOutFile.absolutePath)

      val holder = ProgressHolder()
      progressJob =
        scope.launch(Dispatchers.Main) {
          while (isActive) {
            val state = transformer.getProgress(holder)
            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
              _exportState.value =
                ExportState.Exporting(
                  progressPercent = holder.progress.coerceIn(5, 95),
                  stageLabel =
                    if (project.deinterlaceForYouTube) "Rendering YouTube Deinterlaced MP4..."
                    else "Encoding ${project.formatPreset.badge} MP4...",
                )
            }
            delay(250L)
          }
        }
    }
  }
}
