// Control window (second PApplet with ControlP5).
// It never changes the model directly: every event is posted to the main
// sketch thread, which owns the composition. The window re-reads the model
// when uiDirty / layersChanged are set.

class ControlFrame extends PApplet {
  ControlP5 cp5;
  WaveGenerator app = WaveGenerator.this;
  boolean ready = false;
  boolean syncing = false;
  float variationAmount = 0.1f;
  ArrayList<String> paramControllers = new ArrayList<String>();
  String[] textfields = { "c_seed", "c_bg1", "c_bg2", "c_palName", "c_palHex" };
  final int PARAM_Y = 250;

  public void settings() {
    size(960, 1000);
  }

  public void setup() {
    surface.setTitle("WaveGenerator – Steuerung");
    surface.setLocation(10, 10);
    cp5 = new ControlP5(this);
    cp5.setFont(createFont("SansSerif", 11), 11);

    cp5.getTab("default").setLabel("Bild").activateEvent(true).setId(0);
    cp5.addTab("layer").setLabel("Layer").activateEvent(true).setId(1);
    cp5.addTab("palette").setLabel("Palette").activateEvent(true).setId(2);
    cp5.addTab("export").setLabel("Export").activateEvent(true).setId(3);
    cp5.addTab("sound").setLabel("Schall").activateEvent(true).setId(4);

    buildImageTab();
    buildLayerTab();
    buildPaletteTab();
    buildExportTab();
    buildSoundTab();

    cp5.addListener(new ControlListener() {
      public void controlEvent(ControlEvent e) { onEvent(e); }
    });
    ready = true;
  }

  // ---------------- layout ----------------

  Slider slider(String name, String label, float min, float max, int x, int y, int w, String tab) {
    Slider s = cp5.addSlider(name).setPosition(x, y).setSize(w, 14).setRange(min, max).setLabel(label);
    s.moveTo(tab);
    return s;
  }

  Button button(String name, String label, int x, int y, int w, String tab) {
    Button b = cp5.addButton(name).setPosition(x, y).setSize(w, 20).setLabel(label);
    b.moveTo(tab);
    return b;
  }

  void heading(String name, String text, int x, int y, String tab) {
    cp5.addTextlabel(name).setText(text).setPosition(x - 4, y).setColorValue(0xffffd27a).moveTo(tab);
  }

  void buildImageTab() {
    String t = "default";
    heading("h_format", "FORMAT", 10, 30, t);
    ScrollableList fl = cp5.addScrollableList("c_format").setPosition(10, 48).setSize(140, 20 + FORMATS.length * 18)
      .setBarHeight(20).setItemHeight(18).setType(ScrollableList.LIST).setLabel("Format");
    for (FormatPreset f : FORMATS) fl.addItem(f.name, f.name);
    fl.moveTo(t);
    cp5.addToggle("c_landscape").setPosition(170, 48).setSize(30, 14).setLabel("Querformat").moveTo(t);
    slider("c_customW", "Eigene Breite mm", 50, MAX_SIDE_MM, 170, 90, 180, t);
    slider("c_customH", "Eigene Höhe mm", 50, MAX_SIDE_MM, 170, 110, 180, t);
    slider("c_bleed", "Beschnitt mm", 0, 10, 170, 130, 180, t);
    slider("c_dpi", "dpi", 72, 360, 170, 150, 180, t).setNumberOfTickMarks(13).snapToTickMarks(true).showTickMarks(false);

    heading("h_seed", "ZUFALL", 10, 264, t);
    cp5.addTextfield("c_seed").setPosition(10, 282).setSize(200, 20).setAutoClear(false).setLabel("Seed (Enter)").moveTo(t);
    button("c_newSeed", "Neuer Seed (R)", 220, 282, 130, t);
    button("c_randomAll", "Alles würfeln (X)", 10, 324, 130, t);
    button("c_variation", "Variation (V)", 150, 324, 110, t);
    slider("c_varAmount", "Stärke", 0.01, 0.5, 270, 327, 120, t);

    heading("h_bg", "HINTERGRUND", 10, 364, t);
    ScrollableList bl = cp5.addScrollableList("c_bgMode").setPosition(10, 382).setSize(140, 20 + 3 * 18)
      .setBarHeight(20).setItemHeight(18).setType(ScrollableList.LIST).setLabel("Hintergrund");
    bl.addItem("Einfarbig", 0);
    bl.addItem("Verlauf vertikal", 1);
    bl.addItem("Radial", 2);
    bl.moveTo(t);
    cp5.addTextfield("c_bg1").setPosition(170, 382).setSize(90, 20).setAutoClear(false).setLabel("Farbe 1 (Enter)").moveTo(t);
    cp5.addTextfield("c_bg2").setPosition(280, 382).setSize(90, 20).setAutoClear(false).setLabel("Farbe 2 (Enter)").moveTo(t);
    slider("c_grainAmount", "Papierkorn Menge", 0, 1, 10, 474, 200, t);
    slider("c_grainSize", "Korn Größe mm", 0.05, 1, 10, 494, 200, t);
    slider("c_grainTone", "Korn hell/dunkel", 0, 1, 10, 514, 200, t);

    heading("h_anim", "ANIMATION", 10, 549, t);
    slider("c_loopSeconds", "Loop-Länge s", 2, 60, 10, 567, 200, t);
    cp5.addToggle("c_play").setPosition(10, 589).setSize(30, 14).setLabel("Abspielen (Leertaste)").moveTo(t);

    heading("h_hist", "VERLAUF", 10, 639, t);
    button("c_undo", "Rückgängig (Z)", 10, 657, 120, t);
    button("c_redo", "Wiederholen (Y)", 140, 657, 120, t);

    cp5.addTextlabel("h_keys").setText(
      "Tasten im Vorschaufenster:\n"
      + "R neuer Seed · X alles würfeln · V Variation\n"
      + "E PNG + JSON · S JSON · L laden · M MP4\n"
      + "Leertaste Animation · Z/Y Undo/Redo\n"
      + "P Palette aus Zwischenablage · G Palette generieren\n"
      + "A Mikrofon an / aus")
      .setPosition(6, 714).setColorValue(0xffaaaaaa).moveTo(t);
  }

