package com.example.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
  private var prepareJob: Job? = null
  private val tempArtifacts = mutableListOf<File>()

  fun resetState() {
    _exportState.value = ExportState.Idle
  }

  fun cancelExport() {
    prepareJob?.cancel()
    prepareJob = null
    progressJob?.cancel()
    progressJob = null
    activeTransformer?.cancel()
    activeTransformer = null
    cleanupTempArtifacts()
    _exportState.value = ExportState.Idle
  }

  private fun cleanupTempArtifacts() {
    val files =
      synchronized(tempArtifacts) {
        val copy = tempArtifacts.toList()
        tempArtifacts.clear()
        copy
      }
    files.forEach { file -> runCatching { if (file.exists()) file.delete() } }
  }

  fun startExport(project: TapeProject) {
    cancelExport()
    _exportState.value = ExportState.Exporting(2, "Preparing VHS master reel...")

    prepareJob =
      scope.launch(Dispatchers.IO) {
        try {
          val (outWidth, outHeight) = project.outputDimensions()
          val fpsInt =
            project.exportFps.coerceIn(1f, project.formatPreset.maxFps).toInt().coerceAtLeast(1)

          val tempOutFile = File(context.cacheDir, "vhs_export_${System.currentTimeMillis()}.mp4")
          if (tempOutFile.exists()) tempOutFile.delete()
          synchronized(tempArtifacts) { tempArtifacts.add(tempOutFile) }

          val hasAnyVideoClip = project.clips.any { it.type == MediaClipType.VIDEO }
          val anyClipHasAudio =
            hasAnyVideoClip &&
              project.clips.any { clip ->
                clip.type == MediaClipType.VIDEO && probeHasAudio(context, Uri.parse(clip.uriString))
              }

          val itemPresentation =
            Presentation.createForWidthAndHeight(
              outWidth,
              outHeight,
              Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP,
            )

          val editedVideoItems = mutableListOf<EditedMediaItem>()
          val staticCutTimestamps = mutableListOf<Long>()
          var runningMs = 0L

          if (project.tapeIntroEnabled && project.tapeIntroFadeSec > 0.05f) {
            val introMs = (project.tapeIntroFadeSec * 1000L).toLong().coerceIn(500L, 6000L)
            val introVideoFile =
              if (hasAnyVideoClip) {
                MediaStorageHelper.createBlankVideoClip(
                  context = context,
                  width = outWidth,
                  height = outHeight,
                  durationMs = introMs,
                  includeSilentAudio = anyClipHasAudio,
                )
              } else null

            val introMediaItem =
              if (introVideoFile != null) {
                MediaItem.fromUri(Uri.fromFile(introVideoFile))
              } else {
                val blankUri = MediaStorageHelper.createBlankFrameImage(context, outWidth, outHeight)
                MediaItem.Builder().setUri(blankUri).setImageDurationMs(introMs).build()
              }

            val introBuilder =
              EditedMediaItem.Builder(introMediaItem)
                .setRemoveAudio(introVideoFile == null || !anyClipHasAudio)
                .setEffects(Effects(emptyList(), listOf(itemPresentation)))
            if (introVideoFile == null) {
              introBuilder.setFrameRate(fpsInt.coerceAtMost(30))
            }
            editedVideoItems.add(introBuilder.build())
            runningMs += introMs
          }

          if (project.clips.isEmpty()) {
            val blankUri = MediaStorageHelper.createBlankFrameImage(context, outWidth, outHeight)
            val emptyItem = MediaItem.Builder().setUri(blankUri).setImageDurationMs(4000L).build()
            editedVideoItems.add(
              EditedMediaItem.Builder(emptyItem)
                .setFrameRate(fpsInt.coerceAtMost(30))
                .setRemoveAudio(true)
                .setEffects(Effects(emptyList(), listOf(itemPresentation)))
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

              val itemBuilder =
                EditedMediaItem.Builder(mediaItem)
                  .setEffects(Effects(emptyList(), listOf(itemPresentation)))
              if (clip.type == MediaClipType.PHOTO) {
                itemBuilder.setFrameRate(fpsInt.coerceAtMost(30))
                itemBuilder.setRemoveAudio(true)
              } else if (project.audioTrackUri != null) {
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

          val compositionVideoEffects = mutableListOf<Effect>()
          if (project.exportFps in 1f..29.5f) {
            compositionVideoEffects.add(
              FrameDropEffect.createDefaultFrameDropEffect(project.exportFps)
            )
          }
          compositionVideoEffects.add(vhsEffect)

          val vhsAudioProcessor = VhsAudioProcessor.fromProject(project)
          val videoSequence = EditedMediaItemSequence.Builder(editedVideoItems).build()

          val sequences = mutableListOf(videoSequence)
          val audioUri = project.audioTrackUri
          if (audioUri != null) {
            val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(audioUri))).build()
            val audioSequence =
              EditedMediaItemSequence.Builder(listOf(audioItem))
                .setIsLooping(true)
                .build()
            sequences.add(audioSequence)
          } else if (!anyClipHasAudio && (project.tapeIntroEnabled || project.generationLoss.enabled)) {
            val wavFile = File(context.cacheDir, "vhs_bed_${System.currentTimeMillis()}.wav")
            synchronized(tempArtifacts) { tempArtifacts.add(wavFile) }
            VhsAudioSynthesizer.writeSilentVhsBedWav(wavFile, project.totalDurationMs())
            val bedItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(wavFile))).build()
            sequences.add(EditedMediaItemSequence.Builder(listOf(bedItem)).build())
          }

          val composition =
            Composition.Builder(sequences)
              .setEffects(Effects(listOf(vhsAudioProcessor), compositionVideoEffects))
              .build()

          val encoderFactory =
            DefaultEncoderFactory.Builder(context)
              .setEnableFallback(true)
              .build()

          withContext(Dispatchers.Main) {
            if (!isActive) return@withContext
            val transformer =
              Transformer.Builder(context)
                .setLooper(Looper.getMainLooper())
                .setEncoderFactory(encoderFactory)
                .setMaxDelayBetweenMuxerSamplesMs(C.TIME_UNSET)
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
                            cleanupTempArtifacts()
                            _exportState.value = ExportState.Success(uri, path)
                          }
                          .onFailure { err ->
                            cleanupTempArtifacts()
                            _exportState.value =
                              ExportState.Error(
                                err.message ?: "Failed to save MP4 to DCIM/VHS Recordings"
                              )
                          }
                      }
                    }

                    override fun onError(
                      composition: Composition,
                      exportResult: ExportResult,
                      exportException: ExportException,
                    ) {
                      progressJob?.cancel()
                      cleanupTempArtifacts()
                      _exportState.value =
                        ExportState.Error(
                          exportException.localizedMessage
                            ?: "VHS encoding error (${exportException.errorCodeName})"
                        )
                    }
                  }
                )
                .build()

            activeTransformer = transformer
            _exportState.value = ExportState.Exporting(5, "Starting VHS encoder...")
            transformer.start(composition, tempOutFile.absolutePath)

            val holder = ProgressHolder()
            progressJob =
              scope.launch(Dispatchers.Main) {
                while (isActive) {
                  val state = transformer.getProgress(holder)
                  if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _exportState.value =
                      ExportState.Exporting(
                        progressPercent = holder.progress.coerceIn(6, 95),
                        stageLabel =
                          if (project.deinterlaceForYouTube) "Rendering YouTube Deinterlaced MP4..."
                          else "Encoding ${project.formatPreset.badge} MP4...",
                      )
                  }
                  delay(250L)
                }
              }
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          cleanupTempArtifacts()
          _exportState.value = ExportState.Error(t.message ?: "Unable to prepare VHS export")
        }
      }
  }

  private fun probeHasAudio(context: Context, uri: Uri): Boolean {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, uri)
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
    } catch (_: Exception) {
      false
    } finally {
      runCatching { retriever.release() }
    }
  }
}
