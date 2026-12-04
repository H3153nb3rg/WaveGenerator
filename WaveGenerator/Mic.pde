// Sound input on the desktop: microphone or any other recording device
// (for music played on the computer, pick a loopback input such as
// "Stereomix" on Windows or BlackHole on macOS). The samples go into the
// core's SoundAnalyzer, which keeps a short history of four band levels.
// Layers with "Schall-Stärke" > 0 read that history while rendering.

float micSensitivity = 1.5;
float micSmoothing = 0.6;
String micDevice = "";          // "" = system default input

class MicInput {
  SoundAnalyzer analyzer;
  TargetDataLine line;
  Thread thread;
  volatile boolean running = false;
  String deviceName = "";
  String error = "";

  // names of all mixers that can record
  ArrayList<String> devices() {
    ArrayList<String> r = new ArrayList<String>();
    for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
      try {
        Mixer m = AudioSystem.getMixer(mi);
        if (m.isLineSupported(new Line.Info(TargetDataLine.class))) r.add(mi.getName());
      } catch (Exception e) { }
    }
    return r;
  }

  boolean start(String mixerName) {
    stop();
    error = "";
    float[] rates = { 44100, 48000 };
    int[] channels = { 1, 2 };
    for (float rate : rates) {
      for (int ch : channels) {
        AudioFormat fmt = new AudioFormat(rate, 16, ch, true, false);
        try {
          line = openLine(mixerName, fmt);
          line.open(fmt, (int) (rate * ch * 2 / 20));   // ~50 ms buffer
          line.start();
          begin(fmt);
          deviceName = mixerName == null || mixerName.length() == 0 ? "Standard-Eingang" : mixerName;
          return true;
        } catch (Exception e) {
          error = e.getMessage() != null ? e.getMessage() : e.toString();
          if (line != null) { try { line.close(); } catch (Exception ex) { } line = null; }
        }
      }
    }
    if (error.length() == 0) error = "kein passendes Audioformat";
    return false;
  }

  TargetDataLine openLine(String mixerName, AudioFormat fmt) throws LineUnavailableException {
    DataLine.Info info = new DataLine.Info(TargetDataLine.class, fmt);
    if (mixerName != null && mixerName.length() > 0) {
      for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
        if (mi.getName().equals(mixerName)) return (TargetDataLine) AudioSystem.getMixer(mi).getLine(info);
      }
    }
    return (TargetDataLine) AudioSystem.getLine(info);
  }

  void begin(final AudioFormat fmt) {
    analyzer = new SoundAnalyzer(fmt.getSampleRate());
    applySettings();
    running = true;
    final TargetDataLine ln = line;
    final int ch = fmt.getChannels();
    thread = new Thread(new Runnable() {
      public void run() {
        byte[] buf = new byte[512 * 2 * ch];
        float[] mono = new float[512];
        while (running) {
          int n = ln.read(buf, 0, buf.length);
          if (n <= 0) continue;
          int frames = n / (2 * ch);
          for (int k = 0; k < frames; k++) {
            float s = 0;
            for (int c = 0; c < ch; c++) {
              int i = (k * ch + c) * 2;
              s += (short) ((buf[i] & 0xFF) | (buf[i + 1] << 8)) / 32768f;
            }
            mono[k] = s / ch;
          }
          analyzer.process(mono, 0, frames);
        }
      }
    }, "mic-input");
    thread.setDaemon(true);
    thread.start();
  }

  void applySettings() {
    if (analyzer == null) return;
    analyzer.sensitivity = micSensitivity;
    analyzer.smoothing = micSmoothing;
  }

  void stop() {
    running = false;
    if (line != null) {
      try { line.stop(); line.close(); } catch (Exception e) { }
      line = null;
    }
    if (thread != null) {
      try { thread.join(500); } catch (InterruptedException e) { }
      thread = null;
    }
  }

  // live source for rendering, or null when off
  SoundSource source() { return running && analyzer != null ? analyzer.history : null; }
}

MicInput mic = new MicInput();

void toggleMic() {
  if (mic.running) {
    mic.stop();
    status = "Mikrofon aus";
  } else if (mic.start(micDevice)) {
    status = "Mikrofon an: " + mic.deviceName + (comp.usesSound() ? "" : "  (Tipp: bei einem Layer unter Schall die Stärke erhöhen)");
  } else {
    status = "Mikrofon nicht verfügbar: " + mic.error;
  }
  uiDirty = true;
  dirty = true;
}

// Frozen copy of the current sound levels for a reproducible still.
SoundSnapshot soundSnapshot(Composition c) {
  if (!mic.running || mic.analyzer == null || !c.usesSound()) return null;
  float maxDelay = 0;
  for (WaveLayer l : c.layers) maxDelay = Math.max(maxDelay, l.f("sndDelay"));
  return mic.analyzer.history.snapshot(maxDelay + 0.1);
}
