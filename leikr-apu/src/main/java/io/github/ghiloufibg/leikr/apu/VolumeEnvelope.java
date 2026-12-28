package io.github.ghiloufibg.leikr.apu;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/** Fades a channel in or out in steps. */
final class VolumeEnvelope implements Stateful {

  private static final int DAC_BITS = 0xF8;
  private static final int INCREASING = 0x08;
  private static final int MAX_VOLUME = 15;

  private int register;
  private int volume;
  private int timer;

  void write(final int value) {
    register = value;
  }

  int read() {
    return register;
  }

  int volume() {
    return volume;
  }

  void mute() {
    volume = 0;
  }

  /** The converter is powered by the upper bits of the envelope register. */
  boolean isDacEnabled() {
    return (register & DAC_BITS) != 0;
  }

  void trigger() {
    volume = register >> 4;
    timer = period();
  }

  void clock() {
    if (period() == 0 || --timer > 0) {
      return;
    }
    timer = period();
    if ((register & INCREASING) != 0) {
      volume = Math.min(MAX_VOLUME, volume + 1);
    } else {
      volume = Math.max(0, volume - 1);
    }
  }

  private int period() {
    return register & 7;
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInt(register);
    out.putInt(volume);
    out.putInt(timer);
  }

  @Override
  public void loadState(final StateReader in) {
    register = in.getInt();
    volume = in.getInt();
    timer = in.getInt();
  }
}
