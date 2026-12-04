// PNG export (with dpi and parameters embedded), sidecar JSON,
// re-import from JSON or PNG, and MP4 export through ffmpeg.
// (processing.data.JSONObject is written out in full: the org.json jar in code/ has a class of the same name.)

import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.IIOImage;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.ImageInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

final String PNG_META_KEY = "wavegen";
final String PNG_FORMAT = "javax_imageio_png_1.0";

volatile boolean jobBusy = false;
volatile String jobStatus = "";
volatile float jobProgress = 0;

String baseName(Composition c) {
  String ts = new java.text.SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
  return "wave_" + ts + "_s" + c.seed;
}

File exportDir() {
  File d = new File(sketchPath("exports"));
  d.mkdirs();
  return d;
}

// Bytes needed for one RGB buffer plus room for the PNG encoder.
boolean enoughMemory(long pixels) {
  Runtime rt = Runtime.getRuntime();
  long free = rt.maxMemory() - (rt.totalMemory() - rt.freeMemory());
  return free > pixels * 4L * 2L;
}

void writePng(BufferedImage img, File f, int dpi, String json) throws IOException {
  ImageWriter w = ImageIO.getImageWritersByFormatName("png").next();
  ImageWriteParam param = w.getDefaultWriteParam();
  IIOMetadata meta = w.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(img), param);

  IIOMetadataNode root = new IIOMetadataNode(PNG_FORMAT);
  IIOMetadataNode phys = new IIOMetadataNode("pHYs");
  String ppm = "" + Math.round(dpi / 0.0254);
  phys.setAttribute("pixelsPerUnitXAxis", ppm);
  phys.setAttribute("pixelsPerUnitYAxis", ppm);
  phys.setAttribute("unitSpecifier", "meter");
  root.appendChild(phys);

  if (json != null) {
    IIOMetadataNode itxt = new IIOMetadataNode("iTXt");
    IIOMetadataNode entry = new IIOMetadataNode("iTXtEntry");
    entry.setAttribute("keyword", PNG_META_KEY);
    entry.setAttribute("compressionFlag", "TRUE");
    entry.setAttribute("compressionMethod", "0");
    entry.setAttribute("languageTag", "");
    entry.setAttribute("translatedKeyword", "");
    entry.setAttribute("text", json);
    itxt.appendChild(entry);
    root.appendChild(itxt);
  }
  meta.mergeTree(PNG_FORMAT, root);

  f.delete();
  ImageOutputStream ios = ImageIO.createImageOutputStream(f);
  try {
    w.setOutput(ios);
    w.write(null, new IIOImage(img, null, meta), param);
  } finally {
    ios.close();
    w.dispose();
  }
}

// Reads the embedded parameter JSON from one of our PNGs (no pixel decoding).
String readPngJson(File f) throws IOException {
  ImageInputStream iis = ImageIO.createImageInputStream(f);
  try {
    ImageReader r = ImageIO.getImageReadersByFormatName("png").next();
    r.setInput(iis, true, false);
    IIOMetadata meta = r.getImageMetadata(0);
    org.w3c.dom.Node root = meta.getAsTree(PNG_FORMAT);
    for (org.w3c.dom.Node n = root.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (!n.getNodeName().equals("iTXt") && !n.getNodeName().equals("tEXt")) continue;
      for (org.w3c.dom.Node e = n.getFirstChild(); e != null; e = e.getNextSibling()) {
        org.w3c.dom.NamedNodeMap at = e.getAttributes();
        if (at == null || at.getNamedItem("keyword") == null) continue;
        if (!at.getNamedItem("keyword").getNodeValue().equals(PNG_META_KEY)) continue;
        org.w3c.dom.Node v = at.getNamedItem("text");
        if (v == null) v = at.getNamedItem("value");
        if (v != null) return v.getNodeValue();
      }
    }
    r.dispose();
  } finally {
    iis.close();
  }
  return null;
}

Composition loadCompositionFile(File f) throws IOException {
  String name = f.getName().toLowerCase();
  String text;
  if (name.endsWith(".png")) {
    text = readPngJson(f);
    if (text == null) {
      File side = new File(f.getParentFile(), f.getName().replaceAll("(?i)\\.png$", ".json"));
      if (!side.exists()) throw new IOException("PNG enthält keine Parameter, und keine Sidecar-JSON gefunden");
      text = new String(java.nio.file.Files.readAllBytes(side.toPath()), "UTF-8");
    }
  } else {
    text = new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8");
  }
  processing.data.JSONObject o = parseJSONObject(text);
  if (o == null) throw new IOException("JSON nicht lesbar");
  if (o.hasKey("appVersion") && !o.getString("appVersion").equals(APP_VERSION)) {
    println("Hinweis: Datei stammt von Version " + o.getString("appVersion") + ", aktuell " + APP_VERSION + ".");
  }
  return Composition.fromJsonString(text);
}

// ---------- PNG + JSON export job ----------

void startPngExport(final Composition c, final double anim, final File outDir, final Runnable done) {
  if (jobBusy) { jobStatus = "Export läuft bereits"; return; }
  jobBusy = true;
  jobProgress = 0;
  new Thread(new Runnable() {
    public void run() {
      try {
        exportPngNow(c, anim, outDir);
      } catch (Throwable t) {
        jobStatus = "Export fehlgeschlagen: " + t;
        t.printStackTrace();
      } finally {
        jobBusy = false;
        if (done != null) done.run();
      }
    }
  }, "png-export").start();
}

