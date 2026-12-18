package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.data.TapeProjectRepository
import com.example.data.VhsStudioDatabase
import com.example.media.ExportState
import com.example.media.FontOption
import com.example.media.MediaStorageHelper
import com.example.media.VhsExportManager
import com.example.media.VhsFontResolver
import com.example.media.VhsPreviewStaticPlayer
import com.example.model.DeviceAudioTrack
import com.example.model.GenerationLossConfig
import com.example.model.MediaClipType
import com.example.model.ProcessedTapeEntry
import com.example.model.TapeProject
import com.example.model.TextOverlayItem
import com.example.model.TimelineClip
import com.example.model.VhsAspectRatio
import com.example.model.VhsEffectLayer
import com.example.model.VhsFormatPreset
import com.example.model.VhsResolution
import com.example.model.VhsStickerItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@UnstableApi
class VhsStudioViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val repository =
    TapeProjectRepository(VhsStudioDatabase.getInstance(appContext).tapeProjectDao())
  private val exportManager = VhsExportManager(appContext, viewModelScope)
  private val previewStaticPlayer = VhsPreviewStaticPlayer()

  val allProjects: StateFlow<List<TapeProject>> =
    repository.allProjects.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = emptyList(),
    )

  private val _activeProject = MutableStateFlow<TapeProject?>(null)
  val activeProject: StateFlow<TapeProject?> = _activeProject.asStateFlow()

  private val _deviceAudioTracks = MutableStateFlow<List<DeviceAudioTrack>>(emptyList())
  val deviceAudioTracks: StateFlow<List<DeviceAudioTrack>> = _deviceAudioTracks.asStateFlow()

  private val _customFonts = MutableStateFlow(VhsFontResolver.listSavedCustomFonts(appContext))
  val customFonts: StateFlow<List<FontOption>> = _customFonts.asStateFlow()

  val exportState: StateFlow<ExportState> = exportManager.exportState

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val _playheadMs = MutableStateFlow(0L)
  val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

  private val _seekNonce = MutableStateFlow(0)
  val seekNonce: StateFlow<Int> = _seekNonce.asStateFlow()

  private val _defaultPhotoDurationMs = MutableStateFlow(3500L)
  val defaultPhotoDurationMs: StateFlow<Long> = _defaultPhotoDurationMs.asStateFlow()

  private val _isImportingMedia = MutableStateFlow(false)
  val isImportingMedia: StateFlow<Boolean> = _isImportingMedia.asStateFlow()

  private val _mediaStoreProcessedTapes = MutableStateFlow<List<ProcessedTapeEntry>>(emptyList())
  val processedTapes: StateFlow<List<ProcessedTapeEntry>> =
    combine(_mediaStoreProcessedTapes, allProjects) { storeEntries, projects ->
        MediaStorageHelper.mergeProcessedTapes(storeEntries, projects)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList(),
      )

  private var playbackTickerJob: Job? = null
  private var lastPersistedExportUri: String? = null

  init {
    refreshProcessedTapes()
    viewModelScope.launch {
      exportManager.exportState.collect { state ->
        if (state is ExportState.Success) {
          val uriStr = state.outputUri.toString()
          if (uriStr != lastPersistedExportUri) {
            lastPersistedExportUri = uriStr
            val current = _activeProject.value
            if (current != null && current.lastExportedUri != uriStr) {
              val updated =
                current.copy(lastExportedUri = uriStr, updatedAtMs = System.currentTimeMillis())
              _activeProject.value = updated
              repository.saveProject(updated)
            }
            refreshProcessedTapes()
          }
        }
      }
    }
  }

  fun refreshProcessedTapes() {
    viewModelScope.launch {
      _mediaStoreProcessedTapes.value = MediaStorageHelper.queryProcessedVhsVideos(appContext)
    }
  }

  fun createProject(
    preset: VhsFormatPreset,
    customName: String? = null,
    onCreated: (String) -> Unit,
  ) {
    viewModelScope.launch {
      exportManager.cancelExport()
      val created = repository.createProject(preset, customName)
      _activeProject.value = created
      _playheadMs.value = 0L
      _isPlaying.value = false
      onCreated(created.id)
    }
  }

  fun openProject(projectId: String) {
    viewModelScope.launch {
      if (_activeProject.value?.id != projectId) {
        exportManager.cancelExport()
      }
      val loaded = repository.getProject(projectId)
      _activeProject.value = loaded
      _playheadMs.value = 0L
      _isPlaying.value = false
    }
  }

  fun deleteProject(projectId: String) {
    viewModelScope.launch {
      repository.deleteProject(projectId)
      if (_activeProject.value?.id == projectId) {
        _activeProject.value = null
      }
      val remaining = repository.allProjects.first()
      MediaStorageHelper.cleanupUnreferencedProjectMedia(appContext, remaining)
      refreshProcessedTapes()
    }
  }

  private fun updateProject(transform: (TapeProject) -> TapeProject) {
    val current = _activeProject.value ?: return
    val updated = transform(current).copy(updatedAtMs = System.currentTimeMillis())
    _activeProject.value = updated
    viewModelScope.launch { repository.saveProject(updated) }
  }

  fun renameActiveProject(newName: String) {
    val trimmed = newName.trim().ifBlank { "Untitled VHS Tape" }
    updateProject { it.copy(name = trimmed) }
  }

  fun setDefaultPhotoDurationMs(durationMs: Long) {
    _defaultPhotoDurationMs.value = durationMs.coerceIn(1000L, 15_000L)
  }

  fun addMediaUris(uris: List<Uri>, forcedType: MediaClipType? = null) {
    if (uris.isEmpty()) return
    val photoDur = _defaultPhotoDurationMs.value
    viewModelScope.launch {
      _isImportingMedia.value = true
      try {
        val newClips =
          uris.map { uri ->
            MediaStorageHelper.buildTimelineClip(
              context = appContext,
              uri = uri,
              forcedType = forcedType,
              defaultPhotoDurationMs = photoDur,
            )
          }
        updateProject { it.copy(clips = it.clips + newClips) }
      } finally {
        _isImportingMedia.value = false
      }
    }
  }

  fun addRecordedVideoClip(
    uri: Uri,
    preset: VhsFormatPreset,
    targetProjectId: String?,
    onProjectReady: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      val clip =
        MediaStorageHelper.buildTimelineClip(
          context = appContext,
          uri = uri,
          forcedType = MediaClipType.VIDEO,
        )
      if (targetProjectId != null && _activeProject.value?.id == targetProjectId) {
        updateProject { it.copy(clips = it.clips + clip) }
        onProjectReady(targetProjectId)
      } else {
        val created =
          repository.createProject(preset, "Camcorder VHS ${(System.currentTimeMillis() / 1000L) % 1000L}")
        val withClip = created.copy(clips = listOf(clip))
        repository.saveProject(withClip)
        _activeProject.value = withClip
        onProjectReady(withClip.id)
      }
    }
  }

  fun removeClip(clipId: String) {
    updateProject { it.copy(clips = it.clips.filterNot { c -> c.id == clipId }) }
  }

  fun updateClipDuration(clipId: String, durationMs: Long) {
    updateProject { project ->
      project.copy(
        clips =
          project.clips.map { clip ->
            if (clip.id == clipId) clip.copy(durationMs = durationMs.coerceIn(1000L, 20_000L))
            else clip
          }
      )
    }
  }

  fun toggleClipStaticCut(clipId: String) {
    updateProject { project ->
      project.copy(
        clips =
          project.clips.map { clip ->
            if (clip.id == clipId) clip.copy(staticCutTransition = !clip.staticCutTransition)
            else clip
          }
      )
    }
  }

  fun moveClipLeft(index: Int) {
    if (index <= 0) return
    updateProject { project ->
      val mutable = project.clips.toMutableList()
      if (index < mutable.size) {
        val item = mutable.removeAt(index)
        mutable.add(index - 1, item)
      }
      project.copy(clips = mutable)
    }
  }

  fun setTapeIntro(enabled: Boolean, fadeSec: Float) {
    updateProject {
      it.copy(tapeIntroEnabled = enabled, tapeIntroFadeSec = fadeSec.coerceIn(0f, 4f))
    }
  }

  fun loadDeviceAudio() {
    viewModelScope.launch {
      _deviceAudioTracks.value = MediaStorageHelper.queryDeviceAudioTracks(appContext)
    }
  }

  fun setAudioTrack(uri: Uri, displayName: String? = null) {
    viewModelScope.launch {
      val resolvedName =
        displayName ?: MediaStorageHelper.queryDisplayName(appContext, uri) ?: "Audio Track"
      val persistentUri =
        MediaStorageHelper.persistAudioUriIfNeeded(appContext, uri, resolvedName)
      updateProject {
        it.copy(audioTrackUri = persistentUri, audioTrackName = resolvedName)
      }
    }
  }

  fun clearAudioTrack() {
    updateProject { it.copy(audioTrackUri = null, audioTrackName = null) }
  }

  fun updateVhsAudioEffect(enabled: Boolean, intensity: Float) {
    updateProject {
      it.copy(vhsAudioEffectEnabled = enabled, vhsAudioIntensity = intensity.coerceIn(0f, 1f))
    }
  }

  fun upsertTextOverlay(overlay: TextOverlayItem) {
    updateProject { project ->
      val exists = project.textOverlays.any { it.id == overlay.id }
      val next =
        if (exists) project.textOverlays.map { if (it.id == overlay.id) overlay else it }
        else project.textOverlays + overlay
      project.copy(textOverlays = next)
    }
  }

  fun removeTextOverlay(overlayId: String) {
    updateProject { project ->
      project.copy(textOverlays = project.textOverlays.filterNot { it.id == overlayId })
    }
  }

  fun importCustomFont(uri: Uri): FontOption? {
    val imported = VhsFontResolver.importCustomFont(appContext, uri)
    if (imported != null) {
      _customFonts.value = VhsFontResolver.listSavedCustomFonts(appContext)
    }
    return imported
  }

  fun upsertEffect(effect: VhsEffectLayer) {
    updateProject { project ->
      val exists = project.effects.any { it.id == effect.id }
      val next =
        if (exists) project.effects.map { if (it.id == effect.id) effect else it }
        else project.effects + effect
      project.copy(effects = next)
    }
  }

  fun removeEffect(effectId: String) {
    updateProject { project ->
      project.copy(effects = project.effects.filterNot { it.id == effectId })
    }
  }

  fun upsertSticker(sticker: VhsStickerItem) {
    updateProject { project ->
      val exists = project.stickers.any { it.id == sticker.id }
      val next =
        if (exists) project.stickers.map { if (it.id == sticker.id) sticker else it }
        else project.stickers + sticker
      project.copy(stickers = next)
    }
  }

  fun removeSticker(stickerId: String) {
    updateProject { project ->
      project.copy(stickers = project.stickers.filterNot { it.id == stickerId })
    }
  }

  fun rewind(stepMs: Long = 2000L) {
    seekTo(_playheadMs.value - stepMs)
  }

  fun fastForward(stepMs: Long = 2000L) {
    seekTo(_playheadMs.value + stepMs)
  }

  fun updateAnalogSignal(
    chromaticAberration: Float,
    horizontalMotion: Float,
    scanlineIntensity: Float,
    horizontalSharpness: Float,
    trackingNoise: Float,
  ) {
    updateProject {
      it.copy(
        chromaticAberration = chromaticAberration.coerceIn(0f, 1f),
        horizontalMotion = horizontalMotion.coerceIn(0f, 1f),
        scanlineIntensity = scanlineIntensity.coerceIn(0f, 1f),
        horizontalSharpness = horizontalSharpness.coerceIn(0f, 1f),
        trackingNoise = trackingNoise.coerceIn(0f, 1f),
      )
    }
  }

  fun updateGenerationLoss(config: GenerationLossConfig) {
    val previous = _activeProject.value?.generationLoss
    val total = _activeProject.value?.totalDurationMs() ?: 4000L
    val clampedConfig =
      if (config.enabled && config.startMs >= total) {
        config.copy(startMs = (total * 0.25f).toLong().coerceAtLeast(0L))
      } else {
        config
      }
    updateProject { it.copy(generationLoss = clampedConfig) }
    // When newly enabled while playhead is outside the GL window, jump playhead inside so user sees it live
    if (previous != null && !previous.enabled && clampedConfig.enabled) {
      val end = clampedConfig.startMs + clampedConfig.durationMs
      if (_playheadMs.value !in clampedConfig.startMs..end) {
        seekTo(clampedConfig.startMs + (clampedConfig.durationMs / 4L).coerceAtMost(600L))
      }
    }
  }

  fun updateExportSettings(
    resolution: VhsResolution,
    fps: Float,
    deinterlaceForYouTube: Boolean,
  ) {
    updateProject { project ->
      val clampedFps = fps.coerceIn(0f, project.formatPreset.maxFps)
      project.copy(
        exportResolution = resolution,
        exportFps = clampedFps,
        deinterlaceForYouTube = deinterlaceForYouTube,
      )
    }
  }

  fun updateAspectRatio(
    aspectRatio: VhsAspectRatio,
    customWidth: Float = _activeProject.value?.customAspectWidth ?: 16f,
    customHeight: Float = _activeProject.value?.customAspectHeight ?: 9f,
  ) {
    updateProject { project ->
      project.copy(
        aspectRatio = aspectRatio,
        customAspectWidth = customWidth.coerceIn(1f, 100f),
        customAspectHeight = customHeight.coerceIn(1f, 100f),
      )
    }
  }

  fun togglePlayPause() {
    val project = _activeProject.value ?: return
    val nextPlaying = !_isPlaying.value
    _isPlaying.value = nextPlaying
    if (nextPlaying) {
      if (_playheadMs.value >= project.totalDurationMs()) {
        _playheadMs.value = 0L
        _seekNonce.value += 1
      }
      if (_playheadMs.value < 400L && project.tapeIntroEnabled && project.tapeIntroFadeSec > 0f) {
        previewStaticPlayer.startIntroStaticPreview(
          scope = viewModelScope,
          durationSec = project.tapeIntroFadeSec,
          includeCassetteInsert = true,
        )
      }
      startPlaybackTicker()
    } else {
      stopPlaybackTicker()
    }
  }

  fun seekTo(ms: Long) {
    val project = _activeProject.value
    val total = project?.totalDurationMs() ?: 4000L
    val clamped = ms.coerceIn(0L, total)
    _playheadMs.value = clamped
    _seekNonce.value += 1
    val introMs =
      if (project != null && project.tapeIntroEnabled && project.tapeIntroFadeSec > 0.05f) {
        (project.tapeIntroFadeSec * 1000L).toLong()
      } else 0L
    if (clamped >= introMs || !_isPlaying.value) {
      previewStaticPlayer.stop()
    }
  }

  fun pausePreview() {
    _isPlaying.value = false
    stopPlaybackTicker()
  }

  private fun startPlaybackTicker() {
    playbackTickerJob?.cancel()
    playbackTickerJob =
      viewModelScope.launch {
        var lastTick = System.currentTimeMillis()
        while (isActive && _isPlaying.value) {
          delay(33L)
          val now = System.currentTimeMillis()
          val dt = (now - lastTick).coerceIn(1L, 120L)
          lastTick = now
          val total = _activeProject.value?.totalDurationMs() ?: 4000L
          val next = _playheadMs.value + dt
          if (next >= total) {
            _playheadMs.value = 0L
            _isPlaying.value = false
            previewStaticPlayer.stop()
            break
          } else {
            _playheadMs.value = next
          }
        }
      }
  }

  private fun stopPlaybackTicker() {
    playbackTickerJob?.cancel()
    playbackTickerJob = null
    previewStaticPlayer.stop()
  }

  fun startExport() {
    pausePreview()
    val project = _activeProject.value ?: return
    exportManager.startExport(project)
  }

  fun cancelExport() {
    exportManager.cancelExport()
  }

  fun resetExportState() {
    val state = exportState.value
    if (state is ExportState.Success) {
      updateProject { it.copy(lastExportedUri = state.outputUri.toString()) }
      refreshProcessedTapes()
    }
    lastPersistedExportUri = null
    exportManager.resetState()
  }

  override fun onCleared() {
    super.onCleared()
    stopPlaybackTicker()
    exportManager.cancelExport()
  }
}
