package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Size
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.media.Camera1SessionController
import com.example.media.Camera2SessionController
import com.example.media.CameraApiMode
import com.example.media.CameraCapabilityInspector
import com.example.media.CameraCaptureQuality
import com.example.media.FallbackSurfaceVideoRecorder
import com.example.media.QualityAvailability
import com.example.model.VhsFormatPreset
import com.example.ui.theme.AnalogAmber
import com.example.ui.theme.CrtDeckCharcoal
import com.example.ui.theme.CrtObsidian
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.ShareTechMonoFamily
import com.example.ui.theme.TapeLabelCream
import com.example.ui.theme.TapeMutedText
import com.example.ui.theme.TapeSubtleBorder
import com.example.ui.theme.VhsCrimson
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.delay

@OptIn(ExperimentalCamera2Interop::class)
@Composable
fun CameraVhsScreen(
  initialPreset: VhsFormatPreset,
  onVideoRecorded: (Uri, VhsFormatPreset) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = rememberCoroutineScope()

  var selectedPreset by remember { mutableStateOf(initialPreset) }
  var apiMode by remember { mutableStateOf(CameraApiMode.CAMERA_X) }
  var selectedQuality by remember {
    mutableStateOf(defaultCaptureQualityForPreset(initialPreset))
  }
  var useFrontCamera by remember { mutableStateOf(false) }
  var isRecording by remember { mutableStateOf(false) }
  var isStartingRecording by remember { mutableStateOf(false) }
  var elapsedSec by remember { mutableLongStateOf(0L) }
  var statusMessage by remember { mutableStateOf<String?>(null) }

  var apiDropdownExpanded by remember { mutableStateOf(false) }
  var qualityDropdownExpanded by remember { mutableStateOf(false) }
  var camera1DiscoveredSizes by remember { mutableStateOf<List<Size>?>(null) }

  var hasPermissions by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
          PackageManager.PERMISSION_GRANTED
    )
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      result ->
      hasPermissions =
        (result[Manifest.permission.CAMERA] == true) &&
          (result[Manifest.permission.RECORD_AUDIO] == true)
    }

  LaunchedEffect(Unit) {
    if (!hasPermissions) {
      permissionLauncher.launch(
        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
      )
    }
  }

  LaunchedEffect(isRecording) {
    if (isRecording) {
      elapsedSec = 0L
      while (isRecording) {
        delay(1000L)
        elapsedSec++
      }
    }
  }

  val qualityAvailabilities =
    remember(apiMode, useFrontCamera, hasPermissions, camera1DiscoveredSizes) {
      CameraCapabilityInspector.inspectQualities(
        context = context,
        apiMode = apiMode,
        useFrontCamera = useFrontCamera,
        camera1SizesOverride =
          if (apiMode == CameraApiMode.CAMERA_1) camera1DiscoveredSizes else null,
      )
    }

  // Ensure selectedQuality stays on an available option when switching API or camera lens
  LaunchedEffect(qualityAvailabilities) {
    val currentAvail = qualityAvailabilities.firstOrNull { it.quality == selectedQuality }
    if (currentAvail != null && !currentAvail.isAvailable) {
      val fallbackAvail =
        qualityAvailabilities
          .filter { it.isAvailable }
          .minByOrNull { abs(it.quality.targetHeight - selectedQuality.targetHeight) }
      if (fallbackAvail != null) {
        selectedQuality = fallbackAvail.quality
      }
    }
  }

  val activeQualityInfo =
    remember(qualityAvailabilities, selectedQuality) {
      qualityAvailabilities.firstOrNull { it.quality == selectedQuality }
        ?: QualityAvailability(
          quality = selectedQuality,
          isAvailable = false,
          resolvedWidth = selectedQuality.targetWidth,
          resolvedHeight = selectedQuality.targetHeight,
        )
    }

  var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
  var activeRecording by remember { mutableStateOf<Recording?>(null) }
  val fallbackRecorder = remember { FallbackSurfaceVideoRecorder() }

  val cameraXPreviewView =
    remember {
      PreviewView(context).apply {
        // COMPATIBLE (TextureView) guarantees previewView.bitmap is available for fallback capture
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
      }
    }
  val camera2TextureView = remember { TextureView(context) }
  val camera1TextureView = remember { TextureView(context) }
  val camera2Controller = remember { Camera2SessionController(context, fallbackRecorder) }
  val camera1Controller = remember { Camera1SessionController(context, fallbackRecorder) }

  DisposableEffect(Unit) {
    onDispose {
      activeRecording?.stop()
      activeRecording = null
      fallbackRecorder.stop()
      camera2Controller.close()
      camera1Controller.close()
    }
  }

  Box(modifier = Modifier.fillMaxSize().background(CrtObsidian)) {
    if (hasPermissions) {
      // Tear down inactive backends and bind the selected Camera API + exact selected Quality
      LaunchedEffect(
        apiMode,
        useFrontCamera,
        selectedQuality,
        activeQualityInfo.resolvedWidth,
        activeQualityInfo.resolvedHeight,
        hasPermissions,
      ) {
        statusMessage = null
        activeRecording?.stop()
        activeRecording = null
        videoCapture = null
        camera2Controller.close()
        camera1Controller.close()
        if (apiMode != CameraApiMode.CAMERA_1) {
          camera1DiscoveredSizes = null
        }

        // Unbind CameraX provider before opening Camera2/Camera1 or rebinding CameraX
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
          {
            runCatching { providerFuture.get().unbindAll() }
          },
          ContextCompat.getMainExecutor(context),
        )

        // Small release window so Camera HAL frees hardware cleanly between API switches
        delay(120L)

        when (apiMode) {
          CameraApiMode.CAMERA_X -> {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener(
              {
                runCatching {
                  val cameraProvider = future.get()
                  val targetPreviewSize =
                    Size(activeQualityInfo.resolvedWidth, activeQualityInfo.resolvedHeight)
                  val resolutionSelector =
                    ResolutionSelector.Builder()
                      .setResolutionStrategy(
                        ResolutionStrategy(
                          targetPreviewSize,
                          ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        )
                      )
                      .build()
                  val preview =
                    Preview.Builder()
                      .setResolutionSelector(resolutionSelector)
                      .build()
                      .also {
                        it.surfaceProvider = cameraXPreviewView.surfaceProvider
                      }
                  val selector =
                    if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
                    else CameraSelector.DEFAULT_BACK_CAMERA

                  cameraProvider.unbindAll()
                  val boundCamera =
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview)

                  val camIdStr =
                    runCatching { Camera2CameraInfo.from(boundCamera.cameraInfo).cameraId }
                      .getOrNull()
                  val supportsVideoProfiles =
                    CameraCapabilityInspector.hasValidEncoderProfilesForCameraX(context, camIdStr)
                  // CameraX QualitySelector only has exact profiles for 480p/720p/1080p/4K;
                  // for 144p/240p/360p/576p/1440p use exact targetWidth x targetHeight surface capture!
                  val exactProfileMatch =
                    selectedQuality in
                      setOf(
                        CameraCaptureQuality.Q_480P,
                        CameraCaptureQuality.Q_720P,
                        CameraCaptureQuality.Q_1080P,
                        CameraCaptureQuality.Q_4K,
                      )

                  if (supportsVideoProfiles && exactProfileMatch) {
                    val recorder =
                      Recorder.Builder()
                        .setQualitySelector(
                          QualitySelector.from(
                            selectedQuality.cameraXQuality,
                            FallbackStrategy.lowerQualityOrHigherThan(
                              selectedQuality.cameraXQuality
                            ),
                          )
                        )
                        .build()
                    val capture = VideoCapture.withOutput(recorder)
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                    videoCapture = capture
                  } else {
                    videoCapture = null
                  }
                }.onFailure {
                  statusMessage = "CameraX preview unavailable on this device."
                }
              },
              ContextCompat.getMainExecutor(context),
            )
          }
          CameraApiMode.CAMERA_2 -> {
            camera2Controller.open(
              textureView = camera2TextureView,
              useFrontCamera = useFrontCamera,
              quality = activeQualityInfo,
              onError = { err -> statusMessage = err },
            )
          }
          CameraApiMode.CAMERA_1 -> {
            camera1Controller.open(
              textureView = camera1TextureView,
              useFrontCamera = useFrontCamera,
              quality = activeQualityInfo,
              onSizesDiscovered = { discovered ->
                if (discovered.isNotEmpty()) {
                  camera1DiscoveredSizes = discovered
                }
              },
              onError = { err -> statusMessage = err },
            )
          }
        }
      }

      key(apiMode) {
        when (apiMode) {
          CameraApiMode.CAMERA_X ->
            AndroidView(factory = { cameraXPreviewView }, modifier = Modifier.fillMaxSize())
          CameraApiMode.CAMERA_2 ->
            AndroidView(factory = { camera2TextureView }, modifier = Modifier.fillMaxSize())
          CameraApiMode.CAMERA_1 ->
            AndroidView(factory = { camera1TextureView }, modifier = Modifier.fillMaxSize())
        }
      }

      // Authentic VHS Camcorder CRT Scanline & Viewfinder Reticle Overlay
      Canvas(modifier = Modifier.fillMaxSize()) {
        val step = 4.dp.toPx()
        var y = 0f
        while (y < size.height) {
          drawLine(
            color = Color.Black.copy(alpha = 0.22f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.dp.toPx(),
          )
          y += step
        }
        val cx = size.width / 2f
        val cy = size.height / 2f
        val arm = 16.dp.toPx()
        drawLine(Color.White.copy(alpha = 0.45f), Offset(cx - arm, cy), Offset(cx + arm, cy), 1.5f)
        drawLine(Color.White.copy(alpha = 0.45f), Offset(cx, cy - arm), Offset(cx, cy + arm), 1.5f)
      }
    } else {
      Column(
        modifier = Modifier.align(Alignment.Center).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Videocam,
          contentDescription = null,
          tint = AnalogAmber,
          modifier = Modifier.size(48.dp),
        )
        Text(
          text = "Camera & Mic Permission Required",
          style = MaterialTheme.typography.titleMedium,
          color = TapeLabelCream,
        )
        Text(
          text = "Grant camera and microphone access to record footage directly as a VHS tape.",
          style = MaterialTheme.typography.bodyMedium,
          color = TapeMutedText,
        )
        Button(
          onClick = {
            permissionLauncher.launch(
              arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
          },
          colors = ButtonDefaults.buttonColors(containerColor = AnalogAmber, contentColor = CrtObsidian),
          modifier = Modifier.height(48.dp).testTag("grant_camera_permission_button"),
        ) {
          Text("Allow Camera & Mic")
        }
      }
    }

    // Top Camcorder OSD Bar + Dropdown Controls
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.TopCenter)
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("camera_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = TapeLabelCream,
            )
          }
        }

        Surface(shape = RoundedCornerShape(10.dp), color = Color.Black.copy(alpha = 0.68f)) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier.size(10.dp)
                  .clip(CircleShape)
                  .background(if (isRecording) VhsCrimson else PhosphorCyan)
            )
            Text(
              text =
                if (isRecording) {
                  "REC ${formatElapsed(elapsedSec)} • ${activeQualityInfo.resolvedWidth}×${activeQualityInfo.resolvedHeight}"
                } else {
                  "STBY • ${apiMode.shortBadge} • ${selectedQuality.shortLabel} (${activeQualityInfo.resolvedWidth}×${activeQualityInfo.resolvedHeight})"
                },
              fontFamily = ShareTechMonoFamily,
              style = MaterialTheme.typography.titleSmall,
              color = TapeLabelCream,
            )
          }
        }

        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
          IconButton(
            onClick = { if (!isRecording) useFrontCamera = !useFrontCamera },
            modifier = Modifier.testTag("camera_flip_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Cameraswitch,
              contentDescription = stringResource(R.string.cd_flip_camera),
              tint = TapeLabelCream,
            )
          }
        }
      }

      if (!isRecording) {
        // Camera API & Capture Quality Dropdown Bar
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // 1. Camera API Dropdown (Camera1 API / CameraX API / Camera2 API)
          Box(modifier = Modifier.weight(1f)) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = CrtDeckCharcoal.copy(alpha = 0.88f),
              border = BorderStroke(1.dp, TapeSubtleBorder),
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("camera_api_dropdown_button")
                  .clickable { apiDropdownExpanded = true },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = "Camera API selector",
                    tint = PhosphorCyan,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = apiMode.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TapeLabelCream,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Icon(
                  imageVector = Icons.Filled.ArrowDropDown,
                  contentDescription = null,
                  tint = TapeMutedText,
                  modifier = Modifier.size(20.dp),
                )
              }
            }

            DropdownMenu(
              expanded = apiDropdownExpanded,
              onDismissRequest = { apiDropdownExpanded = false },
              containerColor = CrtDeckCharcoal,
            ) {
              CameraApiMode.entries.forEach { mode ->
                val isSelected = mode == apiMode
                DropdownMenuItem(
                  text = {
                    Column {
                      Text(
                        text = mode.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) AnalogAmber else TapeLabelCream,
                      )
                      Text(
                        text = mode.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = TapeMutedText,
                      )
                    }
                  },
                  trailingIcon = {
                    if (isSelected) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = AnalogAmber,
                      )
                    }
                  },
                  onClick = {
                    apiMode = mode
                    apiDropdownExpanded = false
                  },
                  modifier = Modifier.testTag("camera_api_option_${mode.name}"),
                )
              }
            }
          }

          // 2. Capture Quality Dropdown (144p to 4K + Unavailable indicator)
          Box(modifier = Modifier.weight(1f)) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = CrtDeckCharcoal.copy(alpha = 0.88f),
              border = BorderStroke(1.dp, TapeSubtleBorder),
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("camera_quality_dropdown_button")
                  .clickable { qualityDropdownExpanded = true },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    imageVector = Icons.Filled.HighQuality,
                    contentDescription = "Video quality selector",
                    tint = AnalogAmber,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text =
                      if (activeQualityInfo.isAvailable) selectedQuality.label
                      else "${selectedQuality.shortLabel} (Unavailable)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (activeQualityInfo.isAvailable) TapeLabelCream else VhsCrimson,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Icon(
                  imageVector = Icons.Filled.ArrowDropDown,
                  contentDescription = null,
                  tint = TapeMutedText,
                  modifier = Modifier.size(20.dp),
                )
              }
            }

            DropdownMenu(
              expanded = qualityDropdownExpanded,
              onDismissRequest = { qualityDropdownExpanded = false },
              containerColor = CrtDeckCharcoal,
            ) {
              qualityAvailabilities.forEach { item ->
                val isSelected = item.quality == selectedQuality
                DropdownMenuItem(
                  enabled = item.isAvailable,
                  text = {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text(
                        text = item.quality.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color =
                          when {
                            !item.isAvailable -> TapeMutedText.copy(alpha = 0.55f)
                            isSelected -> AnalogAmber
                            else -> TapeLabelCream
                          },
                      )
                      if (!item.isAvailable) {
                        Surface(
                          color = VhsCrimson.copy(alpha = 0.20f),
                          shape = RoundedCornerShape(6.dp),
                        ) {
                          Text(
                            text = "Unavailable",
                            style = MaterialTheme.typography.labelSmall,
                            color = VhsCrimson,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                          )
                        }
                      } else {
                        Text(
                          text = "${item.resolvedWidth}×${item.resolvedHeight}",
                          fontFamily = ShareTechMonoFamily,
                          style = MaterialTheme.typography.labelSmall,
                          color = TapeMutedText,
                        )
                      }
                    }
                  },
                  trailingIcon = {
                    if (isSelected && item.isAvailable) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = AnalogAmber,
                      )
                    }
                  },
                  onClick = {
                    if (item.isAvailable) {
                      selectedQuality = item.quality
                      qualityDropdownExpanded = false
                    }
                  },
                  modifier = Modifier.testTag("camera_quality_option_${item.quality.shortLabel}"),
                )
              }
            }
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(VhsFormatPreset.entries) { preset ->
            FilterChip(
              selected = selectedPreset == preset,
              onClick = { selectedPreset = preset },
              label = { Text(preset.badge, style = MaterialTheme.typography.labelSmall) },
              colors =
                FilterChipDefaults.filterChipColors(
                  containerColor = CrtDeckCharcoal.copy(alpha = 0.85f),
                  selectedContainerColor = AnalogAmber,
                  labelColor = TapeLabelCream,
                  selectedLabelColor = CrtObsidian,
                ),
            )
          }
        }
      }

      statusMessage?.let { msg ->
        Surface(color = CrtDeckCharcoal.copy(alpha = 0.88f), shape = RoundedCornerShape(10.dp)) {
          Text(
            text = msg,
            style = MaterialTheme.typography.bodyMedium,
            color = AnalogAmber,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }
    }

    // Bottom Shutter & Tape Counter Controls
    if (hasPermissions) {
      Column(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier.size(76.dp)
              .clip(CircleShape)
              .border(3.dp, TapeLabelCream, CircleShape)
              .padding(6.dp)
              .clip(CircleShape)
              .background(if (isRecording) VhsCrimson else Color(0xFFD9264E))
              .testTag("camera_shutter_button")
              .clickable {
                if (isRecording) {
                  when (apiMode) {
                    CameraApiMode.CAMERA_X -> {
                      activeRecording?.stop()
                      activeRecording = null
                      fallbackRecorder.stop()
                    }
                    CameraApiMode.CAMERA_2 -> camera2Controller.stopRecording()
                    CameraApiMode.CAMERA_1 -> camera1Controller.stopRecording()
                  }
                  isRecording = false
                } else if (!isStartingRecording) {
                  if (!activeQualityInfo.isAvailable) {
                    statusMessage = "Selected quality (${selectedQuality.label}) is unavailable on this camera."
                    return@clickable
                  }
                  isStartingRecording = true
                  statusMessage = null
                  val recDir = File(context.filesDir, "vhs_camera_clips").apply { mkdirs() }
                  val outFile = File(recDir, "cam_vhs_${System.currentTimeMillis()}.mp4")

                  when (apiMode) {
                    CameraApiMode.CAMERA_X -> {
                      val capture = videoCapture
                      if (capture != null) {
                        val outputOptions = FileOutputOptions.Builder(outFile).build()
                        val pending =
                          capture.output
                            .prepareRecording(context, outputOptions)
                            .apply {
                              if (
                                ContextCompat.checkSelfPermission(
                                  context,
                                  Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED
                              ) {
                                withAudioEnabled()
                              }
                            }
                        activeRecording =
                          pending.start(ContextCompat.getMainExecutor(context)) { event ->
                            when (event) {
                              is VideoRecordEvent.Start -> {
                                isStartingRecording = false
                                isRecording = true
                              }
                              is VideoRecordEvent.Finalize -> {
                                isStartingRecording = false
                                isRecording = false
                                if (!event.hasError()) {
                                  onVideoRecorded(Uri.fromFile(outFile), selectedPreset)
                                } else {
                                  statusMessage = "Recording error (${event.error})"
                                }
                              }
                            }
                          }
                      } else {
                        fallbackRecorder.start(
                          scope = coroutineScope,
                          captureBitmap = { cameraXPreviewView.bitmap },
                          outputFile = outFile,
                          targetWidth = activeQualityInfo.resolvedWidth,
                          targetHeight = activeQualityInfo.resolvedHeight,
                          onStarted = {
                            isStartingRecording = false
                            isRecording = true
                          },
                          onFinished = { result ->
                            isStartingRecording = false
                            isRecording = false
                            result
                              .onSuccess { file ->
                                onVideoRecorded(Uri.fromFile(file), selectedPreset)
                              }
                              .onFailure { err ->
                                statusMessage = err.message ?: "Unable to capture camera frames."
                              }
                          },
                        )
                      }
                    }
                    CameraApiMode.CAMERA_2 -> {
                      camera2Controller.startRecording(
                        scope = coroutineScope,
                        outputFile = outFile,
                        quality = activeQualityInfo,
                        onStarted = {
                          isStartingRecording = false
                          isRecording = true
                        },
                        onFinished = { result ->
                          isStartingRecording = false
                          isRecording = false
                          result
                            .onSuccess { file ->
                              onVideoRecorded(Uri.fromFile(file), selectedPreset)
                            }
                            .onFailure { err ->
                              statusMessage = err.message ?: "Camera2 recording failed."
                            }
                        },
                      )
                    }
                    CameraApiMode.CAMERA_1 -> {
                      camera1Controller.startRecording(
                        scope = coroutineScope,
                        outputFile = outFile,
                        quality = activeQualityInfo,
                        onStarted = {
                          isStartingRecording = false
                          isRecording = true
                        },
                        onFinished = { result ->
                          isStartingRecording = false
                          isRecording = false
                          result
                            .onSuccess { file ->
                              onVideoRecorded(Uri.fromFile(file), selectedPreset)
                            }
                            .onFailure { err ->
                              statusMessage = err.message ?: "Camera1 recording failed."
                            }
                        },
                      )
                    }
                  }
                }
              },
          contentAlignment = Alignment.Center,
        ) {
          if (isRecording) {
            Box(
              modifier =
                Modifier.size(24.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(TapeLabelCream)
            )
          }
        }
        Spacer(modifier = Modifier.width(1.dp))
        Text(
          text =
            if (isRecording) "TAP TO STOP TAPE"
            else "RECORD ${selectedPreset.badge} • ${selectedQuality.shortLabel} (${apiMode.shortBadge})",
          fontFamily = ShareTechMonoFamily,
          style = MaterialTheme.typography.labelSmall,
          color = TapeLabelCream,
        )
      }
    }
  }
}

private fun defaultCaptureQualityForPreset(preset: VhsFormatPreset): CameraCaptureQuality {
  return when (preset.defaultResolution.height) {
    in 0..180 -> CameraCaptureQuality.Q_144P
    in 181..300 -> CameraCaptureQuality.Q_240P
    in 301..400 -> CameraCaptureQuality.Q_360P
    in 401..520 -> CameraCaptureQuality.Q_480P
    in 521..620 -> CameraCaptureQuality.Q_576P
    in 621..850 -> CameraCaptureQuality.Q_720P
    in 851..1200 -> CameraCaptureQuality.Q_1080P
    in 1201..1700 -> CameraCaptureQuality.Q_1440P
    else -> CameraCaptureQuality.Q_4K
  }
}

private fun formatElapsed(sec: Long): String {
  val m = sec / 60
  val s = sec % 60
  return String.format("%02d:%02d", m, s)
}
