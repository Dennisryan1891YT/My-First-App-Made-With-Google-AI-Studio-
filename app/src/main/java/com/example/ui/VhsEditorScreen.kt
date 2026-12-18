package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import coil.compose.AsyncImage
import com.example.R
import com.example.media.ExportState
import com.example.media.FontOption
import com.example.media.VhsFontResolver
import com.example.model.DeviceAudioTrack
import com.example.model.FontSourceType
import com.example.model.GenerationLossConfig
import com.example.model.MediaClipType
import com.example.model.ProcessedTapeEntry
import com.example.model.TapeProject
import com.example.model.TextOverlayItem
import com.example.model.TimelineClip
import com.example.model.VhsAspectRatio
import com.example.model.VhsEffectLayer
import com.example.model.VhsResolution
import com.example.model.VhsStickerItem
import com.example.ui.theme.AnalogAmber
import com.example.ui.theme.CrtDeckCharcoal
import com.example.ui.theme.CrtElevatedSurface
import com.example.ui.theme.CrtObsidian
import com.example.ui.theme.GlassDockBase
import com.example.ui.theme.GlassSelectedPill
import com.example.ui.theme.GlassTopSpecular
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.ShareTechMonoFamily
import com.example.ui.theme.TapeLabelCream
import com.example.ui.theme.TapeMutedText
import com.example.ui.theme.TapeSubtleBorder
import com.example.ui.theme.VhsCrimson

private enum class ActiveEditorSheet {
  NONE,
  ADD_MEDIA,
  MUSIC,
  TEXT,
  ANALOG_SIGNAL,
  EFFECTS,
  STICKERS,
  GEN_LOSS,
  ASPECT_RATIO,
  PROCESS_EXPORT,
}

