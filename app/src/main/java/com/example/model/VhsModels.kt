package com.example.model

import kotlinx.serialization.Serializable
import java.util.UUID

enum class VhsFormatPreset(
  val title: String,
  val badge: String,
  val subtitle: String,
  val maxResolution: VhsResolution,
  val maxFps: Float,
  val fpsPresets: List<Float>,
  val defaultFps: Float,
  val defaultResolution: VhsResolution,
  val defaultSharpness: Float,
  val defaultChromaticAberration: Float,
  val defaultHorizontalMotion: Float,
  val defaultScanlines: Float,
  val isWidescreen: Boolean,
) {
  STANDARD_VHS(
    title = "VHS Tape",
    badge = "VHS 576i",
    subtitle = "144p–576i • 25 / 29.97 / 59.97i",
    maxResolution = VhsResolution.R_576I,
    maxFps = 59.97f,
    fpsPresets = listOf(25f, 29.97f, 59.97f),
    defaultFps = 29.97f,
    defaultResolution = VhsResolution.R_480I,
    defaultSharpness = 0.25f,
    defaultChromaticAberration = 0.48f,
    defaultHorizontalMotion = 0.35f,
    defaultScanlines = 0.55f,
    isWidescreen = false,
  ),
  S_VHS(
    title = "S-VHS Tape",
    badge = "S-VHS 576i",
    subtitle = "144p–576i • Sharper Horizontal Detail",
    maxResolution = VhsResolution.R_576I,
    maxFps = 59.97f,
    fpsPresets = listOf(25f, 29.97f, 59.97f),
    defaultFps = 29.97f,
    defaultResolution = VhsResolution.R_480I,
    defaultSharpness = 0.78f,
    defaultChromaticAberration = 0.30f,
    defaultHorizontalMotion = 0.25f,
    defaultScanlines = 0.45f,
    isWidescreen = false,
  ),
  W_VHS(
    title = "W-VHS HD",
    badge = "W-VHS 1035i",
    subtitle = "144p–1035i • Analog Hi-Vision 16:9",
    maxResolution = VhsResolution.R_1035I,
    maxFps = 59.94f,
    fpsPresets = listOf(25f, 29.97f, 59.94f),
    defaultFps = 29.97f,
    defaultResolution = VhsResolution.R_1035I,
    defaultSharpness = 0.82f,
    defaultChromaticAberration = 0.28f,
    defaultHorizontalMotion = 0.22f,
    defaultScanlines = 0.40f,
    isWidescreen = true,
  ),
  D_VHS(
    title = "D-VHS Digital",
    badge = "D-VHS 1080i",
    subtitle = "144p–1080i • 0–59.94 FPS",
    maxResolution = VhsResolution.R_1080I,
    maxFps = 59.94f,
    fpsPresets = listOf(25f, 29.97f, 59.94f),
    defaultFps = 59.94f,
    defaultResolution = VhsResolution.R_1080I,
    defaultSharpness = 0.90f,
    defaultChromaticAberration = 0.18f,
    defaultHorizontalMotion = 0.14f,
    defaultScanlines = 0.30f,
    isWidescreen = true,
  ),
  CUSTOM_VHS(
    title = "Custom VHS",
    badge = "4K CUSTOM",
    subtitle = "144p–2160p • Full FPS & Analog Control",
    maxResolution = VhsResolution.R_2160P,
    maxFps = 59.97f,
    fpsPresets = listOf(23.976f, 25f, 29.97f, 59.94f, 59.97f),
    defaultFps = 29.97f,
    defaultResolution = VhsResolution.R_720P,
    defaultSharpness = 0.60f,
    defaultChromaticAberration = 0.40f,
    defaultHorizontalMotion = 0.30f,
    defaultScanlines = 0.48f,
    isWidescreen = true,
  ),
  HOLLYWOOD_MOVIE(
    title = "Hollywood Movie",
    badge = "24p CINEMA",
    subtitle = "144p–2160p • Max 23.976 FPS (24p)",
    maxResolution = VhsResolution.R_2160P,
    maxFps = 23.976f,
    fpsPresets = listOf(18f, 23.976f),
    defaultFps = 23.976f,
    defaultResolution = VhsResolution.R_1080I,
    defaultSharpness = 0.68f,
    defaultChromaticAberration = 0.34f,
    defaultHorizontalMotion = 0.24f,
    defaultScanlines = 0.42f,
    isWidescreen = true,
  );

  fun supportedResolutions(): List<VhsResolution> =
    VhsResolution.entries.filter { it.height <= maxResolution.height }
}

