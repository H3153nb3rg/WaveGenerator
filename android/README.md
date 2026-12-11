# WaverMan – WaveGenerator für Android

Vollbild-Animation der Wellen auf dem Handy, reagiert über das Mikrofon auf Musik und Geräusche.
Die Wellen-Mathematik ist dieselbe wie im Desktop-Programm: das Modul [`wavecore`](../wavecore/README.md)
wird direkt eingebunden, nicht kopiert.

## Bedienung

| Geste | Aktion |
| --- | --- |
| Wischen links / rechts | nächstes / voriges Preset |
| Doppeltippen | neu würfeln: neuer Seed und neue Harmonie-Palette, die Formen bleiben |
| Lange drücken | Menü: würfeln, Mikrofon, Empfindlichkeit, Qualität, Info (fps und Pegel), Bild laden |

Beim ersten Start fragt die App nach der Mikrofon-Erlaubnis. Ohne Erlaubnis laufen die Wellen ohne Schall weiter.
Die App merkt sich das zuletzt gezeigte Bild.

**Bilder vom Desktop:** im Menü „Bild laden" eine JSON-Datei oder ein exportiertes PNG wählen (das PNG trägt
seine Parameter in sich). Das Bild wird auf das Seitenverhältnis des Bildschirms gestreckt, die kurze Seite behält ihr Maß.
Für die Schall-Reaktion im Desktop-Programm bei den Layern unter *Schall* die Stärke über 0 stellen.

**Presets** liegen als JSON in `app/src/main/assets/presets/` und sind normale WaveGenerator-Dateien.
Ein im Desktop gespeichertes JSON dort ablegen, und es erscheint in der Reihe (sortiert nach Dateiname).

## Bauen

1. Android Studio öffnen, *Open* → den Ordner `android/` wählen (nicht das Repo-Hauptverzeichnis).
2. Gradle-Sync abwarten. `wavecore` erscheint als zweites Modul.
3. Handy per USB mit aktiviertem USB-Debugging anschließen, *Run*.

Für eine APK ohne Android Studio: `./gradlew assembleRelease` (braucht ein Android-SDK, Pfad in `local.properties`),
Ergebnis in `app/build/outputs/apk/release/`. Sie ist mit dem Debug-Schlüssel signiert und lässt sich direkt installieren.

Mindestversion Android 8 (API 26). Keine weiteren Bibliotheken außer `wavecore`.

## Technik

- `WaveView`: `SurfaceView` mit eigenem Render-Thread und Hardware-Canvas, zeichnet jedes Frame mit dem aktuellen Schall.
  Die Abtastung entlang der Wellen passt sich an, damit ein Frame rund 12 bis 24 ms braucht (Menü *Qualität*).
- `AndroidWaveCanvas`: die Zeichenfläche des Kerns auf `android.graphics.Canvas`.
- `MicInput`: `AudioRecord`, 44,1 kHz mono, Quelle `VOICE_RECOGNITION` (meist ohne automatische Lautstärke-Regelung),
  Daten gehen in den `SoundAnalyzer` des Kerns.
- Musik, die auf dem Handy selbst läuft, hört die App über das Mikrofon mit. Direktes Abgreifen
  (`AudioPlaybackCapture`) ist noch nicht eingebaut: Android erlaubt es nur mit Bildschirmaufnahme-Freigabe, und viele Apps sperren es.
