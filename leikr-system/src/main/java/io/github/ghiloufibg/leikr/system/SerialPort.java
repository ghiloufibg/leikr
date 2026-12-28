package io.github.ghiloufibg.leikr.system;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import io.github.ghiloufibg.leikr.core.Interrupts;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;
import java.util.function.IntConsumer;

/** The link port with no cable attached: sent bytes go to a listener, received bits are all 1. */
final class SerialPort implements AddressSpace, Stateful {

  static final int DATA = 0xFF01;
  static final int CONTROL = 0xFF02;

  /** The 8192 Hz bit clock is a tap on the timer's divider. */
  static final int CLOCK_BIT = 1 << 8;

  private static final int TRANSFERRING = 0x80;
  private static final int INTERNAL_CLOCK = 0x01;
  private static final int CONTROL_UNUSED = 0x7E;
  private static final int BITS_PER_BYTE = 8;

  private final Interrupts interrupts;
  private IntConsumer listener = value -> {};
  private int data;
  private int control;
  private int remainingBits;

  SerialPort(final Interrupts interrupts) {
    this.interrupts = interrupts;
  }

  void setListener(final IntConsumer newListener) {
    listener = newListener;
  }

  void onClock() {
    if (remainingBits == 0) {
      return;
    }
    data = (data << 1 | 1) & 0xFF;
    if (--remainingBits == 0) {
      control &= ~TRANSFERRING;
      interrupts.request(Interrupts.SERIAL);
    }
  }

  @Override
  public int read(final int address) {
    return address == DATA ? data : control | CONTROL_UNUSED;
  }

  @Override
  public void write(final int address, final int value) {
    if (address == DATA) {
      data = value;
      return;
    }
    control = value & (TRANSFERRING | INTERNAL_CLOCK);
    if (control == (TRANSFERRING | INTERNAL_CLOCK)) {
      listener.accept(data);
      remainingBits = BITS_PER_BYTE;
    } else {
      remainingBits = 0;
    }
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInt(data);
    out.putInt(control);
    out.putInt(remainingBits);
  }

  @Override
  public void loadState(final StateReader in) {
    data = in.getInt();
    control = in.getInt();
    remainingBits = in.getInt();
  }
}