@UnstableApi
@Composable
fun VhsEditorScreen(
  project: TapeProject,
  playheadMs: Long,
  seekNonce: Int,
  isPlaying: Boolean,
  defaultPhotoDurationMs: Long,
  deviceAudioTracks: List<DeviceAudioTrack>,
  customFonts: List<FontOption>,
  exportState: ExportState,
  isImportingMedia: Boolean = false,
  onBack: () -> Unit,
  onRenameProject: (String) -> Unit,
  onTogglePlayPause: () -> Unit,
  onRewind: () -> Unit,
  onFastForward: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onAddUris: (List<Uri>, MediaClipType?) -> Unit,
  onOpenCameraRecorder: () -> Unit,
  onRemoveClip: (String) -> Unit,
  onUpdateClipDuration: (String, Long) -> Unit,
  onToggleClipStaticCut: (String) -> Unit,
  onUpdateIntro: (Boolean, Float) -> Unit,
  onUpdateDefaultPhotoDuration: (Long) -> Unit,
  onLoadDeviceAudio: () -> Unit,
  onSelectAudioTrack: (Uri, String?) -> Unit,
  onClearAudioTrack: () -> Unit,
  onUpdateVhsAudio: (Boolean, Float) -> Unit,
  onUpsertText: (TextOverlayItem) -> Unit,
  onRemoveText: (String) -> Unit,
  onImportCustomFont: (Uri) -> FontOption?,
  onUpsertEffect: (VhsEffectLayer) -> Unit,
  onRemoveEffect: (String) -> Unit,
  onUpsertSticker: (VhsStickerItem) -> Unit,
  onRemoveSticker: (String) -> Unit,
  onUpdateAnalogSignal: (Float, Float, Float, Float, Float) -> Unit,
  onUpdateGenLoss: (GenerationLossConfig) -> Unit,
  onUpdateExportSettings: (VhsResolution, Float, Boolean) -> Unit,
  onUpdateAspectRatio: (VhsAspectRatio, Float, Float) -> Unit,
  onStartExport: () -> Unit,
  onCancelExport: () -> Unit,
  onResetExportState: () -> Unit,
) {
  BackHandler(onBack = onBack)

  var activeSheet by remember { mutableStateOf(ActiveEditorSheet.NONE) }
  var showRenameDialog by remember { mutableStateOf(false) }
  var selectedPhotoClip by remember { mutableStateOf<TimelineClip?>(null) }
  var selectedTextId by remember { mutableStateOf<String?>(null) }
  var selectedStickerId by remember { mutableStateOf<String?>(null) }
  var editingTextItem by remember { mutableStateOf<TextOverlayItem?>(null) }
  var editingStickerItem by remember { mutableStateOf<VhsStickerItem?>(null) }
  var showGenLossPreview by remember(project.id) { mutableStateOf(false) }
  var previewProcessedEntry by remember { mutableStateOf<ProcessedTapeEntry?>(null) }

  val totalDurationMs = project.totalDurationMs()

  Scaffold(
    containerColor = CrtObsidian,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(listOf(Color(0xFF0E121B), CrtObsidian, Color(0xFF07090D)))
          )
          .padding(innerPadding)
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 760.dp)
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(horizontal = 14.dp),
      ) {
        // Top Header: Editable Project Name (Top-Left) + Process Button (Top-Right)
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = TapeLabelCream,
              )
            }
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = CrtElevatedSurface,
              border = BorderStroke(1.dp, TapeSubtleBorder),
              modifier =
                Modifier.weight(1f, fill = false)
                  .height(48.dp)
                  .testTag("project_name_button")
                  .clickable { showRenameDialog = true },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = project.name,
                  style = MaterialTheme.typography.titleMedium,
                  color = TapeLabelCream,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                  imageVector = Icons.Filled.Edit,
                  contentDescription = stringResource(R.string.cd_edit_project_name),
                  tint = AnalogAmber,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          Button(
            onClick = { activeSheet = ActiveEditorSheet.PROCESS_EXPORT },
            colors = ButtonDefaults.buttonColors(containerColor = AnalogAmber, contentColor = CrtObsidian),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            modifier = Modifier.height(48.dp).testTag("process_export_button"),
          ) {
            Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.process_button), fontWeight = FontWeight.Bold)
          }
        }

        // Scrollable Center Stage
        Column(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (isImportingMedia) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = CrtElevatedSurface,
              border = BorderStroke(1.dp, AnalogAmber),
              modifier = Modifier.fillMaxWidth().testTag("importing_media_banner"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "Saving selected photos & videos into project…",
                  fontFamily = ShareTechMonoFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = AnalogAmber,
                )
                LinearProgressIndicator(
                  modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                  color = PhosphorCyan,
                  trackColor = CrtObsidian,
                )
              }
            }
          }

          CrtPreviewMonitor(
            project = project,
            playheadMs = playheadMs,
            seekNonce = seekNonce,
            isPlaying = isPlaying,
            suspendPlayers = exportState is ExportState.Exporting || previewProcessedEntry != null,
            selectedTextId = selectedTextId,
            selectedStickerId = selectedStickerId,
            showGenLossPreview = showGenLossPreview,
            onSelectText = { selectedTextId = it },
            onSelectSticker = { selectedStickerId = it },
            onUpdateTextOverlay = onUpsertText,
            onEditTextRequested = { editingTextItem = it },
            onRemoveText = onRemoveText,
            onUpdateSticker = onUpsertSticker,
            onEditStickerRequested = { editingStickerItem = it },
            onRemoveSticker = onRemoveSticker,
            onToggleGenLossPreview = { showGenLossPreview = !showGenLossPreview },
            onJumpToGenLoss = {
              showGenLossPreview = true
              val gl = project.generationLoss
              onSeekTo((gl.startMs + (gl.durationMs / 4L).coerceAtMost(600L)).coerceAtMost(totalDurationMs))
            },
          )

          // Transport & Scrollable Timeline Scrubber: Rewind, Play/Pause, Fast Forward + Scrollable Scrubber
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = CrtDeckCharcoal,
            border = BorderStroke(1.dp, TapeSubtleBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  IconButton(
                    onClick = onRewind,
                    modifier = Modifier.testTag("rewind_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.FastRewind,
                      contentDescription = "Rewind 2 seconds",
                      tint = AnalogAmber,
                      modifier = Modifier.size(26.dp),
                    )
                  }
                  IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("play_pause_button"),
                  ) {
                    Icon(
                      imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                      contentDescription = stringResource(R.string.cd_play_pause),
                      tint = PhosphorCyan,
                      modifier = Modifier.size(30.dp),
                    )
                  }
                  IconButton(
                    onClick = onFastForward,
                    modifier = Modifier.testTag("fast_forward_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.FastForward,
                      contentDescription = "Fast forward 2 seconds",
                      tint = AnalogAmber,
                      modifier = Modifier.size(26.dp),
                    )
                  }
                }

                Text(
                  text = "${formatTimecode(playheadMs)} / ${formatTimecode(totalDurationMs)}",
                  fontFamily = ShareTechMonoFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = PhosphorCyan,
                )
              }

              Slider(
                value = playheadMs.toFloat().coerceIn(0f, totalDurationMs.toFloat()),
                onValueChange = { onSeekTo(it.toLong()) },
                valueRange = 0f..totalDurationMs.toFloat().coerceAtLeast(1000f),
                colors = SliderDefaults.colors(thumbColor = PhosphorCyan, activeTrackColor = PhosphorCyan),
                modifier = Modifier.fillMaxWidth().testTag("timeline_scrubber_slider"),
              )

              // Visual Timeline Range Bar showing where Generation Loss, Effects & Stickers sit
              if (project.generationLoss.enabled || project.effects.isNotEmpty() || project.stickers.isNotEmpty()) {
                val safeTotal = totalDurationMs.coerceAtLeast(1000L).toFloat()
                Canvas(
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(6.dp)
                      .padding(horizontal = 10.dp)
                      .clip(RoundedCornerShape(3.dp))
                      .background(Color(0xFF1A202D))
                ) {
                  project.effects.forEach { fx ->
                    val s = (fx.startMs / safeTotal).coerceIn(0f, 1f) * size.width
                    val e = ((fx.startMs + fx.durationMs) / safeTotal).coerceIn(0f, 1f) * size.width
                    drawRect(
                      color = AnalogAmber.copy(alpha = 0.85f),
                      topLeft = Offset(s, 0f),
                      size = Size((e - s).coerceAtLeast(4f), size.height * 0.5f),
                    )
                  }
                  project.stickers.forEach { st ->
                    val s = (st.startMs / safeTotal).coerceIn(0f, 1f) * size.width
                    val e = ((st.startMs + st.durationMs) / safeTotal).coerceIn(0f, 1f) * size.width
                    drawRect(
                      color = PhosphorCyan.copy(alpha = 0.85f),
                      topLeft = Offset(s, size.height * 0.5f),
                      size = Size((e - s).coerceAtLeast(4f), size.height * 0.5f),
                    )
                  }
                  if (project.generationLoss.enabled) {
                    val s = (project.generationLoss.startMs / safeTotal).coerceIn(0f, 1f) * size.width
                    val e =
                      ((project.generationLoss.startMs + project.generationLoss.durationMs) / safeTotal)
                        .coerceIn(0f, 1f) * size.width
                    drawRect(
                      color = VhsCrimson.copy(alpha = 0.95f),
                      topLeft = Offset(s, 0f),
                      size = Size((e - s).coerceAtLeast(6f), size.height),
                    )
                  }
                }
              }
            }
          }

          // Timeline Reel Strip
          TimelineClipStrip(
            project = project,
            onOpenAspectRatio = { activeSheet = ActiveEditorSheet.ASPECT_RATIO },
            onAddMedia = { activeSheet = ActiveEditorSheet.ADD_MEDIA },
            onSelectClip = { clip ->
              if (clip.type == MediaClipType.PHOTO) selectedPhotoClip = clip
            },
            onRemoveClip = onRemoveClip,
          )

          Spacer(modifier = Modifier.height(114.dp))
        }
      }

      // Floating 3D Transparent Glass Bottom Toolbar
      FloatingGlassToolbar(
        activeSheet = activeSheet,
        onAddClick = { activeSheet = ActiveEditorSheet.ADD_MEDIA },
        onMusicClick = { activeSheet = ActiveEditorSheet.MUSIC },
        onTextClick = { activeSheet = ActiveEditorSheet.TEXT },
        onSignalClick = { activeSheet = ActiveEditorSheet.ANALOG_SIGNAL },
        onEffectsClick = { activeSheet = ActiveEditorSheet.EFFECTS },
        onStickersClick = { activeSheet = ActiveEditorSheet.STICKERS },
        onGenLossClick = { activeSheet = ActiveEditorSheet.GEN_LOSS },
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp),
      )
    }
  }

  // Rename Project Dialog
  if (showRenameDialog) {
    var draftName by remember(project.name) { mutableStateOf(project.name) }
    AlertDialog(
      onDismissRequest = { showRenameDialog = false },
      containerColor = CrtDeckCharcoal,
      title = { Text("Rename VHS Tape") },
      text = {
        OutlinedTextField(
          value = draftName,
          onValueChange = { draftName = it },
          label = { Text("File name (.mp4)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("rename_project_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRenameProject(draftName)
            showRenameDialog = false
          }
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
      },
    )
  }

  // Photo Slide Timing & Static Cut Dialog
  selectedPhotoClip?.let { clip ->
    val liveClip = project.clips.firstOrNull { it.id == clip.id } ?: clip
    AlertDialog(
      onDismissRequest = { selectedPhotoClip = null },
      containerColor = CrtDeckCharcoal,
      title = { Text("Photo Slide Settings") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Duration: ${String.format("%.1fs", liveClip.durationMs / 1000f)}",
            fontFamily = ShareTechMonoFamily,
            color = PhosphorCyan,
          )
          Slider(
            value = liveClip.durationMs / 1000f,
            onValueChange = { onUpdateClipDuration(liveClip.id, (it * 1000L).toLong()) },
            valueRange = 1f..15f,
            colors = SliderDefaults.colors(thumbColor = AnalogAmber, activeTrackColor = AnalogAmber),
          )
          FilterChip(
            selected = liveClip.staticCutTransition,
            onClick = { onToggleClipStaticCut(liveClip.id) },
            label = {
              Text(
                if (liveClip.staticCutTransition) "Static Cut Transition: ON"
                else "Static Cut Transition: OFF"
              )
            },
          )
        }
      },
      confirmButton = {
        Button(onClick = { selectedPhotoClip = null }) { Text("Done") }
      },
    )
  }

  // Inline Edit Text Dialog (opened from selected text border / double-tap on video)
  editingTextItem?.let { initialText ->
    val context = LocalContext.current
    val liveItem = project.textOverlays.firstOrNull { it.id == initialText.id } ?: initialText
    var draftText by remember(liveItem.id) { mutableStateOf(liveItem.text) }
    var draftFontTab by remember(liveItem.id) {
      mutableIntStateOf(
        when (liveItem.fontSource) {
          FontSourceType.BUILT_IN -> 0
          FontSourceType.SYSTEM -> 1
          FontSourceType.CUSTOM_FILE -> 2
        }
      )
    }
    var draftFont by remember(liveItem.id) {
      mutableStateOf(
        FontOption(liveItem.fontSource, liveItem.fontKey, liveItem.fontDisplayName)
      )
    }
    var draftSize by remember(liveItem.id) { mutableStateOf(liveItem.fontSizeSp) }
    var draftRotation by remember(liveItem.id) { mutableStateOf(liveItem.rotationDegrees) }
    var draftColor by remember(liveItem.id) { mutableStateOf(liveItem.colorArgb) }

    val inlineFontPicker =
      rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
          onImportCustomFont(uri)?.let { imported ->
            draftFont = imported
            draftFontTab = 2
          }
        }
      }

    val fontOptions =
      when (draftFontTab) {
        0 -> VhsFontResolver.builtInFonts
        1 -> VhsFontResolver.systemFonts
        else -> customFonts
      }

    val swatches =
      listOf(
        0xFFF3EFE6.toInt(),
        0xFFFF9E2C.toInt(),
        0xFF3CE8D9.toInt(),
        0xFFFF3B6B.toInt(),
        0xFFFFEE58.toInt(),
        0xFF69F0AE.toInt(),
      )
    AlertDialog(
      onDismissRequest = { editingTextItem = null },
      containerColor = CrtDeckCharcoal,
      title = { Text("Edit Text & Font") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = draftText,
            onValueChange = { draftText = it },
            label = { Text("Text") },
            modifier = Modifier.fillMaxWidth().testTag("inline_edit_text_input"),
          )

          Text(
            text = "Font: ${draftFont.displayName}",
            fontFamily = ShareTechMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = AnalogAmber,
          )
          TabRow(selectedTabIndex = draftFontTab, containerColor = CrtElevatedSurface) {
            Tab(selected = draftFontTab == 0, onClick = { draftFontTab = 0 }, text = { Text("Built-in") })
            Tab(selected = draftFontTab == 1, onClick = { draftFontTab = 1 }, text = { Text("System") })
            Tab(selected = draftFontTab == 2, onClick = { draftFontTab = 2 }, text = { Text("Custom") })
          }
          if (draftFontTab == 2) {
            OutlinedButton(
              onClick = { inlineFontPicker.launch(arrayOf("*/*")) },
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inline_import_font_button"),
            ) {
              Icon(Icons.Filled.UploadFile, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Import .ttf / .otf")
            }
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(fontOptions, key = { "${it.sourceType}_${it.key}" }) { option ->
              val fontFam =
                remember(option) {
                  VhsFontResolver.resolveComposeFontFamily(context, option.sourceType, option.key)
                }
              FilterChip(
                selected = draftFont.key == option.key && draftFont.sourceType == option.sourceType,
                onClick = { draftFont = option },
                label = { Text(option.displayName, fontFamily = fontFam) },
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            swatches.forEach { argb ->
              val sel = draftColor == argb
              Box(
                modifier =
                  Modifier.size(30.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(if (sel) 2.5.dp else 1.dp, if (sel) PhosphorCyan else TapeSubtleBorder, CircleShape)
                    .clickable { draftColor = argb }
              )
            }
          }
          Text("Size: ${draftSize.toInt()}sp", fontFamily = ShareTechMonoFamily, style = MaterialTheme.typography.labelSmall, color = PhosphorCyan)
          Slider(
            value = draftSize,
            onValueChange = { draftSize = it },
            valueRange = 16f..80f,
            colors = SliderDefaults.colors(thumbColor = AnalogAmber, activeTrackColor = AnalogAmber),
          )
          Text("Rotation: ${draftRotation.toInt()}°", fontFamily = ShareTechMonoFamily, style = MaterialTheme.typography.labelSmall, color = AnalogAmber)
          Slider(
            value = draftRotation,
            onValueChange = { draftRotation = it },
            valueRange = -180f..180f,
            colors = SliderDefaults.colors(thumbColor = PhosphorCyan, activeTrackColor = PhosphorCyan),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (draftText.isNotBlank()) {
              onUpsertText(
                liveItem.copy(
                  text = draftText,
                  fontSource = draftFont.sourceType,
                  fontKey = draftFont.key,
                  fontDisplayName = draftFont.displayName,
                  fontSizeSp = draftSize,
                  rotationDegrees = draftRotation,
                  colorArgb = draftColor,
                )
              )
            }
            editingTextItem = null
          },
          modifier = Modifier.testTag("inline_edit_text_save_button"),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { editingTextItem = null }) { Text("Cancel") }
      },
    )
  }

  // Inline Edit Sticker Dialog (scale, rotation, intensity, duration)
  editingStickerItem?.let { initialSticker ->
    val liveSticker = project.stickers.firstOrNull { it.id == initialSticker.id } ?: initialSticker
    var draftScale by remember(liveSticker.id) { mutableStateOf(liveSticker.scale) }
    var draftRotation by remember(liveSticker.id) { mutableStateOf(liveSticker.rotationDegrees) }
    var draftIntensity by remember(liveSticker.id) { mutableStateOf(liveSticker.intensity) }
    var draftDurationSec by remember(liveSticker.id) { mutableStateOf(liveSticker.durationMs / 1000f) }
    AlertDialog(
      onDismissRequest = { editingStickerItem = null },
      containerColor = CrtDeckCharcoal,
      title = { Text("Edit ${liveSticker.type.title} Sticker") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Size: ${(draftScale * 100).toInt()}%", fontFamily = ShareTechMonoFamily, style = MaterialTheme.typography.labelSmall, color = PhosphorCyan)
          Slider(value = draftScale, onValueChange = { draftScale = it }, valueRange = 0.4f..2.5f)
          Text("Rotation: ${draftRotation.toInt()}°", fontFamily = ShareTechMonoFamily, style = MaterialTheme.typography.labelSmall, color = AnalogAmber)
          Slider(value = draftRotation, onValueChange = { draftRotation = it }, valueRange = -180f..180f)
          Text("Intensity: ${(draftIntensity * 100).toInt()}%", fontFamily = ShareTechMonoFamily, style = MaterialTheme.typography.labelSmall, color = PhosphorCyan)
          Slider(value = draftIntensity, onValueChange = { draftIntensity = it }, valueRange = 0.15f..1f)
          Text("Duration: ${String.format("%.1fs", draftDurationSec)}", fontFamily = ShareTechMonoFamily, style = MaterialTheme.typography.labelSmall, color = AnalogAmber)
          Slider(value = draftDurationSec, onValueChange = { draftDurationSec = it }, valueRange = 0.5f..30f)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpsertSticker(
              liveSticker.copy(
                scale = draftScale,
                rotationDegrees = draftRotation,
                intensity = draftIntensity,
                durationMs = (draftDurationSec * 1000L).toLong(),
              )
            )
            editingStickerItem = null
          },
          modifier = Modifier.testTag("inline_edit_sticker_save_button"),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { editingStickerItem = null }) { Text("Cancel") }
      },
    )
  }

  // Active Tool Sheets
  when (activeSheet) {
    ActiveEditorSheet.NONE -> Unit
    ActiveEditorSheet.ADD_MEDIA ->
      AddMediaAndIntroSheet(
        project = project,
        defaultPhotoDurationMs = defaultPhotoDurationMs,
        onDismiss = { activeSheet = ActiveEditorSheet.NONE },
        onAddUris = onAddUris,
        onOpenCameraRecorder = onOpenCameraRecorder,
        onUpdateIntro = onUpdateIntro,
        onUpdateDefaultPhotoDuration = onUpdateDefaultPhotoDuration,
      )
    ActiveEditorSheet.MUSIC ->
      MusicAudioSheet(
        project = project,
        deviceTracks = deviceAudioTracks,
        onLoadDeviceAudio = onLoadDeviceAudio,
        onSelectAudioTrack = onSelectAudioTrack,
        onClearAudioTrack = onClearAudioTrack,
        onUpdateVhsAudio = onUpdateVhsAudio,
        onDismiss = { activeSheet = ActiveEditorSheet.NONE },
      )
    ActiveEditorSheet.TEXT ->
      TextOverlaySheet(
        project = project,
        customFonts = customFonts,
        onUpsertText = onUpsertText,
        onRemoveText = onRemoveText,
        onImportCustomFont = onImportCustomFont,
        onDismiss = { activeSheet = ActiveEditorSheet.NONE },
      )
    ActiveEditorSheet.ANALOG_SIGNAL ->
      AnalogSignalSheet(
        project = project,
        onUpdateSignal = onUpdateAnalogSignal,
        onDismiss = { activeSheet = ActiveEditorSheet.NONE },
      )
    ActiveEditorSheet.EFFECTS ->
      EffectsStudioSheet(
        project = project,
        playheadMs = playheadMs,
        onUpsertEffect = onUpsertEffect,
        onRemoveEffect = onRemoveEffect,
        onDismiss = { activeSheet = ActiveEditorSheet.NONE },
      )
    ActiveEditorSheet.STICKERS ->
      StickersStudioSheet(
        project = project,
        playheadMs = playheadMs,
        onUpsertSticker = onUpsertSticker,
        onRemoveSticker = onRemoveSticker,
        onDismiss = { activeSheet = ActiveEditorSheet.NONE },
      )
    ActiveEditorSheet.GEN_LOSS ->
      GenerationLossSheet(
        project = project,
        onUpdateGenLoss = onUpdateGenLoss,
        onPreviewGenLoss = {
          showGenLossPreview = true
          val gl = project.generationLoss
          onSeekTo((gl.startMs + (gl.durationMs / 4L).coerceAtMost(600L)).coerceAtMost(totalDurationMs))
        },
        onDismiss = { activeSheet = ActiveEditorSheet.NONE },
      )
    ActiveEditorSheet.ASPECT_RATIO ->
      AspectRatioSheet(
        project = project,
        onUpdateAspectRatio = onUpdateAspectRatio,
        onDismiss = { activeSheet = ActiveEditorSheet.NONE },
      )
    ActiveEditorSheet.PROCESS_EXPORT ->
      ProcessExportSheet(
        project = project,
        exportState = exportState,
        onUpdateExportSettings = onUpdateExportSettings,
        onUpdateAspectRatio = onUpdateAspectRatio,
        onOpenAspectRatioSheet = { activeSheet = ActiveEditorSheet.ASPECT_RATIO },
        onStartExport = onStartExport,
        onCancelExport = onCancelExport,
        onPreviewProcessedVideo = { uri ->
          val (outW, outH) = project.outputDimensions()
          previewProcessedEntry =
            ProcessedTapeEntry(
              uriString = uri.toString(),
              title = project.name,
              fileName = "${project.sanitizedFileName()}.mp4",
              durationMs = project.totalDurationMs(),
              width = outW,
              height = outH,
              projectId = project.id,
              formatBadge = project.formatPreset.badge,
            )
          onResetExportState()
          activeSheet = ActiveEditorSheet.NONE
        },
        onDismiss = {
          onResetExportState()
          activeSheet = ActiveEditorSheet.NONE
        },
      )
  }

  previewProcessedEntry?.let { entry ->
    ProcessedVideoPlayerDialog(
      entry = entry,
      onDismiss = { previewProcessedEntry = null },
    )
  }
}