  void buildLayerTab() {
    String t = "layer";
    heading("h_layers", "LAYER (OBEN = HINTEN)", 10, 30, t);
    cp5.addScrollableList("c_layers").setPosition(10, 48).setSize(220, 20 + 6 * 18)
      .setBarHeight(20).setItemHeight(18).setType(ScrollableList.LIST).setLabel("Layer wählen").moveTo(t);
    button("c_addLines", "+ Linienbündel", 245, 48, 125, t);
    button("c_addRibbons", "+ Bänder", 380, 48, 125, t);
    button("c_dup", "Duplizieren", 245, 72, 125, t);
    button("c_del", "Löschen", 380, 72, 125, t);
    button("c_up", "Nach hinten", 245, 96, 125, t);
    button("c_down", "Nach vorne", 380, 96, 125, t);
    button("c_layerRandom", "Layer würfeln", 245, 120, 125, t);
    button("c_layerVariation", "Layer variieren", 380, 120, 125, t);
    button("c_layerSeed", "Neuer Layer-Seed", 245, 144, 125, t);
    button("c_layerPalOwn", "Eigene Palette", 380, 144, 125, t);
    button("c_addParticles", "+ Partikelfeld", 245, 168, 125, t);
    button("c_addSignal", "+ Signallinie", 515, 48, 125, t);
    button("c_addBars", "+ Balken", 515, 72, 125, t);
    button("c_addAreas", "+ Flächen", 515, 96, 125, t);
    button("c_layerPalGlobal", "Globale Palette", 380, 168, 125, t);
    cp5.addToggle("c_visible").setPosition(10, 190).setSize(30, 14).setLabel("sichtbar").moveTo(t);
    slider("c_opacity", "Layer-Deckkraft", 0, 1, 60, 190, 170, t);
    cp5.addTextlabel("h_lockhint").setText("Kästchen links = Parameter sperren (bleibt beim Würfeln fix)")
      .setPosition(6, 225).setColorValue(0xffaaaaaa).moveTo(t);
  }

