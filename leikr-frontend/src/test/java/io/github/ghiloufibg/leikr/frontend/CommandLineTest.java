package io.github.ghiloufibg.leikr.frontend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.ghiloufibg.leikr.core.EmulatorConfig;
import io.github.ghiloufibg.leikr.core.Palette;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CommandLineTest {

  @Test
  void without_arguments_the_defaults_apply() {
    final CommandLine commandLine = CommandLine.parse();
    assertThat(commandLine.rom()).isEmpty();
    assertThat(commandLine.config()).isEqualTo(EmulatorConfig.DEFAULT);
  }

  @Test
  void options_and_rom_are_recognised_in_any_order() {
    final CommandLine commandLine =
        CommandLine.parse("--scale=2", "game.gb", "--mute", "--palette=grey", "--debug");
    assertThat(commandLine.rom()).contains(Path.of("game.gb"));
    assertThat(commandLine.config().windowScale()).isEqualTo(2);
    assertThat(commandLine.config().palette()).isEqualTo(Palette.GREY);
    assertThat(commandLine.config().muted()).isTrue();
    assertThat(commandLine.debugLogging()).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = {"--scale", "--scale=x", "--scale=0", "--palette=pink", "--fast"})
  void invalidOptionsAreRejected(final String option) {
    assertThatIllegalArgumentException().isThrownBy(() -> CommandLine.parse(option));
  }

  @Test
  void a_second_rom_is_rejected() {
    assertThatIllegalArgumentException().isThrownBy(() -> CommandLine.parse("a.gb", "b.gb"));
  }
}
