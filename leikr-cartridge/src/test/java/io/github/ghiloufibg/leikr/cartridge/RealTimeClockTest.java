package io.github.ghiloufibg.leikr.cartridge;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ghiloufibg.leikr.core.Timing;
import org.junit.jupiter.api.Test;

class RealTimeClockTest {

  private static final int HALTED = 0x40;
  private static final int DAY_OVERFLOW = 0x80;

  private final RealTimeClock clock = new RealTimeClock();

  private void set(final int... registers) {
    for (int i = 0; i < registers.length; i++) {
      clock.write(i, registers[i]);
    }
  }

  @Test
  void a_second_passes_after_one_second_of_clocks() {
    for (int i = 0; i < Timing.CLOCK_HZ / 4 - 1; i++) {
      clock.advance(4);
    }
    assertThat(clock.liveRegisters()).startsWith(0);
    clock.advance(4);
    assertThat(clock.liveRegisters()).startsWith(1);
  }

  @Test
  void the_last_day_wraps_and_sets_the_overflow_flag() {
    set(59, 59, 23, 0xFF, 0x01);
    clock.advanceSeconds(1);
    assertThat(clock.liveRegisters()).containsExactly(0, 0, 0, 0, DAY_OVERFLOW);
  }

  @Test
  void out_of_range_values_wrap_without_a_carry() {
    set(63, 5, 0, 0, 0);
    clock.advanceSeconds(1);
    assertThat(clock.liveRegisters()).startsWith(0, 5);
  }

  @Test
  void a_halted_clock_stands_still() {
    set(10, 0, 0, 0, HALTED);
    clock.advanceSeconds(1000);
    clock.advance(Timing.CLOCK_HZ);
    assertThat(clock.liveRegisters()).startsWith(10);
  }

  @Test
  void reads_return_the_latched_time() {
    clock.advanceSeconds(5);
    assertThat(clock.read(0)).isZero();
    clock.latch();
    assertThat(clock.read(0)).isEqualTo(5);
  }

  @Test
  void long_absences_are_added_in_days_hours_minutes_and_seconds() {
    clock.advanceSeconds(300L * 86_400 + 2 * 3_600 + 3 * 60 + 4);
    assertThat(clock.liveRegisters()).containsExactly(4, 3, 2, 300 & 0xFF, 300 >> 8);
  }
}