@Composable
private fun TimelineClipStrip(
  project: TapeProject,
  onOpenAspectRatio: () -> Unit,
  onAddMedia: () -> Unit,
  onSelectClip: (TimelineClip) -> Unit,
  onRemoveClip: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "TAPE REEL (${project.clips.size} CLIPS • ${project.effects.size} FX • ${project.stickers.size} STICKERS)",
        fontFamily = ShareTechMonoFamily,
        style = MaterialTheme.typography.labelSmall,
        color = AnalogAmber,
        modifier = Modifier.weight(1f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.width(8.dp))
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = CrtElevatedSurface,
        border = BorderStroke(1.dp, PhosphorCyan.copy(alpha = 0.65f)),
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenAspectRatio)
            .testTag("aspect_ratio_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.AspectRatio,
            contentDescription = "Change video aspect ratio",
            tint = PhosphorCyan,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Ratio ${project.aspectRatioLabel()}",
            fontFamily = ShareTechMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = TapeLabelCream,
          )
        }
      }
    }

    if (project.clips.isEmpty()) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = CrtDeckCharcoal,
        border = BorderStroke(1.dp, TapeSubtleBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onAddMedia),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, tint = AnalogAmber)
          Column {
            Text("Empty VHS Reel", style = MaterialTheme.typography.titleMedium)
            Text(
              "Tap + below to add videos, a photo slideshow, or record from camera.",
              style = MaterialTheme.typography.bodyMedium,
              color = TapeMutedText,
            )
          }
        }
      }
    } else {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(project.clips, key = { _, item -> item.id }) { _, clip ->
          Box(
            modifier =
              Modifier.size(width = 104.dp, height = 78.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CrtElevatedSurface)
                .border(1.dp, TapeSubtleBorder, RoundedCornerShape(12.dp))
                .clickable { onSelectClip(clip) }
          ) {
            if (clip.type == MediaClipType.PHOTO) {
              AsyncImage(
                model = Uri.parse(clip.uriString),
                contentDescription = clip.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Box(
                modifier = Modifier.fillMaxSize().background(Color(0xFF151C28)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Filled.Movie, contentDescription = null, tint = PhosphorCyan)
              }
            }

            Surface(
              color = Color.Black.copy(alpha = 0.7f),
              shape = RoundedCornerShape(6.dp),
              modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
            ) {
              Text(
                text =
                  (if (clip.type == MediaClipType.PHOTO) "IMG " else "VID ") +
                    String.format("%.1fs", clip.durationMs / 1000f),
                fontFamily = ShareTechMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = TapeLabelCream,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
              )
            }

            Box(
              modifier =
                Modifier.align(Alignment.TopEnd)
                  .minimumInteractiveComponentSize()
                  .size(24.dp)
                  .clip(CircleShape)
                  .background(Color.Black.copy(alpha = 0.72f))
                  .clickable { onRemoveClip(clip.id) },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove clip",
                tint = TapeLabelCream,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FloatingGlassToolbar(
  activeSheet: ActiveEditorSheet,
  onAddClick: () -> Unit,
  onMusicClick: () -> Unit,
  onTextClick: () -> Unit,
  onSignalClick: () -> Unit,
  onEffectsClick: () -> Unit,
  onStickersClick: () -> Unit,
  onGenLossClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val glassShape = RoundedCornerShape(28.dp)
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .widthIn(max = 640.dp)
        .shadow(elevation = 18.dp, shape = glassShape, ambientColor = Color.Black, spotColor = PhosphorCyan)
        .clip(glassShape)
        .background(
          Brush.verticalGradient(
            colors = listOf(Color(0xCC242D3D), GlassDockBase, Color(0xD90E131B))
          )
        )
        .border(
          width = 1.2.dp,
          brush =
            Brush.verticalGradient(
              colors = listOf(GlassTopSpecular, Color(0x22FFFFFF), Color(0x44000000))
            ),
          shape = glassShape,
        )
        .padding(horizontal = 8.dp, vertical = 8.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      GlassToolButton(
        label = stringResource(R.string.action_add_media),
        selected = activeSheet == ActiveEditorSheet.ADD_MEDIA,
        onClick = onAddClick,
        testTag = "tool_add_button",
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = AnalogAmber, modifier = Modifier.size(24.dp))
      }

      GlassToolButton(
        label = stringResource(R.string.action_music),
        selected = activeSheet == ActiveEditorSheet.MUSIC,
        onClick = onMusicClick,
        testTag = "tool_music_button",
      ) {
        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = PhosphorCyan, modifier = Modifier.size(22.dp))
      }

      GlassToolButton(
        label = stringResource(R.string.action_text),
        selected = activeSheet == ActiveEditorSheet.TEXT,
        onClick = onTextClick,
        testTag = "tool_text_button",
      ) {
        DoubleTIcon()
      }

      GlassToolButton(
        label = stringResource(R.string.action_signal),
        selected = activeSheet == ActiveEditorSheet.ANALOG_SIGNAL,
        onClick = onSignalClick,
        testTag = "tool_wrench_button",
      ) {
        Icon(Icons.Filled.Build, contentDescription = null, tint = TapeLabelCream, modifier = Modifier.size(21.dp))
      }

      GlassToolButton(
        label = "Effects",
        selected = activeSheet == ActiveEditorSheet.EFFECTS,
        onClick = onEffectsClick,
        testTag = "tool_effects_screwdriver_button",
      ) {
        ScrewdriverIcon()
      }

      GlassToolButton(
        label = "Stickers",
        selected = activeSheet == ActiveEditorSheet.STICKERS,
        onClick = onStickersClick,
        testTag = "tool_stickers_note_button",
      ) {
        StickyNoteSmileyIcon()
      }

      GlassToolButton(
        label = stringResource(R.string.action_gen_loss),
        selected = activeSheet == ActiveEditorSheet.GEN_LOSS,
        onClick = onGenLossClick,
        testTag = "tool_vhs_tape_button",
      ) {
        VhsTapeIcon()
      }
    }
  }
}

@Composable
private fun GlassToolButton(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  iconContent: @Composable () -> Unit,
) {
  Column(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(18.dp))
        .background(if (selected) GlassSelectedPill else Color.Transparent)
        .clickable(onClick = onClick)
        .padding(horizontal = 9.dp, vertical = 6.dp)
        .testTag(testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) { iconContent() }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (selected) PhosphorCyan else TapeLabelCream,
      maxLines = 1,
    )
  }
}

