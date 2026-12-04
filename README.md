# WaveGenerator

Generator für abstrakte Wellengrafiken als Kunstdrucke, geschrieben in Processing (Java).
Linienbündel und transparente Bänder mit Farbverläufen, viele „fuzzy" Parameter, Export als
PNG bis A2 bei 360 dpi, Sidecar-JSON zur exakten Reproduktion und MP4-Animation über ffmpeg.

![Standardbild](docs/beispiele/standard.png)

## Einrichtung

1. **Processing 4** installieren (getestet mit 4.4).
2. **ControlP5** installieren: in Processing *Sketch → Library importieren → Library hinzufügen…*,
   nach „ControlP5" suchen und installieren (getestet mit 2.2.6).
3. **Speicher erhöhen:** *Datei → Einstellungen →* „Maximal verfügbaren Speicher erhöhen auf" aktivieren
   und z. B. `4096` MB eintragen. Ein A2-Export bei 360 dpi braucht rund 400 MB, der Standardwert reicht nicht.
4. Für Video: **ffmpeg** installieren (macOS: `brew install ffmpeg`, Windows: z. B. `winget install ffmpeg`).
   Wird ffmpeg nicht gefunden, den Pfad in `WaveGenerator/data/config.json` eintragen:
   ```json
   { "ffmpeg": "C:\\ffmpeg\\bin\\ffmpeg.exe" }
   ```
5. `WaveGenerator/WaveGenerator.pde` öffnen und starten.

## Bedienung

Es öffnen sich zwei Fenster: links die **Steuerung** (ControlP5), rechts die **Vorschau**.
Die rote Linie in der Vorschau ist der Endformatrand, außen herum liegt der Beschnitt.

| Reiter | Inhalt |
| --- | --- |
| Bild | Format (A6 bis A2, 30x40, 40x50, Quadrat, eigenes Maß bis 594 mm), Querformat, Beschnitt, dpi, Seed, Würfeln, Hintergrund, Papierkorn, Animation, Undo/Redo |
| Layer | Layer hinzufügen, duplizieren, löschen, sortieren, ein- und ausblenden. Alle Parameter des gewählten Layers als Regler. Das Kästchen links sperrt einen Parameter beim Würfeln. |
| Palette | Bibliothek, Import, Bearbeiten als Hex-Liste, Export, Harmonie-Generator |
| Export | PNG + JSON, nur JSON, Laden, MP4 |

Tasten (im Vorschaufenster, auch im Steuerfenster solange kein Textfeld aktiv ist):

| Taste | Aktion |
| --- | --- |
| R | neuer Seed, Parameter bleiben |
| X | alles würfeln (Seed und alle nicht gesperrten Parameter) |
| V | Variation: kleine Änderungen am aktuellen Stand |
| G | neue Palette mit dem Harmonie-Generator |
| P | Palette aus der Zwischenablage |
| E | PNG + JSON exportieren |
| S | nur JSON speichern |
| L | JSON oder PNG laden |
| M | MP4 exportieren |
| Leertaste | Animation abspielen / anhalten |
| Z / Y | Rückgängig / Wiederholen |

Exporte landen im Ordner `WaveGenerator/exports/` als `wave_<Datum>_<Zeit>_s<Seed>.png` plus `.json`.

## Layer

**Linienbündel:** viele dünne Linien, jede eine leicht verschobene Variante einer Grundwelle
(Sinus mit zwei Oberwellen, Noise, Verzerrung, Einschnürung). Die Gruppe *Fuzzy* sorgt für
Lebendigkeit: Zittern, Lücken, wechselnde Strichstärke und Deckkraft, mehrere versetzte
Skizzen-Durchgänge. Farbmodi: Verlauf entlang x, je Linie, zufällig, diagonal.

Die Gruppe *Dämpfung* bildet gedämpfte Schwingungen ab:

- *Dämpfung entlang x*: Amplitude klingt exponentiell ab (e^(−d·x)), von links, von rechts oder von der Mitte nach außen, ab einem wählbaren Startpunkt.
- *Verzögerung je Linie*: jede Linie ist eine zeitversetzte Kopie ihrer Nachbarin. Verschoben wird das ganze Signal inklusive Noise und Dämpfung, die Schwingung „wandert" so durch die Schar.
- *Scharen-Dämpfung*: jede Linie etwas schwächer als die vorige (positiv: vorne stark, negativ: hinten stark).
- *Noise mitdämpfen*: 1 = Perlin-Noise klingt mit ab, 0 = Noise bleibt in voller Stärke.