  void buildPaletteTab() {
    String t = "palette";
    heading("h_pal", "BIBLIOTHEK", 10, 30, t);
    cp5.addScrollableList("c_palettes").setPosition(10, 48).setSize(220, 20 + 12 * 18)
      .setBarHeight(20).setItemHeight(18).setType(ScrollableList.LIST).setLabel("Palette wählen").moveTo(t);
    button("c_palClipboard", "Aus Zwischenablage (P)", 245, 48, 260, t);
    button("c_palFile", "Datei importieren (.gpl .ase .txt .json)", 245, 72, 260, t);
    button("c_palSave", "In Bibliothek speichern", 245, 96, 260, t);
    button("c_palReverse", "Umkehren", 245, 120, 125, t);
    button("c_palRotate", "Rotieren", 380, 120, 125, t);
    button("c_palReload", "Bibliothek neu laden", 245, 144, 260, t);
    button("c_palExpGpl", "Export .gpl", 245, 180, 80, t);
    button("c_palExpAse", "Export .ase", 335, 180, 80, t);
    button("c_palExpTxt", "Export .txt", 425, 180, 80, t);

    heading("h_paledit", "AKTUELLE PALETTE BEARBEITEN", 10, 290, t);
    cp5.addTextfield("c_palName").setPosition(10, 308).setSize(220, 20).setAutoClear(false).setLabel("Name (Enter)").moveTo(t);
    cp5.addTextfield("c_palHex").setPosition(10, 350).setSize(495, 20).setAutoClear(false)
      .setLabel("Farben als Hex, Leerzeichen getrennt (Enter übernimmt)").moveTo(t);
    cp5.addTextlabel("h_palhint").setText(
      "palette-vault.com: auf der Palettenseite \"Copy palette\" (HEX, RGB, CSS vars oder Array)\n"
      + "oder einfach den Link kopieren, dann \"Aus Zwischenablage\".")
      .setPosition(6, 505).setColorValue(0xffaaaaaa).moveTo(t);

    heading("h_gen", "GENERATOR (HARMONIE-REGELN)", 10, 545, t);
    ScrollableList hl = cp5.addScrollableList("c_harmony").setPosition(10, 563).setSize(170, 20 + HARMONIES.length * 18)
      .setBarHeight(20).setItemHeight(18).setType(ScrollableList.LIST).setLabel("Harmonie");
    for (int k = 0; k < HARMONIES.length; k++) hl.addItem(HARMONIES[k], k);
    hl.moveTo(t);
    slider("c_genCount", "Farben", 2, 12, 195, 563, 150, t).setNumberOfTickMarks(11).snapToTickMarks(true).showTickMarks(false);
    slider("c_genChroma", "Sättigung (Chroma)", 0.02, 0.32, 195, 583, 150, t);
    slider("c_genLight", "Helligkeit", 0.2, 0.95, 195, 603, 150, t);
    slider("c_genLightRange", "Helligkeits-Spanne", 0, 0.7, 195, 623, 150, t);
    slider("c_genHue", "Basis-Farbton", 0, 360, 195, 643, 150, t);
    cp5.addToggle("c_genRandomHue").setPosition(195, 665).setSize(30, 14).setLabel("Farbton zufällig").moveTo(t);
    button("c_generate", "Palette generieren (G)", 195, 710, 200, t);
  }

  void buildExportTab() {
    String t = "export";
    heading("h_png", "BILD", 10, 30, t);
    button("c_exportPng", "PNG + JSON exportieren (E)", 10, 48, 240, t);
    button("c_saveJson", "Nur JSON speichern (S)", 260, 48, 240, t);
    button("c_load", "JSON / PNG laden (L)", 10, 72, 240, t);
    button("c_openFolder", "Export-Ordner öffnen", 260, 72, 240, t);

    heading("h_video", "VIDEO (MP4 ÜBER FFMPEG)", 10, 200, t);
    ScrollableList vl = cp5.addScrollableList("c_videoPreset").setPosition(10, 218).setSize(160, 20 + VIDEO_PRESETS.length * 18)
      .setBarHeight(20).setItemHeight(18).setType(ScrollableList.LIST).setLabel("Auflösung");
    for (int k = 0; k < VIDEO_PRESETS.length; k++) vl.addItem(VIDEO_PRESETS[k], k);
    vl.moveTo(t);
    slider("c_fps", "fps", 12, 60, 190, 218, 150, t);
    slider("c_loops", "Wiederholungen", 1, 10, 190, 238, 150, t).setNumberOfTickMarks(10).snapToTickMarks(true).showTickMarks(false);
    button("c_exportMp4", "MP4 exportieren (M)", 190, 270, 150, t);
  }

