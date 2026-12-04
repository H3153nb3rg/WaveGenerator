// Palette library: data/palettes/*.json. The palette class itself, Oklab
// sampling and the file formats live in the core (wavegen.core.Palette).

// ---------- Library on disk (data/palettes/*.json) ----------

class PaletteLibrary {
  File dir;
  ArrayList<Palette> list = new ArrayList<Palette>();

  PaletteLibrary(File dir) {
    this.dir = dir;
    dir.mkdirs();
    reload();
  }

  void reload() {
    list.clear();
    File[] files = dir.listFiles();
    if (files == null) return;
    Arrays.sort(files);
    for (File f : files) {
      if (!f.getName().toLowerCase().endsWith(".json")) continue;
      try {
        Palette p = Palette.fromJsonString(String.join("\n", loadStrings(f.getAbsolutePath())));
        if (p.size() > 0) list.add(p);
      } catch (Exception e) {
        println("Palette nicht lesbar: " + f + " (" + e.getMessage() + ")");
      }
    }
  }

  Palette get(String name) {
    for (Palette p : list) if (p.name.equalsIgnoreCase(name)) return p;
    return list.isEmpty() ? null : list.get(0);
  }

  ArrayList<String> names() {
    ArrayList<String> n = new ArrayList<String>();
    for (Palette p : list) n.add(p.name);
    return n;
  }

  File save(Palette p) {
    String slug = p.name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    if (slug.length() == 0) slug = "palette";
    File f = new File(dir, slug + ".json");
    saveStrings(f.getAbsolutePath(), new String[] { p.toJsonString() });
    reload();
    return f;
  }
}
