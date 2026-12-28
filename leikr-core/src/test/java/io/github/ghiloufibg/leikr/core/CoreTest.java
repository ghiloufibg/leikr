package io.github.ghiloufibg.leikr.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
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
  void save_files_sit_next_to_the_rom() {
    assertThat(SaveFiles.besideRom(Path.of("games", "my.game.gb"), ".sav"))
        .isEqualTo(Path.of("games", "my.game.sav"));
    assertThat(SaveFiles.besideRom(Path.of("noextension"), ".state1"))
        .isEqualTo(Path.of("noextension.state1"));
  }

  @Test
  void state_values_survive_a_round_trip() {
    final StateWriter out = new StateWriter();
    out.putInt(-2);
    out.putLong(Long.MIN_VALUE + 5);
    out.putFloat(-1.5f);
    out.putBoolean(true);
    out.putInts(new int[] {7, -8});
    final byte[] content = out.toByteArray();

    final StateReader in = new StateReader(content, 0, content.length);
    assertThat(in.getInt()).isEqualTo(-2);
    assertThat(in.getLong()).isEqualTo(Long.MIN_VALUE + 5);
    assertThat(in.getFloat()).isEqualTo(-1.5f);
    assertThat(in.getBoolean()).isTrue();
    final int[] values = new int[2];
    in.getInts(values);
    assertThat(values).containsExactly(7, -8);
    assertThatThrownBy(in::getInt).isInstanceOf(LeikrSaveException.class);
  }

  @Test
  void debug_logging_can_be_switched_on() {
    LeikrLogging.configure(true);
    assertThat(LeikrLogging.logger(CoreTest.class).isLoggable(System.Logger.Level.DEBUG)).isTrue();
    LeikrLogging.configure(false);
    assertThat(LeikrLogging.logger(CoreTest.class).isLoggable(System.Logger.Level.DEBUG)).isFalse();
  }
}
