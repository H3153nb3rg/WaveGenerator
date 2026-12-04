// WaveGenerator – abstract wave graphics for art prints.
//
// Main window: preview. Second window: controls (ControlP5).
// Keys (main window):
//   R  new seed            X  randomize everything     V  variation
//   E  export PNG + JSON   S  save JSON only           L  load JSON / PNG
//   M  export MP4          SPACE  play / pause         Z / Y  undo / redo
//   P  palette from clipboard  G  generate a harmony palette
//   A  microphone on / off (layers with "Schall-Stärke" > 0 react)
//
// The wave maths, model and sound analysis are in ../wavecore (pure Java,
// shared with the Android app); code/wavecore.jar is its build.
//
// Batch mode (no windows), e.g. for re-rendering a saved JSON:
//   processing cli --sketch=WaveGenerator --run --batch in.json [outDir]

import controlP5.*;
import java.util.*;
import java.io.*;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.BasicStroke;
import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.RenderingHints;
import java.awt.GradientPaint;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.MultipleGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.concurrent.ConcurrentLinkedQueue;
import javax.sound.sampled.*;
import wavegen.core.*;
import wavegen.core.sound.*;

final String APP_VERSION = WaveCore.VERSION;

Composition comp;
Renderer renderer = new Renderer();
PaletteLibrary palettes;
History history;
ControlFrame ui;
ConcurrentLinkedQueue<Runnable> tasks = new ConcurrentLinkedQueue<Runnable>();

boolean dirty = true;
volatile boolean uiDirty = true;      // control window must re-read the model
volatile boolean layersChanged = true; // control window must rebuild layer controls
int selectedLayer = 0;

boolean playing = false;
double animT = 0;
long lastFrameMs = 0;

PImage previewImg;
BufferedImage previewBuf;
int prevX, prevY, prevW, prevH;
float lastRenderMs = 0;
int lastWinW, lastWinH;
String status = "";
long changeMs = 0;
boolean batchMode = false;

void settings() {
  batchMode = args != null && args.length > 0 && args[0].equals("--batch");
  if (batchMode) size(100, 100);
  else size(820, 1000);
}

void setup() {
  palettes = new PaletteLibrary(new File(dataPath("palettes")));

  if (batchMode) {
    runBatch();
    exit();
    return;
  }

  surface.setTitle("WaveGenerator " + APP_VERSION + " – Vorschau");
  surface.setResizable(true);
  surface.setLocation(980, 10);
  comp = Composition.createDefault(palettes.get("Spektrum weich"));
  history = new History();
  history.push(comp);

  ui = new ControlFrame();
  PApplet.runSketch(new String[] { "WaveGenerator Steuerung" }, ui);
  lastFrameMs = millis();
}

void runBatch() {
  try {
    File in = new File(args[1]);
    File out = args.length > 2 ? new File(args[2]) : exportDir();
    out.mkdirs();
    Composition c = loadCompositionFile(in);
    File png = exportPngNow(c, 0, out);
    println("Batch fertig: " + png.getAbsolutePath());
  } catch (Exception e) {
    println("Batch fehlgeschlagen: " + e);
    e.printStackTrace();
  }
}

void draw() {
  if (batchMode) return;
  Runnable r;
  while ((r = tasks.poll()) != null) {
    try { r.run(); } catch (Exception e) { status = "Fehler: " + e.getMessage(); e.printStackTrace(); }
  }

  long now = millis();
  if (playing) {
    animT = (animT + (now - lastFrameMs) / 1000.0 / Math.max(0.5, comp.loopSeconds)) % 1.0;
    dirty = true;
  }
  lastFrameMs = now;

  if (mic.running) {
    mic.applySettings();
    if (comp.usesSound()) dirty = true;
  }

  if (width != lastWinW || height != lastWinH) { dirty = true; lastWinW = width; lastWinH = height; }
  if (dirty) {
    renderPreview();
    dirty = false;
  }

  background(38);
  if (previewImg != null) image(previewImg, prevX, prevY);
  drawTrimMarks();
  drawHud();
  history.tick();
}

