# wavecore

Die Wellen-Mathematik des WaveGenerators als reines Java-Modul (Java 11), ohne Processing,
ohne AWT, ohne Android-API. Der Processing-Sketch nutzt es als `WaveGenerator/code/wavecore.jar`,
die Android-App bindet es als Gradle-Modul ein. Beide rendern damit exakt dieselben Bilder aus demselben JSON.

| Paket / Klasse | Inhalt |
| --- | --- |
| `Composition` | Das ganze Bild: Format, Seed, Hintergrund, Palette, Layer, JSON lesen und schreiben |
| `WaveLayer`, `LineBundleLayer`, `RibbonLayer`, `ParticleLayer`, `SignalLayer`, `BarsLayer`, `AreasLayer` | Parameter (`ParamDef`) und Wellenberechnung je Layer-Typ |
| `Shapes` | Gemeinsame Bausteine der neuen Layer: Hüllkurve, Zufallshöhen mit nahtloser Loop-Bewegung, Glüh-Strich |
| `SceneRenderer` | Zeichnet eine Composition auf eine `WaveCanvas` |
| `WaveCanvas` | Schnittstelle zur Zeichenfläche (Desktop: Java2D im Sketch, Android: `android.graphics.Canvas`) |
| `Palette`, `Colors`, `PaletteGenerator`, `PaletteIO` | Paletten, Oklab, Harmonie-Generator, Import/Export (Text, GPL, ASE) |
| `Noise3`, `Seeds` | Perlin-Noise und Seeds, damit jedes Bild reproduzierbar ist |
| `sound.SoundAnalyzer` | Aus Audio-Samples vier geglättete, selbstregelnde Pegel: Gesamt, Bass, Mitten, Höhen |
| `sound.SoundHistory`, `sound.SoundSnapshot` | Pegelverlauf der letzten Sekunden (live) bzw. eingefroren im JSON |

## Bauen

```
./gradlew test               # Tests
./gradlew installToSketch    # wavecore.jar + org.json nach ../WaveGenerator/code/
```

Nach jeder Änderung am Modul `installToSketch` ausführen, sonst sieht der Sketch die Änderung nicht.

## Benutzen

```java
Composition c = Composition.fromJsonString(json);       // oder Composition.createDefault(palette)
SceneRenderer.render(c, canvas, pxPerMm, anim, sound);  // anim 0..1 = eine nahtlose Loop
```

`pxPerMm` ist der Maßstab (Bildbreite in Pixeln / `c.fullW()`), `sound` die Live-Quelle oder `null`
(dann gilt der im JSON eingefrorene Schall, falls vorhanden).

## Schall

```java
SoundAnalyzer an = new SoundAnalyzer(44100);
an.process(samples, 0, n);              // float -1..1 oder short (PCM 16 bit), beliebig große Blöcke
SceneRenderer.render(c, canvas, s, anim, an.history);
```

Der Analysator rechnet mit 60 Pegelwerten pro Sekunde und hält 8 Sekunden Verlauf. Jedes Band regelt
sich gegen seinen eigenen Spitzenwert der letzten Sekunden, leise Räume und laute Musik nutzen also beide den vollen Bereich.
`sensitivity` und `smoothing` lassen sich live setzen.

Jeder Layer hat die Parametergruppe *Schall*: Stärke (0 = aus), Band, Amplitude bei Stille,
Quelle (vorn, Mitte, hinten), Verzögerung über die Schar in Sekunden und Dämpfung über die Schar.
Die Quell-Linie bekommt den aktuellen Pegel, jede weitere Linie den Pegel von *Abstand × Verzögerung*
Sekunden vorher, gedämpft mit e^(−5 · Dämpfung · Abstand). „Vorn“ ist die zuletzt gezeichnete Linie
(oben liegend), die Welle läuft also von vorne nach hinten. Beim Partikelfeld sind die Reihen die Linien,
die Quelle „vorn" ist die vorderste Reihe. Bei Balken ist „vorn“ links.

## Android

In `settings.gradle` der App:

```groovy
include ':wavecore'
project(':wavecore').projectDir = new File(rootDir, '../wavecore')
```

In `app/build.gradle`, ohne org.json (Android hat es eingebaut):

```groovy
implementation(project(':wavecore')) { exclude group: 'org.json', module: 'json' }
```

Der Kern nutzt nur den Teil von org.json, den auch Android hat.

