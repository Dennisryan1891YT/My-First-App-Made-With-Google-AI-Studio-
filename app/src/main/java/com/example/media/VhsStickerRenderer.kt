package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.model.TextOverlayItem
import com.example.model.VhsStickerItem
import com.example.model.VhsStickerType
import kotlin.math.cos
import kotlin.math.sin

object VhsStickerRenderer {
  fun renderCombinedOverlayBitmap(
    context: Context,
    textOverlays: List<TextOverlayItem>,
    stickers: List<VhsStickerItem>,
    width: Int,
    height: Int,
    currentTimeMs: Long,
  ): Bitmap {
    val safeW = width.coerceAtLeast(64)
    val safeH = height.coerceAtLeast(64)
    val bitmap = VhsTextOverlayRenderer.renderTextLayerBitmap(
      context = context,
      overlays = textOverlays,
      width = safeW,
      height = safeH,
      currentTimeMs = currentTimeMs,
    )
    if (stickers.isEmpty()) return bitmap

    val canvas = Canvas(bitmap)
    for (sticker in stickers) {
      val end = sticker.startMs + sticker.durationMs
      if (currentTimeMs !in sticker.startMs..end) continue
      drawSticker(canvas, sticker, safeW, safeH)
    }
    return bitmap
  }

  private fun drawSticker(
    canvas: Canvas,
    sticker: VhsStickerItem,
    frameW: Int,
    frameH: Int,
  ) {
    val cx = sticker.xFraction.coerceIn(0.08f, 0.92f) * frameW
    val cy = sticker.yFraction.coerceIn(0.08f, 0.92f) * frameH
    val baseSize = (frameH * 0.13f * sticker.scale.coerceIn(0.4f, 2.4f)).coerceAtLeast(24f)
    val alpha = (sticker.intensity.coerceIn(0.1f, 1f) * 255f).toInt()

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = (baseSize * 0.07f).coerceAtLeast(2f)
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
      textSize = baseSize * 0.44f
    }

    canvas.save()
    if (sticker.rotationDegrees != 0f) {
      canvas.rotate(sticker.rotationDegrees, cx, cy)
    }

    when (sticker.type) {
      VhsStickerType.REC_DOT -> {
        val w = baseSize * 2.1f
        val h = baseSize * 0.88f
        fillPaint.color = Color.argb((alpha * 0.78f).toInt(), 10, 12, 18)
        canvas.drawRoundRect(RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f), h * 0.25f, h * 0.25f, fillPaint)
        fillPaint.color = Color.argb(alpha, 255, 59, 107)
        canvas.drawCircle(cx - w * 0.26f, cy, h * 0.24f, fillPaint)
        textPaint.color = Color.argb(alpha, 243, 239, 230)
        canvas.drawText("REC", cx + w * 0.14f, cy + textPaint.textSize * 0.34f, textPaint)
      }
      VhsStickerType.PLAY_OSD -> {
        val w = baseSize * 2.3f
        val h = baseSize * 0.88f
        fillPaint.color = Color.argb((alpha * 0.72f).toInt(), 8, 24, 24)
        canvas.drawRoundRect(RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f), h * 0.22f, h * 0.22f, fillPaint)
        textPaint.color = Color.argb(alpha, 60, 232, 217)
        canvas.drawText("PLAY ▶", cx, cy + textPaint.textSize * 0.35f, textPaint)
      }
      VhsStickerType.VHS_HIFI -> {
        val w = baseSize * 2.6f
        val h = baseSize * 0.92f
        fillPaint.color = Color.argb(alpha, 255, 158, 44)
        canvas.drawRoundRect(RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f), h * 0.2f, h * 0.2f, fillPaint)
        textPaint.color = Color.argb(alpha, 12, 15, 22)
        textPaint.textSize = baseSize * 0.36f
        canvas.drawText("VHS HI-FI", cx, cy + textPaint.textSize * 0.35f, textPaint)
      }
      VhsStickerType.TRACKING -> {
        val w = baseSize * 2.5f
        val h = baseSize * 0.82f
        fillPaint.color = Color.argb((alpha * 0.8f).toInt(), 12, 16, 24)
        canvas.drawRoundRect(RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f), 8f, 8f, fillPaint)
        strokePaint.color = Color.argb(alpha, 60, 232, 217)
        canvas.drawRoundRect(RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f), 8f, 8f, strokePaint)
        textPaint.color = Color.argb(alpha, 60, 232, 217)
        textPaint.textSize = baseSize * 0.34f
        canvas.drawText("TRACKING", cx, cy + textPaint.textSize * 0.35f, textPaint)
      }
      VhsStickerType.SMILEY_CRT -> {
        val r = baseSize * 0.65f
        fillPaint.color = Color.argb(alpha, 255, 214, 70)
        canvas.drawCircle(cx, cy, r, fillPaint)
        strokePaint.color = Color.argb(alpha, 15, 18, 24)
        canvas.drawCircle(cx, cy, r, strokePaint)
        fillPaint.color = Color.argb(alpha, 15, 18, 24)
        canvas.drawCircle(cx - r * 0.32f, cy - r * 0.18f, r * 0.11f, fillPaint)
        canvas.drawCircle(cx + r * 0.32f, cy - r * 0.18f, r * 0.11f, fillPaint)
        val mouth = RectF(cx - r * 0.45f, cy - r * 0.18f, cx + r * 0.45f, cy + r * 0.52f)
        canvas.drawArc(mouth, 15f, 150f, false, strokePaint)
      }
      VhsStickerType.NO_SIGNAL -> {
        val w = baseSize * 2.6f
        val h = baseSize * 0.92f
        fillPaint.color = Color.argb(alpha, 255, 59, 107)
        canvas.drawRoundRect(RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f), 8f, 8f, fillPaint)
        textPaint.color = Color.argb(alpha, 255, 255, 255)
        textPaint.textSize = baseSize * 0.34f
        canvas.drawText("NO SIGNAL", cx, cy + textPaint.textSize * 0.35f, textPaint)
      }
      VhsStickerType.REWIND_ARROW -> {
        val w = baseSize * 2.2f
        val h = baseSize * 0.85f
        fillPaint.color = Color.argb((alpha * 0.78f).toInt(), 18, 22, 32)
        canvas.drawRoundRect(RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f), 10f, 10f, fillPaint)
        textPaint.color = Color.argb(alpha, 255, 158, 44)
        canvas.drawText("<< REW", cx, cy + textPaint.textSize * 0.35f, textPaint)
      }
      VhsStickerType.STAR_RETRO -> {
        val path = Path()
        val outerR = baseSize * 0.68f
        val innerR = outerR * 0.44f
        for (i in 0 until 10) {
          val angle = Math.toRadians((i * 36.0) - 90.0)
          val r = if (i % 2 == 0) outerR else innerR
          val px = cx + (cos(angle) * r).toFloat()
          val py = cy + (sin(angle) * r).toFloat()
          if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        fillPaint.color = Color.argb(alpha, 60, 232, 217)
        canvas.drawPath(path, fillPaint)
        strokePaint.color = Color.argb(alpha, 255, 158, 44)
        canvas.drawPath(path, strokePaint)
      }
    }
    canvas.restore()
  }
}
