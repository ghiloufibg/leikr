package io.github.ghiloufibg.leikr.apu;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/** Switches a channel off after a programmed time. */
final class LengthCounter implements Stateful {

  private final int maximum;
  private int remaining;
  private boolean enabled;

  LengthCounter(final int maximum) {
    this.maximum = maximum;
  }

  void load(final int value) {
    remaining = maximum - value;
  }

  boolean isEnabled() {
    return enabled;
  }

  /** Counts one step and returns whether the channel just ran out of time. */
  boolean clock() {
    return enabled && remaining > 0 && --remaining == 0;
  }

  /**
   * Handles a write to the register that holds the enable and trigger bits, and returns whether the
   * channel must be switched off.
   *
   * <p>Quirk: if the current half of the sequencer period has already clocked the length, enabling
   * the counter clocks it once more.
   */
  boolean control(final boolean enable, final boolean trigger, final boolean alreadyClocked) {
    final boolean extraClock = enable && !enabled && alreadyClocked;
    enabled = enable;
    boolean expired = false;
    if (extraClock && remaining > 0) {
      expired = --remaining == 0;
    }
    if (trigger && remaining == 0) {
      remaining = enable && alreadyClocked ? maximum - 1 : maximum;
    }
    return expired && !trigger;
  }

  /** Power-off clears the enable bit, but the original Game Boy keeps the count. */
  void powerOff() {
    enabled = false;
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInt(remaining);
    out.putBoolean(enabled);
  }

  @Override
  public void loadState(final StateReader in) {
    remaining = in.getInt();
    enabled = in.getBoolean();
  }
}
