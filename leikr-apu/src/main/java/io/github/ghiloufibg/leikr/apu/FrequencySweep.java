package io.github.ghiloufibg.leikr.apu;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/**
 * Slides the frequency of the first square channel.
 *
 * <p>Each step computes {@code shadow ± (shadow >> shift)}. A result above 2047 switches the
 * channel off, and that check also runs on trigger and a second time after every update, even
 * though the second result is thrown away.
 */
final class FrequencySweep implements Stateful {

  static final int OVERFLOW = -1;
  static final int UNCHANGED = -2;

  private static final int MAX_FREQUENCY = 2047;
  private static final int DECREASING = 0x08;
  private static final int UNUSED = 0x80;
  private static final int PERIOD_ZERO_LENGTH = 8;

  private int register;
  private int shadow;
  private int timer;
  private boolean enabled;
  private boolean decreaseCalculated;

  int read() {
    return register | UNUSED;
  }

  /** Returns true if the write switches the channel off: leaving decrease mode after using it. */
  boolean write(final int value) {
    final boolean leavesDecrease = (register & DECREASING) != 0 && (value & DECREASING) == 0;
    register = value & 0x7F;
    return leavesDecrease && decreaseCalculated;
  }

  /** Returns true if the channel overflows immediately. */
  boolean trigger(final int frequency) {
    shadow = frequency;
    decreaseCalculated = false;
    reloadTimer();
    enabled = period() != 0 || shift() != 0;
    return shift() != 0 && calculate() > MAX_FREQUENCY;
  }

  /** Returns the new frequency, {@link #UNCHANGED} or {@link #OVERFLOW}. */
  int clock() {
    if (--timer > 0) {
      return UNCHANGED;
    }
    reloadTimer();
    if (!enabled || period() == 0) {
      return UNCHANGED;
    }
    final int next = calculate();
    if (next > MAX_FREQUENCY) {
      return OVERFLOW;
    }
    if (shift() == 0) {
      return UNCHANGED;
    }
    shadow = next;
    return calculate() > MAX_FREQUENCY ? OVERFLOW : next;
  }

  private int calculate() {
    final int change = shadow >> shift();
    if ((register & DECREASING) != 0) {
      decreaseCalculated = true;
      return shadow - change;
    }
    return shadow + change;
  }

  private void reloadTimer() {
    timer = period() == 0 ? PERIOD_ZERO_LENGTH : period();
  }

  private int period() {
    return register >> 4 & 7;
  }

  private int shift() {
    return register & 7;
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInt(register);
    out.putInt(shadow);
    out.putInt(timer);
    out.putBoolean(enabled);
    out.putBoolean(decreaseCalculated);
  }

  @Override
  public void loadState(final StateReader in) {
    register = in.getInt();
    shadow = in.getInt();
    timer = in.getInt();
    enabled = in.getBoolean();
    decreaseCalculated = in.getBoolean();
  }
}