enum class VhsResolution(
  val height: Int,
  val label: String,
  val nativelyInterlaced: Boolean,
) {
  R_144P(144, "144p", false),
  R_240P(240, "240p", false),
  R_360P(360, "360p", false),
  R_480I(480, "480i", true),
  R_576I(576, "576i", true),
  R_720P(720, "720p", false),
  R_1035I(1035, "1035i", true),
  R_1080I(1080, "1080i", true),
  R_1440P(1440, "1440p", false),
  R_2160P(2160, "2160p", false);

  fun widthForAspect(widescreen: Boolean): Int {
    val raw = if (widescreen) (height * 16f / 9f).toInt() else (height * 4f / 3f).toInt()
    // Ensure even dimensions for hardware H.264 encoders across Android 5.0–17
    return (raw / 2) * 2
  }
}

@Serializable
enum class VhsAspectRatio(
  val label: String,
  val ratio: Float,
) {
  RATIO_16_9("16:9", 16f / 9f),
  RATIO_9_16("9:16", 9f / 16f),
  RATIO_4_3("4:3", 4f / 3f),
  RATIO_3_4("3:4", 3f / 4f),
  RATIO_1_1("1:1", 1f),
  RATIO_4_5("4:5", 4f / 5f),
  RATIO_21_9("21:9", 21f / 9f),
  CUSTOM("Custom", 16f / 9f),
}

@Serializable
enum class MediaClipType {
  PHOTO,
  VIDEO,
}

@Serializable
data class TimelineClip(
  val id: String = UUID.randomUUID().toString(),
  val uriString: String,
  val displayName: String,
  val type: MediaClipType,
  val durationMs: Long = 3500L,
  val staticCutTransition: Boolean = true,
)

@Serializable
enum class FontSourceType {
  BUILT_IN,
  SYSTEM,
  CUSTOM_FILE,
}

@Serializable
data class TextOverlayItem(
  val id: String = UUID.randomUUID().toString(),
  val text: String,
  val fontSource: FontSourceType = FontSourceType.BUILT_IN,
  val fontKey: String = "vt323",
  val fontDisplayName: String = "VT323 VCR",
  val xFraction: Float = 0.5f,
  val yFraction: Float = 0.82f,
  val fontSizeSp: Float = 36f,
  val colorArgb: Int = 0xFFF3EFE6.toInt(),
  val rotationDegrees: Float = 0f,
  val startMs: Long = 0L,
  val endMs: Long = 600_000L,
)

@Serializable
data class GenerationLossConfig(
  val enabled: Boolean = false,
  val startMs: Long = 2000L,
  val durationMs: Long = 3500L,
  val intensity: Float = 0.75f,
  val colorLoss: Float = 0.85f,
  val audioLoss: Float = 0.80f,
  val staticLevel: Float = 0.70f,
)

@Serializable
enum class VhsEffectType(
  val title: String,
  val description: String,
) {
  CHROMATIC("Chromatic", "Red & Blue edge separation with chromatic aberration"),
  GRAYSTYLE("Graystyle", "Pre-color TV monochrome grayscale"),
  SCANLINES("Scanlines", "Sweeping black bar moving down and left-to-right"),
  ACID("Acid", "Frozen background frame while live video moves"),
  CCTV("CCTV", "Graystyle security feed at 2x lower quality (4x at 2160p)"),
  FISHEYE("Fisheye", "Circular fish-eye lens with edge chromatic aberration"),
}

@Serializable
data class VhsEffectLayer(
  val id: String = UUID.randomUUID().toString(),
  val type: VhsEffectType,
  val startMs: Long = 0L,
  val durationMs: Long = 4000L,
  val intensity: Float = 0.75f,
)

@Serializable
enum class VhsStickerType(
  val title: String,
  val badgeText: String,
) {
  REC_DOT("REC ●", "REC"),
  PLAY_OSD("PLAY ▶", "PLAY"),
  VHS_HIFI("VHS HI-FI", "HI-FI"),
  TRACKING("TRACKING", "TRK"),
  SMILEY_CRT("Smiley CRT", ":)"),
  NO_SIGNAL("NO SIGNAL", "NO SIG"),
  REWIND_ARROW("<< REW", "<<"),
  STAR_RETRO("Retro Star", "★"),
}

@Serializable
data class VhsStickerItem(
  val id: String = UUID.randomUUID().toString(),
  val type: VhsStickerType,
  val xFraction: Float = 0.22f,
  val yFraction: Float = 0.20f,
  val scale: Float = 1.0f,
  val rotationDegrees: Float = 0f,
  val intensity: Float = 0.90f,
  val startMs: Long = 0L,
  val durationMs: Long = 10_000L,
)

