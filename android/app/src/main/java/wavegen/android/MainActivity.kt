package wavegen.android

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Toast
import wavegen.core.Composition
import wavegen.core.PaletteGenerator
import wavegen.core.PngMeta
import java.util.Random
import kotlin.math.abs

/**
 * Full-screen, sound-reactive wave animation.
 * Swipe left/right: next/previous preset. Double tap: new seed and colours.
 * Long press: menu (load JSON/PNG from the desktop, microphone, sensitivity, info).
 */
class MainActivity : Activity() {

  private lateinit var view: WaveView
  private val mic = MicInput()
  private val presets = ArrayList<Pair<String, String>>()   // name, JSON
  private var index = 0
  private var current: Composition? = null
  private var micWanted = true
  private val rnd = Random()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    view = WaveView(this)
    setContentView(view)
    hideSystemBars()

    val prefs = getPreferences(MODE_PRIVATE)
    loadPresets()
    index = prefs.getInt("preset", 0).coerceIn(0, maxOf(0, presets.size - 1))
    micWanted = prefs.getBoolean("mic", true)
    mic.sensitivity = prefs.getFloat("sensitivity", 1.5f)
    val saved = prefs.getString("composition", null)
    if (saved != null) runCatching { show(Composition.fromJsonString(saved), null) }
    if (current == null) showPreset(index)

    val gestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
      override fun onDown(e: MotionEvent) = true

