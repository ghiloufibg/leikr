package io.github.ghiloufibg.leikr.cartridge;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;
import io.github.ghiloufibg.leikr.core.Timing;

/**
 * The MBC3 clock. It advances with emulated time, which keeps runs deterministic; wall-clock time
 * that passed while the emulator was closed is added when a save is loaded.
 */
final class RealTimeClock implements Stateful {

  static final int REGISTERS = 5;

  private static final int SECONDS = 0;
  private static final int MINUTES = 1;
  private static final int HOURS = 2;
  private static final int DAY_LOW = 3;
  private static final int DAY_HIGH = 4;

  private static final int[] WRITABLE_BITS = {0x3F, 0x3F, 0x1F, 0xFF, 0xC1};
  private static final int DAY_BIT = 0x01;
  private static final int HALTED = 0x40;
  private static final int DAY_OVERFLOW = 0x80;
  private static final int SECONDS_PER_DAY = 86_400;
  private static final int DAYS = 512;

  private final int[] live = new int[REGISTERS];
  private final int[] latched = new int[REGISTERS];
  private int subSecondClocks;

  void advance(final int clocks) {
    if ((live[DAY_HIGH] & HALTED) != 0) {
      return;
    }
    subSecondClocks += clocks;
    if (subSecondClocks >= Timing.CLOCK_HZ) {
      subSecondClocks -= Timing.CLOCK_HZ;
      tickSecond();
    }
  }

  // Counters carry only at exactly 60 or 24. Out-of-range values written by a game keep counting
  // and wrap at their bit width without a carry.
  private void tickSecond() {
    if (!carries(SECONDS, 60) || !carries(MINUTES, 60) || !carries(HOURS, 24)) {
      return;
    }
    addDays(1);
  }

  private boolean carries(final int register, final int limit) {
    final int next = live[register] + 1;
    live[register] = next == limit ? 0 : next & WRITABLE_BITS[register];
    return next == limit;
  }

  private void addDays(final long days) {
    final long total = ((live[DAY_HIGH] & DAY_BIT) << 8 | live[DAY_LOW]) + days;
    final int day = (int) (total % DAYS);
    live[DAY_LOW] = day & 0xFF;
    live[DAY_HIGH] =
        live[DAY_HIGH] & (HALTED | DAY_OVERFLOW) | day >> 8 | (total >= DAYS ? DAY_OVERFLOW : 0);
  }

  void advanceSeconds(final long seconds) {
    if ((live[DAY_HIGH] & HALTED) != 0 || seconds <= 0) {
      return;
    }
    addDays(seconds / SECONDS_PER_DAY);
    for (int i = 0; i < seconds % SECONDS_PER_DAY; i++) {
      tickSecond();
    }
  }

  void latch() {
    System.arraycopy(live, 0, latched, 0, REGISTERS);
  }

  int read(final int register) {
    return latched[register];
  }

  void write(final int register, final int value) {
    live[register] = value & WRITABLE_BITS[register];
    latched[register] = live[register];
    if (register == SECONDS) {
      subSecondClocks = 0;
    }
  }

  int[] liveRegisters() {
    return live.clone();
  }

  int[] latchedRegisters() {
    return latched.clone();
  }

  void restore(final int[] liveValues, final int[] latchedValues) {
    for (int i = 0; i < REGISTERS; i++) {
      live[i] = liveValues[i] & WRITABLE_BITS[i];
      latched[i] = latchedValues[i] & WRITABLE_BITS[i];
    }
    subSecondClocks = 0;
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInts(live);
    out.putInts(latched);
    out.putInt(subSecondClocks);
  }

  @Override
  public void loadState(final StateReader in) {
    in.getInts(live);
    in.getInts(latched);
    subSecondClocks = in.getInt();
  }
}
