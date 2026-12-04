package wavegen.core;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Small org.json helpers. Only uses the API that Android's built-in
 * org.json also has (no getFloat/optFloat there), so the core runs
 * unchanged on desktop and Android.
 */
final class Json {
  private Json() { }

  static void putF(JSONObject o, String k, float v) {
    try {
      o.put(k, (Object) Float.valueOf(v));   // Float keeps "0.8" instead of 0.800000011920929
    } catch (JSONException e) {
      throw new IllegalArgumentException(k + ": " + v, e);
    }
  }

  static void put(JSONObject o, String k, Object v) {
    try {
      o.put(k, v);
    } catch (JSONException e) {
      throw new IllegalArgumentException(k, e);
    }
  }

  static float f(JSONObject o, String k, float def) {
    if (!o.has(k)) return def;
    try {
      return (float) o.getDouble(k);
    } catch (JSONException e) {
      return def;
    }
  }

  static int i(JSONObject o, String k, int def) {
    if (!o.has(k)) return def;
    try {
      return o.getInt(k);
    } catch (JSONException e) {
      return def;
    }
  }

  static long l(JSONObject o, String k, long def) {
    if (!o.has(k)) return def;
    try {
      return o.getLong(k);
    } catch (JSONException e) {
      return def;
    }
  }

  static String s(JSONObject o, String k, String def) {
    if (!o.has(k) || o.isNull(k)) return def;
    try {
      return o.getString(k);
    } catch (JSONException e) {
      return def;
    }
  }

  static boolean b(JSONObject o, String k, boolean def) {
    if (!o.has(k)) return def;
    try {
      return o.getBoolean(k);
    } catch (JSONException e) {
      return def;
    }
  }

  static JSONObject obj(JSONObject o, String k) {
    return o.optJSONObject(k);
  }

  static JSONArray arr(JSONObject o, String k) {
    return o.optJSONArray(k);
  }

  static JSONObject parse(String text) {
    try {
      return new JSONObject(text);
    } catch (JSONException e) {
      throw new IllegalArgumentException("JSON nicht lesbar: " + e.getMessage(), e);
    }
  }

  static String format(JSONObject o, int indent) {
    try {
      return indent > 0 ? o.toString(indent) : o.toString();
    } catch (JSONException e) {
      throw new IllegalStateException(e);
    }
  }
}
