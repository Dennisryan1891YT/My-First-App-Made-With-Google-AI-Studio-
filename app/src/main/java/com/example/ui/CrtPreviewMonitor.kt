package com.example.ui

import android.content.Context
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter as AndroidColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader as AndroidShader
import android.net.Uri
import android.os.Build
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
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
import com.example.model.TextOverlayItem
import com.example.model.TimelineClip
import com.example.model.VhsEffectLayer
import com.example.model.VhsEffectType
import com.example.model.VhsStickerItem
import com.example.model.VhsStickerType
import com.example.ui.theme.AnalogAmber
import com.example.ui.theme.CrtDeckCharcoal
import com.example.ui.theme.CrtElevatedSurface
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.ShareTechMonoFamily
import com.example.ui.theme.TapeLabelCream
import com.example.ui.theme.TapeSubtleBorder
import com.example.ui.theme.VhsCrimson
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

@UnstableApi
@Composable
fun CrtPreviewMonitor(
  project: TapeProject,
  playheadMs: Long,
  seekNonce: Int,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
  suspendPlayers: Boolean = false,
  selectedTextId: String? = null,
  selectedStickerId: String? = null,
  showGenLossPreview: Boolean = false,
  onSelectText: (String?) -> Unit = {},
  onSelectSticker: (String?) -> Unit = {},
  onUpdateTextOverlay: (TextOverlayItem) -> Unit = {},
  onEditTextRequested: (TextOverlayItem) -> Unit = {},
  onRemoveText: (String) -> Unit = {},
  onUpdateSticker: (VhsStickerItem) -> Unit = {},
  onEditStickerRequested: (VhsStickerItem) -> Unit = {},
  onRemoveSticker: (String) -> Unit = {},
  onToggleGenLossPreview: () -> Unit = {},
  onJumpToGenLoss: () -> Unit = {},
) {
  val context = LocalContext.current
  val aspect = project.effectiveAspectRatio()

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

  // Interactive 2-finger pinch zoom & pan on the video preview
  var previewZoom by remember { mutableFloatStateOf(1f) }
  var previewPan by remember { mutableStateOf(Offset.Zero) }
  var viewportPx by remember { mutableStateOf(IntSize(1, 1)) }

  fun clampPan(pan: Offset, zoom: Float, size: IntSize): Offset {
    if (zoom <= 1.01f) return Offset.Zero
    val maxX = ((zoom - 1f) * size.width) / 2f
    val maxY = ((zoom - 1f) * size.height) / 2f
    return Offset(pan.x.coerceIn(-maxX, maxX), pan.y.coerceIn(-maxY, maxY))
  }

  // Clear selection when starting export
  LaunchedEffect(suspendPlayers) {
    if (suspendPlayers) {
      onSelectText(null)
      onSelectSticker(null)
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

  // Build VhsAudioProcessor + ExoPlayer pair together so seeks update startTimeOffsetMs
  val audioBundle =
    remember(
      suspendPlayers,
      project.audioTrackUri,
      project.vhsAudioEffectEnabled,
      project.vhsAudioIntensity,
      project.tapeIntroEnabled,
      project.tapeIntroFadeSec,
      project.generationLoss,
    ) {
      if (suspendPlayers) return@remember null
      val audioUri = project.audioTrackUri ?: return@remember null
      val processor = VhsAudioProcessor.fromProject(project)
      val player =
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
      player to processor
    }
  val audioPlayer = audioBundle?.first
  val audioProcessor = audioBundle?.second

  DisposableEffect(audioBundle) {
    onDispose { audioBundle?.first?.release() }
  }

  // Helper to resolve looped audio position accurately
  fun targetAudioPosition(player: ExoPlayer, timelineMs: Long): Long {
    val dur = player.duration
    return if (dur > 0L && dur != androidx.media3.common.C.TIME_UNSET) {
      ((timelineMs % dur) + dur) % dur
    } else {
      timelineMs.coerceAtLeast(0L)
    }
  }

  // Immediate sync on Rewind / Fast-Forward / Scrubber seek (works both playing and paused!)
  LaunchedEffect(seekNonce, audioPlayer) {
    audioPlayer?.let { player ->
      audioProcessor?.startTimeOffsetMs = playheadMs
      player.seekTo(targetAudioPosition(player, playheadMs))
    }
  }

  // Sync play/pause & keep audio locked to playhead during playback
  LaunchedEffect(isPlaying, audioPlayer) {
    audioPlayer?.let { player ->
      if (isPlaying) {
        val target = targetAudioPosition(player, playheadMs)
        audioProcessor?.startTimeOffsetMs = playheadMs
        if (abs(player.currentPosition - target) > 120L) {
          player.seekTo(target)
        }
        player.play()
      } else {
        player.pause()
      }
    }
  }

  // Periodic drift correction while playing so audio stays synced after seeks or loops
  LaunchedEffect(playheadMs, isPlaying, audioPlayer) {
    if (isPlaying && audioPlayer != null && audioPlayer.duration > 0L &&
      audioPlayer.duration != androidx.media3.common.C.TIME_UNSET
    ) {
      val expected = targetAudioPosition(audioPlayer, playheadMs)
      val drift = abs(audioPlayer.currentPosition - expected)
      val wrapAwareDrift = minOf(drift, abs(audioPlayer.duration - drift))
      if (wrapAwareDrift > 400L) {
        audioProcessor?.startTimeOffsetMs = playheadMs
        audioPlayer.seekTo(expected)
      }
    }
  }

  // Video clip preview player (released while Transformer exports to free MediaCodec & RAM)
  val activeVideoUri =
    if (!suspendPlayers && activeClip?.type == MediaClipType.VIDEO) activeClip.uriString else null
  val videoPlayer =
    remember(activeVideoUri) {
      val uri = activeVideoUri ?: return@remember null
      ExoPlayer.Builder(context).build().apply {
        setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
        volume = if (project.audioTrackUri != null) 0.45f else 1f
        prepare()
      }
    }

  var videoSize by remember(videoPlayer) { mutableStateOf(VideoSize.UNKNOWN) }

  DisposableEffect(videoPlayer) {
    val player = videoPlayer
    val listener =
      if (player != null) {
        object : Player.Listener {
          override fun onVideoSizeChanged(size: VideoSize) {
            videoSize = size
          }
        }.also { player.addListener(it) }
      } else null
    onDispose {
      if (player != null && listener != null) {
        player.removeListener(listener)
      }
      player?.release()
    }
  }

  // Immediate video seek on Rewind / Fast-Forward / Scrubber seek
  LaunchedEffect(seekNonce, videoPlayer) {
    videoPlayer?.let { player ->
      player.seekTo(clipLocalMs.coerceAtLeast(0L))
    }
  }

  LaunchedEffect(isPlaying, videoPlayer, clipLocalMs) {
    videoPlayer?.let { player ->
      if (abs(player.currentPosition - clipLocalMs) > 250L) {
        player.seekTo(clipLocalMs.coerceAtLeast(0L))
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
    if (showGenLossPreview && project.generationLoss.enabled && project.generationLoss.durationMs > 0L) {
      val start = project.generationLoss.startMs
      val end = start + project.generationLoss.durationMs
      if (playheadMs in start..end) {
        val fIn = ((playheadMs - start) / 150f).coerceIn(0f, 1f)
        val fOut = ((end - playheadMs) / 150f).coerceIn(0f, 1f)
        val edge = if (project.generationLoss.durationMs <= 400L) 1f else maxOf(0.25f, fIn * fOut)
        (edge * project.generationLoss.intensity).coerceIn(0f, 1f)
      } else 0f
    } else 0f

  val introStaticAlpha =
    if (project.tapeIntroEnabled && introMs > 0L && playheadMs < introMs) {
      val p = (playheadMs.toFloat() / introMs.toFloat()).coerceIn(0f, 1f)
      val reveal = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
      1f - (reveal * reveal * (3f - 2f * reveal))
    } else 0f

  val coupledChromaPx =
    (project.chromaticAberration * 14f + genLossFactor * 14f + fxChromatic * 18f + fxFisheye * 7f) *
      (1f + abs(driftNorm) * 1.4f)

  val monoFactor =
    maxOf(genLossFactor * project.generationLoss.colorLoss, fxGraystyle, fxCctv).coerceIn(0f, 1f)
  val saturation = (1f - monoFactor * 0.98f).coerceIn(0.0f, 1f)
  val colorMatrix = remember(saturation) { ColorMatrix().apply { setToSaturation(saturation) } }

  // Quality preview softening based on selected exportResolution so Quality shows BEFORE export!
  val qualityBlurPx =
    when (project.exportResolution.height) {
      in 0..180 -> 5.5f // 144p
      in 181..260 -> 4.0f // 240p
      in 261..380 -> 2.8f // 360p
      in 381..500 -> 1.6f // 480i
      in 501..600 -> 1.1f // 576i
      else -> 0f
    }
  val cctvBlurPx = if (fxCctv > 0.01f) (if (project.exportResolution.height >= 2160) 6.0f else 3.2f) * fxCctv else 0f
  val genLossBlurPx = genLossFactor * 2.4f
  val totalPreviewBlurPx = maxOf(qualityBlurPx, cctvBlurPx) + genLossBlurPx

  // Real Android 12+ RenderEffect applied to TextureView / Video layer for true live Graystyle/CCTV/GenLoss/Quality
  val videoRenderEffect =
    remember(saturation, fxCctv, totalPreviewBlurPx, genLossFactor) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val cm = AndroidColorMatrix().apply { setSaturation(saturation) }
        if (fxCctv > 0.01f) {
          val contrast = 1f + 0.35f * fxCctv
          val translate = (-0.5f * contrast + 0.5f) * 255f
          val contrastCm =
            AndroidColorMatrix(
              floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
              )
            )
          cm.postConcat(contrastCm)
        }
        val colorFx =
          AndroidRenderEffect.createColorFilterEffect(AndroidColorMatrixColorFilter(cm))
        val composed =
          if (totalPreviewBlurPx > 0.6f) {
            val blurFx =
              AndroidRenderEffect.createBlurEffect(
                totalPreviewBlurPx,
                totalPreviewBlurPx,
                AndroidShader.TileMode.CLAMP,
              )
            AndroidRenderEffect.createChainEffect(blurFx, colorFx)
          } else {
            colorFx
          }
        composed.asComposeRenderEffect()
      } else null
    }

  val selectedTextItem =
    remember(project.textOverlays, selectedTextId, playheadMs) {
      project.textOverlays.firstOrNull {
        it.id == selectedTextId && playheadMs in it.startMs..it.endMs
      }
    }
  val selectedStickerItem =
    remember(project.stickers, selectedStickerId, playheadMs) {
      project.stickers.firstOrNull {
        it.id == selectedStickerId && playheadMs in it.startMs..(it.startMs + it.durationMs)
      }
    }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = CrtDeckCharcoal,
    border = BorderStroke(1.5.dp, TapeSubtleBorder),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        val maxViewportHeight = if (aspect < 1f) 320.dp else 280.dp
        val fitWidth = minOf(maxWidth, maxViewportHeight * aspect)
        val fitHeight = fitWidth / aspect
        BoxWithConstraints(
          modifier =
            Modifier.size(fitWidth, fitHeight)
              .clip(RoundedCornerShape(14.dp))
              .background(Color.Black)
              .clipToBounds()
              .onSizeChanged { viewportPx = it }
              // 2-finger pinch-to-zoom & pan (single-finger touches pass to overlays unless zoomed & dragging background)
              .pointerInput(Unit) {
                awaitEachGesture {
                  awaitFirstDown(requireUnconsumed = false)
                  do {
                    val event = awaitPointerEvent()
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount >= 2) {
                      val zoomChange = event.calculateZoom()
                      val panChange = event.calculatePan()
                      val centroidSize = event.calculateCentroidSize(useCurrent = false)
                      if (centroidSize > 0f || zoomChange != 1f || panChange != Offset.Zero) {
                        val nextZoom = (previewZoom * zoomChange).coerceIn(1f, 4f)
                        val nextPan = clampPan(previewPan + panChange, nextZoom, viewportPx)
                        previewZoom = nextZoom
                        previewPan = nextPan
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                      }
                    }
                  } while (event.changes.any { it.pressed })
                }
              }
              .pointerInput(previewZoom > 1.02f) {
                detectTapGestures(
                  onTap = {
                    onSelectText(null)
                    onSelectSticker(null)
                  }
                )
              }
              .pointerInput(previewZoom > 1.02f) {
                if (previewZoom > 1.02f) {
                  detectDragGestures { change, dragAmount ->
                    change.consume()
                    previewPan = clampPan(previewPan + dragAmount, previewZoom, viewportPx)
                  }
                }
              }
              .testTag("crt_preview_viewport")
        ) {
          val frameWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
          val frameHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
          val driftPx = horizontalShiftFraction * frameWidthPx
          val density = LocalDensity.current.density

          // Pinch-zoomed video + overlays container
          Box(
            modifier =
              Modifier.fillMaxSize().graphicsLayer {
                scaleX = previewZoom
                scaleY = previewZoom
                translationX = previewPan.x
                translationY = previewPan.y
              }
          ) {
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
              // Video / Photo base layer with live RenderEffect (Quality / Graystyle / CCTV / GenLoss)
              Box(
                modifier =
                  Modifier.fillMaxSize().graphicsLayer {
                    if (videoRenderEffect != null) {
                      renderEffect = videoRenderEffect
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
                        TextureView(ctx).also { tv ->
                          videoPlayer.setVideoTextureView(tv)
                          tv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            applyCenterCropMatrix(tv, videoSize)
                          }
                        }
                      },
                      update = { tv ->
                        videoPlayer.setVideoTextureView(tv)
                        applyCenterCropMatrix(tv, videoSize)
                      },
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
              }

              // Chromatic Effect / Generation Loss Red & Blue Edge Separation (works on Video & Photo!)
              if (fxChromatic > 0.01f || genLossFactor > 0.05f || project.chromaticAberration > 0.25f) {
                val edgeAlpha =
                  (fxChromatic * 0.36f + genLossFactor * 0.28f + (project.chromaticAberration - 0.2f).coerceAtLeast(0f) * 0.14f)
                    .coerceIn(0f, 0.55f)
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .background(
                        Brush.horizontalGradient(
                          colors =
                            listOf(
                              Color(0xFFFF2442).copy(alpha = edgeAlpha),
                              Color.Transparent,
                              Color(0xFF2088FF).copy(alpha = edgeAlpha),
                            )
                        )
                      )
                )
              }

              // Pre-Android 12 Graystyle / CCTV / GenLoss Desaturation fallback veil
              if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
                monoFactor > 0.05f &&
                (activeClip == null || activeClip.type == MediaClipType.VIDEO)
              ) {
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .background(Color(0xFF7D828A).copy(alpha = monoFactor * 0.64f))
                )
              }

              // Low-Resolution Quality Preview Grid (so 144p / 240p / 360p / 480i visibly show BEFORE processing!)
              val showQualityGrid = project.exportResolution.height <= 480 || fxCctv > 0.01f
              if (showQualityGrid) {
                val is4kCctv = fxCctv > 0.01f && project.exportResolution.height >= 2160
                val cellDp =
                  when {
                    is4kCctv -> 8.dp
                    project.exportResolution.height <= 180 -> 9.dp
                    project.exportResolution.height <= 260 -> 6.dp
                    project.exportResolution.height <= 380 -> 4.5.dp
                    fxCctv > 0.01f -> 4.dp
                    else -> 3.dp
                  }
                val gridAlpha =
                  when {
                    fxCctv > 0.01f -> 0.22f * fxCctv
                    project.exportResolution.height <= 180 -> 0.20f
                    project.exportResolution.height <= 260 -> 0.14f
                    project.exportResolution.height <= 380 -> 0.09f
                    else -> 0.04f
                  }
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val step = cellDp.toPx()
                  var x = 0f
                  while (x < size.width) {
                    drawLine(Color.Black.copy(alpha = gridAlpha), Offset(x, 0f), Offset(x, size.height), 1f)
                    x += step
                  }
                  var y = 0f
                  while (y < size.height) {
                    drawLine(Color.Black.copy(alpha = gridAlpha * 1.15f), Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                  }
                }
              }

              // CRT Scanlines + Sweeping Scanlines Effect Black Bar + GenLoss Tears + Snow Static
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
                  val alpha =
                    (project.scanlineIntensity * 0.42f + fxScanlines * 0.30f).coerceIn(0f, 0.72f)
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

                // Generation Loss horizontal analog dropout streaks
                if (genLossFactor > 0.05f) {
                  var glSeed = animTick * 48271 + 91
                  val streaks = (10 * genLossFactor).toInt().coerceAtLeast(2)
                  for (s in 0 until streaks) {
                    glSeed = glSeed * 1664525 + 1013904223
                    val sy = ((glSeed ushr 12) and 0xFF) / 255f * size.height
                    val sx = ((glSeed ushr 4) and 0x7F) / 255f * size.width
                    val sw = size.width * (0.25f + ((glSeed ushr 18) and 0x3F) / 128f)
                    drawRect(
                      color = Color.White.copy(alpha = 0.55f * genLossFactor),
                      topLeft = Offset(sx, sy),
                      size = Size(sw, 2.dp.toPx()),
                    )
                  }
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
                  drawRect(color = Color(0xFF0E1117).copy(alpha = totalStatic * 0.55f))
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
                      color = bright.copy(alpha = totalStatic * 0.75f),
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
                  drawCircle(
                    color = Color.Black,
                    radius = radius + size.maxDimension * 0.45f,
                    center = center,
                    style = Stroke(width = size.maxDimension * 0.9f),
                  )
                }
              }

              // Interactive Draggable & Rotatable Text Overlays inside moving frame
              project.textOverlays.forEach { item ->
                if (playheadMs in item.startMs..item.endMs && item.text.isNotBlank()) {
                  val isSelected = item.id == selectedTextId
                  DraggableTextOverlay(
                    item = item,
                    isSelected = isSelected,
                    coupledChromaPx = coupledChromaPx,
                    frameWidthPx = frameWidthPx,
                    frameHeightPx = frameHeightPx,
                    previewZoom = previewZoom,
                    density = density,
                    onSelect = {
                      onSelectSticker(null)
                      onSelectText(item.id)
                    },
                    onDoubleTapEdit = {
                      onSelectSticker(null)
                      onSelectText(item.id)
                      onEditTextRequested(item)
                    },
                    onUpdate = onUpdateTextOverlay,
                  )
                }
              }

              // Interactive Draggable & Rotatable VHS Stickers inside moving frame
              project.stickers.forEach { sticker ->
                val end = sticker.startMs + sticker.durationMs
                if (playheadMs in sticker.startMs..end) {
                  val isSelected = sticker.id == selectedStickerId
                  DraggableStickerOverlay(
                    sticker = sticker,
                    isSelected = isSelected,
                    frameWidthPx = frameWidthPx,
                    frameHeightPx = frameHeightPx,
                    previewZoom = previewZoom,
                    density = density,
                    onSelect = {
                      onSelectText(null)
                      onSelectSticker(sticker.id)
                    },
                    onDoubleTapEdit = {
                      onSelectText(null)
                      onSelectSticker(sticker.id)
                      onEditStickerRequested(sticker)
                    },
                    onUpdate = onUpdateSticker,
                  )
                }
              }
            }
          }

          // CCTV Badge (stays crisp un-zoomed)
          if (fxCctv > 0.01f) {
            val is4k = project.exportResolution.height >= 2160
            Text(
              text = if (is4k) "CCTV • 4x LO-RES" else "CCTV • 2x LO-RES",
              fontFamily = ShareTechMonoFamily,
              style = MaterialTheme.typography.labelSmall,
              color = TapeLabelCream.copy(alpha = 0.85f),
              modifier =
                Modifier.align(Alignment.BottomStart)
                  .padding(10.dp)
                  .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                  .padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }

          // Pinch-Zoom Reset Pill
          if (previewZoom > 1.05f) {
            Surface(
              color = Color.Black.copy(alpha = 0.72f),
              border = BorderStroke(1.dp, PhosphorCyan),
              shape = RoundedCornerShape(10.dp),
              modifier =
                Modifier.align(Alignment.BottomStart)
                  .padding(8.dp)
                  .minimumInteractiveComponentSize()
                  .clickable {
                    previewZoom = 1f
                    previewPan = Offset.Zero
                  }
                  .testTag("reset_preview_zoom_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Filled.ZoomOutMap, contentDescription = "Reset zoom", tint = PhosphorCyan, modifier = Modifier.size(14.dp))
                Text(
                  text = "${String.format("%.1fx", previewZoom)} Reset",
                  fontFamily = ShareTechMonoFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = TapeLabelCream,
                )
              }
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

          // Live Generation Loss Preview Pill (toggleable so raw video stays clean before processing)
          if (showGenLossPreview && genLossFactor > 0.05f) {
            Surface(
              color = VhsCrimson.copy(alpha = 0.88f),
              shape = RoundedCornerShape(8.dp),
              modifier =
                Modifier.align(Alignment.BottomEnd)
                  .padding(8.dp)
                  .minimumInteractiveComponentSize()
                  .clickable(onClick = onToggleGenLossPreview)
                  .testTag("toggle_gen_loss_preview_pill"),
            ) {
              Text(
                text = "GL PREVIEW ${(genLossFactor * 100).toInt()}% • Hide",
                fontFamily = ShareTechMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = TapeLabelCream,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          } else if (project.generationLoss.enabled) {
            Surface(
              color = Color.Black.copy(alpha = 0.72f),
              border = BorderStroke(1.dp, VhsCrimson.copy(alpha = 0.8f)),
              shape = RoundedCornerShape(8.dp),
              modifier =
                Modifier.align(Alignment.BottomEnd)
                  .padding(8.dp)
                  .minimumInteractiveComponentSize()
                  .clickable(onClick = onJumpToGenLoss)
                  .testTag("jump_gen_loss_button"),
            ) {
              Text(
                text =
                  if (showGenLossPreview) "GL @ ${String.format("%.1fs", project.generationLoss.startMs / 1000f)} • View"
                  else "GL @ ${String.format("%.1fs", project.generationLoss.startMs / 1000f)} • Preview",
                fontFamily = ShareTechMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = VhsCrimson,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
      }

      // Contextual Selection Action Bar (un-rotated, never clipped, guaranteed 48dp touch targets!)
      if (selectedTextItem != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = CrtElevatedSurface,
          border = BorderStroke(1.dp, PhosphorCyan),
          modifier = Modifier.fillMaxWidth().testTag("selected_text_action_bar"),
        ) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "TEXT ${selectedTextItem.rotationDegrees.roundToInt()}°",
              fontFamily = ShareTechMonoFamily,
              style = MaterialTheme.typography.labelSmall,
              color = PhosphorCyan,
              modifier = Modifier.padding(end = 4.dp),
            )
            IconButton(
              onClick = { onEditTextRequested(selectedTextItem) },
              modifier = Modifier.testTag("selected_text_edit_button"),
            ) {
              Icon(Icons.Filled.Edit, contentDescription = "Edit text", tint = AnalogAmber)
            }
            IconButton(
              onClick = {
                onUpdateTextOverlay(
                  selectedTextItem.copy(
                    rotationDegrees = normalizeAngle(selectedTextItem.rotationDegrees - 15f)
                  )
                )
              },
              modifier = Modifier.testTag("selected_text_rotate_left"),
            ) {
              Icon(Icons.Filled.RotateLeft, contentDescription = "Rotate left 15 degrees", tint = TapeLabelCream)
            }
            IconButton(
              onClick = {
                onUpdateTextOverlay(
                  selectedTextItem.copy(
                    rotationDegrees = normalizeAngle(selectedTextItem.rotationDegrees + 15f)
                  )
                )
              },
              modifier = Modifier.testTag("selected_text_rotate_right"),
            ) {
              Icon(Icons.Filled.RotateRight, contentDescription = "Rotate right 15 degrees", tint = TapeLabelCream)
            }
            IconButton(
              onClick = {
                onUpdateTextOverlay(
                  selectedTextItem.copy(fontSizeSp = (selectedTextItem.fontSizeSp - 4f).coerceIn(16f, 80f))
                )
              }
            ) {
              Icon(Icons.Filled.Remove, contentDescription = "Decrease text size", tint = TapeLabelCream)
            }
            IconButton(
              onClick = {
                onUpdateTextOverlay(
                  selectedTextItem.copy(fontSizeSp = (selectedTextItem.fontSizeSp + 4f).coerceIn(16f, 80f))
                )
              }
            ) {
              Icon(Icons.Filled.Add, contentDescription = "Increase text size", tint = TapeLabelCream)
            }
            IconButton(
              onClick = {
                onRemoveText(selectedTextItem.id)
                onSelectText(null)
              },
              modifier = Modifier.testTag("selected_text_delete_button"),
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete text", tint = VhsCrimson)
            }
            IconButton(onClick = { onSelectText(null) }) {
              Icon(Icons.Filled.Check, contentDescription = "Done editing text", tint = PhosphorCyan)
            }
          }
        }
      } else if (selectedStickerItem != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = CrtElevatedSurface,
          border = BorderStroke(1.dp, AnalogAmber),
          modifier = Modifier.fillMaxWidth().testTag("selected_sticker_action_bar"),
        ) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "STICKER ${selectedStickerItem.rotationDegrees.roundToInt()}°",
              fontFamily = ShareTechMonoFamily,
              style = MaterialTheme.typography.labelSmall,
              color = AnalogAmber,
              modifier = Modifier.padding(end = 4.dp),
            )
            IconButton(
              onClick = { onEditStickerRequested(selectedStickerItem) },
              modifier = Modifier.testTag("selected_sticker_edit_button"),
            ) {
              Icon(Icons.Filled.Edit, contentDescription = "Edit sticker", tint = PhosphorCyan)
            }
            IconButton(
              onClick = {
                onUpdateSticker(
                  selectedStickerItem.copy(
                    rotationDegrees = normalizeAngle(selectedStickerItem.rotationDegrees - 15f)
                  )
                )
              },
              modifier = Modifier.testTag("selected_sticker_rotate_left"),
            ) {
              Icon(Icons.Filled.RotateLeft, contentDescription = "Rotate sticker left", tint = TapeLabelCream)
            }
            IconButton(
              onClick = {
                onUpdateSticker(
                  selectedStickerItem.copy(
                    rotationDegrees = normalizeAngle(selectedStickerItem.rotationDegrees + 15f)
                  )
                )
              },
              modifier = Modifier.testTag("selected_sticker_rotate_right"),
            ) {
              Icon(Icons.Filled.RotateRight, contentDescription = "Rotate sticker right", tint = TapeLabelCream)
            }
            IconButton(
              onClick = {
                onUpdateSticker(
                  selectedStickerItem.copy(scale = (selectedStickerItem.scale - 0.15f).coerceIn(0.4f, 2.5f))
                )
              }
            ) {
              Icon(Icons.Filled.Remove, contentDescription = "Shrink sticker", tint = TapeLabelCream)
            }
            IconButton(
              onClick = {
                onUpdateSticker(
                  selectedStickerItem.copy(scale = (selectedStickerItem.scale + 0.15f).coerceIn(0.4f, 2.5f))
                )
              }
            ) {
              Icon(Icons.Filled.Add, contentDescription = "Enlarge sticker", tint = TapeLabelCream)
            }
            IconButton(
              onClick = {
                onRemoveSticker(selectedStickerItem.id)
                onSelectSticker(null)
              },
              modifier = Modifier.testTag("selected_sticker_delete_button"),
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete sticker", tint = VhsCrimson)
            }
            IconButton(onClick = { onSelectSticker(null) }) {
              Icon(Icons.Filled.Check, contentDescription = "Done editing sticker", tint = AnalogAmber)
            }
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
            "${project.formatPreset.badge} • ${project.aspectRatioLabel()} • ${project.exportResolution.label} • ${project.exportFps} FPS" +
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
private fun DraggableTextOverlay(
  item: TextOverlayItem,
  isSelected: Boolean,
  coupledChromaPx: Float,
  frameWidthPx: Float,
  frameHeightPx: Float,
  previewZoom: Float,
  density: Float,
  onSelect: () -> Unit,
  onDoubleTapEdit: () -> Unit,
  onUpdate: (TextOverlayItem) -> Unit,
) {
  val context = LocalContext.current
  val fontFamily =
    remember(item.fontSource, item.fontKey) {
      VhsFontResolver.resolveComposeFontFamily(context, item.fontSource, item.fontKey)
    }

  val latestItem by rememberUpdatedState(item)
  val latestZoom by rememberUpdatedState(previewZoom)
  val latestOnUpdate by rememberUpdatedState(onUpdate)

  var dragX by remember(item.id, item.xFraction) { mutableFloatStateOf(item.xFraction) }
  var dragY by remember(item.id, item.yFraction) { mutableFloatStateOf(item.yFraction) }
  var liveRotation by remember(item.id, item.rotationDegrees) { mutableFloatStateOf(item.rotationDegrees) }

  val offsetX = (dragX - 0.5f) * frameWidthPx
  val offsetY = (dragY - 0.5f) * frameHeightPx

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Box(
      modifier =
        Modifier.offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
          .graphicsLayer { rotationZ = liveRotation }
          .pointerInput(item.id) {
            detectTapGestures(
              onTap = { onSelect() },
              onDoubleTap = { onDoubleTapEdit() },
            )
          }
          .pointerInput(item.id) {
            detectDragGestures(
              onDragStart = { onSelect() },
              onDrag = { change, dragAmount ->
                change.consume()
                val rad = Math.toRadians(liveRotation.toDouble())
                val cosR = cos(rad).toFloat()
                val sinR = sin(rad).toFloat()
                // Convert drag delta from rotated local space back into viewport space
                val worldDx = (dragAmount.x * cosR - dragAmount.y * sinR) / latestZoom.coerceAtLeast(1f)
                val worldDy = (dragAmount.x * sinR + dragAmount.y * cosR) / latestZoom.coerceAtLeast(1f)
                dragX = (dragX + worldDx / frameWidthPx.coerceAtLeast(1f)).coerceIn(0.05f, 0.95f)
                dragY = (dragY + worldDy / frameHeightPx.coerceAtLeast(1f)).coerceIn(0.05f, 0.95f)
                latestOnUpdate(latestItem.copy(xFraction = dragX, yFraction = dragY))
              },
            )
          }
          .drawSelectionBorder(
            visible = isSelected,
            hintVisible = !isSelected,
            accentColor = PhosphorCyan,
          )
          .padding(horizontal = 8.dp, vertical = 4.dp)
          .testTag("overlay_text_${item.id}")
    ) {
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
          modifier = Modifier.graphicsLayer { translationX = coupledChromaPx * 0.9f },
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
          modifier = Modifier.graphicsLayer { translationX = -coupledChromaPx * 0.9f },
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
      )

      // Drag-to-rotate knob anchored above top edge of selected border
      if (isSelected) {
        RotationKnobHandle(
          color = PhosphorCyan,
          onRotateDeltaDegrees = { delta ->
            liveRotation = normalizeAngle(liveRotation + delta)
            latestOnUpdate(latestItem.copy(rotationDegrees = liveRotation))
          },
          modifier = Modifier.align(Alignment.TopCenter).offset(y = (-28).dp),
        )
      }
    }
  }
}

