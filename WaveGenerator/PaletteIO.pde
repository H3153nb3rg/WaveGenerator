// Palette import and export on the desktop: files and the clipboard.
// Parsing and writing of the formats is in the core (wavegen.core.PaletteIO).

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;

Palette parsePaletteText(String text, String name) { return PaletteIO.parsePaletteText(text, name); }

Palette importPaletteFile(File f) throws IOException {
  return PaletteIO.importBytes(java.nio.file.Files.readAllBytes(f.toPath()), f.getName());
}

String readClipboardText() {
  try {
    Object o = Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
    return o == null ? null : o.toString();
  } catch (Exception e) {
    return null;
  }
}

void writeGpl(Palette p, File f) throws IOException {
  java.nio.file.Files.write(f.toPath(), PaletteIO.toGpl(p).getBytes("UTF-8"));
}

void writeHexTxt(Palette p, File f) throws IOException {
  java.nio.file.Files.write(f.toPath(), PaletteIO.toHexText(p).getBytes("UTF-8"));
}

void writeAse(Palette p, File f) throws IOException {
  java.nio.file.Files.write(f.toPath(), PaletteIO.toAse(p));
}
