package io.github.ghiloufibg.leikr.core;

public record EmulatorConfig(int sampleRate, int windowScale, Palette palette, boolean muted) {

  public static final EmulatorConfig DEFAULT = new EmulatorConfig(48_000, 4, Palette.GREEN, false);

  private static final int MIN_SAMPLE_RATE = 8_000;
  private static final int MAX_SAMPLE_RATE = 192_000;
  private static final int MAX_SCALE = 16;

  public EmulatorConfig {
    if (sampleRate < MIN_SAMPLE_RATE || sampleRate > MAX_SAMPLE_RATE) {
      throw new IllegalArgumentException("Unsupported sample rate: " + sampleRate);
    }
    if (windowScale < 1 || windowScale > MAX_SCALE) {
      throw new IllegalArgumentException("Window scale must be 1 to 16, got " + windowScale);
    }
  }

  public EmulatorConfig withWindowScale(final int scale) {
    return new EmulatorConfig(sampleRate, scale, palette, muted);
  }

  public EmulatorConfig withPalette(final Palette newPalette) {
    return new EmulatorConfig(sampleRate, windowScale, newPalette, muted);
  }

  public EmulatorConfig withMuted(final boolean newMuted) {
    return new EmulatorConfig(sampleRate, windowScale, palette, newMuted);
  }
}
