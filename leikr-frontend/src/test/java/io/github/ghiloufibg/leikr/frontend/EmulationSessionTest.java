package io.github.ghiloufibg.leikr.frontend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.ghiloufibg.leikr.core.Button;
import io.github.ghiloufibg.leikr.core.EmulatorConfig;
import io.github.ghiloufibg.leikr.core.LeikrException;
import io.github.ghiloufibg.leikr.core.LeikrRomException;
import io.github.ghiloufibg.leikr.core.LeikrSaveException;
import io.github.ghiloufibg.leikr.debugger.DebuggerCommand;
import io.github.ghiloufibg.leikr.debugger.DebuggerSnapshot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EmulationSessionTest {

  private static final EmulatorConfig MUTED = EmulatorConfig.DEFAULT.withMuted(true);
  private static final int RAM_SIZE = 0x2000;
  private static final int TIMEOUT_SECONDS = 20;

  /** Enables cartridge RAM, then keeps copying the inverted joypad lines to 0xA000. */
  private static final int[] PROGRAM = {
    0x3E,
    0x0A,
    0xEA,
    0x00,
    0x00, // ld a,$0A; ld ($0000),a
    0x3E,
    0x10,
    0xE0,
    0x00, // ld a,$10; ldh ($00),a
    0xF0,
    0x00,
    0x2F,
    0xE6,
    0x0F, // loop: ldh a,($00); cpl; and $0F
    0xEA,
    0x00,
    0xA0, // ld ($A000),a
    0x18,
    0xF6 // jr loop
  };

  @TempDir private Path directory;
  private Path rom;
  private Path save;

  private final BlockingQueue<LeikrException> errors = new LinkedBlockingQueue<>();
  private final BlockingQueue<Integer> savedSlots = new LinkedBlockingQueue<>();
  private final CountDownLatch frames = new CountDownLatch(10);

  private final EmulationSession.Listener listener =
      new EmulationSession.Listener() {
        @Override
        public void onFrame(final byte[] shades) {
          frames.countDown();
        }

        @Override
        public void onError(final LeikrException error) {
          errors.add(error);
        }

        @Override
        public void onStateSaved(final int slot) {
          savedSlots.add(slot);
        }
      };

  @BeforeEach
  void writeRom() throws IOException {
    final byte[] image = new byte[0x8000];
    image[0x100] = 0x18;
    image[0x101] = 0x4E;
    for (int i = 0; i < PROGRAM.length; i++) {
      image[0x150 + i] = (byte) PROGRAM[i];
    }
    image[0x147] = 0x03;
    image[0x149] = 0x02;
    int checksum = 0;
    for (int i = 0x134; i < 0x14D; i++) {
      checksum = checksum - image[i] - 1;
    }
    image[0x14D] = (byte) checksum;
    rom = Files.write(directory.resolve("game.gb"), image);
    save = directory.resolve("game.sav");
  }

  private EmulationSession start(final ButtonState buttons) {
    return EmulationSession.start(MUTED, rom, buttons, listener);
  }

  @Test
  void pressed_buttons_reach_the_game_and_progress_is_saved_on_exit() throws Exception {
    final ButtonState buttons = new ButtonState();
    buttons.set(Button.START, true);
    final EmulationSession session = start(buttons);
    assertThat(frames.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
    session.stop();

    final byte[] saved = Files.readAllBytes(save);
    assertThat(saved).hasSize(RAM_SIZE);
    assertThat(saved[0]).isEqualTo((byte) 0b1000);
  }

  @Test
  void the_debugger_can_pause_and_inspect_a_running_game() throws Exception {
    final BlockingQueue<DebuggerSnapshot> snapshots = new LinkedBlockingQueue<>();
    final EmulationSession session = start(new ButtonState());
    try {
      session.observe(snapshots::add);
      session.send(new DebuggerCommand.Pause());
      DebuggerSnapshot snapshot;
      do {
        snapshot = snapshots.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        assertThat(snapshot).isNotNull();
      } while (!snapshot.paused());
      assertThat(snapshot.cpu().sp()).isEqualTo(0xFFFE);
    } finally {
      session.stop();
    }
  }

  @Test
  void a_state_slot_can_be_saved_and_loaded() throws Exception {
    final EmulationSession session = start(new ButtonState());
    try {
      session.saveState(3);
      assertThat(savedSlots.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEqualTo(3);
      assertThat(directory.resolve("game.state3")).isNotEmptyFile();
      session.loadState(3);
      session.saveState(4);
      assertThat(savedSlots.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEqualTo(4);
      assertThat(errors).isEmpty();
    } finally {
      session.stop();
    }
  }

  @Test
  void loading_an_empty_slot_is_reported_and_the_game_goes_on() throws Exception {
    final EmulationSession session = start(new ButtonState());
    try {
      session.loadState(5);
      assertThat(errors.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS)).hasMessageContaining("slot 5");
      session.saveState(1);
      assertThat(savedSlots.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEqualTo(1);
    } finally {
      session.stop();
    }
  }

  @Test
  void a_missing_rom_is_reported() {
    rom = directory.resolve("nothing.gb");
    assertThatThrownBy(() -> start(new ButtonState())).isInstanceOf(LeikrRomException.class);
  }

  @Test
  void a_corrupt_save_stops_the_game_from_starting_and_is_not_overwritten() throws IOException {
    Files.write(save, new byte[7]);
    assertThatThrownBy(() -> start(new ButtonState())).isInstanceOf(LeikrSaveException.class);
    assertThat(save).hasSize(7);
  }

  @Test
  void silent_output_takes_as_long_as_real_playback() {
    final long start = System.nanoTime();
    try (SilentOutput output = new SilentOutput(48_000)) {
      for (int i = 0; i < 10; i++) {
        output.write(new short[960], 960);
      }
    }
    assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)).isBetween(95L, 1_000L);
  }
}
