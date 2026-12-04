package wavegen.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Palette import and export without any UI or file system dependency.
 * Import: any text with colours (palette-vault "Copy palette" HEX / RGB /
 * CSS vars / Array, a palette-vault link, coolors links, plain hex lists),
 * GIMP .gpl, Adobe .ase, and our own JSON. Export: .gpl, .ase, hex text.
 */
public final class PaletteIO {
  private PaletteIO() { }

  public static final Pattern COLOR_TOKEN = Pattern.compile(
    "rgba?\\(\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})[^)]*\\)"
    + "|(#)?(?<![0-9A-Za-z])([0-9A-Fa-f]{6,})(?![0-9A-Za-z])"
    + "|#([0-9A-Fa-f]{3})(?![0-9A-Za-z])");

  // Pulls colours out of free text, in the order they appear.
  public static Palette parsePaletteText(String text, String name) {
    if (text == null) return null;
    if (text.trim().startsWith("GIMP Palette")) return parseGpl(text, name);
    Palette p = new Palette(name);
    Matcher m = COLOR_TOKEN.matcher(text);
    while (m.find()) {
      if (m.group(1) != null) {
        int r = MathF.constrain(Integer.parseInt(m.group(1)), 0, 255);
        int g = MathF.constrain(Integer.parseInt(m.group(2)), 0, 255);
        int b = MathF.constrain(Integer.parseInt(m.group(3)), 0, 255);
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
          Integer c = Colors.parseHex(run.substring(i, i + 6));
          if (c != null) p.cols.add(c);
        }
      } else if (m.group(6) != null) {
        Integer c = Colors.parseHex(m.group(6));
        if (c != null) p.cols.add(c);
      }
    }
    return p.size() > 0 ? p : null;
  }

  public static Palette parseGpl(String text, String fallbackName) {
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
        p.cols.add((MathF.constrain(r, 0, 255) << 16) | (MathF.constrain(g, 0, 255) << 8) | MathF.constrain(b, 0, 255));
      } catch (NumberFormatException e) {
        // not a colour line
      }
    }
    return p.size() > 0 ? p : null;
  }

  // Adobe Swatch Exchange (binary, big endian).
  public static Palette parseAse(byte[] data, String fallbackName) throws IOException {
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
        rgb = Colors.rgbOf(bi.readFloat(), bi.readFloat(), bi.readFloat());
      } else if (mdl.equals("CMYK")) {
        // Naive conversion without ICC profile.
        float c = bi.readFloat(), m = bi.readFloat(), y = bi.readFloat(), k = bi.readFloat();
        rgb = Colors.rgbOf((1 - c) * (1 - k), (1 - m) * (1 - k), (1 - y) * (1 - k));
      } else if (mdl.equals("Gray")) {
        float g = bi.readFloat();
        rgb = Colors.rgbOf(g, g, g);
      } else if (mdl.equals("LAB")) {
        rgb = Colors.labD50ToRgb(bi.readFloat() * 100, bi.readFloat(), bi.readFloat());
      } else {
        continue;
      }
      p.cols.add(rgb);
    }
    return p.size() > 0 ? p : null;
  }

  /** Reads a palette file's bytes; the file name picks the format. */
  public static Palette importBytes(byte[] data, String fileName) throws IOException {
    String base = fileName.replaceAll("\\.[^.]*$", "");
    String lower = fileName.toLowerCase();
    Palette p;
    if (lower.endsWith(".ase")) {
      p = parseAse(data, base);
    } else {
      String text = new String(data, StandardCharsets.UTF_8);
      p = null;
      if (lower.endsWith(".json")) {
        try {
          org.json.JSONObject o = new org.json.JSONObject(text);
          if (o.has("colors")) p = Palette.fromJson(o);
        } catch (org.json.JSONException e) {
          // not our JSON, fall back to scanning the text
        }
      }
      if (p == null) p = parsePaletteText(text, base);
    }
    if (p != null) p.source = fileName;
    return p;
  }

  public static String toGpl(Palette p) {
    StringBuilder sb = new StringBuilder();
    sb.append("GIMP Palette\n");
    sb.append("Name: ").append(p.name).append('\n');
    sb.append("Columns: ").append(p.size()).append('\n');
    sb.append("#\n");
    for (int c : p.cols) {
      sb.append(String.format("%3d %3d %3d\t%s", (c >> 16) & 255, (c >> 8) & 255, c & 255, Colors.hexOf(c))).append('\n');
    }
    return sb.toString();
  }

  public static String toHexText(Palette p) {
    StringBuilder sb = new StringBuilder();
    for (int c : p.cols) sb.append(Colors.hexOf(c)).append('\n');
    return sb.toString();
  }

  public static byte[] toAse(Palette p) throws IOException {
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
      writeAseBlock(out, 0x0001, aseName(Colors.hexOf(c)), cb.toByteArray());
    }
    writeAseBlock(out, 0xC002, null, null);
    out.flush();
    return bo.toByteArray();
  }

  private static byte[] aseName(String s) throws IOException {
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    DataOutputStream o = new DataOutputStream(b);
    o.writeShort(s.length() + 1);
    o.writeChars(s);
    o.writeShort(0);
    return b.toByteArray();
  }

  private static void writeAseBlock(DataOutputStream out, int type, byte[] name, byte[] body) throws IOException {
    int len = (name == null ? 0 : name.length) + (body == null ? 0 : body.length);
    out.writeShort(type);
    out.writeInt(len);
    if (name != null) out.write(name);
    if (body != null) out.write(body);
  }
}
