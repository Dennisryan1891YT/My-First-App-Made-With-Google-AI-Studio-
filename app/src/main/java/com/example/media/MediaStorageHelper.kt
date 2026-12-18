package com.example.media

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.example.model.DeviceAudioTrack
import com.example.model.MediaClipType
import com.example.model.ProcessedTapeEntry
import com.example.model.TapeProject
import com.example.model.TimelineClip
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaStorageHelper {
  private const val PROJECT_MEDIA_DIR = "vhs_project_media"
  private const val PROJECT_AUDIO_DIR = "vhs_project_audio"
  suspend fun queryDeviceAudioTracks(context: Context): List<DeviceAudioTrack> =
    withContext(Dispatchers.IO) {
      val results = mutableListOf<DeviceAudioTrack>()
      val projection =
        arrayOf(
          MediaStore.Audio.Media._ID,
          MediaStore.Audio.Media.TITLE,
          MediaStore.Audio.Media.ARTIST,
          MediaStore.Audio.Media.DURATION,
          MediaStore.Audio.Media.MIME_TYPE,
          MediaStore.Audio.Media.DISPLAY_NAME,
        )
      val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
      runCatching {
        context.contentResolver
          .query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, null, null, sortOrder)
          ?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

            while (cursor.moveToNext() && results.size < 200) {
              val id = cursor.getLong(idCol)
              val uri =
                ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
              val displayName = cursor.getString(nameCol) ?: "Audio"
              val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: displayName
              val artist =
                cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                  ?: "Local Audio"
              val duration = cursor.getLong(durCol).coerceAtLeast(1000L)
              val mime = cursor.getString(mimeCol) ?: "audio/*"
              val ext =
                displayName.substringAfterLast('.', "").uppercase().ifBlank {
                  mime.substringAfter('/', "AUDIO").uppercase()
                }
              results.add(
                DeviceAudioTrack(
                  uriString = uri.toString(),
                  title = title,
                  artist = artist,
                  durationMs = duration,
                  mimeType = mime,
                  extension = ext,
                )
              )
            }
          }
      }
      results
    }

  suspend fun buildTimelineClip(
    context: Context,
    uri: Uri,
    forcedType: MediaClipType? = null,
    defaultPhotoDurationMs: Long = 3500L,
  ): TimelineClip =
    withContext(Dispatchers.IO) {
      val mime = context.contentResolver.getType(uri).orEmpty()
      val isVideo =
        forcedType == MediaClipType.VIDEO ||
          (forcedType == null && mime.startsWith("video/"))
      val name = queryDisplayName(context, uri) ?: if (isVideo) "Video Clip" else "Photo Slide"
      val duration =
        if (isVideo) {
          readVideoDurationMs(context, uri).coerceAtLeast(1000L)
        } else {
          defaultPhotoDurationMs
        }
      val persistentUriString =
        persistMediaUriIfNeeded(
          context = context,
          uri = uri,
          subDirName = PROJECT_MEDIA_DIR,
          mimeHint = mime,
          displayNameHint = name,
          fallbackExtension = if (isVideo) "mp4" else "jpg",
        )
      TimelineClip(
        uriString = persistentUriString,
        displayName = name,
        type = if (isVideo) MediaClipType.VIDEO else MediaClipType.PHOTO,
        durationMs = duration,
        staticCutTransition = !isVideo,
      )
    }

  suspend fun persistAudioUriIfNeeded(
    context: Context,
    uri: Uri,
    displayNameHint: String? = null,
  ): String =
    withContext(Dispatchers.IO) {
      val mime = context.contentResolver.getType(uri).orEmpty()
      val name = displayNameHint ?: queryDisplayName(context, uri)
      persistMediaUriIfNeeded(
        context = context,
        uri = uri,
        subDirName = PROJECT_AUDIO_DIR,
        mimeHint = mime,
        displayNameHint = name,
        fallbackExtension = "m4a",
      )
    }

  private fun persistMediaUriIfNeeded(
    context: Context,
    uri: Uri,
    subDirName: String,
    mimeHint: String,
    displayNameHint: String?,
    fallbackExtension: String,
  ): String {
    if (uri.scheme == "file") {
      val srcPath = uri.path
      if (!srcPath.isNullOrBlank()) {
        val srcFile = File(srcPath)
        val filesRoot = runCatching { context.filesDir.canonicalPath }.getOrNull()
        val srcCanonical = runCatching { srcFile.canonicalPath }.getOrNull()
        if (srcFile.exists() && filesRoot != null && srcCanonical?.startsWith(filesRoot) == true) {
          return uri.toString()
        }
        if (srcFile.exists() && srcFile.canRead()) {
          val destDir = File(context.filesDir, subDirName).apply { mkdirs() }
          val ext = srcFile.extension.lowercase().ifBlank { fallbackExtension }
          val destFile = File(destDir, "${UUID.randomUUID()}.$ext")
          val copied =
            runCatching {
                srcFile.inputStream().use { input ->
                  destFile.outputStream().use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
                }
                destFile.exists() && destFile.length() > 0L
              }
              .getOrDefault(false)
          if (copied) return Uri.fromFile(destFile).toString()
          runCatching { destFile.delete() }
        }
      }
      return uri.toString()
    }

    val destDir = File(context.filesDir, subDirName).apply { mkdirs() }
    val nameExt =
      displayNameHint
        ?.substringAfterLast('.', "")
        ?.lowercase()
        ?.takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }
    val mimeExt =
      mimeHint
        .takeIf { it.isNotBlank() }
        ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        ?.lowercase()
    val ext = nameExt ?: mimeExt ?: fallbackExtension
    val destFile = File(destDir, "${UUID.randomUUID()}.$ext")

    val copied =
      runCatching {
          context.contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
          } ?: return@runCatching false
          destFile.exists() && destFile.length() > 0L
        }
        .getOrDefault(false)

    if (copied) {
      return Uri.fromFile(destFile).toString()
    }

    runCatching { destFile.delete() }
    runCatching {
      context.contentResolver.takePersistableUriPermission(
        uri,
        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
      )
    }
    return uri.toString()
  }

  suspend fun cleanupUnreferencedProjectMedia(
    context: Context,
    remainingProjects: List<TapeProject>,
  ) =
    withContext(Dispatchers.IO) {
      val referencedPaths = mutableSetOf<String>()
      remainingProjects.forEach { proj ->
        proj.clips.forEach { clip ->
          val u = Uri.parse(clip.uriString)
          if (u.scheme == "file" && u.path != null) {
            runCatching { referencedPaths.add(File(u.path!!).canonicalPath) }
          }
        }
        proj.audioTrackUri?.let { audioStr ->
          val u = Uri.parse(audioStr)
          if (u.scheme == "file" && u.path != null) {
            runCatching { referencedPaths.add(File(u.path!!).canonicalPath) }
          }
        }
      }
      listOf(PROJECT_MEDIA_DIR, PROJECT_AUDIO_DIR).forEach { dirName ->
        val dir = File(context.filesDir, dirName)
        if (dir.exists()) {
          dir.listFiles()?.forEach { file ->
            val canonical = runCatching { file.canonicalPath }.getOrNull()
            if (canonical != null && canonical !in referencedPaths) {
              runCatching { file.delete() }
            }
          }
        }
      }
    }

  suspend fun queryProcessedVhsVideos(context: Context): List<ProcessedTapeEntry> =
    withContext(Dispatchers.IO) {
      val results = mutableListOf<ProcessedTapeEntry>()
      val projection =
        mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.SIZE,
          )
          .toTypedArray()
      val selection =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
        } else {
          @Suppress("DEPRECATION") "${MediaStore.Video.Media.DATA} LIKE ?"
        }
      val selectionArgs =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          arrayOf("%VHS Recordings%")
        } else {
          arrayOf("%/VHS Recordings/%")
        }
      val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"

      runCatching {
        context.contentResolver
          .query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder,
          )
          ?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val wCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val hCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val modCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)

            while (cursor.moveToNext() && results.size < 150) {
              val size = cursor.getLong(sizeCol)
              if (size <= 0L) continue
              val id = cursor.getLong(idCol)
              val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
              val fileName = cursor.getString(nameCol) ?: "VHS_Recording.mp4"
              val title = fileName.removeSuffix(".mp4").removeSuffix(".MP4")
              val durationMs = cursor.getLong(durCol).coerceAtLeast(0L)
              val width = cursor.getInt(wCol).coerceAtLeast(0)
              val height = cursor.getInt(hCol).coerceAtLeast(0)
              val dateModMs = cursor.getLong(modCol).coerceAtLeast(0L) * 1000L
              results.add(
                ProcessedTapeEntry(
                  uriString = uri.toString(),
                  title = title,
                  fileName = fileName,
                  durationMs = durationMs,
                  width = width,
                  height = height,
                  timestampMs = dateModMs,
                )
              )
            }
          }
      }
      results
    }

  fun mergeProcessedTapes(
    mediaStoreEntries: List<ProcessedTapeEntry>,
    projects: List<TapeProject>,
  ): List<ProcessedTapeEntry> {
    val byUri = LinkedHashMap<String, ProcessedTapeEntry>()
    val projectByUri =
      projects.filter { !it.lastExportedUri.isNullOrBlank() }.associateBy { it.lastExportedUri!! }
    val projectByFileName =
      projects
        .filter { !it.lastExportedUri.isNullOrBlank() }
        .associateBy { "${it.sanitizedFileName()}.mp4".lowercase() }

    mediaStoreEntries.forEach { entry ->
      val matched =
        projectByUri[entry.uriString] ?: projectByFileName[entry.fileName.lowercase()]
      val enriched =
        if (matched != null) {
          entry.copy(
            title = matched.name,
            projectId = matched.id,
            formatBadge = matched.formatPreset.badge,
            width = if (entry.width > 0) entry.width else matched.outputDimensions().first,
            height = if (entry.height > 0) entry.height else matched.outputDimensions().second,
          )
        } else {
          entry
        }
      byUri[entry.uriString] = enriched
    }

    projects
      .filter { !it.lastExportedUri.isNullOrBlank() }
      .forEach { project ->
        val uriStr = project.lastExportedUri!!
        val expectedFile = "${project.sanitizedFileName()}.mp4".lowercase()
        val alreadyPresent =
          byUri.containsKey(uriStr) ||
            byUri.values.any { it.projectId == project.id || it.fileName.lowercase() == expectedFile }
        if (!alreadyPresent) {
          val (outW, outH) = project.outputDimensions()
          byUri[uriStr] =
            ProcessedTapeEntry(
              uriString = uriStr,
              title = project.name,
              fileName = "${project.sanitizedFileName()}.mp4",
              durationMs = project.totalDurationMs(),
              width = outW,
              height = outH,
              timestampMs = project.updatedAtMs,
              projectId = project.id,
              formatBadge = project.formatPreset.badge,
            )
        }
      }

    return byUri.values.sortedByDescending { it.timestampMs }
  }

  fun queryDisplayName(context: Context, uri: Uri): String? {
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
          }
        }
    }
    return uri.lastPathSegment
  }

  private fun readVideoDurationMs(context: Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, uri)
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        ?: 5000L
    } catch (_: Exception) {
      5000L
    } finally {
      runCatching { retriever.release() }
    }
  }

  fun createBlankFrameImage(context: Context, width: Int, height: Int): Uri {
    val file = File(context.cacheDir, "vhs_blank_frame.png")
    val bmp = Bitmap.createBitmap(width.coerceAtLeast(320), height.coerceAtLeast(240), Bitmap.Config.ARGB_8888)
    Canvas(bmp).drawColor(Color.BLACK)
    file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
    return Uri.fromFile(file)
  }

  /**
   * Generates a lightweight black H.264 MP4 clip (with optional silent AAC audio) so video-containing
   * sequences stay purely surface-decoded (INPUT_TYPE_SURFACE) with matching track layouts across
   * the intro and main video clips.
   */
  fun createBlankVideoClip(
    context: Context,
    width: Int,
    height: Int,
    durationMs: Long,
    includeSilentAudio: Boolean = false,
  ): File? {
    val safeW = ((width.coerceIn(320, 640)) / 16) * 16
    val safeH = ((height.coerceIn(240, 480)) / 16) * 16
    val tag = if (includeSilentAudio) "av" else "v"
    val outFile = File(context.cacheDir, "vhs_intro_v2_${tag}_${safeW}x${safeH}_${durationMs}.mp4")
    if (outFile.exists() && outFile.length() > 1024L) return outFile

    var videoCodec: MediaCodec? = null
    var audioCodec: MediaCodec? = null
    var muxer: MediaMuxer? = null
    var inputSurface: android.view.Surface? = null
    var muxerStarted = false

    return try {
      val videoPackets = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
      val audioPackets = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()

      val vFormat =
        MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, safeW, safeH).apply {
          setInteger(
            MediaFormat.KEY_COLOR_FORMAT,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,
          )
          setInteger(MediaFormat.KEY_BIT_RATE, 400_000)
          setInteger(MediaFormat.KEY_FRAME_RATE, 15)
          setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
      videoCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
      videoCodec.configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      inputSurface = videoCodec.createInputSurface()
      videoCodec.start()

      val bufferInfo = MediaCodec.BufferInfo()
      var videoOutFormat: MediaFormat? = null
      var audioOutFormat: MediaFormat? = null
      var lastVideoPtsUs = -1L

      val fps = 15
      val clampedDurationMs = durationMs.coerceIn(500L, 6000L)
      val frameCount = ((clampedDurationMs * fps) / 1000L).toInt().coerceAtLeast(8)
      val frameStepUs = 1_000_000L / fps

      for (i in 0 until frameCount) {
        val canvas = inputSurface.lockCanvas(null)
        try {
          canvas.drawColor(Color.BLACK)
        } finally {
          inputSurface.unlockCanvasAndPost(canvas)
        }
        while (true) {
          val idx = videoCodec.dequeueOutputBuffer(bufferInfo, 0L)
          if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) break
          if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            videoOutFormat = videoCodec.outputFormat
          } else if (idx >= 0) {
            val data = videoCodec.getOutputBuffer(idx)
            if (data != null && bufferInfo.size > 0 &&
              (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
            ) {
              val bytes = ByteArray(bufferInfo.size)
              data.position(bufferInfo.offset)
              data.get(bytes)
              val copyInfo = MediaCodec.BufferInfo()
              val pts = if (lastVideoPtsUs < 0L) 0L else lastVideoPtsUs + frameStepUs
              lastVideoPtsUs = pts
              copyInfo.set(0, bytes.size, pts, bufferInfo.flags)
              videoPackets.add(Pair(bytes, copyInfo))
            }
            videoCodec.releaseOutputBuffer(idx, false)
          }
        }
      }

      videoCodec.signalEndOfInputStream()
      var vSpin = 0
      while (vSpin < 40) {
        val idx = videoCodec.dequeueOutputBuffer(bufferInfo, 10_000L)
        if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) {
          vSpin++
        } else if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          videoOutFormat = videoCodec.outputFormat
        } else if (idx >= 0) {
          val data = videoCodec.getOutputBuffer(idx)
          if (data != null && bufferInfo.size > 0 &&
            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
          ) {
            val bytes = ByteArray(bufferInfo.size)
            data.position(bufferInfo.offset)
            data.get(bytes)
            val copyInfo = MediaCodec.BufferInfo()
            val pts = if (lastVideoPtsUs < 0L) 0L else lastVideoPtsUs + frameStepUs
            lastVideoPtsUs = pts
            copyInfo.set(0, bytes.size, pts, bufferInfo.flags)
            videoPackets.add(Pair(bytes, copyInfo))
          }
          val eos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
          videoCodec.releaseOutputBuffer(idx, false)
          if (eos) break
        }
      }

      if (includeSilentAudio) {
        val sampleRate = 44100
        val aFormat =
          MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 64_000)
          }
        audioCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        audioCodec.configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        audioCodec.start()

        val totalSamples = ((clampedDurationMs / 1000.0) * sampleRate).toLong()
        var samplesFed = 0L
        var inputDone = false
        var aSpin = 0
        val aInfo = MediaCodec.BufferInfo()
        var lastAudioPtsUs = -1L

        while (aSpin < 40) {
          if (!inputDone) {
            val inIdx = audioCodec.dequeueInputBuffer(5_000L)
            if (inIdx >= 0) {
              val inBuf = audioCodec.getInputBuffer(inIdx)
              if (samplesFed >= totalSamples) {
                audioCodec.queueInputBuffer(
                  inIdx,
                  0,
                  0,
                  (samplesFed * 1_000_000L) / sampleRate,
                  MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                )
                inputDone = true
              } else if (inBuf != null) {
                val maxBytes = inBuf.capacity().coerceAtMost(4096)
                val samplesToFeed = minOf((maxBytes / 2).toLong(), totalSamples - samplesFed).toInt()
                val byteCount = samplesToFeed * 2
                inBuf.clear()
                inBuf.put(ByteArray(byteCount))
                val pts = (samplesFed * 1_000_000L) / sampleRate
                audioCodec.queueInputBuffer(inIdx, 0, byteCount, pts, 0)
                samplesFed += samplesToFeed
              }
            }
          }

          val outIdx = audioCodec.dequeueOutputBuffer(aInfo, 5_000L)
          if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
            if (inputDone) aSpin++
          } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            audioOutFormat = audioCodec.outputFormat
          } else if (outIdx >= 0) {
            val data = audioCodec.getOutputBuffer(outIdx)
            if (data != null && aInfo.size > 0 &&
              (aInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
            ) {
              val bytes = ByteArray(aInfo.size)
              data.position(aInfo.offset)
              data.get(bytes)
              val copyInfo = MediaCodec.BufferInfo()
              val pts = maxOf(aInfo.presentationTimeUs, lastAudioPtsUs + 1_000L)
              lastAudioPtsUs = pts
              copyInfo.set(0, bytes.size, pts, aInfo.flags)
              audioPackets.add(Pair(bytes, copyInfo))
            }
            val eos = (aInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
            audioCodec.releaseOutputBuffer(outIdx, false)
            if (eos) break
          }
        }
      }

      if (videoOutFormat == null || videoPackets.isEmpty()) return null
      muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val vTrack = muxer.addTrack(videoOutFormat)
      val aTrack =
        if (includeSilentAudio && audioOutFormat != null && audioPackets.isNotEmpty()) {
          muxer.addTrack(audioOutFormat)
        } else {
          -1
        }
      muxer.start()
      muxerStarted = true

      videoPackets.forEach { (bytes, info) ->
        muxer.writeSampleData(vTrack, java.nio.ByteBuffer.wrap(bytes), info)
      }
      if (aTrack >= 0) {
        audioPackets.forEach { (bytes, info) ->
          muxer.writeSampleData(aTrack, java.nio.ByteBuffer.wrap(bytes), info)
        }
      }

      muxer.stop()
      muxerStarted = false
      if (outFile.exists() && outFile.length() > 1024L) outFile else null
    } catch (_: Throwable) {
      runCatching { outFile.delete() }
      null
    } finally {
      runCatching { videoCodec?.stop() }
      runCatching { videoCodec?.release() }
      runCatching { audioCodec?.stop() }
      runCatching { audioCodec?.release() }
      runCatching { inputSurface?.release() }
      runCatching { if (muxerStarted) muxer?.stop() }
      runCatching { muxer?.release() }
    }
  }

  suspend fun saveMp4ToDcimVhsRecordings(
    context: Context,
    sourceTempFile: File,
    projectFileName: String,
  ): Pair<Uri, String> =
    withContext(Dispatchers.IO) {
      val safeName =
        projectFileName.trim().replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "VHS_Recording" }
      val fileName = if (safeName.endsWith(".mp4", ignoreCase = true)) safeName else "$safeName.mp4"

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values =
          ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/VHS Recordings")
            put(MediaStore.Video.Media.IS_PENDING, 1)
          }
        val resolver = context.contentResolver
        val uri =
          resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Unable to create MediaStore entry in DCIM/VHS Recordings")

        resolver.openOutputStream(uri)?.use { out ->
          sourceTempFile.inputStream().use { input -> input.copyTo(out) }
        } ?: throw IllegalStateException("Unable to open MediaStore output stream")

        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        Pair(uri, "DCIM/VHS Recordings/$fileName")
      } else {
        @Suppress("DEPRECATION")
        val dcimDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        val vhsDir = File(dcimDir, "VHS Recordings").apply { mkdirs() }
        var dest = File(vhsDir, fileName)
        if (dest.exists()) {
          val stem = fileName.removeSuffix(".mp4")
          dest = File(vhsDir, "${stem}_${System.currentTimeMillis() % 10000}.mp4")
        }
        sourceTempFile.inputStream().use { input ->
          dest.outputStream().use { output -> input.copyTo(output) }
        }
        MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf("video/mp4"), null)
        Pair(Uri.fromFile(dest), dest.absolutePath)
      }
    }
}
