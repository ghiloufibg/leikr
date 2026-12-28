package io.github.ghiloufibg.leikr.apu;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/** What the four sound channels have in common. Registers are numbered 0 to 4 as in NRx0-NRx4. */
abstract sealed class Channel implements Stateful permits SquareChannel, WaveChannel, NoiseChannel {

  private static final int TRIGGER = 0x80;
  private static final int LENGTH_ENABLED = 0x40;

  final LengthCounter length;
  private boolean active;

  Channel(final int maximumLength) {
    length = new LengthCounter(maximumLength);
  }

  abstract int read(int register);

  abstract void write(int register, int value);

  /** Advances the waveform and returns whether the output may have changed. */
  abstract boolean advance(int clocks);

  /** The current output level, 0 to 15. Only meaningful while active. */
  abstract int level();

  abstract boolean isDacEnabled();

  abstract void trigger();

  void clockEnvelope() {}

  final boolean isActive() {
    return active;
  }

  final void deactivate() {
    active = false;
  }

  final void deactivateIfDacOff() {
    active &= isDacEnabled();
  }

  final void clockLength() {
    if (length.clock()) {
      active = false;
    }
  }

  /** Handles the length and trigger bits of NRx4. */
  final void control(final int value, final boolean lengthAlreadyClocked) {
    final boolean triggered = (value & TRIGGER) != 0;
    if (length.control((value & LENGTH_ENABLED) != 0, triggered, lengthAlreadyClocked)) {
      active = false;
    }
    if (triggered) {
      active = isDacEnabled();
      trigger();
    }
  }

  final int readControl() {
    return length.isEnabled() ? 0xFF : 0xFF & ~LENGTH_ENABLED;
  }

  /** The converter turns 0-15 into a signal centred on zero; switched off it outputs silence. */
  final int amplitude() {
    if (!isDacEnabled()) {
      return 0;
    }
    return (active ? level() : 0) * 2 - 15;
  }

  @Override
  public void saveState(final StateWriter out) {
    length.saveState(out);
    out.putBoolean(active);
  }

  @Override
  public void loadState(final StateReader in) {
    length.loadState(in);
    active = in.getBoolean();
  }
}
