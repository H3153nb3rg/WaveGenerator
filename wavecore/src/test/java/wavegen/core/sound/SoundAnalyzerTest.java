package wavegen.core.sound;

import static org.junit.Assert.*;

import org.junit.Test;

public class SoundAnalyzerTest {

  static float[] sine(double hz, double amp, float rate, int n) {
    float[] s = new float[n];
    for (int k = 0; k < n; k++) s[k] = (float) (amp * Math.sin(2 * Math.PI * hz * k / rate));
    return s;
  }

  @Test
  public void fftFindsTheTone() {
    FFT f = new FFT(1024);
    double[] re = new double[1024], im = new double[1024];
    for (int k = 0; k < 1024; k++) re[k] = Math.sin(2 * Math.PI * 64 * k / 1024);
    f.transform(re, im);
    int best = 0;
    for (int k = 1; k < 512; k++) if (Math.hypot(re[k], im[k]) > Math.hypot(re[best], im[best])) best = k;
    assertEquals(64, best);
  }

  @Test
  public void silenceStaysAtZero() {
    SoundAnalyzer a = new SoundAnalyzer(44100);
    a.process(new float[44100], 0, 44100);
    for (float x : a.levels()) assertEquals(0, x, 1e-3);
  }

  @Test
  public void bassToneLightsUpTheBassBand() {
    SoundAnalyzer a = new SoundAnalyzer(44100);
    float[] s = sine(80, 0.5, 44100, 44100);
    a.process(s, 0, s.length);
    float[] l = a.levels();
    assertTrue("bass " + l[SoundSource.BASS], l[SoundSource.BASS] > 0.8);
    assertTrue("high " + l[SoundSource.HIGH], l[SoundSource.HIGH] < 0.2);
    assertTrue(l[SoundSource.LEVEL] > 0.8);
  }

  @Test
  public void historyRunsAtSixtyFramesPerSecond() {
    SoundAnalyzer a = new SoundAnalyzer(48000);
    // one second of silence, then one second of tone
    a.process(new float[48000], 0, 48000);
    float[] s = sine(3000, 0.5, 48000, 48000);
    a.process(s, 0, s.length);
    assertTrue(a.history.level(SoundSource.HIGH, 0) > 0.5);
    assertEquals(0, a.history.level(SoundSource.HIGH, 1.5), 1e-3);   // before the tone
  }
}
