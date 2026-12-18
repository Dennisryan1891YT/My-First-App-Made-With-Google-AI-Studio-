package com.example.media

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.Camera
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.StreamConfigurationMap
import android.media.CamcorderProfile
import android.media.MediaCodecList
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Size
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.camera.video.Quality
import androidx.core.content.ContextCompat
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope

enum class CameraApiMode(
  val label: String,
  val shortBadge: String,
  val description: String,
) {
  CAMERA_X(
    label = "CameraX API",
    shortBadge = "CAM-X",
    description = "Jetpack CameraX lifecycle pipeline",
  ),
  CAMERA_2(
    label = "Camera2 API",
    shortBadge = "CAM-2",
    description = "Direct Camera2 characteristics & stream control",
  ),
  CAMERA_1(
    label = "Camera1 API",
    shortBadge = "CAM-1",
    description = "Legacy android.hardware.Camera API",
  ),
}

enum class CameraCaptureQuality(
  val label: String,
  val shortLabel: String,
  val targetWidth: Int,
  val targetHeight: Int,
  val camcorderProfileId: Int,
  val cameraXQuality: Quality,
) {
  Q_144P("144p", "144p", 256, 144, CamcorderProfile.QUALITY_QCIF, Quality.LOWEST),
  Q_240P("240p", "240p", 320, 240, CamcorderProfile.QUALITY_QVGA, Quality.LOWEST),
  Q_360P("360p", "360p", 640, 360, CamcorderProfile.QUALITY_480P, Quality.SD),
  Q_480P("480p", "480p", 720, 480, CamcorderProfile.QUALITY_480P, Quality.SD),
  Q_576P("576p", "576p", 720, 576, CamcorderProfile.QUALITY_480P, Quality.SD),
  Q_720P("720p HD", "720p", 1280, 720, CamcorderProfile.QUALITY_720P, Quality.HD),
  Q_1080P("1080p FHD", "1080p", 1920, 1080, CamcorderProfile.QUALITY_1080P, Quality.FHD),
  Q_1440P("1440p QHD", "1440p", 2560, 1440, CamcorderProfile.QUALITY_2160P, Quality.UHD),
  Q_4K("4K (2160p)", "4K", 3840, 2160, CamcorderProfile.QUALITY_2160P, Quality.UHD),
}

data class QualityAvailability(
  val quality: CameraCaptureQuality,
  val isAvailable: Boolean,
  val resolvedWidth: Int,
  val resolvedHeight: Int,
)

object CameraCapabilityInspector {

  fun findCamera2Id(context: Context, useFrontCamera: Boolean): String? {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return null
    val desiredFacing =
      if (useFrontCamera) CameraCharacteristics.LENS_FACING_FRONT
      else CameraCharacteristics.LENS_FACING_BACK
    return runCatching {
        manager.cameraIdList.firstOrNull { id ->
          val facing =
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
          facing == desiredFacing
        } ?: manager.cameraIdList.firstOrNull()
      }
      .getOrNull()
  }

  @Suppress("DEPRECATION")
  fun findCamera1Id(useFrontCamera: Boolean): Int {
    val desiredFacing =
      if (useFrontCamera) Camera.CameraInfo.CAMERA_FACING_FRONT
      else Camera.CameraInfo.CAMERA_FACING_BACK
    val count = runCatching { Camera.getNumberOfCameras() }.getOrDefault(0)
    val info = Camera.CameraInfo()
    for (i in 0 until count) {
      runCatching { Camera.getCameraInfo(i, info) }
      if (info.facing == desiredFacing) return i
    }
    return if (count > 0) 0 else -1
  }

  private fun isEmulatorEnvironment(): Boolean {
    val fp = Build.FINGERPRINT.lowercase()
    val model = Build.MODEL.lowercase()
    val hw = Build.HARDWARE.lowercase()
    val prod = Build.PRODUCT.lowercase()
    return fp.startsWith("generic") ||
      fp.startsWith("unknown") ||
      fp.contains("emulator") ||
      model.contains("emulator") ||
      model.contains("android sdk built for") ||
      hw.contains("goldfish") ||
      hw.contains("ranchu") ||
      prod.contains("sdk_gphone") ||
      prod.contains("emulator")
  }

