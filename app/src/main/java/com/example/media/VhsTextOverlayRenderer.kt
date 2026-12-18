package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.TextPaint
import com.example.model.TextOverlayItem

object VhsTextOverlayRenderer {
  fun renderTextLayerBitmap(
    context: Context,
    overlays: List<TextOverlayItem>,
    width: Int,
    height: Int,
    currentTimeMs: Long? = null,
  ): Bitmap {
    val safeW = width.coerceAtLeast(64)
    val safeH = height.coerceAtLeast(64)
    val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
    if (overlays.isEmpty()) return bitmap

    val canvas = Canvas(bitmap)
    val paint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isSubpixelText = true
      }

    for (item in overlays) {
      if (item.text.isBlank()) continue
      if (currentTimeMs != null && (currentTimeMs < item.startMs || currentTimeMs > item.endMs)) {
        continue
      }
      val typeface = VhsFontResolver.resolveTypeface(context, item.fontSource, item.fontKey)
      paint.typeface = typeface
      val scaledTextSize = (item.fontSizeSp / 480f) * safeH.toFloat()
      paint.textSize = scaledTextSize.coerceIn(14f, safeH * 0.25f)

      val cx = (item.xFraction.coerceIn(0.05f, 0.95f)) * safeW
      val cy = (item.yFraction.coerceIn(0.08f, 0.94f)) * safeH

      canvas.save()
      if (item.rotationDegrees != 0f) {
        canvas.rotate(item.rotationDegrees, cx, cy)
      }

      // Subtle analog phosphor shadow for readability on snow/bright scenes
      paint.color = Color.argb(190, 0, 0, 0)
      val lines = item.text.split("\n")
      val lineHeight = paint.fontSpacing
      val startY = cy - ((lines.size - 1) * lineHeight * 0.5f)
      lines.forEachIndexed { idx, line ->
        val y = startY + idx * lineHeight
        canvas.drawText(line, cx + (scaledTextSize * 0.06f), y + (scaledTextSize * 0.06f), paint)
      }

      paint.color = item.colorArgb
      lines.forEachIndexed { idx, line ->
        val y = startY + idx * lineHeight
        canvas.drawText(line, cx, y, paint)
      }
      canvas.restore()
    }
    return bitmap
  }
}