void renderPreview() {
  int availW = width - 40, availH = height - 70;
  double s = Math.min(availW / (double) comp.fullW(), availH / (double) comp.fullH());
  int w = Math.max(1, (int) Math.round(comp.fullW() * s));
  int h = Math.max(1, (int) Math.round(comp.fullH() * s));
  if (previewBuf == null || previewBuf.getWidth() != w || previewBuf.getHeight() != h) {
    previewBuf = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    previewImg = createImage(w, h, RGB);
  }
  long t0 = System.nanoTime();
  Graphics2D g2 = previewBuf.createGraphics();
  renderer.render(comp, g2, w / (double) comp.fullW(), animT, mic.source());
  g2.dispose();
  previewBuf.getRGB(0, 0, w, h, previewImg.pixels, 0, w);
  previewImg.updatePixels();
  lastRenderMs = (System.nanoTime() - t0) / 1e6f;
  prevW = w; prevH = h;
  prevX = (width - w) / 2;
  prevY = 20 + (availH - h) / 2;
}

void drawTrimMarks() {
  if (comp.bleedMm <= 0 || previewImg == null) return;
  float s = prevW / comp.fullW();
  float b = comp.bleedMm * s;
  noFill();
  stroke(255, 40, 80, 140);
  strokeWeight(1);
  rect(prevX + b, prevY + b, prevW - 2 * b, prevH - 2 * b);
}

void drawHud() {
  fill(220);
  noStroke();
  textSize(12);
  textAlign(LEFT, BOTTOM);
  String fmt = comp.formatName + (comp.landscape ? " quer" : "") + "  " + nf(comp.pageW(), 0, 0) + " x " + nf(comp.pageH(), 0, 0)
    + " mm  +" + nf(comp.bleedMm, 0, 1) + " mm Beschnitt  " + comp.dpi + " dpi = " + comp.pxW() + " x " + comp.pxH() + " px";
  text(fmt, 20, height - 30);
  String line2 = "Seed " + comp.seed + "   Vorschau " + nf(lastRenderMs, 0, 0) + " ms"
    + (playing ? "   ▶ " + nf((float) (animT * comp.loopSeconds), 0, 1) + " s" : "")
    + (mic.running ? "   ♪ " + mic.deviceName : "");
  String st = jobBusy || jobStatus.length() > 0 ? jobStatus : status;
  text(line2 + (st.length() > 0 ? "   |   " + st : ""), 20, height - 12);
  if (jobBusy) {
    fill(80);
    rect(20, height - 50, width - 40, 4);
    fill(120, 200, 255);
    rect(20, height - 50, (width - 40) * jobProgress, 4);
  }
}

// ---------- model changes (always on this thread) ----------

void post(Runnable r) { tasks.add(r); }

void changed() {
  dirty = true;
  changeMs = millis();
}

void replaceComposition(Composition c, boolean record) {
  comp = c;
  selectedLayer = constrain(selectedLayer, 0, Math.max(0, comp.layers.size() - 1));
  dirty = true;
  uiDirty = true;
  layersChanged = true;
  if (record) history.push(comp);
}

WaveLayer currentLayer() {
  if (comp.layers.isEmpty()) return null;
  selectedLayer = constrain(selectedLayer, 0, comp.layers.size() - 1);
  return comp.layers.get(selectedLayer);
}

void newSeed() {
  comp.seed = new Random().nextLong() & 0xFFFFFFFFFFFFL;
  uiDirty = true;
  changed();
}

void randomizeAll() {
  Random r = new Random();
  comp.seed = r.nextLong() & 0xFFFFFFFFFFFFL;
  for (WaveLayer l : comp.layers) l.randomize(r, 1);
  uiDirty = true;
  changed();
}

void variation(float amount) {
  Random r = new Random();
  for (WaveLayer l : comp.layers) l.randomize(r, amount);
  uiDirty = true;
  changed();
}

void exportPng() {
  final Composition c = comp.copy();
  SoundSnapshot snap = soundSnapshot(c);
  if (snap != null) c.sound = snap;   // the still keeps the sound of this moment
  startPngExport(c, animT, exportDir(), null);
}

void saveJsonOnly() {
  Composition c = comp.copy();
  SoundSnapshot snap = soundSnapshot(c);
  if (snap != null) c.sound = snap;
  File f = new File(exportDir(), baseName(c) + ".json");
  saveStrings(f.getAbsolutePath(), new String[] { c.toJsonString(2) });
  status = "JSON gespeichert: " + f.getName();
}

