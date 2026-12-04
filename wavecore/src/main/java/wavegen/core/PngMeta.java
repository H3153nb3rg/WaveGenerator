package wavegen.core;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.Inflater;

/**
 * Reads the parameter JSON that the desktop export embeds in its PNGs
 * (iTXt chunk with keyword "wavegen"), without decoding any pixels.
 */
public final class PngMeta {
  private PngMeta() { }

  public static final String KEY = "wavegen";

  /** The embedded JSON, or null if the bytes are not a PNG or carry none. */
  public static String readJson(byte[] png) {
    if (png.length < 8 || (png[0] & 255) != 0x89 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G') return null;
    int p = 8;
    while (p + 8 <= png.length) {
      int len = ((png[p] & 255) << 24) | ((png[p + 1] & 255) << 16) | ((png[p + 2] & 255) << 8) | (png[p + 3] & 255);
      String type = new String(png, p + 4, 4, StandardCharsets.US_ASCII);
      int d = p + 8;
      if (len < 0 || d + len > png.length) return null;
      if (type.equals("iTXt") || type.equals("tEXt")) {
        String text = chunkText(png, d, len, type.equals("iTXt"));
        if (text != null) return text;
      }
      if (type.equals("IEND")) break;
      p = d + len + 4;   // data + CRC
    }
    return null;
  }

  private static String chunkText(byte[] b, int d, int len, boolean itxt) {
    int end = d + len, k = d;
    while (k < end && b[k] != 0) k++;
    if (k >= end) return null;
    String key = new String(b, d, k - d, StandardCharsets.ISO_8859_1);
    if (!key.equals(KEY)) return null;
    k++;
    if (!itxt) return new String(b, k, end - k, StandardCharsets.ISO_8859_1);
    if (k + 2 > end) return null;
    boolean compressed = b[k] == 1;
    k += 2;                                         // flag + method
    for (int z = 0; z < 2; z++) {                   // language tag, translated keyword
      while (k < end && b[k] != 0) k++;
      k++;
    }
    if (k > end) return null;
    if (!compressed) return new String(b, k, end - k, StandardCharsets.UTF_8);
    try {
      Inflater inf = new Inflater();
      inf.setInput(b, k, end - k);
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      while (!inf.finished()) {
        int n = inf.inflate(buf);
        if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break;
        out.write(buf, 0, n);
      }
      inf.end();
      return new String(out.toByteArray(), StandardCharsets.UTF_8);
    } catch (java.util.zip.DataFormatException e) {
      return null;
    }
  }
}
