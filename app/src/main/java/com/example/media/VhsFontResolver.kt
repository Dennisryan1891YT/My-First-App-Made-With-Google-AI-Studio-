package com.example.media

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.FontSourceType
import java.io.File
import java.util.UUID

data class FontOption(
  val sourceType: FontSourceType,
  val key: String,
  val displayName: String,
)

object VhsFontResolver {
  val builtInFonts: List<FontOption> =
    listOf(
      FontOption(FontSourceType.BUILT_IN, "vt323", "VT323 VCR"),
      FontOption(FontSourceType.BUILT_IN, "share_tech_mono", "Share Tech Mono"),
      FontOption(FontSourceType.BUILT_IN, "orbitron", "Orbitron Retro"),
      FontOption(FontSourceType.BUILT_IN, "permanent_marker", "Marker Tape"),
      FontOption(FontSourceType.BUILT_IN, "space_grotesk", "Space Grotesk"),
      FontOption(FontSourceType.BUILT_IN, "plus_jakarta_sans", "Plus Jakarta"),
    )

  val systemFonts: List<FontOption> =
    listOf(
      FontOption(FontSourceType.SYSTEM, "system_sans", "System Sans"),
      FontOption(FontSourceType.SYSTEM, "system_sans_bold", "System Bold"),
      FontOption(FontSourceType.SYSTEM, "system_serif", "System Serif"),
      FontOption(FontSourceType.SYSTEM, "system_serif_italic", "System Serif Italic"),
      FontOption(FontSourceType.SYSTEM, "system_mono", "System Monospace"),
    )

  fun listSavedCustomFonts(context: Context): List<FontOption> {
    val dir = File(context.filesDir, "custom_fonts")
    if (!dir.exists()) return emptyList()
    return dir
      .listFiles()
      ?.filter {
        val lower = it.name.lowercase()
        lower.endsWith(".ttf") || lower.endsWith(".otf") || lower.endsWith(".ttc")
      }
      ?.sortedByDescending { it.lastModified() }
      ?.map { file ->
        val cleanName = file.name.substringAfter("_", file.name).substringBeforeLast(".")
        FontOption(
          sourceType = FontSourceType.CUSTOM_FILE,
          key = file.absolutePath,
          displayName = cleanName.ifBlank { "Custom Font" },
        )
      }
      ?: emptyList()
  }

  fun importCustomFont(context: Context, uri: Uri): FontOption? {
    val dir = File(context.filesDir, "custom_fonts").apply { mkdirs() }
    val rawName = queryDisplayName(context, uri) ?: "custom_font.ttf"
    val ext =
      when {
        rawName.lowercase().endsWith(".otf") -> "otf"
        rawName.lowercase().endsWith(".ttc") -> "ttc"
        else -> "ttf"
      }
    val baseName = rawName.substringBeforeLast(".").replace(Regex("[^a-zA-Z0-9._ -]"), "_")
    val target = File(dir, "${UUID.randomUUID().toString().take(6)}_${baseName}.$ext")
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
          target.outputStream().use { output -> input.copyTo(output) }
        }
        // Validate typeface loads cleanly
        Typeface.createFromFile(target)
        FontOption(
          sourceType = FontSourceType.CUSTOM_FILE,
          key = target.absolutePath,
          displayName = baseName.ifBlank { "Custom Font" },
        )
      }
      .getOrNull()
  }

  fun resolveTypeface(context: Context, sourceType: FontSourceType, key: String): Typeface {
    return when (sourceType) {
      FontSourceType.BUILT_IN -> {
        val resId =
          when (key) {
            "vt323" -> R.font.vt323
            "share_tech_mono" -> R.font.share_tech_mono
            "orbitron" -> R.font.orbitron
            "permanent_marker" -> R.font.permanent_marker
            "space_grotesk" -> R.font.space_grotesk
            "plus_jakarta_sans" -> R.font.plus_jakarta_sans
            else -> R.font.vt323
          }
        ResourcesCompat.getFont(context, resId) ?: Typeface.MONOSPACE
      }
      FontSourceType.SYSTEM -> {
        when (key) {
          "system_sans" -> Typeface.SANS_SERIF
          "system_sans_bold" -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
          "system_serif" -> Typeface.SERIF
          "system_serif_italic" -> Typeface.create(Typeface.SERIF, Typeface.ITALIC)
          "system_mono" -> Typeface.MONOSPACE
          else -> Typeface.DEFAULT
        }
      }
      FontSourceType.CUSTOM_FILE -> {
        val file = File(key)
        if (file.exists()) {
          runCatching { Typeface.createFromFile(file) }.getOrDefault(Typeface.SANS_SERIF)
        } else {
          Typeface.SANS_SERIF
        }
      }
    }
  }

  fun resolveComposeFontFamily(
    context: Context,
    sourceType: FontSourceType,
    key: String,
  ): FontFamily {
    val tf = resolveTypeface(context, sourceType, key)
    return FontFamily(tf)
  }

  private fun queryDisplayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
      cursor ->
      if (cursor.moveToFirst()) {
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0) return cursor.getString(idx)
      }
    }
    return uri.lastPathSegment
  }
}
