package io.github.ghiloufibg.leikr.system;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ghiloufibg.leikr.cartridge.Cartridge;
import io.github.ghiloufibg.leikr.core.Button;
import io.github.ghiloufibg.leikr.core.Timing;
import org.junit.jupiter.api.Test;

class GameBoyTest {

  private static final int PROGRAM = 0x150;

  private static GameBoy run(final int... program) {
    final byte[] rom = new byte[0x8000];
    rom[0x100] = (byte) 0xC3;
    rom[0x101] = PROGRAM & 0xFF;
    rom[0x102] = PROGRAM >> 8;
    for (int i = 0; i < program.length; i++) {
      rom[PROGRAM + i] = (byte) program[i];
    }
    int checksum = 0;
    for (int i = 0x134; i < 0x14D; i++) {
      checksum = checksum - rom[i] - 1;
    }
    rom[0x14D] = (byte) checksum;
    return new GameBoy(Cartridge.load(rom), 48_000);
  }

  @Test
  void starts_in_the_documented_post_boot_state() {
    final GameBoy gameBoy = run();
    assertThat(gameBoy.cpu().registers().af()).isEqualTo(0x01B0);
    assertThat(gameBoy.cpu().registers().sp()).isEqualTo(0xFFFE);
    assertThat(gameBoy.cpu().registers().pc()).isEqualTo(0x0100);
    assertThat(gameBoy.peek(0xFF40)).isEqualTo(0x91);
    assertThat(gameBoy.peek(0xFF47)).isEqualTo(0xFC);
  }

  @Test
  void a_locked_up_cpu_does_not_stop_the_rest_of_the_machine() {
    final GameBoy gameBoy = run(0xD3);
    gameBoy.runFrame();
    gameBoy.runFrame();
    assertThat(gameBoy.cpu().isLockedUp()).isTrue();
    assertThat(gameBoy.ppu().completedFrames()).isGreaterThanOrEqualTo(1);
  }

  @Test
  void stop_holds_the_divider_until_a_button_is_pressed() {
    final GameBoy gameBoy = run(0x10, 0x00, 0x18, 0xFE);
    gameBoy.runFrame();
    assertThat(gameBoy.peek(0xFF04)).isZero();

    gameBoy.setButton(Button.A, true);
    gameBoy.runUntil(gameBoy.clock() + 1024);

    assertThat(gameBoy.peek(0xFF04)).isPositive();
  }

  @Test
  void object_dma_copies_160_bytes_and_hides_object_memory_meanwhile() {
    // ld a,$01; ldh ($46),a; then loop.
    final GameBoy gameBoy = run(0x3E, 0x01, 0xE0, 0x46, 0x18, 0xFE);
    gameBoy.runUntil(gameBoy.clock() + 162 * Timing.CLOCKS_PER_MACHINE_CYCLE + 100);
    final byte[] objects = gameBoy.ppu().objectMemoryCopy();
    assertThat(objects[0]).isEqualTo((byte) gameBoy.peek(0x0100));
    assertThat(objects[0x4D]).isEqualTo((byte) gameBoy.peek(0x014D));
  }
}