  void buildSoundTab() {
    String t = "sound";
    heading("h_mic", "EINGANG", 10, 30, t);
    cp5.addToggle("c_micOn").setPosition(10, 48).setSize(30, 14).setLabel("Mikrofon an (A)").moveTo(t);
    ScrollableList dl = cp5.addScrollableList("c_micDevice").setPosition(120, 48).setSize(385, 20)
      .setBarHeight(20).setItemHeight(18).setType(ScrollableList.DROPDOWN).setLabel("Gerät: Standard-Eingang").moveTo(t);
    dl.close();
    slider("c_micSens", "Empfindlichkeit", 0.2, 5, 10, 100, 250, t);
    slider("c_micSmooth", "Glättung", 0, 0.95, 10, 120, 250, t);
    button("c_sndLayer", "Aktuellen Layer auf Schall stellen", 10, 150, 250, t);
    button("c_sndOff", "Schall bei allen Layern aus", 270, 150, 235, t);
    cp5.addTextlabel("h_sndHelp").setText(
      "Die Lautstärke des gewählten Bands treibt die Amplitude der Hauptwelle.\n"
      + "Die übrigen Linien übernehmen sie zeitversetzt und gedämpft.\n"
      + "Einstellungen je Layer: Reiter Layer, Gruppe SCHALL (Stärke 0 = aus).\n\n"
      + "Musik vom Rechner statt Mikrofon: einen Loopback-Eingang wählen,\n"
      + "Windows: \"Stereomix\" aktivieren, macOS: BlackHole installieren.\n\n"
      + "PNG-Export friert den Schall des Moments ein (steht im JSON),\n"
      + "das Bild lässt sich so exakt wieder erzeugen.")
      .setPosition(6, 190).setColorValue(0xffaaaaaa).moveTo(t);
    refreshDevices();
  }

  void refreshDevices() {
    ScrollableList dl = cp5.get(ScrollableList.class, "c_micDevice");
    dl.clear();
    dl.addItem("Standard-Eingang", 0);
    ArrayList<String> ds = app.mic.devices();
    for (int k = 0; k < ds.size(); k++) dl.addItem(ds.get(k), k + 1);
    dl.setSize(385, 20 + Math.min(12, ds.size() + 1) * 18);
  }

  // ---------------- per-layer parameter sliders ----------------

  void rebuildLayerControls() {
    syncing = true;   // new controllers fire events with their initial values
    try {
      rebuildLayerControlsInner();
    } finally {
      syncing = false;
    }
  }

  void rebuildLayerControlsInner() {
    for (String n : paramControllers) cp5.remove(n);
    paramControllers.clear();

    ScrollableList ll = cp5.get(ScrollableList.class, "c_layers");
    ll.clear();
    for (int k = 0; k < app.comp.layers.size(); k++) {
      WaveLayer l = app.comp.layers.get(k);
      ll.addItem((k == app.selectedLayer ? "> " : "   ") + l.id + "  " + l.label() + (l.visible ? "" : "  (aus)"), k);
    }

    WaveLayer l = app.currentLayer();
    if (l == null) return;
    // one column if it fits, otherwise two (split at a group boundary)
    int groups = 0;
    String g0 = "";
    for (ParamDef d : l.defs()) if (!d.group.equals(g0)) { g0 = d.group; groups++; }
    int total = groups * 22 + l.defs().length * 17;
    boolean twoCols = PARAM_Y + total > height - 20;
    int sw = twoCols ? 180 : 230;
    int x0 = 0;
    int y = PARAM_Y;
    String group = "";
    for (ParamDef d : l.defs()) {
      if (!d.group.equals(group)) {
        if (twoCols && x0 == 0 && y - PARAM_Y > total / 2) { x0 = 480; y = PARAM_Y; }
        group = d.group;
        y += 6;
        String hn = "ph_" + group;
        cp5.addTextlabel(hn).setText(group.toUpperCase()).setPosition(x0 + 6, y).setColorValue(0xffffd27a).moveTo("layer");
        paramControllers.add(hn);
        y += 16;
      }
      String tn = "lk_" + d.key;
      cp5.addToggle(tn).setPosition(x0 + 10, y + 1).setSize(12, 12).moveTo("layer").getCaptionLabel().setVisible(false);
      paramControllers.add(tn);
      String sn = "p_" + d.key;
      Slider s = cp5.addSlider(sn).setPosition(x0 + 28, y).setSize(sw, 14).setRange(d.min, d.max).setLabel(d.label);
      if (d.isInt) s.setDecimalPrecision(0);
      s.moveTo("layer");
      paramControllers.add(sn);
      y += 17;
    }
  }