  fun hasValidEncoderProfilesForCameraX(context: Context, camIdStr: String?): Boolean {
    if (isEmulatorEnvironment()) return false
    val camIdInt = camIdStr?.toIntOrNull() ?: return false
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
    val recorderSizes =
      runCatching {
          manager
            .getCameraCharacteristics(camIdStr)
            .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(MediaRecorder::class.java)
            ?.toList()
        }
        .getOrNull()
        .orEmpty()
    if (recorderSizes.isEmpty()) return false

    // CameraX CapabilitiesByQuality strictly maps UHD/FHD/HD/SD (2160p/1080p/720p/480p)
    val cameraXQualities =
      listOf(
        CamcorderProfile.QUALITY_2160P,
        CamcorderProfile.QUALITY_1080P,
        CamcorderProfile.QUALITY_720P,
        CamcorderProfile.QUALITY_480P,
      )
    return cameraXQualities.any { q -> hasValidEncoderProfile(camIdStr, camIdInt, q, recorderSizes) }
  }

  @Suppress("DEPRECATION")
  private fun hasValidEncoderProfile(
    camIdStr: String,
    camIdInt: Int,
    profileId: Int,
    recorderSizes: List<Size>,
  ): Boolean {
    val hasLegacy = runCatching { CamcorderProfile.hasProfile(camIdInt, profileId) }.getOrDefault(false)
    if (!hasLegacy) return false
    val encoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val profiles = runCatching { CamcorderProfile.getAll(camIdStr, profileId) }.getOrNull()
      val videoProfiles = profiles?.videoProfiles.orEmpty()
      videoProfiles.any { vp ->
        vp.width > 0 &&
          vp.height > 0 &&
          recorderSizes.any { s -> s.width == vp.width && s.height == vp.height } &&
          encoders.any { ci ->
            ci.isEncoder &&
              ci.supportedTypes.any { t -> t.equals(vp.mediaType, ignoreCase = true) } &&
              runCatching {
                  ci.getCapabilitiesForType(vp.mediaType)
                    .videoCapabilities
                    ?.areSizeAndRateSupported(
                      vp.width,
                      vp.height,
                      vp.frameRate.coerceAtLeast(1).toDouble(),
                    ) == true
                }
                .getOrDefault(false)
          }
      }
    } else {
      val profile = runCatching { CamcorderProfile.get(camIdInt, profileId) }.getOrNull() ?: return false
      recorderSizes.any { s ->
        s.width == profile.videoFrameWidth && s.height == profile.videoFrameHeight
      }
    }
  }

  fun inspectQualities(
    context: Context,
    apiMode: CameraApiMode,
    useFrontCamera: Boolean,
    camera1SizesOverride: List<Size>? = null,
  ): List<QualityAvailability> {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    val cam2Id = findCamera2Id(context, useFrontCamera)
    val characteristics =
      cam2Id?.let { runCatching { manager?.getCameraCharacteristics(it) }.getOrNull() }
    val streamMap: StreamConfigurationMap? =
      characteristics?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)

    val recorderSizes =
      streamMap?.getOutputSizes(MediaRecorder::class.java)?.toList().orEmpty()
    val previewSizes =
      streamMap?.getOutputSizes(SurfaceTexture::class.java)?.toList().orEmpty()

    val candidateSizes: List<Size> =
      when (apiMode) {
        CameraApiMode.CAMERA_1 -> {
          val c1 = camera1SizesOverride.orEmpty()
          if (c1.isNotEmpty()) c1
          else if (recorderSizes.isNotEmpty()) recorderSizes
          else previewSizes
        }
        CameraApiMode.CAMERA_2 -> {
          if (recorderSizes.isNotEmpty()) recorderSizes else previewSizes
        }
        CameraApiMode.CAMERA_X -> {
          if (hasValidEncoderProfilesForCameraX(context, cam2Id) && recorderSizes.isNotEmpty()) {
            recorderSizes
          } else {
            previewSizes
          }
        }
      }

    val maxEncoderSize = findMaxAvcEncoderSize()
    val hasHardwareProfiles =
      apiMode == CameraApiMode.CAMERA_X && hasValidEncoderProfilesForCameraX(context, cam2Id)
    val maxHardwareProfileHeight =
      if (hasHardwareProfiles && cam2Id != null) {
        maxSupportedProfileHeight(cam2Id, recorderSizes)
      } else {
        Int.MAX_VALUE
      }

    return CameraCaptureQuality.entries.map { quality ->
      val matched = findMatchingSize(candidateSizes, quality)
      val encoderSupports =
        matched != null &&
          isAvcSizeSupported(matched.width, matched.height, maxEncoderSize)
      val hardwareCapAllows =
        if (apiMode == CameraApiMode.CAMERA_X && hasHardwareProfiles) {
          quality.targetHeight <= maxHardwareProfileHeight
        } else if (apiMode == CameraApiMode.CAMERA_X && !hasHardwareProfiles) {
          // Emulator/fallback preview-surface capture caps cleanly at 1080p
          quality.targetHeight <= 1080
        } else {
          true
        }

      val available = matched != null && encoderSupports && hardwareCapAllows
      QualityAvailability(
        quality = quality,
        isAvailable = available,
        resolvedWidth = matched?.width ?: quality.targetWidth,
        resolvedHeight = matched?.height ?: quality.targetHeight,
      )
    }
  }

  private fun maxSupportedProfileHeight(camIdStr: String, recorderSizes: List<Size>): Int {
    val camIdInt = camIdStr.toIntOrNull() ?: return 0
    val table =
      listOf(
        CamcorderProfile.QUALITY_2160P to 2160,
        CamcorderProfile.QUALITY_1080P to 1080,
        CamcorderProfile.QUALITY_720P to 720,
        CamcorderProfile.QUALITY_480P to 480,
      )
    for ((profileId, height) in table) {
      if (hasValidEncoderProfile(camIdStr, camIdInt, profileId, recorderSizes)) return height
    }
    return 480
  }

  private fun findMatchingSize(sizes: List<Size>, quality: CameraCaptureQuality): Size? {
    if (sizes.isEmpty()) return null
    // Match discrete stream sizes whose short side is within ±16px of the quality height
    val exactOrNear =
      sizes.filter { s ->
        val shortSide = minOf(s.width, s.height)
        abs(shortSide - quality.targetHeight) <= 16
      }
    if (exactOrNear.isNotEmpty()) {
      return exactOrNear.minByOrNull { abs(maxOf(it.width, it.height) - quality.targetWidth) }
    }
    return null
  }

  private fun findMaxAvcEncoderSize(): Size {
    return runCatching {
        val codec =
          MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.firstOrNull {
            it.isEncoder && it.supportedTypes.any { t -> t.equals("video/avc", ignoreCase = true) }
          }
        val caps = codec?.getCapabilitiesForType("video/avc")?.videoCapabilities
        if (caps != null) {
          Size(caps.supportedWidths.upper, caps.supportedHeights.upper)
        } else {
          Size(1920, 1080)
        }
      }
      .getOrDefault(Size(1920, 1080))
  }

  private fun isAvcSizeSupported(width: Int, height: Int, maxCaps: Size): Boolean {
    return runCatching {
        val avcEncoders =
          MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter {
            it.isEncoder && it.supportedTypes.any { t -> t.equals("video/avc", ignoreCase = true) }
          }
        if (avcEncoders.isEmpty()) {
          maxOf(width, height) <= maxOf(maxCaps.width, maxCaps.height) &&
            minOf(width, height) <= minOf(maxCaps.width, maxCaps.height)
        } else {
          avcEncoders.any { codec ->
            val videoCaps = codec.getCapabilitiesForType("video/avc")?.videoCapabilities
            videoCaps != null &&
              (videoCaps.isSizeSupported(width, height) || videoCaps.isSizeSupported(height, width))
          }
        }
      }
      .getOrDefault(maxOf(width, height) <= 1920)
  }

  fun pickBestPreviewSize(sizes: List<Size>, desiredWidth: Int, desiredHeight: Int): Size {
    if (sizes.isEmpty()) return Size(1280, 720)
    val maxShortSide = maxOf(1080, minOf(desiredWidth, desiredHeight))
    val capped = sizes.filter { minOf(it.width, it.height) <= maxShortSide }.ifEmpty { sizes }
    val targetRatio = desiredWidth.toFloat() / desiredHeight.toFloat().coerceAtLeast(1f)
    return capped.minByOrNull { s ->
      val ratioDiff = abs((s.width.toFloat() / s.height.toFloat().coerceAtLeast(1f)) - targetRatio)
      val heightDiff = abs(minOf(s.width, s.height) - desiredHeight)
      ratioDiff * 1000f + heightDiff
    } ?: capped.first()
  }

  @Suppress("DEPRECATION")
  fun displayRotationDegrees(context: Context): Int {
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    val rotation =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching { context.display?.rotation }.getOrNull() ?: Surface.ROTATION_0
      } else {
        wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
      }
    return when (rotation) {
      Surface.ROTATION_90 -> 90
      Surface.ROTATION_180 -> 180
      Surface.ROTATION_270 -> 270
      else -> 0
    }
  }

  fun applyCenterCropTransform(
    textureView: TextureView,
    previewWidth: Int,
    previewHeight: Int,
    displayDegrees: Int,
  ) {
    val viewW = textureView.width.toFloat()
    val viewH = textureView.height.toFloat()
    if (viewW <= 0f || viewH <= 0f || previewWidth <= 0 || previewHeight <= 0) return

    val isRotated = displayDegrees == 0 || displayDegrees == 180
    val contentW = if (isRotated) minOf(previewWidth, previewHeight).toFloat() else maxOf(previewWidth, previewHeight).toFloat()
    val contentH = if (isRotated) maxOf(previewWidth, previewHeight).toFloat() else minOf(previewWidth, previewHeight).toFloat()

    val sx = viewW / contentW
    val sy = viewH / contentH
    val scale = maxOf(sx, sy)
    val matrix = Matrix()
    matrix.setScale(scale / sx, scale / sy, viewW / 2f, viewH / 2f)
    textureView.setTransform(matrix)
  }
}

