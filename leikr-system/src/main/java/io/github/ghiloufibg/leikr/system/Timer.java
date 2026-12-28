package io.github.ghiloufibg.leikr.system;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import io.github.ghiloufibg.leikr.core.Interrupts;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;
import io.github.ghiloufibg.leikr.core.Timing;

/**
 * DIV, TIMA, TMA and TAC.
 *
 * <p>Everything derives from one free-running 16-bit counter whose upper byte is DIV. TIMA counts
 * when a selected bit of that counter falls, so resetting DIV or changing TAC can also make it
 * count. The serial port and the sound chip watch other bits of the same counter.
 */
final class Timer implements AddressSpace, Stateful {

  static final int DIVIDER = 0xFF04;
  static final int COUNTER = 0xFF05;
  static final int MODULO = 0xFF06;
  static final int CONTROL = 0xFF07;

  private static final int ENABLED = 0x04;
  private static final int CONTROL_UNUSED = 0xF8;
  private static final int[] COUNTER_BITS = {1 << 9, 1 << 3, 1 << 5, 1 << 7};

  /** Receives the counter bits that just changed from 1 to 0. */
  interface FallingBits {
    void onFallingBits(int bits);
  }

  private final Interrupts interrupts;
  private final FallingBits listener;

  private int divider;
  private int counter;
  private int modulo;
  private int control;
  private boolean overflowed;
  private boolean reloading;

  Timer(final Interrupts interrupts, final FallingBits listener) {
    this.interrupts = interrupts;
    this.listener = listener;
  }

  void skipBoot(final int dividerAfterBoot) {
    divider = dividerAfterBoot;
  }

  void advanceMachineCycle() {
    // TIMA stays 0 for one machine cycle after overflowing; only then is TMA loaded.
    reloading = overflowed;
    reloadAfterOverflow();
    setDivider(divider + Timing.CLOCKS_PER_MACHINE_CYCLE & 0xFFFF);
  }

  private void reloadAfterOverflow() {
    if (overflowed) {
      overflowed = false;
      counter = modulo;
      interrupts.request(Interrupts.TIMER);
    }
  }

  private void setDivider(final int value) {
    final int falling = divider & ~value;
    divider = value;
    if (falling != 0) {
      if ((falling & selectedBit()) != 0) {
        increment();
      }
      listener.onFallingBits(falling);
    }
  }

  private int selectedBit() {
    return (control & ENABLED) == 0 ? 0 : COUNTER_BITS[control & 3];
  }

  private void increment() {
    counter = counter + 1 & 0xFF;
    overflowed = counter == 0;
  }

  @Override
  public int read(final int address) {
    return switch (address) {
      case DIVIDER -> divider >> 8;
      case COUNTER -> counter;
      case MODULO -> modulo;
      default -> control | CONTROL_UNUSED;
    };
  }

  @Override
  public void write(final int address, final int value) {
    switch (address) {
      case DIVIDER -> {
        setDivider(0);
        reloadAfterOverflow();
      }
      case COUNTER -> {
        if (!reloading) {
          counter = value;
          overflowed = false;
        }
      }
      case MODULO -> {
        modulo = value;
        if (reloading) {
          counter = value;
        }
      }
      default -> writeControl(value);
    }
  }

  private void writeControl(final int value) {
    final boolean wasHigh = (divider & selectedBit()) != 0;
    control = value & 7;
    if (wasHigh && (divider & selectedBit()) == 0) {
      increment();
      // Writes land in the middle of a machine cycle, so an overflow they cause is over by its end.
      reloadAfterOverflow();
    }
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInt(divider);
    out.putInt(counter);
    out.putInt(modulo);
    out.putInt(control);
    out.putBoolean(overflowed);
    out.putBoolean(reloading);
  }

  @Override
  public void loadState(final StateReader in) {
    divider = in.getInt();
    counter = in.getInt();
    modulo = in.getInt();
    control = in.getInt();
    overflowed = in.getBoolean();
    reloading = in.getBoolean();
  }
}