  void syncFromModel() {
    Composition c = app.comp;
    syncing = true;
    try {
      cp5.get(Toggle.class, "c_landscape").setValue(c.landscape ? 1 : 0);
      cp5.get(Slider.class, "c_customW").setValue(c.widthMm);
      cp5.get(Slider.class, "c_customH").setValue(c.heightMm);
      cp5.get(Slider.class, "c_bleed").setValue(c.bleedMm);
      cp5.get(Slider.class, "c_dpi").setValue(c.dpi);
      cp5.get(ScrollableList.class, "c_format").setLabel("Format: " + c.formatName);
      cp5.get(Textfield.class, "c_seed").setText("" + c.seed);
      cp5.get(Slider.class, "c_varAmount").setValue(variationAmount);
      cp5.get(ScrollableList.class, "c_bgMode").setLabel(new String[] {"Einfarbig", "Verlauf vertikal", "Radial"}[c.bgMode]);
      cp5.get(Textfield.class, "c_bg1").setText(hexOf(c.bg1));
      cp5.get(Textfield.class, "c_bg2").setText(hexOf(c.bg2));
      cp5.get(Slider.class, "c_grainAmount").setValue(c.grainAmount);
      cp5.get(Slider.class, "c_grainSize").setValue(c.grainSize);
      cp5.get(Slider.class, "c_grainTone").setValue(c.grainTone);
      cp5.get(Slider.class, "c_loopSeconds").setValue(c.loopSeconds);
      cp5.get(Toggle.class, "c_play").setValue(app.playing ? 1 : 0);

      WaveLayer l = app.currentLayer();
      if (l != null) {
        cp5.get(ScrollableList.class, "c_layers").setLabel("Layer: " + l.id + " " + l.label());
        cp5.get(Toggle.class, "c_visible").setValue(l.visible ? 1 : 0);
        cp5.get(Slider.class, "c_opacity").setValue(l.opacity);
        for (ParamDef d : l.defs()) {
          Slider s = cp5.get(Slider.class, "p_" + d.key);
          if (s != null) s.setValue(l.f(d.key));
          Toggle tg = cp5.get(Toggle.class, "lk_" + d.key);
          if (tg != null) tg.setValue(l.locked.contains(d.key) ? 1 : 0);
        }
        cp5.get(Button.class, "c_layerPalOwn").setLabel(l.palette != null ? "Eigene: " + l.palette.name : "Eigene Palette");
      }

      ScrollableList pl = cp5.get(ScrollableList.class, "c_palettes");
      pl.clear();
      for (int k = 0; k < app.palettes.list.size(); k++) pl.addItem(app.palettes.list.get(k).name, k);
      pl.setLabel("Global: " + c.palette.name);
      cp5.get(Textfield.class, "c_palName").setText(c.palette.name);
      cp5.get(Textfield.class, "c_palHex").setText(c.palette.hexList());

      cp5.get(ScrollableList.class, "c_videoPreset").setLabel("Auflösung: " + VIDEO_PRESETS[constrain(c.videoPreset, 0, VIDEO_PRESETS.length - 1)]);
      cp5.get(ScrollableList.class, "c_harmony").setLabel("Harmonie: " + HARMONIES[app.genHarmony]);
      cp5.get(Slider.class, "c_genCount").setValue(app.genCount);
      cp5.get(Slider.class, "c_genChroma").setValue(app.genChroma);
      cp5.get(Slider.class, "c_genLight").setValue(app.genLight);
      cp5.get(Slider.class, "c_genLightRange").setValue(app.genLightRange);
      cp5.get(Slider.class, "c_genHue").setValue(app.genHue);
      cp5.get(Toggle.class, "c_genRandomHue").setValue(app.genRandomHue ? 1 : 0);
      cp5.get(Slider.class, "c_fps").setValue(c.videoFps);
      cp5.get(Slider.class, "c_loops").setValue(c.videoLoops);
      cp5.get(Toggle.class, "c_micOn").setValue(app.mic.running ? 1 : 0);
      cp5.get(Slider.class, "c_micSens").setValue(app.micSensitivity);
      cp5.get(Slider.class, "c_micSmooth").setValue(app.micSmoothing);
      cp5.get(ScrollableList.class, "c_micDevice").setLabel("Gerät: " + (app.micDevice.length() == 0 ? "Standard-Eingang" : app.micDevice));
    } finally {
      syncing = false;
    }
  }

  // ---------------- events ----------------

  void onEvent(ControlEvent e) {
    if (!ready || syncing || e.isTab()) return;
    final String n = e.getName();
    final float v = e.getValue();
    final String sv = e.getController() instanceof Textfield ? e.getStringValue() : "";

    if (n.startsWith("p_")) {
      final String key = n.substring(2);
      app.post(() -> {
        WaveLayer l = app.currentLayer();
        if (l != null && l.def(key) != null) { l.set(key, v); app.changed(); }
      });
      return;
    }
    if (n.startsWith("lk_")) {
      final String key = n.substring(3);
      app.post(() -> {
        WaveLayer l = app.currentLayer();
        if (l == null) return;
        if (v > 0.5) l.locked.add(key); else l.locked.remove(key);
        app.changed();
      });
      return;
    }
    if (n.equals("c_varAmount")) { variationAmount = v; return; }

    app.post(() -> handle(n, v, sv));
  }