@Composable
private fun DoubleTIcon() {
  Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
    Text(
      text = "T",
      fontSize = 16.sp,
      fontWeight = FontWeight.ExtraBold,
      color = PhosphorCyan.copy(alpha = 0.72f),
      modifier = Modifier.offset(x = (-4).dp, y = (-3).dp),
    )
    Text(
      text = "T",
      fontSize = 17.sp,
      fontWeight = FontWeight.ExtraBold,
      color = TapeLabelCream,
      modifier = Modifier.offset(x = 3.dp, y = 2.dp),
    )
  }
}

@Composable
private fun ScrewdriverIcon() {
  Canvas(modifier = Modifier.size(24.dp)) {
    rotate(degrees = 45f) {
      val cx = size.width / 2f
      // Handle
      drawRoundRect(
        color = AnalogAmber,
        topLeft = Offset(cx - 3.2.dp.toPx(), size.height * 0.52f),
        size = Size(6.4.dp.toPx(), size.height * 0.40f),
        cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
      )
      // Metal shaft
      drawLine(
        color = TapeLabelCream,
        start = Offset(cx, size.height * 0.52f),
        end = Offset(cx, size.height * 0.14f),
        strokeWidth = 2.2.dp.toPx(),
        cap = StrokeCap.Round,
      )
      // Flathead tip
      drawRect(
        color = PhosphorCyan,
        topLeft = Offset(cx - 2.6.dp.toPx(), size.height * 0.06f),
        size = Size(5.2.dp.toPx(), 3.2.dp.toPx()),
      )
    }
  }
}