void exportVideo() {
  Composition c = comp.copy();
  SoundSnapshot snap = soundSnapshot(c);
  if (snap != null) c.sound = snap;
  startVideoExport(c, exportDir());
}

void loadDialog() {
  selectInput("JSON oder PNG laden", "onLoadSelected", exportDir());
}

public void onLoadSelected(final File f) {
  if (f == null) return;
  post(new Runnable() {
    public void run() {
      try {
        replaceComposition(loadCompositionFile(f), true);
        status = "Geladen: " + f.getName();
      } catch (Exception e) {
        status = "Laden fehlgeschlagen: " + e.getMessage();
      }
    }
  });
}

void importPaletteDialog() {
  selectInput("Palette importieren (.gpl, .ase, .txt, .json)", "onPaletteFileSelected");
}

public void onPaletteFileSelected(final File f) {
  if (f == null) return;
  post(new Runnable() {
    public void run() {
      try {
        Palette p = importPaletteFile(f);
        if (p == null) { status = "Keine Farben gefunden in " + f.getName(); return; }
        applyImportedPalette(p);
      } catch (Exception e) {
        status = "Import fehlgeschlagen: " + e.getMessage();
      }
    }
  });
}

void importPaletteClipboard() {
  String t = readClipboardText();
  if (t == null || t.trim().length() == 0) { status = "Zwischenablage ist leer"; return; }
  Palette p = parsePaletteText(t, "Import " + new java.text.SimpleDateFormat("dd.MM. HH:mm").format(new Date()));
  if (p == null) { status = "Keine Farben in der Zwischenablage gefunden"; return; }
  if (t.contains("palette-vault")) p.source = t.trim();
  applyImportedPalette(p);
}

void applyImportedPalette(Palette p) {
  comp.palette = p;
  status = "Palette importiert: " + p.name + " (" + p.size() + " Farben). Mit \"In Bibliothek speichern\" behalten.";
  uiDirty = true;
  changed();
}

void undo() {
  Composition c = history.undo();
  if (c != null) { replaceComposition(c, false); status = "Rückgängig"; }
}

void redo() {
  Composition c = history.redo();
  if (c != null) { replaceComposition(c, false); status = "Wiederholt"; }
}

void keyPressed() {
  char k = key;
  if (key == ESC) key = 0;   // keep the app open on ESC
  handleKey(k);
}

void handleKey(char key0) {
  char k = Character.toLowerCase(key0);
  if (k == 'r') newSeed();
  else if (k == 'x') randomizeAll();
  else if (k == 'v') variation(ui != null ? ui.variationAmount : 0.1f);
  else if (k == 'e') exportPng();
  else if (k == 's') saveJsonOnly();
  else if (k == 'l') loadDialog();
  else if (k == 'm') exportVideo();
  else if (k == ' ') { playing = !playing; uiDirty = true; dirty = true; }
  else if (k == 'z') undo();
  else if (k == 'y') redo();
  else if (k == 'p') importPaletteClipboard();
  else if (k == 'g') generatePaletteNow();
  else if (k == 'a') toggleMic();
}

// ---------- undo history ----------

class History {
  ArrayList<String> states = new ArrayList<String>();
  int index = -1;

  String snapshot(Composition c) {
    return c.toStableJsonString();
  }

  void push(Composition c) {
    String s = snapshot(c);
    if (index >= 0 && states.get(index).equals(s)) return;
    while (states.size() > index + 1) states.remove(states.size() - 1);
    states.add(s);
    if (states.size() > 200) states.remove(0);
    index = states.size() - 1;
  }

  // records a state ~0.4 s after the last change (slider drags become one step)
  void tick() {
    if (changeMs > 0 && millis() - changeMs > 400) {
      push(comp);
      changeMs = 0;
    }
  }

  Composition undo() {
    if (changeMs > 0) { push(comp); changeMs = 0; }
    if (index <= 0) return null;
    index--;
    return Composition.fromJsonString(states.get(index));
  }

  Composition redo() {
    if (index >= states.size() - 1) return null;
    index++;
    return Composition.fromJsonString(states.get(index));
  }
}