| Gedämpft von links, verzögert | Von der Mitte nach außen |
| --- | --- |
| ![](docs/beispiele/gedaempft-links.png) | ![](docs/beispiele/gedaempft-mitte.png) |

**Bänder:** transparente, verdrehte Flächenbänder mit Kantenlinien und Innenlinien,
Farbverlauf entlang x (wie im Referenzbild). *Weiche Kanten* und *Kanten-Zittern* machen sie weicher und unregelmäßiger.

**Partikelfeld:** ein Raster aus Punkten, das per Noise zu einem 3D-Höhenfeld angehoben und
durch eine geneigte Perspektiv-Kamera gezeigt wird. Drei Formen: organisch (weiche Welle),
Terrassen (Höhenstufen) und Kämme (scharfe Grate, „ridged noise"). Dazu Dünung, Nebel nach hinten,
Punktgröße nach Nähe, optionale Linien quer, Raster-Zittern und Lücken. Farbe nach Höhe, x-Position oder Tiefe.

| Organisch | Terrassen | Kämme (mit Linien) |
| --- | --- | --- |
| ![](docs/beispiele/partikel-organisch.png) | ![](docs/beispiele/partikel-terrassen.png) | ![](docs/beispiele/partikel-kaemme.png) |

Alle Maße sind Millimeter. Die Vorschau und ein 360-dpi-Druck zeigen deshalb dasselbe Bild.

## Reproduzierbarkeit

- Jedes Bild ist vollständig durch das JSON beschrieben: Format, Seed, Hintergrund, Palette
  (komplett mit allen Farben) und alle Layer mit allen Parametern.
- Jeder Layer hat einen eigenen Zufallsgenerator, abgeleitet aus Master-Seed und Layer-ID.
  Ein Layer lässt sich so neu würfeln, ohne die anderen zu verändern.
- Das JSON steckt zusätzlich im PNG (iTXt-Chunk `wavegen`). „Laden" akzeptiert daher auch das PNG allein.
- Gleiches JSON und gleiche Programmversion ergeben ein pixelgleiches Bild.
- Das PNG trägt die dpi als pHYs-Chunk, Grafikprogramme und Druckereien erkennen die Größe.

Ein gespeichertes JSON lässt sich ohne Fenster neu rendern (Batch-Modus), z. B. mit dem Processing-Kommandozeilenwerkzeug:

```
processing cli --sketch=WaveGenerator --run --batch pfad/zur/datei.json [Ausgabeordner]
```

## Paletten

Paletten liegen als JSON in `WaveGenerator/data/palettes/` und können im Palette-Reiter
gewählt, bearbeitet und gespeichert werden. Verläufe werden in Oklab berechnet.

**Import** (Zwischenablage oder Datei):

- [palette-vault.com](https://palette-vault.com): auf der Palettenseite „Copy palette" (HEX, RGB, CSS vars oder Array)
  oder einfach den Link der Palette kopieren, dann „Aus Zwischenablage".
- Jeder Text mit Hex-Farben oder `rgb(…)`-Werten (Coolors-Links, Lospec, CSS).
- GIMP/Inkscape/Krita `.gpl`, Adobe `.ase` (RGB, CMYK, LAB, Grau; CMYK ohne Farbprofil umgerechnet).

**Export:** `.gpl`, `.ase`, `.txt` in den Export-Ordner.

**Generator:** erzeugt zufällige Paletten nach Harmonie-Regeln in OKLCH: Analog, Komplementär,
Split-Komplementär, Triade, Tetrade, Quadrat, Monochrom, Goldener Winkel. Einstellbar sind Anzahl,
Sättigung, Helligkeit, Helligkeitsspanne und Basis-Farbton (fest oder zufällig). Farben außerhalb
von sRGB werden in der Sättigung zurückgenommen.

## Video

MP4 (H.264) über ffmpeg in 1080p, 4K, Hochformat, Quadrat oder im Seitenverhältnis des Formats.
Eine Loop-Länge ist nahtlos: Phasen laufen ganze Zyklen, Noise wird auf einem Kreis abgetastet.
Je Layer steuern *Phasen-Zyklen je Loop* und *Noise-Drift je Loop* die Bewegung.

## Beispiele

| | | |
| --- | --- | --- |
| ![](docs/beispiele/zufall0.png) | ![](docs/beispiele/zufall2.png) | ![](docs/beispiele/zufall5.png) |

Zu jedem Beispiel liegt das JSON daneben und kann geladen werden.

![Oberfläche](docs/oberflaeche.png)
