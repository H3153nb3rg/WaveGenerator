package wavegen.core.sound;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * A frozen piece of sound history, stored in the image JSON so a still of a
 * sound-driven image renders identically later. Levels are quantised to
 * 1/1000, the exact values the JSON holds.
 */
public final class SoundSnapshot implements SoundSource {
  public static final int Q = 1000;

  private final float rate;
  private final float[][] v;   // [band][framesAgo], index 0 = newest

  public SoundSnapshot(float rate, float[][] values) {
    this.rate = rate;
    v = new float[BANDS][];
    for (int b = 0; b < BANDS; b++) {
      float[] src = b < values.length ? values[b] : new float[1];
      v[b] = new float[Math.max(1, src.length)];
      for (int k = 0; k < src.length; k++) v[b][k] = Math.round(Math.max(0, Math.min(1, src[k])) * Q) / (float) Q;
    }
  }

  @Override
  public float level(int band, double secondsAgo) {
    float[] a = v[Math.max(0, Math.min(BANDS - 1, band))];
    double pos = Math.max(0, secondsAgo) * rate;
    int i0 = (int) Math.floor(pos);
    double f = pos - i0;
    float x0 = a[Math.min(i0, a.length - 1)], x1 = a[Math.min(i0 + 1, a.length - 1)];
    return (float) (x0 + (x1 - x0) * f);
  }

  public JSONObject toJson() {
    JSONObject o = new JSONObject();
    try {
      o.put("rate", (Object) Float.valueOf(rate));
      o.put("scale", Q);
      for (int b = 0; b < BANDS; b++) {
        JSONArray a = new JSONArray();
        for (float x : v[b]) a.put(Math.round(x * Q));
        o.put(key(b), a);
      }
    } catch (JSONException e) {
      throw new IllegalStateException(e);
    }
    return o;
  }

  public static SoundSnapshot fromJson(JSONObject o) {
    float rate = (float) o.optDouble("rate", 60);
    float q = (float) o.optDouble("scale", Q);
    float[][] v = new float[BANDS][];
    for (int b = 0; b < BANDS; b++) {
      JSONArray a = o.optJSONArray(key(b));
      if (a == null || a.length() == 0) { v[b] = new float[1]; continue; }
      v[b] = new float[a.length()];
      for (int k = 0; k < a.length(); k++) v[b][k] = (float) (a.optDouble(k, 0) / q);
    }
    return new SoundSnapshot(rate, v);
  }

  private static String key(int b) {
    return new String[] { "level", "bass", "mid", "high" }[b];
  }
}
