package io.github.ghiloufibg.leikr.apu;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;

/** A square wave with four duty cycles; the first of the two also has a frequency sweep. */
final class SquareChannel extends Channel {

  private static final int MAX_LENGTH = 64;
  private static final int WAVE_STEPS = 8;
  private static final int CLOCKS_PER_STEP_UNIT = 4;
  private static final int[] DUTY_PATTERNS = {0b1000_0000, 0b1000_0001, 0b1110_0001, 0b0111_1110};

  private final VolumeEnvelope envelope = new VolumeEnvelope();
  private final FrequencySweep sweep;

  private int duty;
  private int frequency;
  private int timer = CLOCKS_PER_STEP_UNIT;
  private int step;

  SquareChannel(final boolean hasSweep) {
    super(MAX_LENGTH);
    sweep = hasSweep ? new FrequencySweep() : null;
  }

  void clockSweep() {
    final int result = sweep.clock();
    if (result == FrequencySweep.OVERFLOW) {
      deactivate();
    } else if (result != FrequencySweep.UNCHANGED) {
      frequency = result;
    }
  }

  @Override
  void clockEnvelope() {
    envelope.clock();
  }

  void clearDuty() {
    duty = 0;
    step = 0;
  }

  void mute() {
    envelope.mute();
  }

  @Override
  int read(final int register) {
    return switch (register) {
      case 0 -> sweep == null ? 0xFF : sweep.read();
      case 1 -> duty << 6 | 0x3F;
      case 2 -> envelope.read();
      case 4 -> readControl();
      default -> 0xFF;
    };
  }

  @Override
  void write(final int register, final int value) {
    switch (register) {
      case 0 -> {
        if (sweep != null && sweep.write(value)) {
          deactivate();
        }
      }
      case 1 -> {
        duty = value >> 6;
        length.load(value & 0x3F);
      }
      case 2 -> {
        envelope.write(value);
        deactivateIfDacOff();
      }
      case 3 -> frequency = frequency & 0x700 | value;
      default -> frequency = frequency & 0xFF | (value & 7) << 8;
    }
  }

  @Override
  void trigger() {
    timer = period();
    envelope.trigger();
    if (sweep != null && sweep.trigger(frequency)) {
      deactivate();
    }
  }

  @Override
  boolean advance(final int clocks) {
    timer -= clocks;
    if (timer > 0) {
      return false;
    }
    while (timer <= 0) {
      timer += period();
      step = step + 1 & WAVE_STEPS - 1;
    }
    return isActive();
  }

  private int period() {
    return (2048 - frequency) * CLOCKS_PER_STEP_UNIT;
  }

  @Override
  int level() {
    return (DUTY_PATTERNS[duty] >> step & 1) * envelope.volume();
  }

  @Override
  boolean isDacEnabled() {
    return envelope.isDacEnabled();
  }

  @Override
  public void saveState(final StateWriter out) {
    super.saveState(out);
    envelope.saveState(out);
    if (sweep != null) {
      sweep.saveState(out);
    }
    out.putInt(duty);
    out.putInt(frequency);
    out.putInt(timer);
    out.putInt(step);
  }

  @Override
  public void loadState(final StateReader in) {
    super.loadState(in);
    envelope.loadState(in);
    if (sweep != null) {
      sweep.loadState(in);
    }
    duty = in.getInt();
    frequency = in.getInt();
    timer = in.getInt();
    step = in.getInt();
  }
}