      override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
        if (e1 == null) return false
        val dx = e2.x - e1.x
        if (abs(dx) < abs(e2.y - e1.y) || abs(dx) < view.width / 8f) return false
        showPreset(if (dx < 0) index + 1 else index - 1)
        return true
      }

      override fun onDoubleTap(e: MotionEvent): Boolean {
        reroll(true)
        return true
      }

      override fun onLongPress(e: MotionEvent) = showMenu()
    })
    view.setOnTouchListener { _, ev -> gestures.onTouchEvent(ev) }

    view.flash(getString(R.string.hint_gestures), 5000)
  }

  override fun onResume() {
    super.onResume()
    hideSystemBars()
    view.resume()
    if (micWanted) startMic(ask = true)
  }

  override fun onPause() {
    super.onPause()
    mic.stop()
    view.sound = null
    view.pause()
    val e = getPreferences(MODE_PRIVATE).edit()
      .putInt("preset", index)
      .putBoolean("mic", micWanted)
      .putFloat("sensitivity", mic.sensitivity)
    current?.let { e.putString("composition", it.toJsonString(0)) }
    e.apply()
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) hideSystemBars()
  }

  // ---------------- pictures ----------------

  private fun loadPresets() {
    val files = assets.list("presets")?.filter { it.endsWith(".json") }?.sorted() ?: emptyList()
    for (f in files) {
      val json = assets.open("presets/$f").bufferedReader(Charsets.UTF_8).use { it.readText() }
      val name = f.removeSuffix(".json").replace(Regex("^\\d+-"), "").replace('-', ' ')
      presets.add(name to json)
    }
  }

  private fun showPreset(i: Int) {
    if (presets.isEmpty()) {
      show(Composition.createDefault(null), getString(R.string.preset_default))
      return
    }
    index = ((i % presets.size) + presets.size) % presets.size
    val (name, json) = presets[index]
    show(Composition.fromJsonString(json), "${index + 1}/${presets.size}  $name")
  }

  private fun show(c: Composition, label: String?) {
    current = c
    view.composition = c
    if (label != null) view.flash(label)
  }

  /** New seed and a new harmony palette; the shapes keep their parameters. */
  private fun reroll(colours: Boolean) {
    val c = current?.copy() ?: return
    c.seed = rnd.nextLong() and 0xFFFFFFFFFFFFL
    if (colours) {
      val dark = luminance(c.bg1) < 0.4
      val harmony = rnd.nextInt(PaletteGenerator.HARMONIES.size)
      c.palette = PaletteGenerator.generatePalette(harmony, 5, rnd.nextDouble() * 360, 0.16,
        if (dark) 0.72 else 0.6, 0.3, rnd)
      for (l in c.layers) l.palette = null
    }
    show(c, if (colours) getString(R.string.msg_new_palette, c.palette.name) else getString(R.string.msg_new_seed))
  }

  private fun luminance(rgb: Int): Double =
    (0.2126 * (rgb shr 16 and 255) + 0.7152 * (rgb shr 8 and 255) + 0.0722 * (rgb and 255)) / 255

  // ---------------- menu ----------------

  private fun showMenu() {
    val items = arrayOf(
      getString(R.string.menu_reroll),
      getString(R.string.menu_new_seed),
      getString(if (mic.running) R.string.menu_mic_off else R.string.menu_mic_on),
      getString(R.string.menu_more_sensitive),
      getString(R.string.menu_less_sensitive),
      getString(if (view.highQuality) R.string.menu_quality_fast else R.string.menu_quality_high),
      getString(if (view.showInfo) R.string.menu_info_hide else R.string.menu_info_show),
      getString(R.string.menu_open_file)
    )
    AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
      .setItems(items) { _, which ->
        when (which) {
          0 -> reroll(true)
          1 -> reroll(false)
          2 -> if (mic.running) {
            micWanted = false
            mic.stop()
            view.sound = null
            view.flash(getString(R.string.menu_mic_off))
          } else {
            micWanted = true
            startMic(ask = true)
          }
          3 -> setSensitivity(mic.sensitivity * 1.35f)
          4 -> setSensitivity(mic.sensitivity / 1.35f)
          5 -> { view.highQuality = !view.highQuality; view.flash(getString(if (view.highQuality) R.string.menu_quality_high else R.string.menu_quality_fast)) }
          6 -> view.showInfo = !view.showInfo
          7 -> openFile()
        }
      }
      .show()
  }

  private fun setSensitivity(v: Float) {
    mic.sensitivity = v.coerceIn(0.2f, 8f)
    view.flash(getString(R.string.msg_sensitivity, mic.sensitivity))
  }

  // ---------------- microphone ----------------

  private fun startMic(ask: Boolean) {
    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
      if (ask) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
      return
    }
    if (mic.start()) {
      view.sound = mic.source()
    } else {
      view.flash(getString(R.string.msg_mic_error, mic.errorDetail ?: getString(mic.errorRes)))
    }
  }

  override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    if (requestCode != REQ_MIC) return
    if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
      startMic(ask = false)
    } else {
      micWanted = false
      view.flash(getString(R.string.msg_no_mic_permission), 4000)
    }
  }

  // ---------------- files ----------------

  private fun openFile() {
    val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
      addCategory(Intent.CATEGORY_OPENABLE)
      type = "*/*"
      putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/json", "image/png", "text/plain", "application/octet-stream"))
    }
    startActivityForResult(i, REQ_OPEN)
  }

  @Deprecated("Activity result API without AndroidX")
  override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
    super.onActivityResult(requestCode, resultCode, data)
    if (requestCode != REQ_OPEN || resultCode != RESULT_OK) return
    val uri: Uri = data?.data ?: return
    try {
      val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return
      val json = PngMeta.readJson(bytes) ?: String(bytes, Charsets.UTF_8)
      show(Composition.fromJsonString(json), getString(R.string.msg_loaded))
    } catch (e: Exception) {
      Toast.makeText(this, getString(R.string.msg_unreadable, e.message ?: e.javaClass.simpleName), Toast.LENGTH_LONG).show()
    }
  }

  // ---------------- full screen ----------------

  @Suppress("DEPRECATION")
  private fun hideSystemBars() {
    if (Build.VERSION.SDK_INT >= 30) {
      window.insetsController?.let {
        it.hide(WindowInsets.Type.systemBars())
        it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      }
    } else {
      window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
    }
  }

  private companion object {
    const val REQ_MIC = 1
    const val REQ_OPEN = 2
  }
}
