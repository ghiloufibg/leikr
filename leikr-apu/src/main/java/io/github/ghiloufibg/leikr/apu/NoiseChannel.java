package io.github.ghiloufibg.leikr.apu;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;

/** Pseudo-random noise from a linear feedback shift register. */
final class NoiseChannel extends Channel {

  private static final int MAX_LENGTH = 64;
  private static final int INITIAL_SHIFT_REGISTER = 0x7FFF;
  private static final int SHORT_MODE = 0x08;
  private static final int FIRST_DEAD_SHIFT = 14;

  private final VolumeEnvelope envelope = new VolumeEnvelope();
  private int polynomial;
  private int shiftRegister = INITIAL_SHIFT_REGISTER;
  private int timer = 8;

  NoiseChannel() {
    super(MAX_LENGTH);
  }

  @Override
  void clockEnvelope() {
    envelope.clock();
  }

  @Override
  int read(final int register) {
    return switch (register) {
      case 2 -> envelope.read();
      case 3 -> polynomial;
      case 4 -> readControl();
      default -> 0xFF;
    };
  }

  @Override
  void write(final int register, final int value) {
    switch (register) {
      case 1 -> length.load(value & 0x3F);
      case 2 -> {
        envelope.write(value);
        deactivateIfDacOff();
      }
      case 3 -> polynomial = value;
      default -> {}
    }
  }

  @Override
  void trigger() {
    timer = period();
    shiftRegister = INITIAL_SHIFT_REGISTER;
    envelope.trigger();
  }

  @Override
  boolean advance(final int clocks) {
    if (!isActive() || polynomial >> 4 >= FIRST_DEAD_SHIFT) {
      return false;
    }
    timer -= clocks;
    if (timer > 0) {
      return false;
    }
    while (timer <= 0) {
      timer += period();
      shift();
    }
    return true;
  }

  private int period() {
    final int divisor = polynomial & 7;
    return (divisor == 0 ? 8 : divisor * 16) << (polynomial >> 4);
  }

  private void shift() {
    final int feedback = (shiftRegister ^ shiftRegister >> 1) & 1;
    shiftRegister = shiftRegister >> 1 | feedback << 14;
    if ((polynomial & SHORT_MODE) != 0) {
      shiftRegister = shiftRegister & ~0x40 | feedback << 6;
    }
  }

  @Override
  int level() {
    return (~shiftRegister & 1) * envelope.volume();
  }

  @Override
  boolean isDacEnabled() {
    return envelope.isDacEnabled();
  }

  @Override
  public void saveState(final StateWriter out) {
    super.saveState(out);
    envelope.saveState(out);
    out.putInt(polynomial);
    out.putInt(shiftRegister);
    out.putInt(timer);
  }

  @Override
  public void loadState(final StateReader in) {
    super.loadState(in);
    envelope.loadState(in);
    polynomial = in.getInt();
    shiftRegister = in.getInt();
    timer = in.getInt();
  }
}
