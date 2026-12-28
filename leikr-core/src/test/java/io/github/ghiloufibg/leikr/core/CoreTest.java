package io.github.ghiloufibg.leikr.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import org.junit.jupiter.api.Test;

class CoreTest {

  @Test
  void only_requested_and_enabled_interrupts_are_pending() {
    final Interrupts interrupts = new Interrupts();
    interrupts.request(Interrupts.TIMER | Interrupts.VBLANK);
    interrupts.write(Interrupts.ENABLE_REGISTER, Interrupts.TIMER);

    assertThat(interrupts.pending()).isEqualTo(Interrupts.TIMER);

    interrupts.acknowledge(Interrupts.TIMER);
    assertThat(interrupts.pending()).isZero();
  }

  @Test
  void unused_interrupt_request_bits_read_as_one() {
    final Interrupts interrupts = new Interrupts();
    interrupts.write(Interrupts.REQUEST_REGISTER, 0xFF);
    assertThat(interrupts.read(Interrupts.REQUEST_REGISTER)).isEqualTo(0xFF);
    interrupts.write(Interrupts.REQUEST_REGISTER, 0x00);
    assertThat(interrupts.read(Interrupts.REQUEST_REGISTER)).isEqualTo(0xE0);
  }

  @Test
  void a_palette_needs_four_colours() {
    assertThatIllegalArgumentException().isThrownBy(() -> new Palette(List.of(1, 2, 3)));
    assertThat(Palette.GREY.toRgb()).containsExactly(0xFFFFFF, 0xAAAAAA, 0x555555, 0x000000);
  }

  @Test
  void invalid_configuration_is_rejected() {
    final EmulatorConfig config = EmulatorConfig.DEFAULT;
    assertThatIllegalArgumentException().isThrownBy(() -> config.withWindowScale(0));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new EmulatorConfig(1, 1, Palette.GREY, false));
  }

  @Test
  void debug_logging_can_be_switched_on() {
    LeikrLogging.configure(true);
    assertThat(LeikrLogging.logger(CoreTest.class).isLoggable(System.Logger.Level.DEBUG)).isTrue();
    LeikrLogging.configure(false);
    assertThat(LeikrLogging.logger(CoreTest.class).isLoggable(System.Logger.Level.DEBUG)).isFalse();
  }
}
