// Palette import and export.
// Import: any text with colours (palette-vault "Copy palette" HEX / RGB /
// CSS vars / Array, a palette-vault link, coolors links, plain hex lists),
// GIMP .gpl, Adobe .ase, and our own .json. Export: .gpl, .ase, .txt.

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;

Pattern COLOR_TOKEN = Pattern.compile(
  "rgba?\\(\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})[^)]*\\)"
  + "|(#)?(?<![0-9A-Za-z])([0-9A-Fa-f]{6,})(?![0-9A-Za-z])"
  + "|#([0-9A-Fa-f]{3})(?![0-9A-Za-z])");

// Pulls colours out of free text, in the order they appear.
Palette parsePaletteText(String text, String name) {
  if (text == null) return null;
  if (text.trim().startsWith("GIMP Palette")) return parseGpl(text, name);
  Palette p = new Palette(name);
  Matcher m = COLOR_TOKEN.matcher(text);
  while (m.find()) {
    if (m.group(1) != null) {
      int r = constrain(Integer.parseInt(m.group(1)), 0, 255);
      int g = constrain(Integer.parseInt(m.group(2)), 0, 255);
      int b = constrain(Integer.parseInt(m.group(3)), 0, 255);
      p.cols.add((r << 16) | (g << 8) | b);
    } else if (m.group(5) != null) {
      String run = m.group(5);
      boolean hashed = m.group(4) != null;
      // A run without '#' must look like colour data (contain a digit),
      // so that words such as "facade" are not read as colours.
      if (run.length() % 6 != 0) continue;
      if (!hashed && !run.matches(".*[0-9].*")) continue;
      // palette-vault links carry all colours as one run: /palette/b9dbca69958f.../
      for (int i = 0; i + 6 <= run.length(); i += 6) {
        Integer c = parseHex(run.substring(i, i + 6));
        if (c != null) p.cols.add(c);
      }
    } else if (m.group(6) != null) {
      Integer c = parseHex(m.group(6));
      if (c != null) p.cols.add(c);
    }
  }
  return p.size() > 0 ? p : null;
}

Palette parseGpl(String text, String fallbackName) {
  Palette p = new Palette(fallbackName);
  for (String line : text.split("\\r?\\n")) {
    String t = line.trim();
    if (t.length() == 0 || t.startsWith("#") || t.startsWith("GIMP Palette") || t.startsWith("Columns:")) continue;
    if (t.startsWith("Name:")) {
      String n = t.substring(5).trim();
      if (n.length() > 0) p.name = n;
      continue;
    }
    String[] parts = t.split("\\s+");
    if (parts.length < 3) continue;
    try {
      int r = Integer.parseInt(parts[0]), g = Integer.parseInt(parts[1]), b = Integer.parseInt(parts[2]);
      p.cols.add((constrain(r, 0, 255) << 16) | (constrain(g, 0, 255) << 8) | constrain(b, 0, 255));
    } catch (NumberFormatException e) {
      // not a colour line
    }
  }
  return p.size() > 0 ? p : null;
}

// Adobe Swatch Exchange (binary, big endian).
Palette parseAse(byte[] data, String fallbackName) throws IOException {
  DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
  byte[] sig = new byte[4];
  in.readFully(sig);
  if (!new String(sig, "US-ASCII").equals("ASEF")) throw new IOException("Keine ASE-Datei");
  in.readUnsignedShort(); in.readUnsignedShort();   // version
  int blocks = in.readInt();
  Palette p = new Palette(fallbackName);
  for (int b = 0; b < blocks; b++) {
    int type = in.readUnsignedShort();
    int len = in.readInt();
    byte[] block = new byte[len];
    in.readFully(block);
    if (len < 2) continue;          // e.g. group end
    DataInputStream bi = new DataInputStream(new ByteArrayInputStream(block));
    int nameLen = bi.readUnsignedShort();
    StringBuilder nm = new StringBuilder();
    for (int i = 0; i < nameLen; i++) {
      char ch = bi.readChar();
      if (ch != 0) nm.append(ch);
    }
    if (type == 0xC001) {          // group start: use as palette name
      if (nm.length() > 0) p.name = nm.toString();
      continue;
    }
    if (type != 0x0001) continue;  // only colour entries
    byte[] model = new byte[4];
    bi.readFully(model);
    String mdl = new String(model, "US-ASCII").trim();
    int rgb;
    if (mdl.equals("RGB")) {
      rgb = rgbOf(bi.readFloat(), bi.readFloat(), bi.readFloat());
    } else if (mdl.equals("CMYK")) {
      // Naive conversion without ICC profile.
      float c = bi.readFloat(), m = bi.readFloat(), y = bi.readFloat(), k = bi.readFloat();
      rgb = rgbOf((1 - c) * (1 - k), (1 - m) * (1 - k), (1 - y) * (1 - k));
    } else if (mdl.equals("Gray")) {
      float g = bi.readFloat();
      rgb = rgbOf(g, g, g);
    } else if (mdl.equals("LAB")) {
      rgb = labD50ToRgb(bi.readFloat() * 100, bi.readFloat(), bi.readFloat());
    } else {
      continue;
    }
    p.cols.add(rgb);
  }
  return p.size() > 0 ? p : null;
}