@Composable
private fun StickyNoteSmileyIcon() {
  Canvas(modifier = Modifier.size(24.dp)) {
    val pad = 2.dp.toPx()
    val w = size.width - pad * 2
    val h = size.height - pad * 2
    val fold = w * 0.28f
    val notePath =
      Path().apply {
        moveTo(pad, pad)
        lineTo(pad + w, pad)
        lineTo(pad + w, pad + h - fold)
        lineTo(pad + w - fold, pad + h)
        lineTo(pad, pad + h)
        close()
      }
    drawPath(notePath, color = Color(0xFFFFD646))
    // Folded corner flap
    val flap =
      Path().apply {
        moveTo(pad + w - fold, pad + h - fold)
        lineTo(pad + w, pad + h - fold)
        lineTo(pad + w - fold, pad + h)
        close()
      }
    drawPath(flap, color = AnalogAmber)
    // Smiley eyes & mouth
    val cx = size.width / 2f
    val cy = size.height / 2f
    drawCircle(color = Color(0xFF12161E), radius = 1.4.dp.toPx(), center = Offset(cx - 3.dp.toPx(), cy - 2.2.dp.toPx()))
    drawCircle(color = Color(0xFF12161E), radius = 1.4.dp.toPx(), center = Offset(cx + 3.dp.toPx(), cy - 2.2.dp.toPx()))
    drawArc(
      color = Color(0xFF12161E),
      startAngle = 18f,
      sweepAngle = 144f,
      useCenter = false,
      topLeft = Offset(cx - 4.2.dp.toPx(), cy - 1.dp.toPx()),
      size = Size(8.4.dp.toPx(), 5.5.dp.toPx()),
      style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
    )
  }
}

@Composable
private fun VhsTapeIcon() {
  Canvas(modifier = Modifier.size(24.dp)) {
    val w = size.width
    val h = size.height * 0.68f
    val top = (size.height - h) / 2f
    drawRoundRect(
      color = TapeLabelCream,
      topLeft = Offset(0f, top),
      size = Size(w, h),
      cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
      style = Stroke(width = 1.6.dp.toPx()),
    )
    drawRect(
      color = AnalogAmber,
      topLeft = Offset(w * 0.14f, top + h * 0.18f),
      size = Size(w * 0.72f, h * 0.22f),
    )
    val reelY = top + h * 0.68f
    drawCircle(color = PhosphorCyan, radius = h * 0.14f, center = Offset(w * 0.30f, reelY))
    drawCircle(color = PhosphorCyan, radius = h * 0.14f, center = Offset(w * 0.70f, reelY))
  }
}
