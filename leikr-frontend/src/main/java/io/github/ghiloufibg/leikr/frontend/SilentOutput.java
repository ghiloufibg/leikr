package io.github.ghiloufibg.leikr.frontend;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/** Discards sound, but takes exactly as long as playing it would. */
final class SilentOutput implements AudioOutput {

  private static final int CHANNELS = 2;
  private static final long MAX_LAG_NANOS = TimeUnit.MILLISECONDS.toNanos(100);

  private final int sampleRate;
  private long nextDeadline = System.nanoTime();

  SilentOutput(final int sampleRate) {
    this.sampleRate = sampleRate;
  }

  @Override
  public void write(final short[] samples, final int count) {
    final long now = System.nanoTime();
    // After a long pause, continue at normal speed instead of rushing to catch up.
    if (now - nextDeadline > MAX_LAG_NANOS) {
      nextDeadline = now;
    }
    nextDeadline += TimeUnit.SECONDS.toNanos(count / CHANNELS) / sampleRate;
    long remaining = nextDeadline - System.nanoTime();
    while (remaining > 0 && !Thread.currentThread().isInterrupted()) {
      LockSupport.parkNanos(remaining);
      remaining = nextDeadline - System.nanoTime();
    }
  }

  @Override
  public void close() {}
}
