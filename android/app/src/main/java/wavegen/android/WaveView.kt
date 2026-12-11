package wavegen.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.view.SurfaceHolder
import android.view.SurfaceView
import wavegen.core.Composition
import wavegen.core.SceneRenderer
import wavegen.core.sound.SoundSource

/**
 * Full-screen animation on its own render thread. The composition is
 * stretched to the screen's aspect ratio (its short side keeps its size in
 * mm, so wave heights stay in proportion) and drawn every frame with the
 * live sound. The sampling step adapts so the frame rate stays smooth.
 */
class WaveView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {

  /** Set from the UI thread; the render thread picks it up next frame. */
  @Volatile var composition: Composition? = null
    set(v) { field = v; screenComp = null }

  @Volatile var sound: SoundSource? = null
  @Volatile var showInfo = false
  /** false = fastest: coarser sampling, no automatic refinement. */
  @Volatile var highQuality = true

  @Volatile private var screenComp: Composition? = null
  private var screenW = 0
  private var screenH = 0
  private var thread: Thread? = null
  @Volatile private var running = false
  @Volatile private var surfaceReady = false
  private var stepPx = 4.0
  private val startMs = SystemClock.uptimeMillis()

  private var message = ""

  // Resolved once here: the render thread only formats them.
  private val txtMicOff = context.getString(R.string.info_mic_off)
  private val fmtLevels = context.getString(R.string.info_levels)
  private val fmtStats = context.getString(R.string.info_stats)
  private var messageUntil = 0L

  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.WHITE
    setShadowLayer(4f, 0f, 1f, Color.BLACK)
  }

  init {
    holder.addCallback(this)
    keepScreenOn = true
  }

  /** Shows a short text in the bottom left corner. */
  fun flash(text: String, ms: Long = 2500) {
    message = text
    messageUntil = SystemClock.uptimeMillis() + ms
  }

  fun resume() {
    running = true
    startThreadIfReady()
  }

  fun pause() {
    running = false
    thread?.join(500)
    thread = null
  }

  override fun surfaceCreated(h: SurfaceHolder) {
    surfaceReady = true
    startThreadIfReady()
  }

  override fun surfaceChanged(h: SurfaceHolder, format: Int, w: Int, hh: Int) {
    screenW = w
    screenH = hh
    screenComp = null
  }

  override fun surfaceDestroyed(h: SurfaceHolder) {
    surfaceReady = false
    thread?.join(500)
    thread = null
  }

  private fun startThreadIfReady() {
    if (!running || !surfaceReady || thread != null) return
    thread = Thread({ loop() }, "wave-render").apply { start() }
  }

  private fun loop() {
    var fps = 0.0
    var last = SystemClock.uptimeMillis()
    while (running && surfaceReady) {
      val canvas = try { holder.lockHardwareCanvas() } catch (e: IllegalStateException) { null } ?: break
      val t0 = SystemClock.uptimeMillis()
      try {
        drawFrame(canvas, fps)
      } finally {
        holder.unlockCanvasAndPost(canvas)
      }
      val now = SystemClock.uptimeMillis()
      val renderMs = now - t0
      fps = fps * 0.9 + 0.1 * (1000.0 / maxOf(1L, now - last))
      last = now
      adaptQuality(renderMs)
    }
  }

  // keeps the drawing time per frame around 12 to 24 ms
  private fun adaptQuality(renderMs: Long) {
    val min = if (highQuality) 2.0 else 5.0
    if (renderMs > 24) stepPx = minOf(10.0, stepPx + 0.25)
    else if (renderMs < 12 && highQuality) stepPx = maxOf(min, stepPx - 0.1)
    if (stepPx < min) stepPx = min
  }

  private fun drawFrame(canvas: Canvas, fps: Double) {
    val w = canvas.width
    val h = canvas.height
    val src = composition
    if (src == null) {
      canvas.drawColor(Color.BLACK)
      return
    }
    var c = screenComp
    if (c == null || w != screenW || h != screenH) {
      screenW = w
      screenH = h
      c = fitToScreen(src, w, h)
      screenComp = c
    }
    val loopMs = (maxOf(0.5f, c.loopSeconds) * 1000).toDouble()
    val anim = ((SystemClock.uptimeMillis() - startMs) % loopMs.toLong()) / loopMs
    val pxPerMm = w / c.fullW().toDouble()

    canvas.save()
    SceneRenderer.render(c, AndroidWaveCanvas(canvas), pxPerMm, anim, sound, stepPx)
    canvas.restore()

    val size = h / 32f
    textPaint.textSize = size
    if (SystemClock.uptimeMillis() < messageUntil) canvas.drawText(message, size, h - size, textPaint)
    if (showInfo) {
      val s = sound
      val lv = if (s == null) txtMicOff else
        fmtLevels.format(s.level(0, 0.0), s.level(1, 0.0), s.level(2, 0.0), s.level(3, 0.0))
      canvas.drawText(fmtStats.format(fps, stepPx, lv), size, size * 1.6f, textPaint)
    }
  }

  companion object {
    /**
     * Same picture, stretched to the screen: no bleed, page in the screen's
     * aspect ratio, the short side as long as the original's short side.
     */
    fun fitToScreen(src: Composition, w: Int, h: Int): Composition {
      val c = src.copy()
      val short = minOf(src.fullW(), src.fullH())
      c.formatName = "Eigenes"
      c.landscape = false
      c.bleedMm = 0f
      if (w >= h) {
        c.heightMm = short
        c.widthMm = short * w / h
      } else {
        c.widthMm = short
        c.heightMm = short * h / w
      }
      return c
    }
  }
}