@Composable
private fun DraggableStickerOverlay(
  sticker: VhsStickerItem,
  isSelected: Boolean,
  frameWidthPx: Float,
  frameHeightPx: Float,
  previewZoom: Float,
  density: Float,
  onSelect: () -> Unit,
  onDoubleTapEdit: () -> Unit,
  onUpdate: (VhsStickerItem) -> Unit,
) {
  val latestSticker by rememberUpdatedState(sticker)
  val latestZoom by rememberUpdatedState(previewZoom)
  val latestOnUpdate by rememberUpdatedState(onUpdate)

  var dragX by remember(sticker.id, sticker.xFraction) { mutableFloatStateOf(sticker.xFraction) }
  var dragY by remember(sticker.id, sticker.yFraction) { mutableFloatStateOf(sticker.yFraction) }
  var liveRotation by remember(sticker.id, sticker.rotationDegrees) {
    mutableFloatStateOf(sticker.rotationDegrees)
  }

  val offsetX = (dragX - 0.5f) * frameWidthPx
  val offsetY = (dragY - 0.5f) * frameHeightPx

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Box(
      modifier =
        Modifier.offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
          .graphicsLayer {
            rotationZ = liveRotation
          }
          .pointerInput(sticker.id) {
            detectTapGestures(
              onTap = { onSelect() },
              onDoubleTap = { onDoubleTapEdit() },
            )
          }
          .pointerInput(sticker.id) {
            detectDragGestures(
              onDragStart = { onSelect() },
              onDrag = { change, dragAmount ->
                change.consume()
                val rad = Math.toRadians(liveRotation.toDouble())
                val cosR = cos(rad).toFloat()
                val sinR = sin(rad).toFloat()
                val worldDx = (dragAmount.x * cosR - dragAmount.y * sinR) / latestZoom.coerceAtLeast(1f)
                val worldDy = (dragAmount.x * sinR + dragAmount.y * cosR) / latestZoom.coerceAtLeast(1f)
                dragX = (dragX + worldDx / frameWidthPx.coerceAtLeast(1f)).coerceIn(0.05f, 0.95f)
                dragY = (dragY + worldDy / frameHeightPx.coerceAtLeast(1f)).coerceIn(0.05f, 0.95f)
                latestOnUpdate(latestSticker.copy(xFraction = dragX, yFraction = dragY))
              },
            )
          }
          .drawSelectionBorder(
            visible = isSelected,
            hintVisible = false,
            accentColor = AnalogAmber,
          )
          .padding(4.dp)
          .testTag("overlay_sticker_${sticker.id}")
    ) {
      VhsStickerBadgePreview(
        sticker = sticker,
        modifier =
          Modifier.graphicsLayer {
            scaleX = sticker.scale
            scaleY = sticker.scale
            alpha = sticker.intensity.coerceIn(0.15f, 1f)
          },
      )

      if (isSelected) {
        RotationKnobHandle(
          color = AnalogAmber,
          onRotateDeltaDegrees = { delta ->
            liveRotation = normalizeAngle(liveRotation + delta)
            latestOnUpdate(latestSticker.copy(rotationDegrees = liveRotation))
          },
          modifier = Modifier.align(Alignment.TopCenter).offset(y = (-28).dp),
        )
      }
    }
  }
}