class Camera2SessionController(
  private val context: Context,
  private val fallbackRecorder: FallbackSurfaceVideoRecorder,
) {
  private val mainHandler = Handler(Looper.getMainLooper())
  private var bgThread: HandlerThread? = null
  private var bgHandler: Handler? = null
  private var cameraDevice: CameraDevice? = null
  private var captureSession: CameraCaptureSession? = null
  private var mediaRecorder: MediaRecorder? = null
  private var activeTextureView: TextureView? = null
  private var previewSize: Size = Size(1280, 720)
  private var currentCameraId: String? = null
  private var isFrontCamera: Boolean = false
  private var activeOutputFile: File? = null
  private var usingFallbackRecording = false
  private var onRecordingFinishedCallback: ((Result<File>) -> Unit)? = null

  @SuppressLint("MissingPermission")
  fun open(
    textureView: TextureView,
    useFrontCamera: Boolean,
    quality: QualityAvailability,
    onError: (String) -> Unit,
  ) {
    close()
    activeTextureView = textureView
    isFrontCamera = useFrontCamera

    val thread = HandlerThread("Camera2VhsThread").apply { start() }
    bgThread = thread
    bgHandler = Handler(thread.looper)

    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    val camId = CameraCapabilityInspector.findCamera2Id(context, useFrontCamera)
    if (manager == null || camId == null) {
      mainHandler.post { onError("Camera2 device unavailable.") }
      return
    }
    currentCameraId = camId

    val chars = runCatching { manager.getCameraCharacteristics(camId) }.getOrNull()
    val map = chars?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
    val previewCandidates = map?.getOutputSizes(SurfaceTexture::class.java)?.toList().orEmpty()
    previewSize =
      CameraCapabilityInspector.pickBestPreviewSize(
        previewCandidates,
        quality.resolvedWidth,
        quality.resolvedHeight,
      )

    fun startOpeningCamera() {
      runCatching {
          manager.openCamera(
            camId,
            object : CameraDevice.StateCallback() {
              override fun onOpened(camera: CameraDevice) {
                cameraDevice = camera
                startPreviewSession(textureView)
              }

              override fun onDisconnected(camera: CameraDevice) {
                camera.close()
                cameraDevice = null
              }

              override fun onError(camera: CameraDevice, error: Int) {
                camera.close()
                cameraDevice = null
                mainHandler.post { onError("Camera2 open error ($error)") }
              }
            },
            bgHandler,
          )
        }
        .onFailure { err ->
          mainHandler.post { onError(err.message ?: "Unable to open Camera2.") }
        }
    }

    if (textureView.isAvailable) {
      startOpeningCamera()
    } else {
      textureView.surfaceTextureListener =
        object : TextureView.SurfaceTextureListener {
          override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
            startOpeningCamera()
          }

          override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
            CameraCapabilityInspector.applyCenterCropTransform(
              textureView,
              previewSize.width,
              previewSize.height,
              CameraCapabilityInspector.displayRotationDegrees(context),
            )
          }

          override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true

          override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
        }
    }
  }

  @Suppress("DEPRECATION")
  private fun startPreviewSession(textureView: TextureView) {
    val device = cameraDevice ?: return
    val surfaceTexture = textureView.surfaceTexture ?: return
    surfaceTexture.setDefaultBufferSize(previewSize.width, previewSize.height)
    mainHandler.post {
      CameraCapabilityInspector.applyCenterCropTransform(
        textureView,
        previewSize.width,
        previewSize.height,
        CameraCapabilityInspector.displayRotationDegrees(context),
      )
    }

    val previewSurface = Surface(surfaceTexture)
    runCatching { captureSession?.close() }
    captureSession = null

    runCatching {
      val builder =
        device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
          addTarget(previewSurface)
          set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
        }
      device.createCaptureSession(
        listOf(previewSurface),
        object : CameraCaptureSession.StateCallback() {
          override fun onConfigured(session: CameraCaptureSession) {
            if (cameraDevice == null) return
            captureSession = session
            runCatching { session.setRepeatingRequest(builder.build(), null, bgHandler) }
          }

          override fun onConfigureFailed(session: CameraCaptureSession) = Unit
        },
        bgHandler,
      )
    }
  }

  @Suppress("DEPRECATION")
  fun startRecording(
    scope: CoroutineScope,
    outputFile: File,
    quality: QualityAvailability,
    onStarted: () -> Unit,
    onFinished: (Result<File>) -> Unit,
  ) {
    val textureView = activeTextureView
    val device = cameraDevice
    val st = textureView?.surfaceTexture
    if (textureView == null || device == null || st == null) {
      onFinished(Result.failure(IllegalStateException("Camera2 preview not ready.")))
      return
    }

    val canUseHardwareMediaRecorder =
      CameraCapabilityInspector.hasValidEncoderProfilesForCameraX(context, currentCameraId)

    if (canUseHardwareMediaRecorder) {
      val hwResult = runCatching {
        val recorder =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
          else MediaRecorder()
        val hasAudio =
          ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val chars = currentCameraId?.let { manager.getCameraCharacteristics(it) }
        val sensorOrientation = chars?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        val displayDeg = CameraCapabilityInspector.displayRotationDegrees(context)
        val orientationHint =
          if (isFrontCamera) (sensorOrientation + displayDeg) % 360
          else (sensorOrientation - displayDeg + 360) % 360

        recorder.apply {
          if (hasAudio) setAudioSource(MediaRecorder.AudioSource.MIC)
          setVideoSource(MediaRecorder.VideoSource.SURFACE)
          setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
          setOutputFile(outputFile.absolutePath)
          setVideoEncodingBitRate(bitRateForHeight(quality.resolvedHeight))
          setVideoFrameRate(30)
          setVideoSize(quality.resolvedWidth, quality.resolvedHeight)
          setVideoEncoder(MediaRecorder.VideoEncoder.H264)
          if (hasAudio) setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
          setOrientationHint(orientationHint)
          prepare()
        }

        captureSession?.close()
        captureSession = null

        st.setDefaultBufferSize(previewSize.width, previewSize.height)
        val previewSurface = Surface(st)
        val recordSurface = recorder.surface
        val reqBuilder =
          device.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
            addTarget(previewSurface)
            addTarget(recordSurface)
            set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
          }

        mediaRecorder = recorder
        activeOutputFile = outputFile
        onRecordingFinishedCallback = onFinished
        usingFallbackRecording = false

        device.createCaptureSession(
          listOf(previewSurface, recordSurface),
          object : CameraCaptureSession.StateCallback() {
            override fun onConfigured(session: CameraCaptureSession) {
              captureSession = session
              runCatching {
                  session.setRepeatingRequest(reqBuilder.build(), null, bgHandler)
                  recorder.start()
                  mainHandler.post { onStarted() }
                }
                .onFailure { err ->
                  cleanupMediaRecorder()
                  mainHandler.post { onFinished(Result.failure(err)) }
                }
            }

            override fun onConfigureFailed(session: CameraCaptureSession) {
              cleanupMediaRecorder()
              // Automatic fallback to surface capture if MediaRecorder stream combo isn't supported
              startFallback(scope, textureView, outputFile, quality, onStarted, onFinished)
            }
          },
          bgHandler,
        )
      }
      if (hwResult.isSuccess) return
      cleanupMediaRecorder()
    }

    startFallback(scope, textureView, outputFile, quality, onStarted, onFinished)
  }

  private fun startFallback(
    scope: CoroutineScope,
    textureView: TextureView,
    outputFile: File,
    quality: QualityAvailability,
    onStarted: () -> Unit,
    onFinished: (Result<File>) -> Unit,
  ) {
    usingFallbackRecording = true
    fallbackRecorder.start(
      scope = scope,
      captureBitmap = { textureView.bitmap },
      outputFile = outputFile,
      targetWidth = quality.resolvedWidth,
      targetHeight = quality.resolvedHeight,
      onStarted = onStarted,
      onFinished = onFinished,
    )
  }

  fun stopRecording() {
    if (usingFallbackRecording) {
      fallbackRecorder.stop()
      usingFallbackRecording = false
      return
    }
    val recorder = mediaRecorder ?: return
    val outFile = activeOutputFile
    val callback = onRecordingFinishedCallback
    mediaRecorder = null
    activeOutputFile = null
    onRecordingFinishedCallback = null

    val stopResult = runCatching {
      recorder.stop()
      recorder.reset()
      recorder.release()
    }
    activeTextureView?.let { startPreviewSession(it) }
    if (stopResult.isSuccess && outFile != null && outFile.exists() && outFile.length() > 0L) {
      callback?.invoke(Result.success(outFile))
    } else {
      runCatching { outFile?.delete() }
      callback?.invoke(
        Result.failure(stopResult.exceptionOrNull() ?: IllegalStateException("Camera2 stop failed"))
      )
    }
  }

  private fun cleanupMediaRecorder() {
    runCatching { mediaRecorder?.reset() }
    runCatching { mediaRecorder?.release() }
    mediaRecorder = null
    activeOutputFile = null
    onRecordingFinishedCallback = null
  }

  fun close() {
    fallbackRecorder.stop()
    cleanupMediaRecorder()
    runCatching { captureSession?.close() }
    captureSession = null
    runCatching { cameraDevice?.close() }
    cameraDevice = null
    activeTextureView?.surfaceTextureListener = null
    activeTextureView = null
    bgThread?.quitSafely()
    bgThread = null
    bgHandler = null
  }
}

