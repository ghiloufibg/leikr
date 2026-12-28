package io.github.ghiloufibg.leikr.core;

import java.nio.ByteBuffer;

/** Reads back what {@link StateWriter} wrote. */
public final class StateReader {

  private final ByteBuffer in;

  public StateReader(final byte[] content, final int offset, final int length) {
    in = ByteBuffer.wrap(content, offset, length);
  }

  public boolean getBoolean() {
    require(Byte.BYTES);
    return in.get() != 0;
  }

  public int getInt() {
    require(Integer.BYTES);
    return in.getInt();
  }

  public long getLong() {
    require(Long.BYTES);
    return in.getLong();
  }

  public float getFloat() {
    return Float.intBitsToFloat(getInt());
  }

  public void getBytes(final byte[] target) {
    require(target.length);
    in.get(target);
  }

  public void getInts(final int[] target) {
    for (int i = 0; i < target.length; i++) {
      target[i] = getInt();
    }
  }

  private void require(final int bytes) {
    if (in.remaining() < bytes) {
      throw new LeikrSaveException("The save state ends too early");
    }
  }
}
