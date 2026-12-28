package io.github.ghiloufibg.leikr.apu;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;
import io.github.ghiloufibg.leikr.core.Timing;

/**
 * Turns the output level, sampled every machine cycle, into audio at the host's rate: average over
 * each output sample, then remove the constant part like the console's output capacitor does.
 */
final class Mixer implements Stateful {

  private static final int GAIN = 48;
  private static final double CAPACITOR_CHARGE_PER_CLOCK = 0.999958;

  private final int sampleRate;
  private final float capacitorCharge;
  private final SampleBuffer output;

  private int left;
  private int right;
  private int leftSum;
  private int rightSum;
  private int summed;
  private int phase;
  private float leftCapacitor;
  private float rightCapacitor;

  Mixer(final int sampleRate, final SampleBuffer output) {
    this.sampleRate = sampleRate;
    this.output = output;
    capacitorCharge =
        (float) Math.pow(CAPACITOR_CHARGE_PER_CLOCK, (double) Timing.CLOCK_HZ / sampleRate);
  }

  void setLevels(final int newLeft, final int newRight) {
    left = newLeft;
    right = newRight;
  }

  void advanceMachineCycle() {
    leftSum += left;
    rightSum += right;
    summed++;
    phase += sampleRate * Timing.CLOCKS_PER_MACHINE_CYCLE;
    if (phase >= Timing.CLOCK_HZ) {
      phase -= Timing.CLOCK_HZ;
      emit();
    }
  }

  private void emit() {
    final float leftInput = (float) leftSum * GAIN / summed;
    final float rightInput = (float) rightSum * GAIN / summed;
    final float leftOutput = leftInput - leftCapacitor;
    final float rightOutput = rightInput - rightCapacitor;
    leftCapacitor = leftInput - leftOutput * capacitorCharge;
    rightCapacitor = rightInput - rightOutput * capacitorCharge;
    output.add(clamp(leftOutput), clamp(rightOutput));
    leftSum = 0;
    rightSum = 0;
    summed = 0;
  }

  private static int clamp(final float value) {
    return Math.clamp((long) value, Short.MIN_VALUE, Short.MAX_VALUE);
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInt(left);
    out.putInt(right);
    out.putInt(leftSum);
    out.putInt(rightSum);
    out.putInt(summed);
    out.putInt(phase);
    out.putFloat(leftCapacitor);
    out.putFloat(rightCapacitor);
  }

  @Override
  public void loadState(final StateReader in) {
    left = in.getInt();
    right = in.getInt();
    leftSum = in.getInt();
    rightSum = in.getInt();
    summed = in.getInt();
    phase = in.getInt();
    leftCapacitor = in.getFloat();
    rightCapacitor = in.getFloat();
  }
}
