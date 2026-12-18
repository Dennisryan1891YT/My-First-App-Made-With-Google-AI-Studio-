package com.example

import com.example.data.toDomain
import com.example.data.toEntity
import com.example.media.MediaStorageHelper
import com.example.media.VhsAudioSynthesizer
import com.example.model.FontSourceType
import com.example.model.GenerationLossConfig
import com.example.model.MediaClipType
import com.example.model.ProcessedTapeEntry
import com.example.model.TapeProject
import com.example.model.TextOverlayItem
import com.example.model.TimelineClip
import com.example.ui.formatProcessedTime
import com.example.model.VhsAspectRatio
import com.example.model.VhsEffectLayer
import com.example.model.VhsEffectType
import com.example.model.VhsFormatPreset
import com.example.model.VhsResolution
import com.example.model.VhsStickerItem
import com.example.model.VhsStickerType
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VhsFormatAndProjectTest {
  @Test
  fun formatPresets_haveExpectedResolutionsAndFpsCaps() {
    assertEquals(VhsResolution.R_576I, VhsFormatPreset.STANDARD_VHS.supportedResolutions().last())
    assertEquals(VhsResolution.R_576I, VhsFormatPreset.S_VHS.supportedResolutions().last())
    assertTrue(VhsFormatPreset.S_VHS.defaultSharpness > VhsFormatPreset.STANDARD_VHS.defaultSharpness)
    assertEquals(VhsResolution.R_1035I, VhsFormatPreset.W_VHS.supportedResolutions().last())
    assertEquals(VhsResolution.R_1080I, VhsFormatPreset.D_VHS.supportedResolutions().last())
    assertEquals(59.94f, VhsFormatPreset.D_VHS.maxFps, 0.001f)
    assertEquals(VhsResolution.R_2160P, VhsFormatPreset.CUSTOM_VHS.supportedResolutions().last())
    assertEquals(VhsResolution.R_2160P, VhsFormatPreset.HOLLYWOOD_MOVIE.supportedResolutions().last())
    assertEquals(23.976f, VhsFormatPreset.HOLLYWOOD_MOVIE.maxFps, 0.001f)
  }

  @Test
  fun projectEntityRoundTrip_preservesClipsTextsEffectsStickersAndGenLoss() {
    val original =
      TapeProject(
        id = "tape-1",
        name = "Summer / 1995: Tape*",
        formatPreset = VhsFormatPreset.S_VHS,
        clips =
          listOf(
            TimelineClip(
              id = "c1",
              uriString = "content://media/1",
              displayName = "beach.jpg",
              type = MediaClipType.PHOTO,
              durationMs = 4000L,
              staticCutTransition = true,
            )
          ),
        textOverlays =
          listOf(
            TextOverlayItem(
              id = "t1",
              text = "JULY 1995",
              fontSource = FontSourceType.BUILT_IN,
              fontKey = "vt323",
              fontDisplayName = "VT323 VCR",
              rotationDegrees = -12.5f,
            )
          ),
        effects =
          VhsEffectType.entries.mapIndexed { idx, fx ->
            VhsEffectLayer(type = fx, startMs = idx * 1000L, durationMs = 2500L, intensity = 0.8f)
          },
        stickers =
          listOf(
            VhsStickerItem(
              type = VhsStickerType.SMILEY_CRT,
              startMs = 500L,
              durationMs = 5000L,
              intensity = 0.9f,
              rotationDegrees = 35f,
            )
          ),
        generationLoss = GenerationLossConfig(enabled = true, startMs = 1500L, durationMs = 3000L),
        deinterlaceForYouTube = true,
        aspectRatio = VhsAspectRatio.CUSTOM,
        customAspectWidth = 21f,
        customAspectHeight = 9f,
      )

    val restored = original.toEntity().toDomain()
    assertEquals(original.id, restored.id)
    assertEquals(original.formatPreset, restored.formatPreset)
    assertEquals(1, restored.clips.size)
    assertEquals("JULY 1995", restored.textOverlays.first().text)
    assertEquals(-12.5f, restored.textOverlays.first().rotationDegrees, 0.01f)
    assertEquals(6, restored.effects.size)
    assertEquals(VhsEffectType.CCTV, restored.effects[4].type)
    assertEquals(1, restored.stickers.size)
    assertEquals(VhsStickerType.SMILEY_CRT, restored.stickers.first().type)
    assertEquals(35f, restored.stickers.first().rotationDegrees, 0.01f)
    assertTrue(restored.generationLoss.enabled)
    assertTrue(restored.deinterlaceForYouTube)
    assertEquals(VhsAspectRatio.CUSTOM, restored.aspectRatio)
    assertEquals(21f, restored.customAspectWidth, 0.01f)
    assertEquals(9f, restored.customAspectHeight, 0.01f)
    assertEquals("21:9", restored.aspectRatioLabel())
    assertEquals("Summer _ 1995_ Tape_", restored.sanitizedFileName())
  }

  @Test
  fun aspectRatio_producesExpectedEvenOutputDimensions() {
    val landscape =
      TapeProject(
        formatPreset = VhsFormatPreset.CUSTOM_VHS,
        exportResolution = VhsResolution.R_720P,
        aspectRatio = VhsAspectRatio.RATIO_16_9,
      )
    assertEquals(Pair(1280, 720), landscape.outputDimensions())

    val portrait = landscape.copy(aspectRatio = VhsAspectRatio.RATIO_9_16)
    assertEquals(Pair(720, 1280), portrait.outputDimensions())

    val square = landscape.copy(aspectRatio = VhsAspectRatio.RATIO_1_1)
    assertEquals(Pair(720, 720), square.outputDimensions())

    val classic = landscape.copy(aspectRatio = VhsAspectRatio.RATIO_4_3)
    assertEquals(Pair(960, 720), classic.outputDimensions())

    val custom =
      landscape.copy(
        aspectRatio = VhsAspectRatio.CUSTOM,
        customAspectWidth = 5f,
        customAspectHeight = 4f,
      )
    val (cw, ch) = custom.outputDimensions()
    assertEquals(0, cw % 2)
    assertEquals(0, ch % 2)
    assertEquals(900, cw)
    assertEquals(720, ch)
  }

  @Test
  fun wavSynthesizer_createsValidHeaderAndSize() {
    val temp = File.createTempFile("vhs_test", ".wav")
    try {
      VhsAudioSynthesizer.writeSilentVhsBedWav(temp, durationMs = 1000L, sampleRate = 44100)
      val bytes = temp.readBytes()
      assertEquals('R'.code.toByte(), bytes[0])
      assertEquals('I'.code.toByte(), bytes[1])
      assertEquals('F'.code.toByte(), bytes[2])
      assertEquals('F'.code.toByte(), bytes[3])
      assertEquals(44 + 44100 * 2, bytes.size)
    } finally {
      temp.delete()
    }
  }

  @Test
  fun mergeProcessedTapes_deduplicatesAndEnrichesProjects() {
    val proj1 =
      TapeProject(
        id = "p1",
        name = "Birthday 1998",
        formatPreset = VhsFormatPreset.S_VHS,
        updatedAtMs = 5000L,
        lastExportedUri = "content://media/external/video/media/101",
      )
    val proj2 =
      TapeProject(
        id = "p2",
        name = "Road Trip",
        formatPreset = VhsFormatPreset.CUSTOM_VHS,
        exportResolution = VhsResolution.R_720P,
        aspectRatio = VhsAspectRatio.RATIO_16_9,
        updatedAtMs = 9000L,
        lastExportedUri = "content://media/external/video/media/202",
      )
    val mediaStoreEntries =
      listOf(
        ProcessedTapeEntry(
          uriString = "content://media/external/video/media/101",
          title = "Birthday 1998",
          fileName = "Birthday 1998.mp4",
          durationMs = 12_000L,
          width = 640,
          height = 480,
          timestampMs = 4000L,
        ),
        ProcessedTapeEntry(
          uriString = "content://media/external/video/media/303",
          title = "Old Export",
          fileName = "Old Export.mp4",
          durationMs = 8_000L,
          width = 1280,
          height = 720,
          timestampMs = 2000L,
        ),
      )

    val merged = MediaStorageHelper.mergeProcessedTapes(mediaStoreEntries, listOf(proj1, proj2))
    assertEquals(3, merged.size)
    // Newest first (proj2 at 9000ms)
    assertEquals("p2", merged[0].projectId)
    assertEquals(1280, merged[0].width)
    assertEquals(720, merged[0].height)
    // proj1 merged into MediaStore row without duplicate
    assertEquals("p1", merged[1].projectId)
    assertEquals(VhsFormatPreset.S_VHS.badge, merged[1].formatBadge)
    // Unlinked DCIM video kept
    assertEquals("Old Export", merged[2].title)
    assertEquals("02:05", formatProcessedTime(125_000L))
  }
}
