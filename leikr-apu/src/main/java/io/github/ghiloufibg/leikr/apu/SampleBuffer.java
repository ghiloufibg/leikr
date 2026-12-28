package io.github.ghiloufibg.leikr.apu;

/** Finished samples, left and right interleaved, waiting for the audio output. */
public final class SampleBuffer {

  private static final int CHANNELS = 2;

  private final short[] samples;
  private int size;

  SampleBuffer(final int frames) {
    samples = new short[frames * CHANNELS];
  }

  /** Drops the frame if nobody has drained the buffer, which is the normal case without audio. */
  void add(final int left, final int right) {
    if (size < samples.length) {
      samples[size++] = (short) left;
      samples[size++] = (short) right;
    }
  }

  public int size() {
    return size;
  }

  public int capacity() {
    return samples.length;
  }

  /** Moves all samples into the target and returns how many there were. */
  public int drainTo(final short[] target) {
    final int count = size;
    System.arraycopy(samples, 0, target, 0, count);
    size = 0;
    return count;
  }
}
