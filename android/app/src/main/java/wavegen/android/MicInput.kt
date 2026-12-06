package wavegen.android

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import wavegen.core.sound.SoundAnalyzer
import wavegen.core.sound.SoundSource

/**
 * Microphone into the core's SoundAnalyzer. The analyzer keeps the last
 * seconds of four band levels, which the layers read while drawing.
 */
class MicInput {
  @Volatile var analyzer: SoundAnalyzer? = null
    private set
  @Volatile var running = false
    private set
  var error = ""
    private set

  var sensitivity = 1.5f
    set(v) { field = v; analyzer?.sensitivity = v }
  var smoothing = 0.6f
    set(v) { field = v; analyzer?.smoothing = v }

  private var record: AudioRecord? = null
  private var thread: Thread? = null

  /** Needs the RECORD_AUDIO permission. */
  fun start(): Boolean {
    if (running) return true
    val rate = 44100
    val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
    if (min <= 0) { error = "Kein Audioeingang"; return false }
    val rec = try {
      // VOICE_RECOGNITION: usually without automatic gain and noise suppression, better for music
      AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 4096) * 2)
    } catch (e: SecurityException) {
      error = "Keine Mikrofon-Erlaubnis"; return false
    } catch (e: IllegalArgumentException) {
      error = e.message ?: "Mikrofon nicht verfügbar"; return false
    }
    if (rec.state != AudioRecord.STATE_INITIALIZED) {
      rec.release(); error = "Mikrofon nicht verfügbar"; return false
    }
    val an = SoundAnalyzer(rate.toFloat()).also {
      it.sensitivity = sensitivity
      it.smoothing = smoothing
    }
    analyzer = an
    record = rec
    rec.startRecording()
    running = true
    error = ""
    thread = Thread({
      val buf = ShortArray(512)
      while (running) {
        val n = rec.read(buf, 0, buf.size)
        if (n > 0) an.process(buf, 0, n)
      }
    }, "mic-input").apply { isDaemon = true; start() }
    return true
  }

  fun stop() {
    running = false
    thread?.join(300)
    thread = null
    record?.let {
      try { it.stop() } catch (_: IllegalStateException) { }
      it.release()
    }
    record = null
  }

  /** Live source for rendering, or null when off. */
  fun source(): SoundSource? = if (running) analyzer?.history else null
}