data class TapeProject(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Untitled VHS Tape",
  val formatPreset: VhsFormatPreset = VhsFormatPreset.STANDARD_VHS,
  val createdAtMs: Long = System.currentTimeMillis(),
  val updatedAtMs: Long = System.currentTimeMillis(),
  val clips: List<TimelineClip> = emptyList(),
  val textOverlays: List<TextOverlayItem> = emptyList(),
  val effects: List<VhsEffectLayer> = emptyList(),
  val stickers: List<VhsStickerItem> = emptyList(),
  val audioTrackUri: String? = null,
  val audioTrackName: String? = null,
  val vhsAudioEffectEnabled: Boolean = true,
  val vhsAudioIntensity: Float = 0.65f,
  val tapeIntroEnabled: Boolean = true,
  val tapeIntroFadeSec: Float = 3.0f,
  val chromaticAberration: Float = formatPreset.defaultChromaticAberration,
  val horizontalMotion: Float = formatPreset.defaultHorizontalMotion,
  val scanlineIntensity: Float = formatPreset.defaultScanlines,
  val horizontalSharpness: Float = formatPreset.defaultSharpness,
  val trackingNoise: Float = 0.25f,
  val generationLoss: GenerationLossConfig = GenerationLossConfig(),
  val exportResolution: VhsResolution = formatPreset.defaultResolution,
  val exportFps: Float = formatPreset.defaultFps,
  val deinterlaceForYouTube: Boolean = false,
  val aspectRatio: VhsAspectRatio =
    if (formatPreset.isWidescreen) VhsAspectRatio.RATIO_16_9 else VhsAspectRatio.RATIO_4_3,
  val customAspectWidth: Float = 16f,
  val customAspectHeight: Float = 9f,
  val lastExportedUri: String? = null,
) {
  fun effectiveAspectRatio(): Float {
    return if (aspectRatio == VhsAspectRatio.CUSTOM) {
      val w = customAspectWidth.coerceIn(1f, 100f)
      val h = customAspectHeight.coerceIn(1f, 100f)
      (w / h).coerceIn(0.35f, 3.0f)
    } else {
      aspectRatio.ratio
    }
  }

  fun aspectRatioLabel(): String {
    return if (aspectRatio == VhsAspectRatio.CUSTOM) {
      val w = formatRatioPart(customAspectWidth.coerceIn(1f, 100f))
      val h = formatRatioPart(customAspectHeight.coerceIn(1f, 100f))
      "$w:$h"
    } else {
      aspectRatio.label
    }
  }

  fun outputDimensions(): Pair<Int, Int> {
    val shortSide = exportResolution.height.coerceAtLeast(144)
    val ratio = effectiveAspectRatio()
    val rawW: Int
    val rawH: Int
    if (ratio >= 1f) {
      rawH = shortSide
      rawW = (shortSide * ratio).toInt()
    } else {
      rawW = shortSide
      rawH = (shortSide / ratio).toInt()
    }
    val evenW = ((rawW / 2) * 2).coerceAtLeast(144)
    val evenH = ((rawH / 2) * 2).coerceAtLeast(144)
    return Pair(evenW, evenH)
  }

  fun totalDurationMs(): Long {
    val clipsMs = clips.sumOf { it.durationMs.coerceAtLeast(500L) }
    val introMs = if (tapeIntroEnabled && tapeIntroFadeSec > 0f) (tapeIntroFadeSec * 1000L).toLong() else 0L
    return (clipsMs + introMs).coerceAtLeast(if (clips.isEmpty()) 4000L else 1000L)
  }

  fun sanitizedFileName(): String {
    val cleaned = name.trim().replace(Regex("[^a-zA-Z0-9._ -]"), "_")
    return if (cleaned.isBlank()) "VHS_Recording" else cleaned
  }

  private fun formatRatioPart(v: Float): String {
    val rounded = v.toInt()
    return if (kotlin.math.abs(v - rounded) < 0.05f) rounded.toString()
    else String.format("%.1f", v)
  }
}

data class DeviceAudioTrack(
  val uriString: String,
  val title: String,
  val artist: String,
  val durationMs: Long,
  val mimeType: String,
  val extension: String,
)

data class ProcessedTapeEntry(
  val uriString: String,
  val title: String,
  val fileName: String,
  val durationMs: Long = 0L,
  val width: Int = 0,
  val height: Int = 0,
  val timestampMs: Long = System.currentTimeMillis(),
  val projectId: String? = null,
  val formatBadge: String? = null,
  val savedLocationLabel: String = "DCIM/VHS Recordings",
)