@Suppress("DEPRECATION")
class Camera1SessionController(
  private val context: Context,
  private val fallbackRecorder: FallbackSurfaceVideoRecorder,
) {
  private val mainHandler = Handler(Looper.getMainLooper())
  private var camera: Camera? = null
  private var cameraId: Int = -1
  private var mediaRecorder: MediaRecorder? = null
  private var activeTextureView: TextureView? = null
  private var previewSize: Size = Size(1280, 720)
  private var isFrontCamera: Boolean = false
  private var activeOutputFile: File? = null
  private var usingFallbackRecording = false
  private var onRecordingFinishedCallback: ((Result<File>) -> Unit)? = null

  fun open(
    textureView: TextureView,
    useFrontCamera: Boolean,
    quality: QualityAvailability,
    onSizesDiscovered: (List<Size>) -> Unit,
    onError: (String) -> Unit,
  ) {
    close()
    activeTextureView = textureView
    isFrontCamera = useFrontCamera

    val id = CameraCapabilityInspector.findCamera1Id(useFrontCamera)
    if (id < 0) {
      onError("Camera1 hardware unavailable.")
      return
    }
    cameraId = id

    fun openAndStartPreview() {
      val st = textureView.surfaceTexture ?: return
      runCatching {
          val cam = Camera.open(id)
          camera = cam
          val params = cam.parameters

          val videoSizes =
            (params.supportedVideoSizes ?: params.supportedPreviewSizes).orEmpty().map {
              Size(it.width, it.height)
            }
          val previewSizes =
            params.supportedPreviewSizes.orEmpty().map { Size(it.width, it.height) }

          previewSize =
            CameraCapabilityInspector.pickBestPreviewSize(
              previewSizes,
              quality.resolvedWidth,
              quality.resolvedHeight,
            )
          params.setPreviewSize(previewSize.width, previewSize.height)
          if (
            params.supportedFocusModes?.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO) ==
              true
          ) {
            params.focusMode = Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO
          }
          cam.parameters = params

          val info = Camera.CameraInfo()
          Camera.getCameraInfo(id, info)
          val displayDeg = CameraCapabilityInspector.displayRotationDegrees(context)
          val orientation =
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) {
              (360 - ((info.orientation + displayDeg) % 360)) % 360
            } else {
              (info.orientation - displayDeg + 360) % 360
            }
          cam.setDisplayOrientation(orientation)
          cam.setPreviewTexture(st)
          cam.startPreview()

          mainHandler.post {
            CameraCapabilityInspector.applyCenterCropTransform(
              textureView,
              previewSize.width,
              previewSize.height,
              displayDeg,
            )
            onSizesDiscovered(videoSizes)
          }
        }
        .onFailure { err ->
          close()
          mainHandler.post { onError(err.message ?: "Unable to open Camera1.") }
        }
    }

    if (textureView.isAvailable) {
      openAndStartPreview()
    } else {
      textureView.surfaceTextureListener =
        object : TextureView.SurfaceTextureListener {
          override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
            openAndStartPreview()
          }

          override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
            CameraCapabilityInspector.applyCenterCropTransform(
              textureView,
              previewSize.width,
              previewSize.height,
              CameraCapabilityInspector.displayRotationDegrees(context),
            )
          }

          override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true

          override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
        }
    }
  }

  fun startRecording(
    scope: CoroutineScope,
    outputFile: File,
    quality: QualityAvailability,
    onStarted: () -> Unit,
    onFinished: (Result<File>) -> Unit,
  ) {
    val cam = camera
    val textureView = activeTextureView
    if (cam == null || textureView == null) {
      onFinished(Result.failure(IllegalStateException("Camera1 preview not ready.")))
      return
    }

    val hasHwProfile =
      CameraCapabilityInspector.hasValidEncoderProfilesForCameraX(context, cameraId.toString())

    if (hasHwProfile) {
      val hwAttempt = runCatching {
        val recorder =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
          else MediaRecorder()
        val hasAudio =
          ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

        val info = Camera.CameraInfo()
        Camera.getCameraInfo(cameraId, info)
        val displayDeg = CameraCapabilityInspector.displayRotationDegrees(context)
        val orientationHint =
          if (isFrontCamera) (info.orientation + displayDeg) % 360
          else (info.orientation - displayDeg + 360) % 360

        cam.unlock()
        recorder.apply {
          setCamera(cam)
          if (hasAudio) setAudioSource(MediaRecorder.AudioSource.CAMCORDER)
          setVideoSource(MediaRecorder.VideoSource.CAMERA)
          setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
          setOutputFile(outputFile.absolutePath)
          setVideoSize(quality.resolvedWidth, quality.resolvedHeight)
          setVideoFrameRate(30)
          setVideoEncodingBitRate(bitRateForHeight(quality.resolvedHeight))
          setVideoEncoder(MediaRecorder.VideoEncoder.H264)
          if (hasAudio) setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
          setOrientationHint(orientationHint)
          prepare()
          start()
        }
        mediaRecorder = recorder
        activeOutputFile = outputFile
        onRecordingFinishedCallback = onFinished
        usingFallbackRecording = false
        onStarted()
      }
      if (hwAttempt.isSuccess) return
      runCatching { mediaRecorder?.reset() }
      runCatching { mediaRecorder?.release() }
      mediaRecorder = null
      runCatching { cam.lock() }
    }

    usingFallbackRecording = true
    fallbackRecorder.start(
      scope = scope,
      captureBitmap = { textureView.bitmap },
      outputFile = outputFile,
      targetWidth = quality.resolvedWidth,
      targetHeight = quality.resolvedHeight,
      onStarted = onStarted,
      onFinished = onFinished,
    )
  }

  fun stopRecording() {
    if (usingFallbackRecording) {
      fallbackRecorder.stop()
      usingFallbackRecording = false
      return
    }
    val recorder = mediaRecorder ?: return
    val outFile = activeOutputFile
    val callback = onRecordingFinishedCallback
    mediaRecorder = null
    activeOutputFile = null
    onRecordingFinishedCallback = null

    val stopRes = runCatching {
      recorder.stop()
      recorder.reset()
      recorder.release()
      camera?.lock()
      camera?.startPreview()
    }
    if (stopRes.isSuccess && outFile != null && outFile.exists() && outFile.length() > 0L) {
      callback?.invoke(Result.success(outFile))
    } else {
      runCatching { outFile?.delete() }
      callback?.invoke(
        Result.failure(stopRes.exceptionOrNull() ?: IllegalStateException("Camera1 stop failed"))
      )
    }
  }

  fun close() {
    fallbackRecorder.stop()
    runCatching { mediaRecorder?.reset() }
    runCatching { mediaRecorder?.release() }
    mediaRecorder = null
    activeOutputFile = null
    onRecordingFinishedCallback = null
    runCatching { camera?.stopPreview() }
    runCatching { camera?.release() }
    camera = null
    activeTextureView?.surfaceTextureListener = null
    activeTextureView = null
  }
}

private fun bitRateForHeight(height: Int): Int =
  when {
    height >= 2160 -> 24_000_000
    height >= 1440 -> 14_000_000
    height >= 1080 -> 9_000_000
    height >= 720 -> 5_000_000
    height >= 480 -> 2_200_000
    else -> 900_000
  }