  // runs on the main sketch thread
  void handle(String n, float v, String sv) {
    Composition c = app.comp;
    WaveLayer l = app.currentLayer();
    switch (n) {
    case "c_format":
      c.applyFormat(FORMATS[constrain((int) v, 0, FORMATS.length - 1)].name);
      app.uiDirty = true; app.changed(); break;
    case "c_landscape": c.landscape = v > 0.5; app.changed(); break;
    case "c_customW": c.formatName = "Eigenes"; c.widthMm = v; app.uiDirty = true; app.changed(); break;
    case "c_customH": c.formatName = "Eigenes"; c.heightMm = v; app.uiDirty = true; app.changed(); break;
    case "c_bleed": c.bleedMm = v; app.changed(); break;
    case "c_dpi": c.dpi = Math.round(v); app.changed(); break;
    case "c_seed":
      try { c.seed = Long.parseLong(sv.trim()); app.changed(); }
      catch (NumberFormatException ex) { app.status = "Seed muss eine ganze Zahl sein"; app.uiDirty = true; }
      break;
    case "c_newSeed": app.newSeed(); break;
    case "c_randomAll": app.randomizeAll(); break;
    case "c_variation": app.variation(variationAmount); break;
    case "c_bgMode": c.bgMode = constrain((int) v, 0, 2); app.uiDirty = true; app.changed(); break;
    case "c_bg1": { Integer x = parseHex(sv); if (x != null) { c.bg1 = x; app.changed(); } else app.status = "Hex-Farbe ungültig"; app.uiDirty = true; break; }
    case "c_bg2": { Integer x = parseHex(sv); if (x != null) { c.bg2 = x; app.changed(); } else app.status = "Hex-Farbe ungültig"; app.uiDirty = true; break; }
    case "c_grainAmount": c.grainAmount = v; app.changed(); break;
    case "c_grainSize": c.grainSize = v; app.changed(); break;
    case "c_grainTone": c.grainTone = v; app.changed(); break;
    case "c_loopSeconds": c.loopSeconds = v; app.changed(); break;
    case "c_play": app.playing = v > 0.5; if (!app.playing) app.dirty = true; break;
    case "c_undo": app.undo(); break;
    case "c_redo": app.redo(); break;

    case "c_layers": app.selectedLayer = (int) v; app.layersChanged = true; app.uiDirty = true; break;
    case "c_addLines": addLayer("LineBundle"); break;
    case "c_addRibbons": addLayer("Ribbons"); break;
    case "c_addParticles": addLayer("Particles"); break;
    case "c_addSignal": addLayer("Signal"); break;
    case "c_addBars": addLayer("Bars"); break;
    case "c_addAreas": addLayer("Areas"); break;
    case "c_dup":
      if (l != null) {
        WaveLayer d = l.copy();
        d.id = c.nextLayerId();
        c.layers.add(app.selectedLayer + 1, d);
        app.selectedLayer++;
        layersDone();
      }
      break;
    case "c_del":
      if (l != null) { c.layers.remove(l); layersDone(); }
      break;
    case "c_up":
      if (l != null && app.selectedLayer > 0) {
        Collections.swap(c.layers, app.selectedLayer, app.selectedLayer - 1);
        app.selectedLayer--; layersDone();
      }
      break;
    case "c_down":
      if (l != null && app.selectedLayer < c.layers.size() - 1) {
        Collections.swap(c.layers, app.selectedLayer, app.selectedLayer + 1);
        app.selectedLayer++; layersDone();
      }
      break;
    case "c_visible": if (l != null) { l.visible = v > 0.5; layersDone(); } break;
    case "c_opacity": if (l != null) { l.opacity = v; app.changed(); } break;
    case "c_layerRandom": if (l != null) { l.randomize(new Random(), 1); l.seedOffset = new Random().nextInt(1 << 30); app.uiDirty = true; app.changed(); } break;
    case "c_layerVariation": if (l != null) { l.randomize(new Random(), variationAmount); app.uiDirty = true; app.changed(); } break;
    case "c_layerSeed": if (l != null) { l.seedOffset = new Random().nextInt(1 << 30); app.changed(); } break;
    case "c_layerPalOwn": if (l != null) { l.palette = c.palette.copy(); app.uiDirty = true; app.changed(); app.status = "Layer " + l.id + " nutzt jetzt fest: " + l.palette.name; } break;
    case "c_layerPalGlobal": if (l != null) { l.palette = null; app.uiDirty = true; app.changed(); } break;

    case "c_palettes": {
      int k = (int) v;
      if (k >= 0 && k < app.palettes.list.size()) { c.palette = app.palettes.list.get(k).copy(); app.uiDirty = true; app.changed(); }
      break;
    }
    case "c_palClipboard": app.importPaletteClipboard(); break;
    case "c_palFile": app.importPaletteDialog(); break;
    case "c_palSave": {
      File f = app.palettes.save(c.palette);
      app.status = "Palette gespeichert: " + f.getName();
      app.uiDirty = true;
      break;
    }
    case "c_palReverse": Collections.reverse(c.palette.cols); app.uiDirty = true; app.changed(); break;
    case "c_palRotate": Collections.rotate(c.palette.cols, 1); app.uiDirty = true; app.changed(); break;
    case "c_palReload": app.palettes.reload(); app.uiDirty = true; break;
    case "c_palExpGpl":
      try { app.writeGpl(c.palette, new File(app.exportDir(), slug(c.palette.name) + ".gpl")); app.status = "Palette als .gpl im Export-Ordner"; }
      catch (IOException ex) { app.status = "GPL-Export fehlgeschlagen: " + ex.getMessage(); }
      break;
    case "c_palExpTxt":
      try { app.writeHexTxt(c.palette, new File(app.exportDir(), slug(c.palette.name) + ".txt")); app.status = "Palette als .txt im Export-Ordner"; }
      catch (IOException ex) { app.status = "TXT-Export fehlgeschlagen: " + ex.getMessage(); }
      break;
    case "c_palExpAse":
      try { app.writeAse(c.palette, new File(app.exportDir(), slug(c.palette.name) + ".ase")); app.status = "Palette als .ase im Export-Ordner"; }
      catch (IOException ex) { app.status = "ASE-Export fehlgeschlagen: " + ex.getMessage(); }
      break;
    case "c_palName": if (sv.trim().length() > 0) { c.palette.name = sv.trim(); app.uiDirty = true; app.changed(); } break;
    case "c_palHex": {
      Palette p = app.parsePaletteText(sv, c.palette.name);
      if (p != null) { c.palette = p; app.changed(); } else app.status = "Keine gültigen Farben";
      app.uiDirty = true;
      break;
    }

    case "c_harmony": app.genHarmony = constrain((int) v, 0, HARMONIES.length - 1); app.uiDirty = true; break;
    case "c_genCount": app.genCount = Math.round(v); break;
    case "c_genChroma": app.genChroma = v; break;
    case "c_genLight": app.genLight = v; break;
    case "c_genLightRange": app.genLightRange = v; break;
    case "c_genHue": app.genHue = v; break;
    case "c_genRandomHue": app.genRandomHue = v > 0.5; break;
    case "c_generate": app.generatePaletteNow(); break;

    case "c_exportPng": app.exportPng(); break;
    case "c_saveJson": app.saveJsonOnly(); break;
    case "c_load": app.loadDialog(); break;
    case "c_openFolder":
      try { java.awt.Desktop.getDesktop().open(app.exportDir()); } catch (Exception ex) { app.status = "Ordner: " + app.exportDir(); }
      break;
    case "c_videoPreset": c.videoPreset = (int) v; app.uiDirty = true; app.changed(); break;
    case "c_fps": c.videoFps = Math.round(v); app.changed(); break;
    case "c_loops": c.videoLoops = Math.round(v); app.changed(); break;
    case "c_exportMp4": app.exportVideo(); break;

    case "c_micOn": if ((v > 0.5) != app.mic.running) app.toggleMic(); break;
    case "c_micDevice": {
      Map<String, Object> item = cp5.get(ScrollableList.class, "c_micDevice").getItem((int) v);
      app.micDevice = (int) v == 0 ? "" : item.get("name").toString();
      if (app.mic.running) { app.mic.stop(); app.toggleMic(); }
      app.uiDirty = true;
      break;
    }
    case "c_micSens": app.micSensitivity = v; break;
    case "c_micSmooth": app.micSmoothing = v; break;
    case "c_sndLayer":
      if (l != null) {
        l.set("sndAmount", 1.5);
        l.set("sndFloor", 0.25);
        app.layersChanged = true;
        app.changed();
        app.status = "Layer " + l.id + " reagiert auf Schall (Regler unter Layer → SCHALL)";
        if (!app.mic.running) app.toggleMic();   // its message replaces the line above
      }
      break;
    case "c_sndOff":
      for (WaveLayer x : c.layers) x.set("sndAmount", 0);
      app.layersChanged = true;
      app.changed();
      break;
    default: break;
    }
  }