File exportPngNow(Composition c, double anim, File outDir) throws IOException {
  int w = c.pxW(), h = c.pxH();
  if (!enoughMemory((long) w * h)) {
    long need = (long) w * h * 8 / (1024 * 1024);
    throw new IOException("Zu wenig Java-Speicher für " + w + " x " + h + " px (ca. " + need
      + " MB nötig). In Processing unter Einstellungen den maximalen Speicher erhöhen.");
  }
  String base = baseName(c);
  long t0 = System.currentTimeMillis();
  jobStatus = "Rendere " + w + " x " + h + " px …";
  jobProgress = 0.1;
  BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
  Graphics2D g2 = img.createGraphics();
  renderer.render(c, g2, w / (double) c.fullW(), anim, null);   // sound: c.sound snapshot, if any
  g2.dispose();

  jobStatus = "Schreibe PNG …";
  jobProgress = 0.6;
  processing.data.JSONObject j = parseJSONObject(c.toJsonString(0));
  j.setFloat("animationPhase", (float) anim);
  String json = j.toString();
  File png = new File(outDir, base + ".png");
  writePng(img, png, c.dpi, json);
  saveStrings(new File(outDir, base + ".json").getAbsolutePath(), new String[] { j.format(2) });

  jobProgress = 1;
  jobStatus = "Gespeichert: " + png.getName() + " (" + (System.currentTimeMillis() - t0) / 1000.0 + " s)";
  println(jobStatus);
  return png;
}

// ---------- MP4 via ffmpeg ----------

String[] VIDEO_PRESETS = { "1920x1080", "1080x1920", "3840x2160", "2160x3840", "1080x1080", "Format 2000px" };

int[] videoSize(Composition c) {
  String p = VIDEO_PRESETS[constrain(c.videoPreset, 0, VIDEO_PRESETS.length - 1)];
  if (p.startsWith("Format")) {
    double s = 2000.0 / Math.max(c.fullW(), c.fullH());
    int w = (int) Math.round(c.fullW() * s) / 2 * 2, h = (int) Math.round(c.fullH() * s) / 2 * 2;
    return new int[] { w, h };
  }
  String[] wh = p.split("x");
  return new int[] { Integer.parseInt(wh[0]), Integer.parseInt(wh[1]) };
}

String findFfmpeg() {
  File cfg = new File(dataPath("config.json"));
  if (cfg.exists()) {
    try {
      processing.data.JSONObject o = loadJSONObject(cfg);
      if (o.hasKey("ffmpeg") && o.getString("ffmpeg").length() > 0) return o.getString("ffmpeg");
    } catch (Exception e) { }
  }
  String[] candidates = { "/opt/homebrew/bin/ffmpeg", "/usr/local/bin/ffmpeg", "/usr/bin/ffmpeg",
    "C:\\ffmpeg\\bin\\ffmpeg.exe" };
  for (String s : candidates) if (new File(s).exists()) return s;
  return "ffmpeg";   // hope it is on PATH
}

void startVideoExport(final Composition c, final File outDir) {
  if (jobBusy) { jobStatus = "Export läuft bereits"; return; }
  jobBusy = true;
  jobProgress = 0;
  new Thread(new Runnable() {
    public void run() {
      try {
        exportVideoNow(c, outDir);
      } catch (Throwable t) {
        jobStatus = "Video fehlgeschlagen: " + t.getMessage();
        t.printStackTrace();
      } finally {
        jobBusy = false;
      }
    }
  }, "video-export").start();
}

File exportVideoNow(Composition c, File outDir) throws Exception {
  int[] wh = videoSize(c);
  int w = wh[0], h = wh[1];
  int fps = Math.max(1, c.videoFps);
  int loops = Math.max(1, c.videoLoops);
  int framesPerLoop = Math.max(1, Math.round(c.loopSeconds * fps));
  int frames = framesPerLoop * loops;
  String base = baseName(c);
  File mp4 = new File(outDir, base + ".mp4");
  File log = new File(outDir, base + "_ffmpeg.log");

  ProcessBuilder pb = new ProcessBuilder(findFfmpeg(), "-y",
    "-f", "rawvideo", "-pix_fmt", "bgr0", "-s", w + "x" + h, "-r", "" + fps, "-i", "-",
    "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "18", "-preset", "medium",
    "-movflags", "+faststart", mp4.getAbsolutePath());
  pb.redirectErrorStream(true);
  pb.redirectOutput(log);
  Process proc;
  try {
    proc = pb.start();
  } catch (IOException e) {
    throw new IOException("ffmpeg nicht gefunden. Pfad in data/config.json eintragen (siehe README).");
  }
  OutputStream os = new BufferedOutputStream(proc.getOutputStream(), 1 << 20);
  ByteBuffer bb = ByteBuffer.allocate(w * h * 4).order(ByteOrder.LITTLE_ENDIAN);
  long t0 = System.currentTimeMillis();
  try {
    for (int fr = 0; fr < frames; fr++) {
      double anim = (fr % framesPerLoop) / (double) framesPerLoop;
      BufferedImage img = renderer.renderImage(c, w, h, anim, null);
      int[] px = ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
      bb.clear();
      bb.asIntBuffer().put(px);
      os.write(bb.array());
      jobProgress = (fr + 1) / (float) frames;
      jobStatus = "Video: Frame " + (fr + 1) + " / " + frames;
    }
  } finally {
    os.close();
  }
  int code = proc.waitFor();
  if (code != 0) throw new IOException("ffmpeg Fehlercode " + code + ", siehe " + log.getName());
  log.delete();
  saveStrings(new File(outDir, base + ".json").getAbsolutePath(), new String[] { c.toJsonString(2) });
  jobStatus = "Video gespeichert: " + mp4.getName() + " (" + (System.currentTimeMillis() - t0) / 1000 + " s)";
  println(jobStatus);
  return mp4;
}
