// Palette generator UI state. The harmony rules themselves are in the core
// (wavegen.core.PaletteGenerator).

// Generator settings (UI state, not part of the image; the resulting
// palette itself is stored in the JSON).
int genHarmony = 0;
int genCount = 5;
float genChroma = 0.14;
float genLight = 0.68;
float genLightRange = 0.3;
float genHue = 220;
boolean genRandomHue = true;

void generatePaletteNow() {
  Random r = new Random();
  double hue = genRandomHue ? r.nextDouble() * 360 : genHue;
  Palette p = PaletteGenerator.generatePalette(genHarmony, genCount, hue, genChroma, genLight, genLightRange, r);
  comp.palette = p;
  status = "Palette generiert: " + p.name + " (G für die nächste)";
  uiDirty = true;
  changed();
}
