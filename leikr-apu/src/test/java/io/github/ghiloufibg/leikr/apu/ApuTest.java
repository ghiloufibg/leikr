package io.github.ghiloufibg.leikr.apu;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ghiloufibg.leikr.core.Timing;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ApuTest {

  private static final int SAMPLE_RATE = 48_000;
  private static final int POWER = 0xFF26;

  private final Apu apu = new Apu(SAMPLE_RATE);
  private final short[] drained = new short[apu.samples().capacity()];

  @BeforeEach
  void powerOn() {
    apu.write(POWER, 0x80);
    apu.write(0xFF24, 0x77);
    apu.write(0xFF25, 0xFF);
  }

  private int run(final int clocks) {
    for (int i = 0; i < clocks / Timing.CLOCKS_PER_MACHINE_CYCLE; i++) {
      apu.advanceMachineCycle();
    }
    return apu.samples().drainTo(drained);
  }

  private void playSquare2(final int panning, final int frequency) {
    apu.write(0xFF25, panning);
    apu.write(0xFF16, 0x80);
    apu.write(0xFF17, 0xF0);
    apu.write(0xFF18, frequency & 0xFF);
    apu.write(0xFF19, 0x80 | frequency >> 8);
  }

  private static int risingEdges(final short[] samples, final int count, final int side) {
    int edges = 0;
    for (int i = side + 2; i < count; i += 2) {
      if (samples[i - 2] < 0 && samples[i] >= 0) {
        edges++;
      }
    }
    return edges;
  }

  @Test
  void samples_are_produced_at_the_requested_rate() {
    assertThat(run(Timing.CLOCK_HZ / 20) / 2).isBetween(2399, 2401);
  }

  @Test
  void a_square_wave_has_the_programmed_pitch() {
    playSquare2(0xFF, 2048 - 131);
    final int count = run(Timing.CLOCK_HZ / 10);
    // 131072 / 131 is almost exactly 1000 Hz, so a tenth of a second holds 100 periods.
    assertThat(risingEdges(drained, count, 0)).isBetween(98, 102);
  }

  @Test
  void panning_sends_a_channel_to_one_side_only() {
    playSquare2(0x20, 1900);
    final int count = run(Timing.CLOCK_HZ / 20);
    int loudestLeft = 0;
    int loudestRight = 0;
    for (int i = 0; i < count; i += 2) {
      loudestLeft = Math.max(loudestLeft, Math.abs(drained[i]));
      loudestRight = Math.max(loudestRight, Math.abs(drained[i + 1]));
    }
    assertThat(loudestLeft).isGreaterThan(3000);
    assertThat(loudestRight).isZero();
  }

  @Test
  void the_length_counter_stops_a_channel() {
    playSquare2(0xFF, 1000);
    apu.write(0xFF16, 0x80 | 62);
    apu.write(0xFF19, 0xC3);
    assertThat(apu.read(POWER) & 2).isNotZero();
    for (int i = 0; i < 4; i++) {
      apu.clockSequencer();
    }
    assertThat(apu.read(POWER) & 2).isZero();
  }

  @Test
  void a_sweep_past_the_highest_frequency_silences_the_channel() {
    apu.write(0xFF10, 0x11);
    apu.write(0xFF12, 0xF0);
    apu.write(0xFF13, 0xFF);
    apu.write(0xFF14, 0x87);
    assertThat(apu.read(POWER) & 1).isZero();
  }

  @Test
  void registers_ignore_writes_while_powered_off() {
    apu.write(POWER, 0);
    apu.write(0xFF24, 0x55);
    assertThat(apu.read(0xFF24)).isZero();
    assertThat(apu.read(POWER)).isEqualTo(0x70);
  }

  @Test
  void undrained_samples_are_dropped_instead_of_growing() {
    run(Timing.CLOCK_HZ);
    for (int i = 0; i < Timing.CLOCK_HZ / 4; i++) {
      apu.advanceMachineCycle();
    }
    assertThat(apu.samples().size()).isEqualTo(apu.samples().capacity());
  }
}