Mikrofon: `AudioRecord` mit `ENCODING_PCM_16BIT`, mono, 44100 Hz, Blöcke an `an.process(short[], 0, n)`.
Für Musik, die auf dem Handy läuft, geht seit Android 10 `AudioPlaybackCaptureConfiguration`
(nur bei Apps, die das erlauben); sonst das Mikrofon.

Skizze einer `WaveCanvas` für Android (Java2D-Semantik: `setAlpha` ist eine zusätzliche Deckkraft auf die Farbe):

```java
class AndroidWaveCanvas implements WaveCanvas {
  final Canvas cv; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final Path path = new Path();
  float layerAlpha = 1, colorAlpha = 1;
  final ArrayDeque<Float> alphas = new ArrayDeque<>();
  AndroidWaveCanvas(Canvas cv) { this.cv = cv; p.setStrokeJoin(Paint.Join.ROUND); }
  public void scale(double s) { cv.scale((float) s, (float) s); }
  public void save() { cv.save(); alphas.push(layerAlpha); }
  public void restore() { cv.restore(); layerAlpha = alphas.pop(); applyAlpha(); }
  public void rotate(double rad, double cx, double cy) { cv.rotate((float) Math.toDegrees(rad), (float) cx, (float) cy); }
  public void setAlpha(double a) { layerAlpha = (float) Math.max(0, Math.min(1, a)); applyAlpha(); }
  void applyAlpha() { p.setAlpha(Math.round(255 * layerAlpha * colorAlpha)); }
  public void setColor(int rgb, double a) { p.setShader(null); p.setColor(0xFF000000 | rgb); colorAlpha = (float) a; applyAlpha(); }
  public void setGradient(Gradient g) {   // in echt: Shader je Gradient-Objekt cachen
    int[] cs = new int[g.colors.length];
    for (int k = 0; k < cs.length; k++) cs[k] = 0xFF000000 | g.colors[k];
    p.setShader(new LinearGradient((float) g.x0, 0, (float) g.x1, 0, cs, g.fractions, Shader.TileMode.MIRROR));
    colorAlpha = 1; applyAlpha();
  }
  public void setVerticalGradient(int a, double y0, int b, double y1) {
    p.setShader(new LinearGradient(0, (float) y0, 0, (float) y1, 0xFF000000 | a, 0xFF000000 | b, Shader.TileMode.CLAMP));
    colorAlpha = 1; applyAlpha();
  }
  public void setRadialGradient(double cx, double cy, double r, int a, int b) {
    p.setShader(new RadialGradient((float) cx, (float) cy, (float) r, 0xFF000000 | a, 0xFF000000 | b, Shader.TileMode.CLAMP));
    colorAlpha = 1; applyAlpha();
  }
  public void setStroke(double w, boolean round) { p.setStrokeWidth((float) w); p.setStrokeCap(round ? Paint.Cap.ROUND : Paint.Cap.BUTT); }
  public void strokePolyline(double[] xs, double[] ys, int a, int b) {
    path.rewind(); path.moveTo((float) xs[a], (float) ys[a]);
    for (int k = a + 1; k <= b; k++) path.lineTo((float) xs[k], (float) ys[k]);
    p.setStyle(Paint.Style.STROKE); cv.drawPath(path, p);
  }
  public void fillBand(double[] xs, double[] top, double[] bot, double dy) {
    path.rewind(); path.moveTo((float) xs[0], (float) (top[0] + dy));
    for (int k = 1; k < xs.length; k++) path.lineTo((float) xs[k], (float) (top[k] + dy));
    for (int k = xs.length - 1; k >= 0; k--) path.lineTo((float) xs[k], (float) (bot[k] + dy));
    path.close(); p.setStyle(Paint.Style.FILL); cv.drawPath(path, p);
  }
  public void fillEllipse(double x, double y, double w, double h) { p.setStyle(Paint.Style.FILL); cv.drawOval((float) x, (float) y, (float) (x + w), (float) (y + h), p); }
  public void fillRect(double x, double y, double w, double h) { p.setStyle(Paint.Style.FILL); cv.drawRect((float) x, (float) y, (float) (x + w), (float) (y + h), p); }
}
```

Android zeichnet mit eigener Kantenglättung, die Bilder sind daher sehr ähnlich, aber nicht pixelgleich zum Desktop.
Für flüssige 60 fps im Vollbild: kleinere Linienzahl, `pxPerMm` passend zur Bildschirmbreite, und auf einer
`SurfaceView` bzw. `TextureView` in einem eigenen Thread zeichnen.