  void addLayer(String type) {
    app.comp.addLayer(type);
    app.selectedLayer = app.comp.layers.size() - 1;
    layersDone();
  }

  void layersDone() {
    app.layersChanged = true;
    app.uiDirty = true;
    app.changed();
  }

  String slug(String s) {
    String r = s.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    return r.length() == 0 ? "palette" : r;
  }

  // ---------------- drawing ----------------

  public void draw() {
    background(32);
    try {
      if (app.layersChanged) {
        app.layersChanged = false;
        rebuildLayerControls();
        app.uiDirty = true;
      }
      if (app.uiDirty) {
        app.uiDirty = false;
        syncFromModel();
      }
    } catch (Exception e) {
      // the model changed while we read it; try again next frame
      app.uiDirty = true;
    }
    String tab = cp5.getWindow().getCurrentTab().getName();
    if (tab.equals("palette")) drawPalette();
    if (tab.equals("export")) drawExportInfo();
    if (tab.equals("sound")) drawSound();
  }

  void drawPalette() {
    Palette p = app.comp.palette;
    if (p == null || p.size() == 0) return;
    int x = 10, y = 400, w = 495;
    float sw = w / (float) p.size();
    noStroke();
    for (int k = 0; k < p.size(); k++) {
      int c = p.get(k);
      fill((c >> 16) & 255, (c >> 8) & 255, c & 255);
      rect(x + k * sw, y, sw, 40);
    }
    for (int k = 0; k < w; k++) {
      int c = p.sample(k / (double) (w - 1));
      stroke((c >> 16) & 255, (c >> 8) & 255, c & 255);
      line(x + k, y + 48, x + k, y + 78);
    }
    fill(170);
    noStroke();
    textSize(11);
    text("Swatches und Oklab-Verlauf", x, y + 96);
  }