int rgbOf(double r, double g, double b) {
  int R = constrain((int) Math.round(r * 255), 0, 255);
  int G = constrain((int) Math.round(g * 255), 0, 255);
  int B = constrain((int) Math.round(b * 255), 0, 255);
  return (R << 16) | (G << 8) | B;
}

// CIE Lab (D50) -> sRGB, with Bradford adaptation to D65.
int labD50ToRgb(double L, double a, double b) {
  double fy = (L + 16) / 116, fx = fy + a / 500, fz = fy - b / 200;
  double e = 216.0 / 24389, k = 24389.0 / 27;
  double xr = fx * fx * fx > e ? fx * fx * fx : (116 * fx - 16) / k;
  double yr = L > k * e ? fy * fy * fy : L / k;
  double zr = fz * fz * fz > e ? fz * fz * fz : (116 * fz - 16) / k;
  double X = xr * 0.96422, Y = yr, Z = zr * 0.82521;
  double X65 = 0.9555766 * X - 0.0230393 * Y + 0.0631636 * Z;
  double Y65 = -0.0282895 * X + 1.0099416 * Y + 0.0210077 * Z;
  double Z65 = 0.0122982 * X - 0.0204830 * Y + 1.3299098 * Z;
  double r = 3.2404542 * X65 - 1.5371385 * Y65 - 0.4985314 * Z65;
  double g = -0.9692660 * X65 + 1.8760108 * Y65 + 0.0415560 * Z65;
  double bl = 0.0556434 * X65 - 0.2040259 * Y65 + 1.0572252 * Z65;
  return rgbOf(linearToSrgb(r), linearToSrgb(g), linearToSrgb(bl));
}

Palette importPaletteFile(File f) throws IOException {
  String fn = f.getName();
  String base = fn.replaceAll("\\.[^.]*$", "");
  String lower = fn.toLowerCase();
  byte[] data = java.nio.file.Files.readAllBytes(f.toPath());
  Palette p;
  if (lower.endsWith(".ase")) {
    p = parseAse(data, base);
  } else if (lower.endsWith(".json")) {
    JSONObject o = parseJSONObject(new String(data, "UTF-8"));
    if (o != null && o.hasKey("colors")) p = paletteFromJSON(o);
    else p = parsePaletteText(new String(data, "UTF-8"), base);
  } else {
    p = parsePaletteText(new String(data, "UTF-8"), base);
  }
  if (p != null) p.source = fn;
  return p;
}

String readClipboardText() {
  try {
    Object o = Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
    return o == null ? null : o.toString();
  } catch (Exception e) {
    return null;
  }
}

void writeGpl(Palette p, File f) {
  ArrayList<String> lines = new ArrayList<String>();
  lines.add("GIMP Palette");
  lines.add("Name: " + p.name);
  lines.add("Columns: " + p.size());
  lines.add("#");
  for (int c : p.cols) {
    lines.add(String.format("%3d %3d %3d\t%s", (c >> 16) & 255, (c >> 8) & 255, c & 255, hexOf(c)));
  }
  saveStrings(f.getAbsolutePath(), lines.toArray(new String[0]));
}

void writeHexTxt(Palette p, File f) {
  ArrayList<String> lines = new ArrayList<String>();
  for (int c : p.cols) lines.add(hexOf(c));
  saveStrings(f.getAbsolutePath(), lines.toArray(new String[0]));
}

void writeAse(Palette p, File f) throws IOException {
  ByteArrayOutputStream bo = new ByteArrayOutputStream();
  DataOutputStream out = new DataOutputStream(bo);
  out.writeBytes("ASEF");
  out.writeShort(1); out.writeShort(0);
  out.writeInt(p.size() + 2);
  writeAseBlock(out, 0xC001, aseName(p.name), null);
  for (int c : p.cols) {
    ByteArrayOutputStream cb = new ByteArrayOutputStream();
    DataOutputStream co = new DataOutputStream(cb);
    co.writeBytes("RGB ");
    co.writeFloat(((c >> 16) & 255) / 255f);
    co.writeFloat(((c >> 8) & 255) / 255f);
    co.writeFloat((c & 255) / 255f);
    co.writeShort(2);   // normal colour
    writeAseBlock(out, 0x0001, aseName(hexOf(c)), cb.toByteArray());
  }
  writeAseBlock(out, 0xC002, null, null);
  out.flush();
  java.nio.file.Files.write(f.toPath(), bo.toByteArray());
}

byte[] aseName(String s) throws IOException {
  ByteArrayOutputStream b = new ByteArrayOutputStream();
  DataOutputStream o = new DataOutputStream(b);
  o.writeShort(s.length() + 1);
  o.writeChars(s);
  o.writeShort(0);
  return b.toByteArray();
}

void writeAseBlock(DataOutputStream out, int type, byte[] name, byte[] body) throws IOException {
  int len = (name == null ? 0 : name.length) + (body == null ? 0 : body.length);
  out.writeShort(type);
  out.writeInt(len);
  if (name != null) out.write(name);
  if (body != null) out.write(body);
}
