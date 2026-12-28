package io.github.ghiloufibg.leikr.core;

import java.io.ByteArrayOutputStream;

/** Collects the values of a save state in big-endian order. */
public final class StateWriter {

  private final ByteArrayOutputStream out = new ByteArrayOutputStream();

  public void putBoolean(final boolean value) {
    out.write(value ? 1 : 0);
  }

  public void putInt(final int value) {
    for (int shift = Integer.SIZE - Byte.SIZE; shift >= 0; shift -= Byte.SIZE) {
      out.write(value >> shift);
    }
  }

  public void putLong(final long value) {
    putInt((int) (value >> Integer.SIZE));
    putInt((int) value);
  }

  public void putFloat(final float value) {
    putInt(Float.floatToRawIntBits(value));
  }

  public void putBytes(final byte[] values) {
    out.writeBytes(values);
  }

  public void putInts(final int[] values) {
    for (final int value : values) {
      putInt(value);
    }
  }

  public byte[] toByteArray() {
    return out.toByteArray();
  }
}
