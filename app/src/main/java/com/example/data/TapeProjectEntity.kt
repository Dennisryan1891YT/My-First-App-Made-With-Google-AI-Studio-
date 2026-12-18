package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.GenerationLossConfig
import com.example.model.TapeProject
import com.example.model.TextOverlayItem
import com.example.model.TimelineClip
import com.example.model.VhsAspectRatio
import com.example.model.VhsEffectLayer
import com.example.model.VhsFormatPreset
import com.example.model.VhsResolution
import com.example.model.VhsStickerItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "tape_projects")
data class TapeProjectEntity(
  @PrimaryKey val id: String,
  val name: String,
  val formatPresetName: String,
  val createdAtMs: Long,
  val updatedAtMs: Long,
  val clipsJson: String,
  val textOverlaysJson: String,
  val effectsJson: String = "[]",
  val stickersJson: String = "[]",
  val audioTrackUri: String?,
  val audioTrackName: String?,
  val vhsAudioEffectEnabled: Boolean,
  val vhsAudioIntensity: Float,
  val tapeIntroEnabled: Boolean,
  val tapeIntroFadeSec: Float,
  val chromaticAberration: Float,
  val horizontalMotion: Float,
  val scanlineIntensity: Float,
  val horizontalSharpness: Float,
  val trackingNoise: Float,
  val generationLossJson: String,
  val exportResolutionName: String,
  val exportFps: Float,
  val deinterlaceForYouTube: Boolean,
  val aspectRatioName: String = "AUTO",
  val customAspectWidth: Float = 16f,
  val customAspectHeight: Float = 9f,
  val lastExportedUri: String?,
)

private val projectJson = Json {
  ignoreUnknownKeys = true
  encodeDefaults = true
}

fun TapeProjectEntity.toDomain(): TapeProject {
  val preset =
    VhsFormatPreset.entries.firstOrNull { it.name == formatPresetName } ?: VhsFormatPreset.STANDARD_VHS
  val resolution =
    VhsResolution.entries.firstOrNull { it.name == exportResolutionName } ?: preset.defaultResolution
  val resolvedAspectRatio =
    VhsAspectRatio.entries.firstOrNull { it.name == aspectRatioName }
      ?: if (preset.isWidescreen) VhsAspectRatio.RATIO_16_9 else VhsAspectRatio.RATIO_4_3
  val clips =
    runCatching { projectJson.decodeFromString<List<TimelineClip>>(clipsJson) }
      .getOrDefault(emptyList())
  val texts =
    runCatching { projectJson.decodeFromString<List<TextOverlayItem>>(textOverlaysJson) }
      .getOrDefault(emptyList())
  val effects =
    runCatching { projectJson.decodeFromString<List<VhsEffectLayer>>(effectsJson) }
      .getOrDefault(emptyList())
  val stickers =
    runCatching { projectJson.decodeFromString<List<VhsStickerItem>>(stickersJson) }
      .getOrDefault(emptyList())
  val genLoss =
    runCatching { projectJson.decodeFromString<GenerationLossConfig>(generationLossJson) }
      .getOrDefault(GenerationLossConfig())
  return TapeProject(
    id = id,
    name = name,
    formatPreset = preset,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
    clips = clips,
    textOverlays = texts,
    effects = effects,
    stickers = stickers,
    audioTrackUri = audioTrackUri,
    audioTrackName = audioTrackName,
    vhsAudioEffectEnabled = vhsAudioEffectEnabled,
    vhsAudioIntensity = vhsAudioIntensity,
    tapeIntroEnabled = tapeIntroEnabled,
    tapeIntroFadeSec = tapeIntroFadeSec,
    chromaticAberration = chromaticAberration,
    horizontalMotion = horizontalMotion,
    scanlineIntensity = scanlineIntensity,
    horizontalSharpness = horizontalSharpness,
    trackingNoise = trackingNoise,
    generationLoss = genLoss,
    exportResolution = resolution,
    exportFps = exportFps,
    deinterlaceForYouTube = deinterlaceForYouTube,
    aspectRatio = resolvedAspectRatio,
    customAspectWidth = customAspectWidth.coerceIn(1f, 100f),
    customAspectHeight = customAspectHeight.coerceIn(1f, 100f),
    lastExportedUri = lastExportedUri,
  )
}

fun TapeProject.toEntity(): TapeProjectEntity =
  TapeProjectEntity(
    id = id,
    name = name,
    formatPresetName = formatPreset.name,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
    clipsJson = projectJson.encodeToString(clips),
    textOverlaysJson = projectJson.encodeToString(textOverlays),
    effectsJson = projectJson.encodeToString(effects),
    stickersJson = projectJson.encodeToString(stickers),
    audioTrackUri = audioTrackUri,
    audioTrackName = audioTrackName,
    vhsAudioEffectEnabled = vhsAudioEffectEnabled,
    vhsAudioIntensity = vhsAudioIntensity,
    tapeIntroEnabled = tapeIntroEnabled,
    tapeIntroFadeSec = tapeIntroFadeSec,
    chromaticAberration = chromaticAberration,
    horizontalMotion = horizontalMotion,
    scanlineIntensity = scanlineIntensity,
    horizontalSharpness = horizontalSharpness,
    trackingNoise = trackingNoise,
    generationLossJson = projectJson.encodeToString(generationLoss),
    exportResolutionName = exportResolution.name,
    exportFps = exportFps,
    deinterlaceForYouTube = deinterlaceForYouTube,
    aspectRatioName = aspectRatio.name,
    customAspectWidth = customAspectWidth,
    customAspectHeight = customAspectHeight,
    lastExportedUri = lastExportedUri,
  )
