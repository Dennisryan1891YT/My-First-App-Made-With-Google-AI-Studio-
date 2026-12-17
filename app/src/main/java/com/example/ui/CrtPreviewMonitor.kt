package com.example.ui

import android.content.Context
import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import coil.compose.AsyncImage
import com.example.media.VhsAudioProcessor
import com.example.media.VhsFontResolver
import com.example.model.MediaClipType
import com.example.model.TapeProject
import com.example.model.TimelineClip
import com.example.model.VhsEffectLayer
import com.example.model.VhsEffectType
import com.example.model.VhsStickerItem
import com.example.model.VhsStickerType
import com.example.ui.theme.AnalogAmber
import com.example.ui.theme.CrtDeckCharcoal
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.ShareTechMonoFamily
import com.example.ui.theme.TapeLabelCream
import com.example.ui.theme.TapeSubtleBorder
import com.example.ui.theme.VhsCrimson
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

@UnstableApi
@Composable
fun CrtPreviewMonitor(
  project: TapeProject,
  playheadMs: Long,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val aspect = if (project.formatPreset.isWidescreen) 16f / 9f else 4f / 3f

  val introMs =
    if (project.tapeIntroEnabled && project.tapeIntroFadeSec > 0.05f) {
      (project.tapeIntroFadeSec * 1000L).toLong()
    } else 0L

  val (activeClip, clipLocalMs, inStaticCut) =
    remember(project.clips, playheadMs, introMs) {
      resolveClipAtTime(project.clips, playheadMs, introMs)
    }

  var animTick by remember { mutableIntStateOf(0) }
  LaunchedEffect(isPlaying) {
    while (true) {
      delay(if (isPlaying) 33L else 90L)
      animTick++
    }
  }

  // Active timed VHS Effects at playheadMs
  val fxChromatic = activeEffectIntensity(project.effects, VhsEffectType.CHROMATIC, playheadMs)
  val fxGraystyle = activeEffectIntensity(project.effects, VhsEffectType.GRAYSTYLE, playheadMs)
  val fxScanlines = activeEffectIntensity(project.effects, VhsEffectType.SCANLINES, playheadMs)
  val fxAcid = activeEffectIntensity(project.effects, VhsEffectType.ACID, playheadMs)
  val fxCctv = activeEffectIntensity(project.effects, VhsEffectType.CCTV, playheadMs)
  val fxFisheye = activeEffectIntensity(project.effects, VhsEffectType.FISHEYE, playheadMs)

  // Track frozen snapshot clip for Acid effect background
  var frozenAcidClip by remember { mutableStateOf<TimelineClip?>(null) }
  LaunchedEffect(fxAcid > 0.01f) {
    if (fxAcid > 0.01f && frozenAcidClip == null) {
      frozenAcidClip = activeClip
    } else if (fxAcid <= 0.01f) {
      frozenAcidClip = null
    }
  }

  // Audio track preview player
  val audioPlayer =
    remember(
      project.audioTrackUri,
      project.vhsAudioEffectEnabled,
      project.vhsAudioIntensity,
      project.tapeIntroEnabled,
      project.tapeIntroFadeSec,
      project.generationLoss,
    ) {
      val audioUri = project.audioTrackUri ?: return@remember null
      val processor = VhsAudioProcessor.fromProject(project)
      ExoPlayer.Builder(
          context,
          object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
              ctx: Context,
              enableFloatOutput: Boolean,
              enableAudioOutputPlaybackParams: Boolean,
            ): AudioSink {
              return DefaultAudioSink.Builder(ctx)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioOutputPlaybackParams)
                .setAudioProcessors(arrayOf(processor))
                .build()
            }
          },
        )
        .build()
        .apply {
          repeatMode = Player.REPEAT_MODE_ALL
          setMediaItem(MediaItem.fromUri(Uri.parse(audioUri)))
          prepare()
        }
    }

  DisposableEffect(audioPlayer) {
    onDispose { audioPlayer?.release() }
  }

  LaunchedEffect(isPlaying, audioPlayer) {
    audioPlayer?.let { player ->
      if (isPlaying) {
        player.seekTo(playheadMs)
        player.play()
      } else {
        player.pause()
      }
    }
  }

  // Video clip preview player
  val activeVideoUri = if (activeClip?.type == MediaClipType.VIDEO) activeClip.uriString else null
  val videoPlayer =
    remember(activeVideoUri) {
      val uri = activeVideoUri ?: return@remember null
      ExoPlayer.Builder(context).build().apply {
        setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
        volume = if (project.audioTrackUri != null) 0.45f else 1f
        prepare()
      }
    }

  DisposableEffect(videoPlayer) {
    onDispose { videoPlayer?.release() }
  }

  LaunchedEffect(isPlaying, videoPlayer, clipLocalMs) {
    videoPlayer?.let { player ->
      if (abs(player.currentPosition - clipLocalMs) > 350L) {
        player.seekTo(clipLocalMs)
      }
      if (isPlaying) player.play() else player.pause()
    }
  }

  val timeSec = if (isPlaying) playheadMs / 1000f else animTick * 0.04f
  val effectiveMotion = (project.horizontalMotion + fxScanlines * 0.75f).coerceIn(0f, 1.4f)
  val driftNorm = sin(timeSec * 2.4f * PI.toFloat()) * effectiveMotion
  val jitterNorm =
    (((animTick * 1103515245 + 12345) and 0xFF) / 255f - 0.5f) * 0.45f * effectiveMotion
  val horizontalShiftFraction = (driftNorm * 0.025f + jitterNorm * 0.018f)

  val genLossFactor =
    if (project.generationLoss.enabled && project.generationLoss.durationMs > 0L) {
      val start = project.generationLoss.startMs
      val end = start + project.generationLoss.durationMs
      if (playheadMs in start..end) {
        val fIn = ((playheadMs - start) / 300f).coerceIn(0f, 1f)
        val fOut = ((end - playheadMs) / 300f).coerceIn(0f, 1f)
        (fIn * fOut * project.generationLoss.intensity).coerceIn(0f, 1f)
      } else 0f
    } else 0f

  val introStaticAlpha =
    if (project.tapeIntroEnabled && introMs > 0L && playheadMs < introMs) {
      val p = (playheadMs.toFloat() / introMs.toFloat()).coerceIn(0f, 1f)
      val reveal = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
      1f - (reveal * reveal * (3f - 2f * reveal))
    } else 0f

  val coupledChromaPx =
    (project.chromaticAberration * 14f + genLossFactor * 10f + fxChromatic * 18f + fxFisheye * 7f) *
      (1f + abs(driftNorm) * 1.4f)

  val monoFactor = maxOf(genLossFactor * project.generationLoss.colorLoss, fxGraystyle, fxCctv)
  val saturation = (1f - monoFactor * 0.98f).coerceIn(0.0f, 1f)
  val colorMatrix = remember(saturation) { ColorMatrix().apply { setToSaturation(saturation) } }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = CrtDeckCharcoal,
    border = BorderStroke(1.5.dp, TapeSubtleBorder),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      BoxWithConstraints(
        modifier =
          Modifier.fillMaxWidth()
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black)
            .clipToBounds()
      ) {
        val frameWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val driftPx = horizontalShiftFraction * frameWidthPx

        // Acid Effect Frozen Background Layer (stationary while active video moves)
        if (fxAcid > 0.01f) {
          val bgClip = frozenAcidClip ?: activeClip
          if (bgClip != null && bgClip.type == MediaClipType.PHOTO) {
            AsyncImage(
              model = Uri.parse(bgClip.uriString),
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.72f * fxAcid },
            )
          } else {
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(Color(0xFF191F2E).copy(alpha = 0.6f * fxAcid))
            )
          }
        }

        // Moving VHS Tape Frame (Video/Photo + Baked Text + Baked Stickers all move together!)
        Box(
          modifier =
            Modifier.fillMaxSize().graphicsLayer {
              translationX = driftPx
              if (fxAcid > 0.01f) {
                alpha = (1f - 0.35f * fxAcid).coerceIn(0.5f, 1f)
              }
              if (fxFisheye > 0.01f) {
                val zoom = 1f + 0.14f * fxFisheye
                scaleX = zoom
                scaleY = zoom
              }
            }
        ) {
          when {
            activeClip == null -> {
              Box(modifier = Modifier.fillMaxSize().background(Color(0xFF070B12)))
            }
            activeClip.type == MediaClipType.VIDEO && videoPlayer != null -> {
              AndroidView(
                factory = { ctx ->
                  TextureView(ctx).also { tv -> videoPlayer.setVideoTextureView(tv) }
                },
                update = { tv -> videoPlayer.setVideoTextureView(tv) },
                modifier = Modifier.fillMaxSize(),
              )
            }
            else -> {
              if (coupledChromaPx > 0.8f) {
                AsyncImage(
                  model = Uri.parse(activeClip.uriString),
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  colorFilter =
                    ColorFilter.tint(Color(0xFFFF2442).copy(alpha = 0.45f), BlendMode.Screen),
                  modifier =
                    Modifier.fillMaxSize().graphicsLayer {
                      translationX = coupledChromaPx
                      alpha = 0.60f
                    },
                )
                AsyncImage(
                  model = Uri.parse(activeClip.uriString),
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  colorFilter =
                    ColorFilter.tint(Color(0xFF20E0FF).copy(alpha = 0.45f), BlendMode.Screen),
                  modifier =
                    Modifier.fillMaxSize().graphicsLayer {
                      translationX = -coupledChromaPx
                      alpha = 0.60f
                    },
                )
              }
              AsyncImage(
                model = Uri.parse(activeClip.uriString),
                contentDescription = activeClip.displayName,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(colorMatrix),
                modifier = Modifier.fillMaxSize(),
              )
            }
          }

          // Text Overlays inside moving frame
          project.textOverlays.forEach { item ->
            if (playheadMs in item.startMs..item.endMs && item.text.isNotBlank()) {
              val fontFamily =
                remember(item.fontSource, item.fontKey) {
                  VhsFontResolver.resolveComposeFontFamily(context, item.fontSource, item.fontKey)
                }
              val boxX = (item.xFraction - 0.5f) * this@BoxWithConstraints.maxWidth.value
              val boxY = (item.yFraction - 0.5f) * this@BoxWithConstraints.maxHeight.value
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val baseModifier =
                  Modifier.graphicsLayer {
                    translationX = boxX * density
                    translationY = boxY * density
                  }
                if (coupledChromaPx > 0.8f) {
                  Text(
                    text = item.text,
                    style =
                      TextStyle(
                        fontFamily = fontFamily,
                        fontSize = (item.fontSizeSp * 0.68f).sp,
                        color = Color(0xFFFF3355).copy(alpha = 0.65f),
                        textAlign = TextAlign.Center,
                      ),
                    modifier = baseModifier.graphicsLayer { translationX += coupledChromaPx * 0.9f },
                  )
                  Text(
                    text = item.text,
                    style =
                      TextStyle(
                        fontFamily = fontFamily,
                        fontSize = (item.fontSizeSp * 0.68f).sp,
                        color = Color(0xFF33EEFF).copy(alpha = 0.65f),
                        textAlign = TextAlign.Center,
                      ),
                    modifier = baseModifier.graphicsLayer { translationX -= coupledChromaPx * 0.9f },
                  )
                }
                Text(
                  text = item.text,
                  style =
                    TextStyle(
                      fontFamily = fontFamily,
                      fontSize = (item.fontSizeSp * 0.68f).sp,
                      color = Color(item.colorArgb),
                      textAlign = TextAlign.Center,
                      shadow = Shadow(color = Color.Black.copy(alpha = 0.85f), blurRadius = 6f),
                    ),
                  modifier = baseModifier,
                )
              }
            }
          }

          // VHS Stickers inside moving frame (move & split with VHS intensity and effects!)
          project.stickers.forEach { sticker ->
            val end = sticker.startMs + sticker.durationMs
            if (playheadMs in sticker.startMs..end) {
              val boxX = (sticker.xFraction - 0.5f) * this@BoxWithConstraints.maxWidth.value
              val boxY = (sticker.yFraction - 0.5f) * this@BoxWithConstraints.maxHeight.value
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                VhsStickerBadgePreview(
                  sticker = sticker,
                  modifier =
                    Modifier.graphicsLayer {
                      translationX = boxX * density
                      translationY = boxY * density
                      scaleX = sticker.scale
                      scaleY = sticker.scale
                      alpha = sticker.intensity.coerceIn(0.15f, 1f)
                    },
                )
              }
            }
          }
        }

        // Chromatic Effect Red & Blue Edge Halo
        if (fxChromatic > 0.01f) {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.horizontalGradient(
                    colors =
                      listOf(
                        Color(0xFFFF2442).copy(alpha = 0.34f * fxChromatic),
                        Color.Transparent,
                        Color(0xFF2088FF).copy(alpha = 0.34f * fxChromatic),
                      )
                  )
                )
          )
        }

        // Graystyle / CCTV Desaturation Veil for VideoView layer
        if (monoFactor > 0.05f && (activeClip == null || activeClip.type == MediaClipType.VIDEO)) {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(Color(0xFF7D828A).copy(alpha = monoFactor * 0.58f))
          )
        }

        // CCTV Low-Res Pixel Grid + Security Feed Overlay (2x or 4x at 2160p)
        if (fxCctv > 0.01f) {
          val is4k = project.exportResolution.height >= 2160
          val cellDp = if (is4k) 8.dp else 4.dp
          Canvas(modifier = Modifier.fillMaxSize()) {
            val step = cellDp.toPx()
            var x = 0f
            while (x < size.width) {
              drawLine(Color.Black.copy(alpha = 0.18f * fxCctv), Offset(x, 0f), Offset(x, size.height), 1f)
              x += step
            }
            var y = 0f
            while (y < size.height) {
              drawLine(Color.Black.copy(alpha = 0.22f * fxCctv), Offset(0f, y), Offset(size.width, y), 1f)
              y += step
            }
          }
          Text(
            text = if (is4k) "CCTV • 4x LO-RES" else "CCTV • 2x LO-RES",
            fontFamily = ShareTechMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = TapeLabelCream.copy(alpha = 0.85f),
            modifier =
              Modifier.align(Alignment.BottomStart)
                .padding(10.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }

        // CRT Scanlines + Sweeping Scanlines Effect Black Bar + Snow Static Canvas
        val totalStatic =
          (introStaticAlpha +
              (if (inStaticCut) 0.78f else 0f) +
              (genLossFactor * project.generationLoss.staticLevel * 0.85f) +
              (if (activeClip == null) 0.48f else 0f))
            .coerceIn(0f, 1f)

        Canvas(modifier = Modifier.fillMaxSize()) {
          // Base CRT scanlines
          if (project.scanlineIntensity > 0.02f || fxScanlines > 0.01f) {
            val step = 3.5.dp.toPx()
            val alpha = (project.scanlineIntensity * 0.42f + fxScanlines * 0.30f).coerceIn(0f, 0.72f)
            var y = 0f
            while (y < size.height) {
              drawLine(
                color = Color.Black.copy(alpha = alpha),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.4.dp.toPx(),
              )
              y += step
            }
          }

          // Scanlines Effect: black horizontal line/bar sweeping down the whole screen
          if (fxScanlines > 0.01f) {
            val sweepFrac = (timeSec * 0.45f) % 1.0f
            val barCenterY = sweepFrac * size.height
            val barH = size.height * 0.14f
            drawRect(
              brush =
                Brush.verticalGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      Color.Black.copy(alpha = 0.92f * fxScanlines),
                      Color.Transparent,
                    ),
                  startY = barCenterY - barH / 2f,
                  endY = barCenterY + barH / 2f,
                ),
              topLeft = Offset(0f, (barCenterY - barH / 2f).coerceAtLeast(0f)),
              size = Size(size.width, barH),
            )
          }

          // Bottom head-switching tape noise strip
          if (project.trackingNoise > 0.05f) {
            val stripH = size.height * 0.04f
            var seed = animTick * 7919
            for (i in 0..24) {
              seed = seed * 1664525 + 1013904223
              val x = ((seed ushr 16) and 0xFF) / 255f * size.width
              val w = (10f + ((seed ushr 8) and 0x3F))
              drawRect(
                color = Color.White.copy(alpha = project.trackingNoise * 0.45f),
                topLeft = Offset(x, size.height - stripH),
                size = Size(w, stripH),
              )
            }
          }

          // Analog snow static
          if (totalStatic > 0.03f) {
            drawRect(color = Color(0xFF0E1117).copy(alpha = totalStatic * 0.65f))
            var rng = animTick * 2654435761L.toInt() + 17
            val speckCount = (180 * totalStatic).toInt().coerceIn(20, 220)
            for (i in 0 until speckCount) {
              rng = rng * 1664525 + 1013904223
              val sx = ((rng ushr 16) and 0x3FF) / 1023f * size.width
              val sy = ((rng ushr 6) and 0x3FF) / 1023f * size.height
              val sw = if (i % 7 == 0) size.width * 0.25f else 5.dp.toPx()
              val sh = if (i % 7 == 0) 2.dp.toPx() else 2.5.dp.toPx()
              val bright = if (i % 2 == 0) Color.White else Color(0xFF8AA0B8)
              drawRect(
                color = bright.copy(alpha = totalStatic * 0.72f),
                topLeft = Offset(sx, sy),
                size = Size(sw, sh),
              )
            }
          }

          // Fisheye Circular Lens Mask + Rim Chromatic Glow
          if (fxFisheye > 0.01f) {
            val radius = (minOf(size.width, size.height) * 0.48f)
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
              brush =
                Brush.radialGradient(
                  0.82f to Color.Transparent,
                  0.93f to Color(0xFF20E0FF).copy(alpha = 0.28f * fxFisheye),
                  0.97f to Color(0xFFFF2442).copy(alpha = 0.30f * fxFisheye),
                  1.0f to Color.Black,
                  center = center,
                  radius = radius * 1.15f,
                ),
              center = center,
              radius = size.maxDimension,
            )
            // Outer dark ring framing the fish-eye circle
            drawCircle(
              color = Color.Black,
              radius = radius + size.maxDimension * 0.45f,
              center = center,
              style = Stroke(width = size.maxDimension * 0.9f),
            )
          }
        }

        // VCR OSD Status & Timecode Corner Badges
        Row(
          modifier = Modifier.fillMaxWidth().padding(10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Top,
        ) {
          Surface(
            color = Color.Black.copy(alpha = 0.55f),
            shape = RoundedCornerShape(6.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(7.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) PhosphorCyan else AnalogAmber)
              )
              Text(
                text =
                  when {
                    introStaticAlpha > 0.3f -> "TAPE INSERT"
                    isPlaying -> "PLAY ▶"
                    else -> "PAUSE ❚❚"
                  },
                fontFamily = ShareTechMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = TapeLabelCream,
              )
            }
          }

          Surface(
            color = Color.Black.copy(alpha = 0.55f),
            shape = RoundedCornerShape(6.dp),
          ) {
            Text(
              text = formatTimecode(playheadMs),
              fontFamily = ShareTechMonoFamily,
              style = MaterialTheme.typography.labelSmall,
              color = PhosphorCyan,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }

        if (genLossFactor > 0.1f) {
          Surface(
            color = VhsCrimson.copy(alpha = 0.85f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
          ) {
            Text(
              text = "GEN LOSS ${(genLossFactor * 100).toInt()}%",
              fontFamily = ShareTechMonoFamily,
              style = MaterialTheme.typography.labelSmall,
              color = TapeLabelCream,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      // CRT Bezel Bottom Telemetry Strip
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            "${project.formatPreset.badge} • ${project.exportResolution.label} • ${project.exportFps} FPS" +
              if (project.deinterlaceForYouTube) " • YT DEINTERLACED" else " • INTERLACED",
          fontFamily = ShareTechMonoFamily,
          style = MaterialTheme.typography.labelSmall,
          color = PhosphorCyan,
        )
        if (project.audioTrackName != null) {
          Text(
            text = "♪ ${project.audioTrackName}",
            style = MaterialTheme.typography.labelSmall,
            color = AnalogAmber,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
fun VhsStickerBadgePreview(
  sticker: VhsStickerItem,
  modifier: Modifier = Modifier,
) {
  when (sticker.type) {
    VhsStickerType.REC_DOT ->
      Surface(color = Color.Black.copy(alpha = 0.75f), shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(VhsCrimson))
          Text("REC", fontFamily = ShareTechMonoFamily, fontWeight = FontWeight.Bold, color = TapeLabelCream)
        }
      }
    VhsStickerType.PLAY_OSD ->
      Surface(color = Color(0xCC071818), shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Text(
          "PLAY ▶",
          fontFamily = ShareTechMonoFamily,
          fontWeight = FontWeight.Bold,
          color = PhosphorCyan,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    VhsStickerType.VHS_HIFI ->
      Surface(color = AnalogAmber, shape = RoundedCornerShape(6.dp), modifier = modifier) {
        Text(
          "VHS HI-FI",
          fontFamily = ShareTechMonoFamily,
          fontWeight = FontWeight.Bold,
          color = Color.Black,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    VhsStickerType.TRACKING ->
      Surface(
        color = Color(0xCC0C1018),
        border = BorderStroke(1.5.dp, PhosphorCyan),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier,
      ) {
        Text(
          "TRACKING",
          fontFamily = ShareTechMonoFamily,
          fontWeight = FontWeight.Bold,
          color = PhosphorCyan,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    VhsStickerType.SMILEY_CRT ->
      Canvas(modifier = modifier.size(44.dp)) {
        val r = size.minDimension / 2f - 2.dp.toPx()
        drawCircle(color = Color(0xFFFFD646), radius = r)
        drawCircle(color = Color(0xFF0F1218), radius = r, style = Stroke(2.dp.toPx()))
        drawCircle(color = Color(0xFF0F1218), radius = r * 0.12f, center = Offset(center.x - r * 0.32f, center.y - r * 0.18f))
        drawCircle(color = Color(0xFF0F1218), radius = r * 0.12f, center = Offset(center.x + r * 0.32f, center.y - r * 0.18f))
        drawArc(
          color = Color(0xFF0F1218),
          startAngle = 15f,
          sweepAngle = 150f,
          useCenter = false,
          topLeft = Offset(center.x - r * 0.45f, center.y - r * 0.18f),
          size = Size(r * 0.9f, r * 0.7f),
          style = Stroke(2.2.dp.toPx()),
        )
      }
    VhsStickerType.NO_SIGNAL ->
      Surface(color = VhsCrimson, shape = RoundedCornerShape(6.dp), modifier = modifier) {
        Text(
          "NO SIGNAL",
          fontFamily = ShareTechMonoFamily,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    VhsStickerType.REWIND_ARROW ->
      Surface(color = Color(0xCC121620), shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Text(
          "<< REW",
          fontFamily = ShareTechMonoFamily,
          fontWeight = FontWeight.Bold,
          color = AnalogAmber,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    VhsStickerType.STAR_RETRO ->
      Canvas(modifier = modifier.size(44.dp)) {
        val path = Path()
        val outerR = size.minDimension * 0.45f
        val innerR = outerR * 0.44f
        for (i in 0 until 10) {
          val angle = Math.toRadians((i * 36.0) - 90.0)
          val r = if (i % 2 == 0) outerR else innerR
          val px = center.x + (cos(angle) * r).toFloat()
          val py = center.y + (sin(angle) * r).toFloat()
          if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        drawPath(path, color = PhosphorCyan)
        drawPath(path, color = AnalogAmber, style = Stroke(2.dp.toPx()))
      }
  }
}

private fun activeEffectIntensity(
  effects: List<VhsEffectLayer>,
  type: VhsEffectType,
  timeMs: Long,
): Float {
  var best = 0f
  for (fx in effects) {
    if (fx.type == type && timeMs in fx.startMs..(fx.startMs + fx.durationMs)) {
      if (fx.intensity > best) best = fx.intensity
    }
  }
  return best.coerceIn(0f, 1f)
}

private data class ResolvedClipFrame(
  val clip: TimelineClip?,
  val localMs: Long,
  val inStaticCut: Boolean,
)

private fun resolveClipAtTime(
  clips: List<TimelineClip>,
  playheadMs: Long,
  introMs: Long,
): ResolvedClipFrame {
  if (clips.isEmpty()) return ResolvedClipFrame(null, 0L, false)
  val timelineMs = (playheadMs - introMs).coerceAtLeast(0L)
  var cursor = 0L
  clips.forEachIndexed { index, clip ->
    val dur = clip.durationMs.coerceAtLeast(500L)
    if (timelineMs < cursor + dur || index == clips.lastIndex) {
      val local = (timelineMs - cursor).coerceIn(0L, dur)
      val staticCut = index > 0 && clip.staticCutTransition && local < 190L
      return ResolvedClipFrame(clip, local, staticCut)
    }
    cursor += dur
  }
  return ResolvedClipFrame(clips.last(), 0L, false)
}

fun formatTimecode(ms: Long): String {
  val totalSec = ms / 1000L
  val min = (totalSec / 60L) % 60L
  val sec = totalSec % 60L
  val frames = ((ms % 1000L) * 30L / 1000L)
  return String.format("%02d:%02d:%02d", min, sec, frames)
}
