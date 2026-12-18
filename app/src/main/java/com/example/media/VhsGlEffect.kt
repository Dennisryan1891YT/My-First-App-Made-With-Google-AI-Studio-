package com.example.media

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLUtils
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.model.GenerationLossConfig
import com.example.model.TapeProject
import com.example.model.TextOverlayItem
import com.example.model.VhsEffectLayer
import com.example.model.VhsEffectType
import com.example.model.VhsStickerItem

@UnstableApi
data class VhsEffectParams(
  val chromaticAberration: Float,
  val horizontalMotion: Float,
  val scanlineIntensity: Float,
  val horizontalSharpness: Float,
  val trackingNoise: Float,
  val tapeIntroEnabled: Boolean,
  val tapeIntroFadeSec: Float,
  val generationLoss: GenerationLossConfig,
  val deinterlace: Boolean,
  val is4kResolution: Boolean,
  val effects: List<VhsEffectLayer> = emptyList(),
  val textOverlays: List<TextOverlayItem> = emptyList(),
  val stickers: List<VhsStickerItem> = emptyList(),
  val staticCutTimestampsMs: List<Long> = emptyList(),
) {
  companion object {
    fun fromProject(
      project: TapeProject,
      staticCutTimestampsMs: List<Long> = emptyList(),
    ): VhsEffectParams =
      VhsEffectParams(
        chromaticAberration = project.chromaticAberration,
        horizontalMotion = project.horizontalMotion,
        scanlineIntensity = project.scanlineIntensity,
        horizontalSharpness = project.horizontalSharpness,
        trackingNoise = project.trackingNoise,
        tapeIntroEnabled = project.tapeIntroEnabled,
        tapeIntroFadeSec = project.tapeIntroFadeSec,
        generationLoss = project.generationLoss,
        deinterlace = project.deinterlaceForYouTube,
        is4kResolution = project.exportResolution.height >= 2160,
        effects = project.effects,
        textOverlays = project.textOverlays,
        stickers = project.stickers,
        staticCutTimestampsMs = staticCutTimestampsMs,
      )
  }
}

@UnstableApi
class VhsGlEffect(private val params: VhsEffectParams) : GlEffect {
  override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
    return VhsGlShaderProgram(context.applicationContext, params)
  }

  override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}

