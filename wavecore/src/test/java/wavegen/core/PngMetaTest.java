package wavegen.core;

import static org.junit.Assert.*;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import org.junit.Test;

public class PngMetaTest {

  // a minimal PNG skeleton with the same iTXt layout the desktop export writes
  static byte[] png(String json) throws Exception {
    ByteArrayOutputStream z = new ByteArrayOutputStream();
    try (DeflaterOutputStream d = new DeflaterOutputStream(z)) { d.write(json.getBytes(StandardCharsets.UTF_8)); }
    ByteArrayOutputStream body = new ByteArrayOutputStream();
    body.write("wavegen".getBytes(StandardCharsets.ISO_8859_1));
    body.write(new byte[] { 0, 1, 0, 0, 0 });   // NUL, compressed, method 0, empty language, empty translated keyword
    body.write(z.toByteArray());
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.write(new byte[] { (byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10 });
    chunk(out, "IHDR", new byte[13]);
    chunk(out, "iTXt", body.toByteArray());
    chunk(out, "IEND", new byte[0]);
    return out.toByteArray();
  }

  static void chunk(ByteArrayOutputStream out, String type, byte[] data) throws Exception {
    DataOutputStream o = new DataOutputStream(out);
    o.writeInt(data.length);
    byte[] t = type.getBytes(StandardCharsets.US_ASCII);
    o.write(t);
    o.write(data);
    CRC32 crc = new CRC32();
    crc.update(t);
    crc.update(data);
    o.writeInt((int) crc.getValue());
  }

  @Test
  public void readsTheEmbeddedJson() throws Exception {
    String json = Composition.createDefault(null).toJsonString(0);
    String back = PngMeta.readJson(png(json));
    assertEquals(json, back);
    assertEquals(2, Composition.fromJsonString(back).layers.size());
  }

  @Test
  public void otherBytesGiveNull() {
    assertNull(PngMeta.readJson("{\"schema\":1}".getBytes()));
  }
}
