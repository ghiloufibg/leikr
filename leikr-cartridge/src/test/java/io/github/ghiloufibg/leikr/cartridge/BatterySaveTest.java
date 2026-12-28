package io.github.ghiloufibg.leikr.cartridge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.ghiloufibg.leikr.core.LeikrSaveException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BatterySaveTest {

  private static final int MBC1_BATTERY = 0x03;
  private static final int MBC1_PLAIN = 0x02;
  private static final int MBC3_CLOCK_BATTERY = 0x10;
  private static final Instant NOW = Instant.ofEpochSecond(1_000_000);

  @TempDir private Path directory;
  private Path file;

  @BeforeEach
  void chooseFile() {
    file = directory.resolve("game.sav");
  }

  private BatterySave saveAt(final Instant instant) {
    return new BatterySave(file, InstantSource.fixed(instant));
  }

  private static Cartridge cartridge(final int type) {
    final Cartridge cartridge = Cartridge.load(TestRom.create(type, 0, 2));
    cartridge.write(0x0000, 0x0A);
    return cartridge;
  }

  @Test
  void ram_survives_a_round_trip() {
    final Cartridge played = cartridge(MBC1_BATTERY);
    played.write(0xA123, 0x42);
    saveAt(NOW).store(played);

    final Cartridge resumed = cartridge(MBC1_BATTERY);
    saveAt(NOW).load(resumed);

    assertThat(resumed.read(0xA123)).isEqualTo(0x42);
    assertThat(directory.toFile().list()).containsExactly("game.sav");
  }

  @Test
  void built_in_mbc2_ram_is_saved_too() {
    final Cartridge played = cartridge(0x06);
    played.write(0xA1FF, 0x9);
    saveAt(NOW).store(played);
    assertThat(file).hasSize(512);

    final Cartridge resumed = cartridge(0x06);
    saveAt(NOW).load(resumed);
    assertThat(resumed.read(0xA1FF)).isEqualTo(0xF9);
  }

  @Test
  void a_missing_file_leaves_the_cartridge_untouched() {
    final Cartridge cartridge = cartridge(MBC1_BATTERY);
    saveAt(NOW).load(cartridge);
    assertThat(cartridge.read(0xA000)).isZero();
  }

  @Test
  void a_file_of_the_wrong_size_is_rejected_and_kept() throws IOException {
    Files.write(file, new byte[100]);
    assertThatThrownBy(() -> saveAt(NOW).load(cartridge(MBC1_BATTERY)))
        .isInstanceOf(LeikrSaveException.class)
        .hasMessageContaining("corrupt");
    assertThat(file).hasSize(100);
  }

  @Test
  void an_unreadable_or_unwritable_location_is_reported() throws IOException {
    Files.createDirectory(file);
    assertThatThrownBy(() -> saveAt(NOW).load(cartridge(MBC1_BATTERY)))
        .isInstanceOf(LeikrSaveException.class)
        .hasMessageContaining("Cannot read");

    final BatterySave nowhere =
        new BatterySave(directory.resolve("missing/game.sav"), InstantSource.fixed(NOW));
    assertThatThrownBy(() -> nowhere.store(cartridge(MBC1_BATTERY)))
        .isInstanceOf(LeikrSaveException.class)
        .hasMessageContaining("Cannot write");
  }

  @Test
  void cartridges_without_a_battery_are_not_saved() {
    saveAt(NOW).store(cartridge(MBC1_PLAIN));
    assertThat(file).doesNotExist();
  }

  @Test
  void the_clock_catches_up_with_the_time_spent_switched_off() {
    saveAt(NOW).store(cartridge(MBC3_CLOCK_BATTERY));

    final Cartridge resumed = cartridge(MBC3_CLOCK_BATTERY);
    saveAt(NOW.plusSeconds(3_725)).load(resumed);

    final RealTimeClock clock = ((Mbc3) resumed).clock().orElseThrow();
    assertThat(clock.liveRegisters()).containsExactly(5, 2, 1, 0, 0);
  }

  @Test
  void a_save_from_the_future_does_not_turn_the_clock_back() {
    saveAt(NOW).store(cartridge(MBC3_CLOCK_BATTERY));
    final Cartridge resumed = cartridge(MBC3_CLOCK_BATTERY);
    saveAt(NOW.minusSeconds(500)).load(resumed);
    assertThat(((Mbc3) resumed).clock().orElseThrow().liveRegisters()).containsOnly(0);
  }

  @Test
  void the_save_file_sits_next_to_the_rom() {
    assertThat(BatterySave.fileFor(Path.of("games", "my.game.gb")))
        .isEqualTo(Path.of("games", "my.game.sav"));
    assertThat(BatterySave.fileFor(Path.of("noextension"))).isEqualTo(Path.of("noextension.sav"));
  }
}