  void drawExportInfo() {
    Composition c = app.comp;
    fill(200);
    textSize(12);
    long px = (long) c.pxW() * c.pxH();
    long maxMb = Runtime.getRuntime().maxMemory() / (1024 * 1024);
    String s = "Bild: " + c.pxW() + " x " + c.pxH() + " px (" + nf(px / 1e6f, 0, 1) + " MP) bei " + c.dpi + " dpi\n"
      + "Speicherbedarf ca. " + (px * 8 / (1024 * 1024)) + " MB, verfügbar max. " + maxMb + " MB\n"
      + (app.enoughMemory(px) ? "Speicher reicht." : "ZU WENIG SPEICHER: in Processing Einstellungen erhöhen!") + "\n"
      + "Dateien landen in: exports/";
    text(s, 10, 120);
    int[] wh = app.videoSize(c);
    int frames = Math.round(c.loopSeconds * c.videoFps) * c.videoLoops;
    text("Video: " + wh[0] + " x " + wh[1] + " px, " + frames + " Frames, "
      + nf(frames / (float) c.videoFps, 0, 1) + " s (Loop " + nf(c.loopSeconds, 0, 1) + " s, nahtlos)", 10, 390);
    if (app.jobBusy || app.jobStatus.length() > 0) {
      text(app.jobStatus, 10, 420);
      fill(70);
      rect(10, 430, 495, 6);
      fill(120, 200, 255);
      rect(10, 430, 495 * app.jobProgress, 6);
    }
  }

  // band meters and the last 4 s of each band
  void drawSound() {
    int x = 10, y = 340, w = 495, rowH = 46;
    SoundSource s = app.mic.source();
    textSize(11);
    for (int b = 0; b < SoundSource.BANDS; b++) {
      int yy = y + b * (rowH + 10);
      noStroke();
      fill(48);
      rect(x, yy, w, rowH);
      fill(200);
      text(SoundSource.BAND_NAMES[b], x, yy - 3);
      if (s == null) continue;
      stroke(120, 200, 255);
      noFill();
      beginShape();
      for (int k = 0; k <= 240; k++) {
        float lv = s.level(b, (240 - k) / 60.0);
        vertex(x + 60 + (w - 60) * k / 240f, yy + rowH - 2 - lv * (rowH - 4));
      }
      endShape();
      noStroke();
      fill(120, 200, 255);
      float now = s.level(b, 0);
      rect(x, yy + rowH * (1 - now), 50, rowH * now);
    }
    fill(170);
    text(s == null ? "Mikrofon aus" + (app.mic.error.length() > 0 ? " (" + app.mic.error + ")" : "")
      : "Links: jetzt · rechts: die letzten 4 Sekunden", x, y + 4 * (rowH + 10) + 4);
  }

  public void keyPressed() {
    for (String tf : textfields) {
      Textfield t = cp5.get(Textfield.class, tf);
      if (t != null && t.isFocus()) return;
    }
    final char k = key;
    if (key == ESC) key = 0;
    app.post(() -> app.handleKey(k));
  }
}
