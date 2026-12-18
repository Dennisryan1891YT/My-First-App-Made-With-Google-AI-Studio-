package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.media.ExportState
import com.example.media.FontOption
import com.example.media.VhsFontResolver
import com.example.model.DeviceAudioTrack
import com.example.model.FontSourceType
import com.example.model.GenerationLossConfig
import com.example.model.MediaClipType
import com.example.model.TapeProject
import com.example.model.TextOverlayItem
import com.example.model.VhsAspectRatio
import com.example.model.VhsEffectLayer
import com.example.model.VhsEffectType
import com.example.model.VhsResolution
import com.example.model.VhsStickerItem
import com.example.model.VhsStickerType
import com.example.ui.theme.AnalogAmber
import com.example.ui.theme.CrtDeckCharcoal
import com.example.ui.theme.CrtElevatedSurface
import com.example.ui.theme.CrtObsidian
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.ShareTechMonoFamily
import com.example.ui.theme.TapeLabelCream
import com.example.ui.theme.TapeMutedText
import com.example.ui.theme.TapeSubtleBorder
import com.example.ui.theme.VhsCrimson
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMediaAndIntroSheet(
  project: TapeProject,
  defaultPhotoDurationMs: Long,
  onDismiss: () -> Unit,
  onAddUris: (List<Uri>, MediaClipType?) -> Unit,
  onOpenCameraRecorder: () -> Unit,
  onUpdateIntro: (Boolean, Float) -> Unit,
  onUpdateDefaultPhotoDuration: (Long) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val mediaAndVideoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(25)) { uris ->
      if (uris.isNotEmpty()) {
        onAddUris(uris, null)
        onDismiss()
      }
    }

  val videoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(25)) { uris ->
      if (uris.isNotEmpty()) {
        onAddUris(uris, MediaClipType.VIDEO)
        onDismiss()
      }
    }

  val photoSlideshowPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(25)) { uris ->
      if (uris.isNotEmpty()) {
        onAddUris(uris, MediaClipType.PHOTO)
        onDismiss()
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = CrtDeckCharcoal,
    contentColor = TapeLabelCream,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text("Add Media & VHS Tape Intro", style = MaterialTheme.typography.headlineSmall)

      Button(
        onClick = {
          mediaAndVideoPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
          )
        },
        colors = ButtonDefaults.buttonColors(containerColor = AnalogAmber, contentColor = CrtObsidian),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("add_photos_and_videos_button"),
      ) {
        Icon(Icons.Filled.VideoLibrary, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Select Multiple Photos & Videos", fontWeight = FontWeight.Bold)
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = {
            videoPicker.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
          },
          colors = ButtonDefaults.buttonColors(containerColor = CrtElevatedSurface, contentColor = TapeLabelCream),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.weight(1f).height(56.dp).testTag("add_video_file_button"),
        ) {
          Icon(Icons.Filled.Movie, contentDescription = null, tint = PhosphorCyan)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Add Videos")
        }

        Button(
          onClick = {
            photoSlideshowPicker.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          colors = ButtonDefaults.buttonColors(containerColor = CrtElevatedSurface, contentColor = TapeLabelCream),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.weight(1f).height(56.dp).testTag("add_photo_slideshow_button"),
        ) {
          Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = AnalogAmber)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Add Photos")
        }
      }

      Text(
        text = "Selected photos and videos are saved inside this project so they stay after closing the app.",
        style = MaterialTheme.typography.bodySmall,
        color = TapeMutedText,
      )

      Button(
        onClick = {
          onDismiss()
          onOpenCameraRecorder()
        },
        colors = ButtonDefaults.buttonColors(containerColor = VhsCrimson, contentColor = TapeLabelCream),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("add_sheet_camera_button"),
      ) {
        Icon(Icons.Filled.Videocam, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Record Camera as VHS Tape")
      }

      HorizontalDivider(color = TapeSubtleBorder)

      // VHS Tape Coming In Intro Settings
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = CrtElevatedSurface,
        border = BorderStroke(1.dp, TapeSubtleBorder),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("VHS Tape Coming In Intro", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Cassette insert sound + snow static at start",
                style = MaterialTheme.typography.bodyMedium,
                color = TapeMutedText,
              )
            }
            Switch(
              checked = project.tapeIntroEnabled,
              onCheckedChange = { enabled ->
                onUpdateIntro(enabled, if (enabled && project.tapeIntroFadeSec == 0f) 3.0f else project.tapeIntroFadeSec)
              },
              modifier = Modifier.testTag("tape_intro_switch"),
            )
          }

          if (project.tapeIntroEnabled) {
            Text(
              text =
                if (project.tapeIntroFadeSec <= 0.1f) "Start Mode: Immediate (0s fade)"
                else "Fade-In Duration: ${String.format("%.1fs", project.tapeIntroFadeSec)} (2–4s recommended)",
              fontFamily = ShareTechMonoFamily,
              style = MaterialTheme.typography.labelSmall,
              color = PhosphorCyan,
            )
            Slider(
              value = project.tapeIntroFadeSec,
              onValueChange = { onUpdateIntro(true, it) },
              valueRange = 0f..4f,
              colors = SliderDefaults.colors(thumbColor = AnalogAmber, activeTrackColor = AnalogAmber),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(0f to "Immediate", 2.0f to "2.0s", 3.0f to "3.0s", 4.0f to "4.0s").forEach {
                (sec, label) ->
                FilterChip(
                  selected = kotlin.math.abs(project.tapeIntroFadeSec - sec) < 0.25f,
                  onClick = { onUpdateIntro(true, sec) },
                  label = { Text(label) },
                )
              }
            }
          }
        }
      }

      // Default Photo Slide Duration
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = CrtElevatedSurface,
        border = BorderStroke(1.dp, TapeSubtleBorder),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
          Text(
            text = "Default Slideshow Photo Duration: ${String.format("%.1fs", defaultPhotoDurationMs / 1000f)}",
            fontFamily = ShareTechMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = AnalogAmber,
          )
          Slider(
            value = defaultPhotoDurationMs / 1000f,
            onValueChange = { onUpdateDefaultPhotoDuration((it * 1000L).toLong()) },
            valueRange = 1f..10f,
            colors = SliderDefaults.colors(thumbColor = PhosphorCyan, activeTrackColor = PhosphorCyan),
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicAudioSheet(
  project: TapeProject,
  deviceTracks: List<DeviceAudioTrack>,
  onLoadDeviceAudio: () -> Unit,
  onSelectAudioTrack: (Uri, String?) -> Unit,
  onClearAudioTrack: () -> Unit,
  onUpdateVhsAudio: (Boolean, Float) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val audioPermission =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.READ_MEDIA_AUDIO
    } else {
      Manifest.permission.READ_EXTERNAL_STORAGE
    }

  var hasPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, audioPermission) ==
        PackageManager.PERMISSION_GRANTED
    )
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasPermission = granted
      if (granted) onLoadDeviceAudio()
    }

  val filePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        runCatching {
          context.contentResolver.takePersistableUriPermission(
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        }
        onSelectAudioTrack(uri, null)
      }
    }

  LaunchedEffect(Unit) {
    if (hasPermission) {
      onLoadDeviceAudio()
    } else {
      permissionLauncher.launch(audioPermission)
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = CrtDeckCharcoal,
    contentColor = TapeLabelCream,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.MusicNote, contentDescription = null, tint = PhosphorCyan)
          Text("Tape Audio & Music", style = MaterialTheme.typography.headlineSmall)
        }
        if (project.audioTrackUri != null) {
          OutlinedButton(onClick = onClearAudioTrack) { Text("Remove") }
        }
      }

      if (project.audioTrackName != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = PhosphorCyan.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, PhosphorCyan.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PhosphorCyan)
            Text(
              text = "Attached: ${project.audioTrackName}",
              style = MaterialTheme.typography.bodyMedium,
              color = TapeLabelCream,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      // VHS Audio Degradation Toggle & Intensity
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = CrtElevatedSurface,
        border = BorderStroke(1.dp, TapeSubtleBorder),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("VHS Tape Audio Sound", style = MaterialTheme.typography.titleMedium)
              Text(
                "Analog low-pass warmth, wow/flutter & tape hiss",
                style = MaterialTheme.typography.bodyMedium,
                color = TapeMutedText,
              )
            }
            Switch(
              checked = project.vhsAudioEffectEnabled,
              onCheckedChange = { onUpdateVhsAudio(it, project.vhsAudioIntensity) },
            )
          }
          if (project.vhsAudioEffectEnabled) {
            Slider(
              value = project.vhsAudioIntensity,
              onValueChange = { onUpdateVhsAudio(true, it) },
              valueRange = 0f..1f,
              colors = SliderDefaults.colors(thumbColor = AnalogAmber, activeTrackColor = AnalogAmber),
            )
          }
        }
      }

      Button(
        onClick = { filePickerLauncher.launch(arrayOf("audio/*")) },
        colors = ButtonDefaults.buttonColors(containerColor = AnalogAmber, contentColor = CrtObsidian),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_audio_file_button"),
      ) {
        Icon(Icons.Filled.FolderOpen, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Pick Audio File (.mp3, .m4a, .wav, .flac)")
      }

      if (!hasPermission) {
        OutlinedButton(
          onClick = { permissionLauncher.launch(audioPermission) },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text("Allow Device Audio Scan")
        }
      } else {
        Text(
          text = "DEVICE AUDIO FILES (${deviceTracks.size})",
          fontFamily = ShareTechMonoFamily,
          style = MaterialTheme.typography.labelSmall,
          color = TapeMutedText,
        )
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (deviceTracks.isEmpty()) {
            item {
              Text(
                text = "No indexed tracks found yet. Use the file picker button above to select any .mp3, .m4a, or .wav on your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = TapeMutedText,
                modifier = Modifier.padding(vertical = 12.dp),
              )
            }
          } else {
            items(deviceTracks, key = { it.uriString }) { track ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = CrtElevatedSurface,
                modifier =
                  Modifier.fillMaxWidth().clickable {
                    onSelectAudioTrack(Uri.parse(track.uriString), track.title)
                  },
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(Icons.Filled.AudioFile, contentDescription = null, tint = AnalogAmber)
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      track.title,
                      style = MaterialTheme.typography.bodyLarge,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      "${track.artist} • ${track.extension}",
                      style = MaterialTheme.typography.bodyMedium,
                      color = TapeMutedText,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextOverlaySheet(
  project: TapeProject,
  customFonts: List<FontOption>,
  onUpsertText: (TextOverlayItem) -> Unit,
  onRemoveText: (String) -> Unit,
  onImportCustomFont: (Uri) -> FontOption?,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var editingId by remember { mutableStateOf<String?>(null) }
  var textInput by remember { mutableStateOf("REC 1994") }
  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedFont by remember { mutableStateOf(VhsFontResolver.builtInFonts.first()) }
  var fontSize by remember { mutableFloatStateOf(38f) }
  var posX by remember { mutableFloatStateOf(0.5f) }
  var posY by remember { mutableFloatStateOf(0.82f) }
  var rotationDeg by remember { mutableFloatStateOf(0f) }
  var selectedColor by remember { mutableIntStateOf(0xFFF3EFE6.toInt()) }

  val fontPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        onImportCustomFont(uri)?.let { imported ->
          selectedFont = imported
          selectedTab = 2
        }
      }
    }

  val fontList =
    when (selectedTab) {
      0 -> VhsFontResolver.builtInFonts
      1 -> VhsFontResolver.systemFonts
      else -> customFonts
    }

  val colorSwatches =
    listOf(
      0xFFF3EFE6.toInt(),
      0xFFFF9E2C.toInt(),
      0xFF3CE8D9.toInt(),
      0xFFFF3B6B.toInt(),
      0xFFFFEE58.toInt(),
      0xFF69F0AE.toInt(),
    )

  fun loadForEditing(item: TextOverlayItem) {
    editingId = item.id
    textInput = item.text
    selectedTab =
      when (item.fontSource) {
        FontSourceType.BUILT_IN -> 0
        FontSourceType.SYSTEM -> 1
        FontSourceType.CUSTOM_FILE -> 2
      }
    selectedFont = FontOption(item.fontSource, item.fontKey, item.fontDisplayName)
    fontSize = item.fontSizeSp
    posX = item.xFraction
    posY = item.yFraction
    rotationDeg = item.rotationDegrees
    selectedColor = item.colorArgb
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = CrtDeckCharcoal,
    contentColor = TapeLabelCream,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          if (editingId != null) "Edit Tape Text & Font" else "Add Tape Text (Moves With Video)",
          style = MaterialTheme.typography.headlineSmall,
          modifier = Modifier.weight(1f),
        )
        if (editingId != null) {
          OutlinedButton(
            onClick = {
              editingId = null
              textInput = "REC 1994"
              selectedTab = 0
              selectedFont = VhsFontResolver.builtInFonts.first()
              fontSize = 38f
              posX = 0.5f
              posY = 0.82f
              rotationDeg = 0f
              selectedColor = 0xFFF3EFE6.toInt()
            }
          ) {
            Text("New")
          }
        }
      }

      OutlinedTextField(
        value = textInput,
        onValueChange = { textInput = it },
        label = { Text("Text on VHS Tape") },
        modifier = Modifier.fillMaxWidth().testTag("text_overlay_input"),
      )

      TabRow(selectedTabIndex = selectedTab, containerColor = CrtElevatedSurface) {
        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Built-in") })
        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("System") })
        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Custom") })
      }

      if (selectedTab == 2) {
        OutlinedButton(
          onClick = { fontPicker.launch(arrayOf("*/*")) },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("import_custom_font_button"),
        ) {
          Icon(Icons.Filled.UploadFile, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Import .ttf / .otf Font File")
        }
      }

      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(fontList, key = { "${it.sourceType}_${it.key}" }) { option ->
          val fontFam =
            remember(option) {
              VhsFontResolver.resolveComposeFontFamily(context, option.sourceType, option.key)
            }
          FilterChip(
            selected = selectedFont.key == option.key && selectedFont.sourceType == option.sourceType,
            onClick = { selectedFont = option },
            label = { Text(option.displayName, fontFamily = fontFam) },
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        colorSwatches.forEach { argb ->
          val isSel = selectedColor == argb
          Box(
            modifier =
              Modifier.size(34.dp)
                .clip(CircleShape)
                .background(Color(argb))
                .border(if (isSel) 3.dp else 1.dp, if (isSel) PhosphorCyan else TapeSubtleBorder, CircleShape)
                .clickable { selectedColor = argb }
          )
        }
      }

      LabeledSlider("Text Size", "${fontSize.toInt()}sp", fontSize, 18f..72f) { fontSize = it }
      LabeledSlider("Horizontal Position", "${(posX * 100).toInt()}%", posX, 0.1f..0.9f) { posX = it }
      LabeledSlider("Vertical Position", "${(posY * 100).toInt()}%", posY, 0.1f..0.9f) { posY = it }
      LabeledSlider("Rotation", "${rotationDeg.toInt()}°", rotationDeg, -180f..180f) { rotationDeg = it }

      Button(
        onClick = {
          if (textInput.isNotBlank()) {
            val existing = editingId?.let { id -> project.textOverlays.firstOrNull { it.id == id } }
            val next =
              existing?.copy(
                text = textInput,
                fontSource = selectedFont.sourceType,
                fontKey = selectedFont.key,
                fontDisplayName = selectedFont.displayName,
                xFraction = posX,
                yFraction = posY,
                fontSizeSp = fontSize,
                colorArgb = selectedColor,
                rotationDegrees = rotationDeg,
              )
                ?: TextOverlayItem(
                  text = textInput,
                  fontSource = selectedFont.sourceType,
                  fontKey = selectedFont.key,
                  fontDisplayName = selectedFont.displayName,
                  xFraction = posX,
                  yFraction = posY,
                  fontSizeSp = fontSize,
                  colorArgb = selectedColor,
                  rotationDegrees = rotationDeg,
                )
            onUpsertText(next)
            editingId = null
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = AnalogAmber, contentColor = CrtObsidian),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_text_overlay_button"),
      ) {
        Text(if (editingId != null) "Update Tape Title" else "Bake Text Onto VHS Tape")
      }

      if (project.textOverlays.isNotEmpty()) {
        HorizontalDivider(color = TapeSubtleBorder)
        Text("Active Tape Titles (Tap to edit)", style = MaterialTheme.typography.titleSmall, color = PhosphorCyan)
        project.textOverlays.forEach { item ->
          val isEditing = item.id == editingId
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = CrtElevatedSurface,
            border = BorderStroke(1.dp, if (isEditing) PhosphorCyan else TapeSubtleBorder),
            modifier =
              Modifier.fillMaxWidth()
                .clickable { loadForEditing(item) }
                .testTag("text_title_item_${item.id}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(item.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.fontDisplayName, style = MaterialTheme.typography.bodyMedium, color = TapeMutedText)
              }
              IconButton(onClick = { loadForEditing(item) }) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit text and font", tint = AnalogAmber)
              }
              IconButton(
                onClick = {
                  if (editingId == item.id) editingId = null
                  onRemoveText(item.id)
                }
              ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove text", tint = VhsCrimson)
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalogSignalSheet(
  project: TapeProject,
  onUpdateSignal: (Float, Float, Float, Float, Float) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = CrtDeckCharcoal,
    contentColor = TapeLabelCream,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("VHS Analog Signal Tuning", style = MaterialTheme.typography.headlineSmall)
      Text(
        "Chromatic aberration dynamically shifts with left-to-right tape movement.",
        style = MaterialTheme.typography.bodyMedium,
        color = TapeMutedText,
      )
      LabeledSlider(
        "Chromatic Aberration",
        "${(project.chromaticAberration * 100).toInt()}%",
        project.chromaticAberration,
        0f..1f,
      ) {
        onUpdateSignal(
          it,
          project.horizontalMotion,
          project.scanlineIntensity,
          project.horizontalSharpness,
          project.trackingNoise,
        )
      }
      LabeledSlider(
        "Left-to-Right Tape Motion",
        "${(project.horizontalMotion * 100).toInt()}%",
        project.horizontalMotion,
        0f..1f,
      ) {
        onUpdateSignal(
          project.chromaticAberration,
          it,
          project.scanlineIntensity,
          project.horizontalSharpness,
          project.trackingNoise,
        )
      }
      LabeledSlider(
        "Scanlines",
        "${(project.scanlineIntensity * 100).toInt()}%",
        project.scanlineIntensity,
        0f..1f,
      ) {
        onUpdateSignal(
          project.chromaticAberration,
          project.horizontalMotion,
          it,
          project.horizontalSharpness,
          project.trackingNoise,
        )
      }
      LabeledSlider(
        "Horizontal Detail (S-VHS Sharpness)",
        "${(project.horizontalSharpness * 100).toInt()}%",
        project.horizontalSharpness,
        0f..1f,
      ) {
        onUpdateSignal(
          project.chromaticAberration,
          project.horizontalMotion,
          project.scanlineIntensity,
          it,
          project.trackingNoise,
        )
      }
      LabeledSlider(
        "Tracking Head Noise",
        "${(project.trackingNoise * 100).toInt()}%",
        project.trackingNoise,
        0f..1f,
      ) {
        onUpdateSignal(
          project.chromaticAberration,
          project.horizontalMotion,
          project.scanlineIntensity,
          project.horizontalSharpness,
          it,
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenerationLossSheet(
  project: TapeProject,
  onUpdateGenLoss: (GenerationLossConfig) -> Unit,
  onPreviewGenLoss: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val gl = project.generationLoss
  val maxStartSec = (project.totalDurationMs() / 1000f).coerceAtLeast(5f)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = CrtDeckCharcoal,
    contentColor = TapeLabelCream,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("VHS Generation Loss", style = MaterialTheme.typography.headlineSmall)
          Text(
            "Degrades color, audio, and picture static over a chosen duration.",
            style = MaterialTheme.typography.bodyMedium,
            color = TapeMutedText,
          )
        }
        Switch(
          checked = gl.enabled,
          onCheckedChange = { onUpdateGenLoss(gl.copy(enabled = it)) },
          modifier = Modifier.testTag("gen_loss_switch"),
        )
      }

      LabeledSlider(
        "Start Time",
        String.format("%.1fs", gl.startMs / 1000f),
        (gl.startMs / 1000f).coerceIn(0f, maxStartSec),
        0f..maxStartSec,
      ) {
        onUpdateGenLoss(gl.copy(startMs = (it * 1000L).toLong()))
      }

      LabeledSlider(
        "Duration",
        String.format("%.1fs", gl.durationMs / 1000f),
        (gl.durationMs / 1000f).coerceIn(0.5f, 20f),
        0.5f..20f,
      ) {
        onUpdateGenLoss(gl.copy(durationMs = (it * 1000L).toLong()))
      }

      LabeledSlider(
        "Overall Intensity",
        "${(gl.intensity * 100).toInt()}%",
        gl.intensity,
        0f..1f,
      ) {
        onUpdateGenLoss(gl.copy(intensity = it))
      }

      LabeledSlider(
        "Color Loss",
        "${(gl.colorLoss * 100).toInt()}%",
        gl.colorLoss,
        0f..1f,
      ) {
        onUpdateGenLoss(gl.copy(colorLoss = it))
      }

      LabeledSlider(
        "Audio Loss & Dropouts",
        "${(gl.audioLoss * 100).toInt()}%",
        gl.audioLoss,
        0f..1f,
      ) {
        onUpdateGenLoss(gl.copy(audioLoss = it))
      }

      LabeledSlider(
        "Video Static",
        "${(gl.staticLevel * 100).toInt()}%",
        gl.staticLevel,
        0f..1f,
      ) {
        onUpdateGenLoss(gl.copy(staticLevel = it))
      }

      if (gl.enabled) {
        Text(
          text = "Generation Loss is baked into the processed MP4 in DCIM/VHS Recordings. Toggle preview below to inspect it before processing.",
          style = MaterialTheme.typography.bodySmall,
          color = TapeMutedText,
        )
        Button(
          onClick = {
            onPreviewGenLoss()
            onDismiss()
          },
          colors = ButtonDefaults.buttonColors(containerColor = VhsCrimson, contentColor = TapeLabelCream),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("preview_gen_loss_button"),
        ) {
          Text("Preview Generation Loss on Monitor", fontWeight = FontWeight.Bold)
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProcessExportSheet(
  project: TapeProject,
  exportState: ExportState,
  onUpdateExportSettings: (VhsResolution, Float, Boolean) -> Unit,
  onUpdateAspectRatio: (VhsAspectRatio, Float, Float) -> Unit,
  onOpenAspectRatioSheet: () -> Unit,
  onStartExport: () -> Unit,
  onCancelExport: () -> Unit,
  onPreviewProcessedVideo: (Uri) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val resolutions = project.formatPreset.supportedResolutions()
  val maxFps = project.formatPreset.maxFps
  val (outW, outH) = project.outputDimensions()

  ModalBottomSheet(
    onDismissRequest = {
      if (exportState !is ExportState.Exporting) onDismiss()
    },
    sheetState = sheetState,
    containerColor = CrtDeckCharcoal,
    contentColor = TapeLabelCream,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Process VHS MP4", style = MaterialTheme.typography.headlineSmall)
      Text(
        text = "Output: /storage/emulated/0/DCIM/VHS Recordings/${project.sanitizedFileName()}.mp4",
        fontFamily = ShareTechMonoFamily,
        style = MaterialTheme.typography.labelSmall,
        color = PhosphorCyan,
      )
      Text(
        text = "Frame Size: ${outW}×${outH} px (${project.aspectRatioLabel()})",
        fontFamily = ShareTechMonoFamily,
        style = MaterialTheme.typography.labelSmall,
        color = AnalogAmber,
      )

      // Aspect Ratio Selector
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Aspect Ratio", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = onOpenAspectRatioSheet) {
          Icon(Icons.Filled.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Custom W:H")
        }
      }
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        VhsAspectRatio.entries.forEach { ratio ->
          FilterChip(
            selected = project.aspectRatio == ratio,
            onClick = {
              if (ratio == VhsAspectRatio.CUSTOM) {
                onUpdateAspectRatio(ratio, project.customAspectWidth, project.customAspectHeight)
                onOpenAspectRatioSheet()
              } else {
                onUpdateAspectRatio(ratio, project.customAspectWidth, project.customAspectHeight)
              }
            },
            label = {
              Text(
                if (ratio == VhsAspectRatio.CUSTOM && project.aspectRatio == VhsAspectRatio.CUSTOM) {
                  "Custom (${project.aspectRatioLabel()})"
                } else {
                  ratio.label
                }
              )
            },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = PhosphorCyan,
                selectedLabelColor = CrtObsidian,
              ),
          )
        }
      }

      // Resolution / Quality Selector
      Text("Quality (${project.formatPreset.title})", style = MaterialTheme.typography.titleMedium)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        resolutions.forEach { res ->
          FilterChip(
            selected = project.exportResolution == res,
            onClick = { onUpdateExportSettings(res, project.exportFps, project.deinterlaceForYouTube) },
            label = { Text(res.label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = AnalogAmber,
                selectedLabelColor = CrtObsidian,
              ),
          )
        }
      }

      // FPS Selector bounded by project type (Japan 25, NTSC 29.97, 59.97i, D-VHS 59.94, Hollywood 23.976)
      Text(
        text = "Frame Rate: ${formatFps(project.exportFps)} FPS (Max ${formatFps(maxFps)})",
        fontFamily = ShareTechMonoFamily,
        style = MaterialTheme.typography.labelSmall,
        color = AnalogAmber,
      )
      Slider(
        value = project.exportFps.coerceIn(0f, maxFps),
        onValueChange = { onUpdateExportSettings(project.exportResolution, (it * 100f).roundToInt() / 100f, project.deinterlaceForYouTube) },
        valueRange = 0f..maxFps,
        colors = SliderDefaults.colors(thumbColor = PhosphorCyan, activeTrackColor = PhosphorCyan),
      )
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        project.formatPreset.fpsPresets.forEach { presetFps ->
          val label =
            when (presetFps) {
              23.976f -> "23.976 (24p)"
              25f -> "25 (Japan/PAL)"
              29.97f -> "29.97"
              59.94f -> "59.94 (D-VHS)"
              59.97f -> "59.97 (Interlaced)"
              else -> "${formatFps(presetFps)}"
            }
          FilterChip(
            selected = kotlin.math.abs(project.exportFps - presetFps) < 0.05f,
            onClick = {
              onUpdateExportSettings(project.exportResolution, presetFps, project.deinterlaceForYouTube)
            },
            label = { Text(label) },
          )
        }
      }

      // Interlace vs YouTube Proper Deinterlace
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = CrtElevatedSurface,
        border = BorderStroke(1.dp, if (project.deinterlaceForYouTube) VhsCrimson else TapeSubtleBorder),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Interlaced Lines / Deinterlace", style = MaterialTheme.typography.titleMedium)
              Text(
                if (project.deinterlaceForYouTube) "Properly Deinterlaced for YouTube"
                else "Interlaced Tape Scan Fields Active",
                style = MaterialTheme.typography.bodyMedium,
                color = if (project.deinterlaceForYouTube) PhosphorCyan else TapeMutedText,
              )
            }
            Switch(
              checked = project.deinterlaceForYouTube,
              onCheckedChange = { onUpdateExportSettings(project.exportResolution, project.exportFps, it) },
            )
          }
          Button(
            onClick = {
              onUpdateExportSettings(project.exportResolution, project.exportFps, true)
            },
            colors =
              ButtonDefaults.buttonColors(
                containerColor = if (project.deinterlaceForYouTube) VhsCrimson else CrtDeckCharcoal,
                contentColor = TapeLabelCream,
              ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("youtube_deinterlace_button"),
          ) {
            Icon(Icons.Filled.SmartDisplay, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              if (project.deinterlaceForYouTube) "YouTube Ready: Deinterlace Enabled"
              else "Prepare for YouTube (Deinterlace Properly)"
            )
          }
        }
      }

      when (exportState) {
        is ExportState.Idle -> {
          Button(
            onClick = onStartExport,
            colors = ButtonDefaults.buttonColors(containerColor = AnalogAmber, contentColor = CrtObsidian),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("start_processing_mp4_button"),
          ) {
            Text("Start Processing MP4", fontWeight = FontWeight.Bold)
          }
        }
        is ExportState.Exporting -> {
          Surface(shape = RoundedCornerShape(14.dp), color = CrtElevatedSurface) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(exportState.stageLabel, style = MaterialTheme.typography.titleMedium)
              LinearProgressIndicator(
                progress = { exportState.progressPercent / 100f },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = PhosphorCyan,
                trackColor = CrtObsidian,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("${exportState.progressPercent}%", fontFamily = ShareTechMonoFamily, color = AnalogAmber)
                OutlinedButton(onClick = onCancelExport) { Text("Cancel") }
              }
            }
          }
        }
        is ExportState.Success -> {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = PhosphorCyan.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, PhosphorCyan),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text("VHS Tape Saved!", style = MaterialTheme.typography.titleMedium, color = PhosphorCyan)
              Text("Saved to ${exportState.displayPath}", style = MaterialTheme.typography.bodyMedium)
              Button(
                onClick = { onPreviewProcessedVideo(exportState.outputUri) },
                colors = ButtonDefaults.buttonColors(containerColor = AnalogAmber, contentColor = CrtObsidian),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("preview_processed_export_button"),
              ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Preview Processed Tape", fontWeight = FontWeight.Bold)
              }
              OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Done")
              }
            }
          }
        }
        is ExportState.Error -> {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = VhsCrimson.copy(alpha = 0.18f),
            border = BorderStroke(1.dp, VhsCrimson),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text("Export Failed", style = MaterialTheme.typography.titleMedium, color = VhsCrimson)
              Text(exportState.message, style = MaterialTheme.typography.bodyMedium)
              Button(onClick = onStartExport, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Retry Processing")
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EffectsStudioSheet(
  project: TapeProject,
  playheadMs: Long,
  onUpsertEffect: (VhsEffectLayer) -> Unit,
  onRemoveEffect: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val totalSec = (project.totalDurationMs() / 1000f).coerceAtLeast(5f)

  var selectedType by remember { mutableStateOf(VhsEffectType.CHROMATIC) }
  var startSec by remember(playheadMs) { mutableFloatStateOf((playheadMs / 1000f).coerceIn(0f, totalSec)) }
  var durationSec by remember { mutableFloatStateOf(4.0f) }
  var intensity by remember { mutableFloatStateOf(0.80f) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = CrtDeckCharcoal,
    contentColor = TapeLabelCream,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("VHS Effects Studio", style = MaterialTheme.typography.headlineSmall)
      Text(
        "Pick an effect, set how many seconds it lasts, and tune its intensity.",
        style = MaterialTheme.typography.bodyMedium,
        color = TapeMutedText,
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        VhsEffectType.entries.forEach { fxType ->
          FilterChip(
            selected = selectedType == fxType,
            onClick = { selectedType = fxType },
            label = { Text(fxType.title) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = AnalogAmber,
                selectedLabelColor = CrtObsidian,
              ),
            modifier = Modifier.testTag("effect_chip_${fxType.name.lowercase()}"),
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = CrtElevatedSurface,
        border = BorderStroke(1.dp, TapeSubtleBorder),
      ) {
        Text(
          text =
            if (selectedType == VhsEffectType.CCTV && project.exportResolution.height >= 2160)
              "CCTV (4K Mode): Graystyle security feed at 4x lower quality."
            else selectedType.description,
          style = MaterialTheme.typography.bodyMedium,
          color = PhosphorCyan,
          modifier = Modifier.fillMaxWidth().padding(12.dp),
        )
      }

      LabeledSlider(
        "Start Time",
        String.format("%.1fs", startSec),
        startSec,
        0f..totalSec,
      ) { startSec = it }

      LabeledSlider(
        "Effect Duration (Seconds)",
        String.format("%.1fs", durationSec),
        durationSec,
        0.5f..30f,
      ) { durationSec = it }

      LabeledSlider(
        "Effect Intensity",
        "${(intensity * 100).toInt()}%",
        intensity,
        0.05f..1f,
      ) { intensity = it }

      Button(
        onClick = {
          onUpsertEffect(
            VhsEffectLayer(
              type = selectedType,
              startMs = (startSec * 1000L).toLong(),
              durationMs = (durationSec * 1000L).toLong(),
              intensity = intensity,
            )
          )
        },
        colors = ButtonDefaults.buttonColors(containerColor = AnalogAmber, contentColor = CrtObsidian),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_effect_button"),
      ) {
        Text("Add ${selectedType.title} Effect")
      }

      if (project.effects.isNotEmpty()) {
        HorizontalDivider(color = TapeSubtleBorder)
        Text("Active Tape Effects", style = MaterialTheme.typography.titleSmall, color = PhosphorCyan)
        project.effects.forEach { fx ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = CrtElevatedSurface,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(fx.type.title, style = MaterialTheme.typography.titleMedium)
                Text(
                  "${String.format("%.1fs", fx.startMs / 1000f)} • ${String.format("%.1fs", fx.durationMs / 1000f)} long • ${(fx.intensity * 100).toInt()}%",
                  fontFamily = ShareTechMonoFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = TapeMutedText,
                )
              }
              IconButton(onClick = { onRemoveEffect(fx.id) }) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove effect", tint = VhsCrimson)
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StickersStudioSheet(
  project: TapeProject,
  playheadMs: Long,
  onUpsertSticker: (VhsStickerItem) -> Unit,
  onRemoveSticker: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val totalSec = (project.totalDurationMs() / 1000f).coerceAtLeast(5f)

  var selectedSticker by remember { mutableStateOf(VhsStickerType.SMILEY_CRT) }
  var startSec by remember(playheadMs) { mutableFloatStateOf((playheadMs / 1000f).coerceIn(0f, totalSec)) }
  var durationSec by remember { mutableFloatStateOf(6.0f) }
  var posX by remember { mutableFloatStateOf(0.24f) }
  var posY by remember { mutableFloatStateOf(0.22f) }
  var scale by remember { mutableFloatStateOf(1.0f) }
  var rotationDeg by remember { mutableFloatStateOf(0f) }
  var intensity by remember { mutableFloatStateOf(0.95f) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = CrtDeckCharcoal,
    contentColor = TapeLabelCream,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("VHS Stickers", style = MaterialTheme.typography.headlineSmall)
      Text(
        "Stickers move with the VHS tape and respond to VHS intensity and Effects.",
        style = MaterialTheme.typography.bodyMedium,
        color = TapeMutedText,
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        VhsStickerType.entries.forEach { stType ->
          FilterChip(
            selected = selectedSticker == stType,
            onClick = { selectedSticker = stType },
            label = { Text(stType.title) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = PhosphorCyan,
                selectedLabelColor = CrtObsidian,
              ),
            modifier = Modifier.testTag("sticker_chip_${stType.name.lowercase()}"),
          )
        }
      }

      LabeledSlider("Start Time", String.format("%.1fs", startSec), startSec, 0f..totalSec) {
        startSec = it
      }
      LabeledSlider("Duration (Seconds)", String.format("%.1fs", durationSec), durationSec, 0.5f..30f) {
        durationSec = it
      }
      LabeledSlider("Horizontal Position", "${(posX * 100).toInt()}%", posX, 0.1f..0.9f) {
        posX = it
      }
      LabeledSlider("Vertical Position", "${(posY * 100).toInt()}%", posY, 0.1f..0.9f) {
        posY = it
      }
      LabeledSlider("Sticker Size", "${(scale * 100).toInt()}%", scale, 0.5f..2.0f) {
        scale = it
      }
      LabeledSlider("Rotation", "${rotationDeg.toInt()}°", rotationDeg, -180f..180f) {
        rotationDeg = it
      }
      LabeledSlider("Sticker Intensity", "${(intensity * 100).toInt()}%", intensity, 0.15f..1f) {
        intensity = it
      }

      Button(
        onClick = {
          onUpsertSticker(
            VhsStickerItem(
              type = selectedSticker,
              xFraction = posX,
              yFraction = posY,
              scale = scale,
              rotationDegrees = rotationDeg,
              intensity = intensity,
              startMs = (startSec * 1000L).toLong(),
              durationMs = (durationSec * 1000L).toLong(),
            )
          )
        },
        colors = ButtonDefaults.buttonColors(containerColor = PhosphorCyan, contentColor = CrtObsidian),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_sticker_button"),
      ) {
        Text("Add ${selectedSticker.title} Sticker")
      }

      if (project.stickers.isNotEmpty()) {
        HorizontalDivider(color = TapeSubtleBorder)
        Text("Active Tape Stickers", style = MaterialTheme.typography.titleSmall, color = AnalogAmber)
        project.stickers.forEach { st ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = CrtElevatedSurface,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(st.type.title, style = MaterialTheme.typography.titleMedium)
                Text(
                  "${String.format("%.1fs", st.startMs / 1000f)} • ${String.format("%.1fs", st.durationMs / 1000f)} • ${(st.intensity * 100).toInt()}%",
                  fontFamily = ShareTechMonoFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = TapeMutedText,
                )
              }
              IconButton(onClick = { onRemoveSticker(st.id) }) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove sticker", tint = VhsCrimson)
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AspectRatioSheet(
  project: TapeProject,
  onUpdateAspectRatio: (VhsAspectRatio, Float, Float) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var customWidthText by remember(project.customAspectWidth) {
    mutableStateOf(
      if (kotlin.math.abs(project.customAspectWidth - project.customAspectWidth.toInt()) < 0.05f)
        project.customAspectWidth.toInt().toString()
      else String.format("%.1f", project.customAspectWidth)
    )
  }
  var customHeightText by remember(project.customAspectHeight) {
    mutableStateOf(
      if (kotlin.math.abs(project.customAspectHeight - project.customAspectHeight.toInt()) < 0.05f)
        project.customAspectHeight.toInt().toString()
      else String.format("%.1f", project.customAspectHeight)
    )
  }
  val (outW, outH) = project.outputDimensions()

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = CrtDeckCharcoal,
    contentColor = TapeLabelCream,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Video Aspect Ratio", style = MaterialTheme.typography.headlineSmall)
          Text(
            text = "Applies to both CRT preview and exported MP4 (${outW}×${outH} px)",
            style = MaterialTheme.typography.bodyMedium,
            color = PhosphorCyan,
          )
        }
        OutlinedButton(
          onClick = {
            when (project.aspectRatio) {
              VhsAspectRatio.RATIO_16_9 ->
                onUpdateAspectRatio(
                  VhsAspectRatio.RATIO_9_16,
                  project.customAspectWidth,
                  project.customAspectHeight,
                )
              VhsAspectRatio.RATIO_9_16 ->
                onUpdateAspectRatio(
                  VhsAspectRatio.RATIO_16_9,
                  project.customAspectWidth,
                  project.customAspectHeight,
                )
              VhsAspectRatio.RATIO_4_3 ->
                onUpdateAspectRatio(
                  VhsAspectRatio.RATIO_3_4,
                  project.customAspectWidth,
                  project.customAspectHeight,
                )
              VhsAspectRatio.RATIO_3_4 ->
                onUpdateAspectRatio(
                  VhsAspectRatio.RATIO_4_3,
                  project.customAspectWidth,
                  project.customAspectHeight,
                )
              VhsAspectRatio.RATIO_4_5 ->
                onUpdateAspectRatio(VhsAspectRatio.CUSTOM, 5f, 4f)
              VhsAspectRatio.RATIO_21_9 ->
                onUpdateAspectRatio(VhsAspectRatio.CUSTOM, 9f, 21f)
              VhsAspectRatio.RATIO_1_1 ->
                onUpdateAspectRatio(
                  VhsAspectRatio.RATIO_1_1,
                  project.customAspectWidth,
                  project.customAspectHeight,
                )
              VhsAspectRatio.CUSTOM ->
                onUpdateAspectRatio(
                  VhsAspectRatio.CUSTOM,
                  project.customAspectHeight,
                  project.customAspectWidth,
                )
            }
          },
          modifier = Modifier.testTag("swap_aspect_button"),
        ) {
          Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap orientation")
          Spacer(modifier = Modifier.width(6.dp))
          Text("Flip")
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        VhsAspectRatio.entries.forEach { ratio ->
          FilterChip(
            selected = project.aspectRatio == ratio,
            onClick = {
              onUpdateAspectRatio(ratio, project.customAspectWidth, project.customAspectHeight)
            },
            label = { Text(ratio.label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = AnalogAmber,
                selectedLabelColor = CrtObsidian,
              ),
            modifier = Modifier.testTag("aspect_chip_${ratio.name.lowercase()}"),
          )
        }
      }

      // Custom Any-Ratio Builder
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = CrtElevatedSurface,
        border =
          BorderStroke(
            1.dp,
            if (project.aspectRatio == VhsAspectRatio.CUSTOM) PhosphorCyan else TapeSubtleBorder,
          ),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Custom Ratio (Any W : H)",
            style = MaterialTheme.typography.titleMedium,
            color = if (project.aspectRatio == VhsAspectRatio.CUSTOM) PhosphorCyan else TapeLabelCream,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = customWidthText,
              onValueChange = { raw ->
                customWidthText = raw
                val parsedW = raw.toFloatOrNull()
                if (parsedW != null && parsedW > 0f) {
                  onUpdateAspectRatio(
                    VhsAspectRatio.CUSTOM,
                    parsedW.coerceIn(1f, 100f),
                    project.customAspectHeight,
                  )
                }
              },
              label = { Text("Width") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f).testTag("custom_aspect_width_input"),
            )
            Text(":", style = MaterialTheme.typography.titleLarge, color = AnalogAmber)
            OutlinedTextField(
              value = customHeightText,
              onValueChange = { raw ->
                customHeightText = raw
                val parsedH = raw.toFloatOrNull()
                if (parsedH != null && parsedH > 0f) {
                  onUpdateAspectRatio(
                    VhsAspectRatio.CUSTOM,
                    project.customAspectWidth,
                    parsedH.coerceIn(1f, 100f),
                  )
                }
              },
              label = { Text("Height") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f).testTag("custom_aspect_height_input"),
            )
          }

          LabeledSlider(
            "Custom Width Part",
            customWidthText,
            project.customAspectWidth,
            1f..32f,
          ) { nextW ->
            val rounded = (nextW * 10f).roundToInt() / 10f
            onUpdateAspectRatio(VhsAspectRatio.CUSTOM, rounded, project.customAspectHeight)
          }
          LabeledSlider(
            "Custom Height Part",
            customHeightText,
            project.customAspectHeight,
            1f..32f,
          ) { nextH ->
            val rounded = (nextH * 10f).roundToInt() / 10f
            onUpdateAspectRatio(VhsAspectRatio.CUSTOM, project.customAspectWidth, rounded)
          }
        }
      }

      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(containerColor = AnalogAmber, contentColor = CrtObsidian),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("aspect_ratio_done_button"),
      ) {
        Text("Apply ${project.aspectRatioLabel()} (${outW}×${outH} px)", fontWeight = FontWeight.Bold)
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@Composable
private fun LabeledSlider(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = MaterialTheme.typography.bodyMedium, color = TapeLabelCream)
      Text(valueText, fontFamily = ShareTechMonoFamily, style = MaterialTheme.typography.labelSmall, color = PhosphorCyan)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      colors = SliderDefaults.colors(thumbColor = AnalogAmber, activeTrackColor = AnalogAmber),
    )
  }
}

private fun formatFps(fps: Float): String =
  if (fps == fps.toInt().toFloat()) fps.toInt().toString() else String.format("%.3f", fps).trimEnd('0').trimEnd('.')
