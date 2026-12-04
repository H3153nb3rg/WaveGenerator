package wavegen.android

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import wavegen.core.Gradient
import wavegen.core.WaveCanvas

/**
 * WaveCanvas on android.graphics.Canvas. Follows the Java2D meaning of the
 * core's calls: setAlpha is an extra opacity on top of the paint, a solid
 * colour may carry its own alpha as well.
 */
class AndroidWaveCanvas(private val cv: Canvas) : WaveCanvas {
  private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }
  private val path = Path()
  private var layerAlpha = 1f
  private var colorAlpha = 1f
  private val alphas = ArrayDeque<Float>()
  private var lastGradient: Gradient? = null
  private var lastShader: Shader? = null

  override fun scale(s: Double) = cv.scale(s.toFloat(), s.toFloat())

  override fun save() {
    cv.save()
    alphas.addLast(layerAlpha)
  }

  override fun restore() {
    cv.restore()
    layerAlpha = alphas.removeLast()
    applyAlpha()
  }

  override fun rotate(rad: Double, cx: Double, cy: Double) =
    cv.rotate(Math.toDegrees(rad).toFloat(), cx.toFloat(), cy.toFloat())

  override fun setAlpha(a: Double) {
    layerAlpha = a.coerceIn(0.0, 1.0).toFloat()
    applyAlpha()
  }

  private fun applyAlpha() {
    p.alpha = Math.round(255 * layerAlpha * colorAlpha)
  }

  override fun setColor(rgb: Int, alpha: Double) {
    p.shader = null
    p.color = OPAQUE or rgb
    colorAlpha = (Math.round(alpha.coerceIn(0.0, 1.0) * 255) / 255.0).toFloat()
    applyAlpha()
  }

  override fun setGradient(g: Gradient) {
    if (g !== lastGradient) {
      val cs = IntArray(g.colors.size) { OPAQUE or g.colors[it] }
      lastShader = LinearGradient(g.x0.toFloat(), 0f, g.x1.toFloat(), 0f, cs, g.fractions, Shader.TileMode.MIRROR)
      lastGradient = g
    }
    p.color = OPAQUE
    p.shader = lastShader
    colorAlpha = 1f
    applyAlpha()
  }

  override fun setVerticalGradient(rgb1: Int, y0: Double, rgb2: Int, y1: Double) {
    p.color = OPAQUE
    p.shader = LinearGradient(0f, y0.toFloat(), 0f, y1.toFloat(), OPAQUE or rgb1, OPAQUE or rgb2, Shader.TileMode.CLAMP)
    colorAlpha = 1f
    applyAlpha()
  }

  override fun setRadialGradient(cx: Double, cy: Double, radius: Double, rgbInner: Int, rgbOuter: Int) {
    p.color = OPAQUE
    p.shader = RadialGradient(cx.toFloat(), cy.toFloat(), radius.toFloat().coerceAtLeast(1e-3f),
      OPAQUE or rgbInner, OPAQUE or rgbOuter, Shader.TileMode.CLAMP)
    colorAlpha = 1f
    applyAlpha()
  }

  override fun setStroke(width: Double, round: Boolean) {
    p.strokeWidth = width.toFloat()
    p.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
  }

  override fun strokePolyline(xs: DoubleArray, ys: DoubleArray, a: Int, b: Int) {
    path.rewind()
    path.moveTo(xs[a].toFloat(), ys[a].toFloat())
    for (k in a + 1..b) path.lineTo(xs[k].toFloat(), ys[k].toFloat())
    p.style = Paint.Style.STROKE
    cv.drawPath(path, p)
  }

  override fun fillBand(xs: DoubleArray, top: DoubleArray, bot: DoubleArray, dy: Double) {
    path.rewind()
    path.fillType = Path.FillType.WINDING
    path.moveTo(xs[0].toFloat(), (top[0] + dy).toFloat())
    for (k in 1 until xs.size) path.lineTo(xs[k].toFloat(), (top[k] + dy).toFloat())
    for (k in xs.size - 1 downTo 0) path.lineTo(xs[k].toFloat(), (bot[k] + dy).toFloat())
    path.close()
    p.style = Paint.Style.FILL
    cv.drawPath(path, p)
  }

  override fun fillEllipse(x: Double, y: Double, w: Double, h: Double) {
    p.style = Paint.Style.FILL
    cv.drawOval(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), p)
  }

  override fun fillRect(x: Double, y: Double, w: Double, h: Double) {
    p.style = Paint.Style.FILL
    cv.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), p)
  }

  private companion object {
    const val OPAQUE = -0x1000000   // 0xFF000000
  }
}
