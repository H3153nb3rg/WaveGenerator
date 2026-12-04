package wavegen.core.sound;

/** Loudness over time, per band, normalised to 0..1. */
public interface SoundSource {
  int LEVEL = 0, BASS = 1, MID = 2, HIGH = 3;
  int BANDS = 4;
  String[] BAND_NAMES = { "Pegel", "Bass", "Mitten", "Höhen" };

  /** Level of a band some seconds ago (0 = now). Older than the history: the oldest value. */
  float level(int band, double secondsAgo);
}
