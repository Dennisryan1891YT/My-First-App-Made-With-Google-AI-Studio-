package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.VhsFormatPreset
import com.example.ui.theme.AnalogAmber
import com.example.ui.theme.CrtDeckCharcoal
import com.example.ui.theme.CrtObsidian
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.ShareTechMonoFamily
import com.example.ui.theme.TapeLabelCream
import com.example.ui.theme.TapeMutedText
import com.example.ui.theme.VhsCrimson
import java.io.File
import kotlinx.coroutines.delay

@Composable
fun CameraVhsScreen(
  initialPreset: VhsFormatPreset,
  onVideoRecorded: (Uri, VhsFormatPreset) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var selectedPreset by remember { mutableStateOf(initialPreset) }
  var useFrontCamera by remember { mutableStateOf(false) }
  var isRecording by remember { mutableStateOf(false) }
  var elapsedSec by remember { mutableLongStateOf(0L) }
  var statusMessage by remember { mutableStateOf<String?>(null) }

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

  var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
  var activeRecording by remember { mutableStateOf<Recording?>(null) }
  var lensKey by remember { mutableIntStateOf(0) }

  DisposableEffect(Unit) {
    onDispose {
      activeRecording?.stop()
      activeRecording = null
    }
  }

  Box(modifier = Modifier.fillMaxSize().background(CrtObsidian)) {
    if (hasPermissions) {
      val previewView = remember { PreviewView(context) }

      LaunchedEffect(useFrontCamera, hasPermissions, lensKey) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
          {
            runCatching {
              val cameraProvider = providerFuture.get()
              val preview =
                Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
              val recorder =
                Recorder.Builder()
                  .setQualitySelector(QualitySelector.from(Quality.SD))
                  .build()
              val capture = VideoCapture.withOutput(recorder)
              val selector =
                if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
                else CameraSelector.DEFAULT_BACK_CAMERA
              cameraProvider.unbindAll()
              cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
              videoCapture = capture
            }.onFailure {
              statusMessage = "Camera preview unavailable on this device."
            }
          },
          ContextCompat.getMainExecutor(context),
        )
      }

      AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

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
        // Center viewfinder cross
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

    // Top Camcorder OSD Bar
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
        Surface(
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.55f),
        ) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("camera_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = TapeLabelCream,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color.Black.copy(alpha = 0.65f),
        ) {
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
                if (isRecording) "REC ${formatElapsed(elapsedSec)}"
                else "STBY • ${selectedPreset.badge}",
              fontFamily = ShareTechMonoFamily,
              style = MaterialTheme.typography.titleSmall,
              color = TapeLabelCream,
            )
          }
        }

        Surface(
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.55f),
        ) {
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
                val capture = videoCapture ?: return@clickable
                if (isRecording) {
                  activeRecording?.stop()
                  activeRecording = null
                  isRecording = false
                } else {
                  val recDir = File(context.filesDir, "vhs_camera_clips").apply { mkdirs() }
                  val outFile = File(recDir, "cam_vhs_${System.currentTimeMillis()}.mp4")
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
                        is VideoRecordEvent.Start -> isRecording = true
                        is VideoRecordEvent.Finalize -> {
                          isRecording = false
                          if (!event.hasError()) {
                            onVideoRecorded(Uri.fromFile(outFile), selectedPreset)
                          } else {
                            statusMessage = "Recording error (${event.error})"
                          }
                        }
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
        Text(
          text = if (isRecording) "TAP TO STOP TAPE" else "RECORD AS ${selectedPreset.badge}",
          fontFamily = ShareTechMonoFamily,
          style = MaterialTheme.typography.labelSmall,
          color = TapeLabelCream,
        )
      }
    }
  }
}

private fun formatElapsed(sec: Long): String {
  val m = sec / 60
  val s = sec % 60
  return String.format("%02d:%02d", m, s)
}
