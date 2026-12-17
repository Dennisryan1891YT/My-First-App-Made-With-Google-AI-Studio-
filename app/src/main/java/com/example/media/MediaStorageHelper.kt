package com.example.media

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.model.DeviceAudioTrack
import com.example.model.MediaClipType
import com.example.model.TimelineClip
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaStorageHelper {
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
      TimelineClip(
        uriString = uri.toString(),
        displayName = name,
        type = if (isVideo) MediaClipType.VIDEO else MediaClipType.PHOTO,
        durationMs = duration,
        staticCutTransition = !isVideo,
      )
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