@Composable
private fun RotationKnobHandle(
  color: Color,
  onRotateDeltaDegrees: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .size(22.dp)
        .clip(CircleShape)
        .background(color)
        .border(1.5.dp, Color.Black, CircleShape)
        .pointerInput(Unit) {
          detectDragGestures { change, dragAmount ->
            change.consume()
            // Horizontal drag around the top handle maps smoothly to rotation angle
            val deltaDeg = (dragAmount.x * 1.15f)
            onRotateDeltaDegrees(deltaDeg)
          }
        },
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = Icons.Filled.RotateRight,
      contentDescription = "Drag to rotate",
      tint = Color.Black,
      modifier = Modifier.size(13.dp),
    )
  }
}

private fun Modifier.drawSelectionBorder(
  visible: Boolean,
  hintVisible: Boolean,
  accentColor: Color,
): Modifier =
  this.drawBehind {
    if (visible) {
      val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
      drawRoundRect(
        color = accentColor,
        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
        style = Stroke(width = 2.dp.toPx(), pathEffect = dash),
      )
      // Corner bracket dots for clear tactile feedback
      val r = 3.5.dp.toPx()
      drawCircle(accentColor, r, Offset(0f, 0f))
      drawCircle(accentColor, r, Offset(size.width, 0f))
      drawCircle(accentColor, r, Offset(0f, size.height))
      drawCircle(accentColor, r, Offset(size.width, size.height))
    } else if (hintVisible) {
      val subtleDash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
      drawRoundRect(
        color = Color.White.copy(alpha = 0.25f),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        style = Stroke(width = 1.dp.toPx(), pathEffect = subtleDash),
      )
    }
  }

private fun normalizeAngle(deg: Float): Float {
  var a = deg % 360f
  if (a > 180f) a -= 360f
  if (a < -180f) a += 360f
  return a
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

private fun applyCenterCropMatrix(textureView: TextureView, videoSize: VideoSize) {
  val viewW = textureView.width.toFloat()
  val viewH = textureView.height.toFloat()
  if (viewW <= 0f || viewH <= 0f || videoSize.width <= 0 || videoSize.height <= 0) {
    textureView.setTransform(null)
    return
  }
  val videoAspect =
    (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
  val viewAspect = viewW / viewH
  val scaleX: Float
  val scaleY: Float
  if (videoAspect > viewAspect) {
    scaleX = videoAspect / viewAspect
    scaleY = 1f
  } else {
    scaleX = 1f
    scaleY = viewAspect / videoAspect
  }
  val matrix = Matrix()
  matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
  textureView.setTransform(matrix)
}