@UnstableApi
class VhsGlShaderProgram(
  private val appContext: Context,
  private val params: VhsEffectParams,
) : BaseGlShaderProgram(/* useHighPrecisionColorComponents= */ false, /* texturePoolCapacity= */ 2) {

  private var glProgram: GlProgram? = null
  private var copyProgram: GlProgram? = null
  private var overlayTexId: Int = 0
  private var frozenTexId: Int = 0
  private var frozenFboId: Int = 0
  private var frozenW: Int = 0
  private var frozenH: Int = 0
  private var hasFrozenFrame: Boolean = false
  private var lastOverlayKey: String = "__init__"
  private var hasActiveOverlay: Boolean = false
  private var width: Int = 640
  private var height: Int = 480
  private var frameCounter: Int = 0

  private val needsAcidBuffer = params.effects.any { it.type == VhsEffectType.ACID }
  private val hasAnyOverlayConfigured =
    params.textOverlays.any { it.text.isNotBlank() } || params.stickers.isNotEmpty()

  override fun configure(inputWidth: Int, inputHeight: Int): Size {
    width = inputWidth.coerceAtLeast(2)
    height = inputHeight.coerceAtLeast(2)

    if (glProgram == null) {
      glProgram =
        GlProgram(VERTEX_SHADER, FRAGMENT_SHADER).apply {
          setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
          )
        }
    }

    if (needsAcidBuffer && copyProgram == null) {
      copyProgram =
        GlProgram(VERTEX_SHADER, COPY_FRAGMENT_SHADER).apply {
          setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
          )
        }
    }

    if (overlayTexId == 0) {
      overlayTexId = createTexture2D(2, 2)
    }

    if (needsAcidBuffer && (frozenTexId == 0 || frozenW != width || frozenH != height)) {
      if (frozenTexId != 0) {
        GLES20.glDeleteTextures(1, intArrayOf(frozenTexId), 0)
        frozenTexId = 0
      }
      if (frozenFboId != 0) {
        GLES20.glDeleteFramebuffers(1, intArrayOf(frozenFboId), 0)
        frozenFboId = 0
      }
      frozenW = width
      frozenH = height
      hasFrozenFrame = false
      frozenTexId = createTexture2D(width, height)
      val fbos = IntArray(1)
      GLES20.glGenFramebuffers(1, fbos, 0)
      frozenFboId = fbos[0]
      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frozenFboId)
      GLES20.glFramebufferTexture2D(
        GLES20.GL_FRAMEBUFFER,
        GLES20.GL_COLOR_ATTACHMENT0,
        GLES20.GL_TEXTURE_2D,
        frozenTexId,
        0,
      )
      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    }

    return Size(width, height)
  }

  override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
    val program = glProgram ?: return
    frameCounter++
    val timeSec = (presentationTimeUs / 1_000_000.0).toFloat()
    val timeMs = presentationTimeUs / 1000L

    if (hasAnyOverlayConfigured) {
      updateOverlayTextureIfNeeded(timeMs)
    }

    val fxChromatic = activeEffectIntensity(VhsEffectType.CHROMATIC, timeMs)
    val fxGraystyle = activeEffectIntensity(VhsEffectType.GRAYSTYLE, timeMs)
    val fxScanlines = activeEffectIntensity(VhsEffectType.SCANLINES, timeMs)
    val fxAcid = if (needsAcidBuffer) activeEffectIntensity(VhsEffectType.ACID, timeMs) else 0f
    val fxCctv = activeEffectIntensity(VhsEffectType.CCTV, timeMs)
    val fxFisheye = activeEffectIntensity(VhsEffectType.FISHEYE, timeMs)

    if (fxAcid > 0.01f) {
      if (!hasFrozenFrame && frozenFboId != 0) {
        captureFrozenFrame(inputTexId)
        hasFrozenFrame = true
      }
    } else {
      hasFrozenFrame = false
    }

    val inStaticCut =
      params.staticCutTimestampsMs.any { cutMs -> timeMs in cutMs..(cutMs + 190L) }

    val genLossFactor =
      if (params.generationLoss.enabled && params.generationLoss.durationMs > 0L) {
        val start = params.generationLoss.startMs
        val end = start + params.generationLoss.durationMs
        if (timeMs in start..end) {
          val fadeIn = ((timeMs - start).toFloat() / 150f).coerceIn(0f, 1f)
          val fadeOut = ((end - timeMs).toFloat() / 150f).coerceIn(0f, 1f)
          val edge = if (params.generationLoss.durationMs <= 400L) 1f else maxOf(0.25f, fadeIn * fadeOut)
          (edge * params.generationLoss.intensity).coerceIn(0f, 1f)
        } else 0f
      } else 0f

    val introStaticMix =
      if (params.tapeIntroEnabled && params.tapeIntroFadeSec > 0.05f) {
        if (timeSec < params.tapeIntroFadeSec) {
          val p = (timeSec / params.tapeIntroFadeSec).coerceIn(0f, 1f)
          val reveal = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
          1f - (reveal * reveal * (3f - 2f * reveal))
        } else 0f
      } else 0f

    val frozenSamplerId = if (frozenTexId != 0) frozenTexId else overlayTexId

    program.use()
    program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
    program.setSamplerTexIdUniform("uOverlaySampler", overlayTexId, 1)
    program.setSamplerTexIdUniform("uFrozenSampler", frozenSamplerId, 2)
    program.setFloatUniform("uTime", timeSec)
    program.setFloatUniform("uWidth", width.toFloat())
    program.setFloatUniform("uHeight", height.toFloat())
    program.setFloatUniform("uChroma", params.chromaticAberration)
    program.setFloatUniform("uHorizMotion", params.horizontalMotion)
    program.setFloatUniform("uScanlines", params.scanlineIntensity)
    program.setFloatUniform("uSharpness", params.horizontalSharpness)
    program.setFloatUniform("uTrackingNoise", params.trackingNoise)
    program.setFloatUniform("uIntroStatic", if (inStaticCut) 0.85f else introStaticMix)
    program.setFloatUniform("uGenLoss", genLossFactor)
    program.setFloatUniform("uGenColorLoss", params.generationLoss.colorLoss)
    program.setFloatUniform("uGenStatic", params.generationLoss.staticLevel)
    program.setFloatUniform("uInterlaced", if (params.deinterlace) 0f else 1f)
    program.setFloatUniform("uFieldParity", (frameCounter % 2).toFloat())
    program.setFloatUniform("uHasOverlay", if (hasActiveOverlay) 1f else 0f)
    program.setFloatUniform("uFxChromatic", fxChromatic)
    program.setFloatUniform("uFxGraystyle", fxGraystyle)
    program.setFloatUniform("uFxScanlines", fxScanlines)
    program.setFloatUniform("uFxAcid", fxAcid)
    program.setFloatUniform("uFxCctv", fxCctv)
    program.setFloatUniform("uCctvDownscale", if (params.is4kResolution) 4f else 2f)
    program.setFloatUniform("uFxFisheye", fxFisheye)

    program.bindAttributesAndUniforms()
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
  }

  private fun captureFrozenFrame(inputTexId: Int) {
    val copy = copyProgram ?: return
    val prevFbo = IntArray(1)
    val prevViewport = IntArray(4)
    GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, prevFbo, 0)
    GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, prevViewport, 0)

    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frozenFboId)
    GLES20.glViewport(0, 0, width, height)
    copy.use()
    copy.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
    copy.bindAttributesAndUniforms()
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, prevFbo[0])
    GLES20.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3])
  }

  private fun updateOverlayTextureIfNeeded(timeMs: Long) {
    val activeTexts =
      params.textOverlays.filter { timeMs in it.startMs..it.endMs && it.text.isNotBlank() }
    val activeStickers =
      params.stickers.filter { timeMs in it.startMs..(it.startMs + it.durationMs) }
    val key =
      activeTexts.joinToString("|") { it.id } + "::" + activeStickers.joinToString("|") { it.id }
    if (key == lastOverlayKey) return
    lastOverlayKey = key

    if (activeTexts.isEmpty() && activeStickers.isEmpty()) {
      hasActiveOverlay = false
      return
    }
    hasActiveOverlay = true

    // Cap overlay bitmap to <= 960px on long side to prevent large ARGB_8888 RAM spikes on 4GB devices
    val scale = minOf(960f / width.coerceAtLeast(1), 960f / height.coerceAtLeast(1), 1f)
    val overlayW = ((width * scale).toInt()).coerceAtLeast(64)
    val overlayH = ((height * scale).toInt()).coerceAtLeast(64)

    val bmp =
      VhsStickerRenderer.renderCombinedOverlayBitmap(
        context = appContext,
        textOverlays = activeTexts,
        stickers = activeStickers,
        width = overlayW,
        height = overlayH,
        currentTimeMs = timeMs,
      )
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTexId)
    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
    bmp.recycle()
  }

  private fun activeEffectIntensity(type: VhsEffectType, timeMs: Long): Float {
    var best = 0f
    for (fx in params.effects) {
      if (fx.type == type) {
        val end = fx.startMs + fx.durationMs
        if (timeMs in fx.startMs..end) {
          if (fx.intensity > best) best = fx.intensity
        }
      }
    }
    return best.coerceIn(0f, 1f)
  }

  private fun createTexture2D(w: Int, h: Int): Int {
    val textures = IntArray(1)
    GLES20.glGenTextures(1, textures, 0)
    val tex = textures[0]
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexImage2D(
      GLES20.GL_TEXTURE_2D,
      0,
      GLES20.GL_RGBA,
      w,
      h,
      0,
      GLES20.GL_RGBA,
      GLES20.GL_UNSIGNED_BYTE,
      null,
    )
    return tex
  }

  override fun release() {
    super.release()
    glProgram?.delete()
    glProgram = null
    copyProgram?.delete()
    copyProgram = null
    if (overlayTexId != 0) {
      GLES20.glDeleteTextures(1, intArrayOf(overlayTexId), 0)
      overlayTexId = 0
    }
    if (frozenTexId != 0) {
      GLES20.glDeleteTextures(1, intArrayOf(frozenTexId), 0)
      frozenTexId = 0
    }
    if (frozenFboId != 0) {
      GLES20.glDeleteFramebuffers(1, intArrayOf(frozenFboId), 0)
      frozenFboId = 0
    }
  }

  companion object {
    private const val VERTEX_SHADER =
      """
      #ifdef GL_FRAGMENT_PRECISION_HIGH
      precision highp float;
      #else
      precision mediump float;
      #endif
      attribute vec4 aFramePosition;
      varying vec2 vTexSamplingCoord;
      void main() {
        gl_Position = aFramePosition;
        vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
      }
      """

    private const val COPY_FRAGMENT_SHADER =
      """
      #ifdef GL_FRAGMENT_PRECISION_HIGH
      precision highp float;
      #else
      precision mediump float;
      #endif
      uniform sampler2D uTexSampler;
      varying vec2 vTexSamplingCoord;
      void main() {
        gl_FragColor = texture2D(uTexSampler, vTexSamplingCoord);
      }
      """

    private const val FRAGMENT_SHADER =
      """
      #ifdef GL_FRAGMENT_PRECISION_HIGH
      precision highp float;
      #else
      precision mediump float;
      #endif
      uniform sampler2D uTexSampler;
      uniform sampler2D uOverlaySampler;
      uniform sampler2D uFrozenSampler;
      uniform float uTime;
      uniform float uWidth;
      uniform float uHeight;
      uniform float uChroma;
      uniform float uHorizMotion;
      uniform float uScanlines;
      uniform float uSharpness;
      uniform float uTrackingNoise;
      uniform float uIntroStatic;
      uniform float uGenLoss;
      uniform float uGenColorLoss;
      uniform float uGenStatic;
      uniform float uInterlaced;
      uniform float uFieldParity;
      uniform float uHasOverlay;
      uniform float uFxChromatic;
      uniform float uFxGraystyle;
      uniform float uFxScanlines;
      uniform float uFxAcid;
      uniform float uFxCctv;
      uniform float uCctvDownscale;
      uniform float uFxFisheye;
      varying vec2 vTexSamplingCoord;

      float hash12(vec2 p) {
        vec3 p3 = fract(vec3(p.xyx) * 0.1031);
        p3 += dot(p3, p3.yzx + 33.33);
        return fract((p3.x + p3.y) * p3.z);
      }

      void main() {
        vec2 uv = vTexSamplingCoord;
        float tMod = mod(uTime, 600.0);

        // Fisheye circular lens distortion with edge chromatic boost
        float fisheyeOutside = 0.0;
        if (uFxFisheye > 0.01) {
          vec2 p = uv - 0.5;
          float r = length(p);
          float maxR = 0.5;
          if (r > maxR) {
            fisheyeOutside = 1.0;
          } else {
            float normR = r / maxR;
            float warpedR = pow(normR, 1.0 + 0.65 * uFxFisheye) * maxR;
            vec2 dir = (r > 0.0001) ? (p / r) : vec2(0.0);
            uv = 0.5 + dir * warpedR;
          }
        }

        // CCTV 2x (or 4x at 2160p) resolution drop quantization
        if (uFxCctv > 0.01) {
          float blockPx = max(2.0, uCctvDownscale * (1.0 + uFxCctv * 3.0));
          vec2 grid = vec2(max(40.0, uWidth / blockPx), max(30.0, uHeight / blockPx));
          uv = (floor(uv * grid) + 0.5) / grid;
        }

        // Left-to-right tape drift + analog head jitter (boosted by Scanlines effect)
        float motionAmp = uHorizMotion + uFxScanlines * 0.85;
        float slowDrift = sin(tMod * 2.1 + uv.y * 3.0) * 0.014 * motionAmp;
        float lineJitter = (hash12(vec2(floor(uv.y * 120.0), floor(tMod * 24.0))) - 0.5)
                           * 0.011 * (uHorizMotion + uGenLoss * 0.7);
        float trackingBand = smoothstep(0.12, 0.0, abs(fract(uv.y - tMod * 0.35) - 0.15));
        float trackingShift = trackingBand * sin(uv.y * 90.0 + tMod * 25.0)
                              * 0.020 * (uTrackingNoise + uGenLoss * 0.8);

        // Interlaced field modulation (encoder-safe micro shift + field luminance cadence)
        float fieldLine = mod(floor(uv.y * min(uHeight, 576.0)), 2.0);
        float parityMatch = 1.0 - step(0.5, abs(fieldLine - uFieldParity));
        float interlaceOffset = uInterlaced * mix(-0.00055, 0.00055, parityMatch);

        float totalShiftX = slowDrift + lineJitter + trackingShift + interlaceOffset;

        // Chromatic aberration moves dynamically with horizontal tape motion + Chromatic/Fisheye effects
        float motionCoupling = 1.0 + abs(slowDrift + trackingShift) * 55.0;
        float chromaBase = uChroma * 0.016 + uGenLoss * 0.010 + uFxChromatic * 0.028 + uFxFisheye * 0.008;
        float chromaOffset = chromaBase * motionCoupling;

        vec2 uvR = clamp(vec2(uv.x + totalShiftX + chromaOffset, uv.y), vec2(0.001), vec2(0.999));
        vec2 uvG = clamp(vec2(uv.x + totalShiftX, uv.y), vec2(0.001), vec2(0.999));
        vec2 uvB = clamp(vec2(uv.x + totalShiftX - chromaOffset, uv.y), vec2(0.001), vec2(0.999));

        float r = texture2D(uTexSampler, uvR).r;
        vec3 centerSample = texture2D(uTexSampler, uvG).rgb;
        float g = centerSample.g;
        float b = texture2D(uTexSampler, uvB).b;

        if (uHasOverlay > 0.5) {
          vec2 ovUvR = vec2(uvR.x, 1.0 - uvR.y);
          vec2 ovUvG = vec2(uvG.x, 1.0 - uvG.y);
          vec2 ovUvB = vec2(uvB.x, 1.0 - uvB.y);
          vec4 ovG = texture2D(uOverlaySampler, ovUvG);
          vec4 ovR = texture2D(uOverlaySampler, ovUvR);
          vec4 ovB = texture2D(uOverlaySampler, ovUvB);
          r = mix(r, ovR.r, ovR.a);
          g = mix(g, ovG.g, ovG.a);
          b = mix(b, ovB.b, ovB.a);
          centerSample = mix(centerSample, ovG.rgb, ovG.a);
        }

        vec3 col = vec3(r, g, b);

        // S-VHS vs VHS horizontal luminance detail / sharpness (only sample neighbors when active)
        float sharpenAmt = (uSharpness - 0.35) * 1.1;
        if (abs(sharpenAmt) > 0.03) {
          float dx = 1.5 / max(uWidth, 320.0);
          vec3 leftS = texture2D(uTexSampler, clamp(uvG - vec2(dx, 0.0), vec2(0.001), vec2(0.999))).rgb;
          vec3 rightS = texture2D(uTexSampler, clamp(uvG + vec2(dx, 0.0), vec2(0.001), vec2(0.999))).rgb;
          col += (centerSample - 0.5 * (leftS + rightS)) * sharpenAmt;
        }

        // Chromatic Effect: strong Red & Blue edge glow across ends of frame
        if (uFxChromatic > 0.01) {
          float edgeMask = smoothstep(0.18, 0.92, abs(uv.x - 0.5) * 2.0);
          col.r = clamp(col.r + edgeMask * 0.28 * uFxChromatic, 0.0, 1.0);
          col.b = clamp(col.b + edgeMask * 0.28 * uFxChromatic, 0.0, 1.0);
        }

        // Acid Effect: frozen background frame while live video moves over it
        if (uFxAcid > 0.01) {
          vec3 frozenCol = texture2D(uFrozenSampler, clamp(vTexSamplingCoord, vec2(0.001), vec2(0.999))).rgb;
          float diff = clamp(length(col - frozenCol) * 2.4, 0.0, 1.0);
          vec3 acidBlend = mix(frozenCol, col, clamp(0.40 + diff * 0.60, 0.0, 1.0));
          col = mix(col, acidBlend, uFxAcid);
        }

        // Subtle analog warmth & black-level lift
        col = clamp(col * vec3(1.02, 0.99, 0.96) + vec3(0.015), 0.0, 1.0);

        // Graystyle, CCTV, and Generation Loss monochrome desaturation
        float luma = dot(col, vec3(0.299, 0.587, 0.114));
        float monoAmt = clamp(max(uGenLoss * uGenColorLoss, max(uFxGraystyle, uFxCctv)), 0.0, 1.0);
        col = mix(col, vec3(luma), monoAmt);
        if (uFxCctv > 0.01) {
          col = clamp((col - 0.5) * (1.0 + 0.35 * uFxCctv) + 0.5, 0.0, 1.0);
        }

        // CRT scanlines + interlaced field cadence
        float scanWave = 0.5 + 0.5 * sin(uv.y * min(uHeight, 540.0) * 3.14159);
        float scanMask = 1.0 - (uScanlines * 0.34 * scanWave);
        float fieldDim = 1.0 - (uInterlaced * parityMatch * 0.08);
        col *= scanMask * fieldDim;

        // Scanlines Effect: sweeping black horizontal bar moving down the whole screen
        if (uFxScanlines > 0.01) {
          float barPos = 1.0 - fract(tMod * 0.45);
          float distToBar = abs(uv.y - barPos);
          float barDark = 1.0 - smoothstep(0.0, 0.09, distToBar) * (0.92 * uFxScanlines);
          col *= barDark;
        }

        // Head-switching noise at bottom edge of tape
        if (uv.y < 0.035) {
          float edgeNoise = hash12(vec2(uv.x * 160.0, floor(tMod * 60.0)));
          col = mix(col, vec3(edgeNoise), 0.45 * (uTrackingNoise + 0.3));
        }

        // Generation Loss analog dropout white streaks matching preview monitor
        if (uGenLoss > 0.05) {
          float bandRow = floor(uv.y * 90.0);
          float bandChance = hash12(vec2(bandRow, floor(tMod * 20.0) * 3.7));
          if (bandChance > (0.985 - 0.055 * uGenLoss)) {
            float segStart = hash12(vec2(bandRow * 1.9, floor(tMod * 18.0)));
            float segLen = 0.25 + 0.45 * hash12(vec2(bandRow, floor(tMod * 12.0) + 5.0));
            if (uv.x > segStart && uv.x < segStart + segLen) {
              col = mix(col, vec3(0.95, 0.96, 1.0), 0.72 * uGenLoss);
            }
          }
        }

        // Analog snow static for Intro, photo cuts, and Generation Loss
        float snow = hash12(vec2(floor(uv.x * 240.0), floor(uv.y * 180.0) + floor(tMod * 30.0) * 17.0));
        float streak = step(0.92, hash12(vec2(floor(uv.y * 120.0), floor(tMod * 24.0)))) * 0.7;
        vec3 staticRgb = vec3(clamp(snow * 0.9 + streak * 0.3, 0.0, 1.0));

        float totalStatic = clamp(uIntroStatic + (uGenLoss * uGenStatic * 0.85) + trackingBand * uTrackingNoise * 0.45, 0.0, 1.0);
        col = mix(col, staticRgb, totalStatic);

        // Subtle CRT vignette
        vec2 centered = uv - 0.5;
        float vig = 1.0 - dot(centered, centered) * 0.42;
        col *= clamp(vig, 0.55, 1.0);

        // Mask outside circular Fisheye lens
        col = mix(col, vec3(0.0), fisheyeOutside);

        gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
      }
      """
  }
}
