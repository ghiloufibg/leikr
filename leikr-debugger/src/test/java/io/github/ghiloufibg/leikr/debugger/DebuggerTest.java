package io.github.ghiloufibg.leikr.debugger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.ghiloufibg.leikr.cartridge.Cartridge;
import io.github.ghiloufibg.leikr.core.Palette;
import io.github.ghiloufibg.leikr.system.GameBoy;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class DebuggerTest {

  private static final int WHITE = 0xFFFFFFFF;
  private static final int BLACK = 0xFF000000;

  /** At 0x0100: loop: INC A; INC B; JR loop. */
  private final GameBoy gameBoy = new GameBoy(Cartridge.load(rom(0x3C, 0x04, 0x18, 0xFC)), 48_000);

  private final Debugger debugger = new Debugger(gameBoy);

  private static byte[] rom(final int... program) {
    final byte[] rom = new byte[0x8000];
    for (int i = 0; i < program.length; i++) {
      rom[0x100 + i] = (byte) program[i];
    }
    int checksum = 0;
    for (int i = 0x134; i < 0x14D; i++) {
      checksum = checksum - rom[i] - 1;
    }
    rom[0x14D] = (byte) checksum;
    return rom;
  }

  @Test
  void a_breakpoint_pauses_before_its_instruction_runs() {
    debugger.execute(new DebuggerCommand.AddBreakpoint(0x101));
    debugger.runFrame();
    assertThat(debugger.isPaused()).isTrue();
    assertThat(gameBoy.cpu().registers().pc()).isEqualTo(0x101);
    assertThat(gameBoy.cpu().registers().b()).isZero();
  }

  @Test
  void continuing_runs_until_the_breakpoint_is_reached_again() {
    debugger.execute(new DebuggerCommand.AddBreakpoint(0x101));
    debugger.runFrame();
    debugger.execute(new DebuggerCommand.Resume());
    debugger.runFrame();
    assertThat(debugger.isPaused()).isTrue();
    assertThat(gameBoy.cpu().registers().b()).isEqualTo(1);
  }

  @Test
  void a_removed_breakpoint_no_longer_pauses() {
    debugger.execute(new DebuggerCommand.AddBreakpoint(0x101));
    debugger.execute(new DebuggerCommand.RemoveBreakpoint(0x101));
    debugger.runFrame();
    assertThat(debugger.isPaused()).isFalse();
  }

  @Test
  void stepping_runs_exactly_one_instruction() {
    debugger.execute(new DebuggerCommand.Pause());
    debugger.runFrame();
    assertThat(gameBoy.clock()).isZero();
    debugger.execute(new DebuggerCommand.StepInstruction());
    assertThat(gameBoy.cpu().registers().pc()).isEqualTo(0x101);
    assertThat(debugger.isPaused()).isTrue();
  }

  @Test
  void stepping_a_frame_pauses_again_afterwards() {
    debugger.execute(new DebuggerCommand.StepFrame());
    assertThat(gameBoy.clock()).isGreaterThanOrEqualTo(70_224);
    assertThat(debugger.isPaused()).isTrue();
  }

  @Test
  void breakpoints_must_be_16_bit_addresses() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new DebuggerCommand.AddBreakpoint(0x10000));
    assertThatIllegalArgumentException().isThrownBy(() -> new DebuggerCommand.RemoveBreakpoint(-1));
  }

  @Test
  void a_snapshot_describes_the_machine_and_then_stays_unchanged() {
    debugger.execute(new DebuggerCommand.AddBreakpoint(0x101));
    final DebuggerSnapshot snapshot = debugger.snapshot();
    debugger.runFrame();

    assertThat(snapshot.cpu().pc()).isEqualTo(0x100);
    assertThat(snapshot.cpu().flags()).isEqualTo("Z-HC");
    assertThat(snapshot.objects()).hasSize(40);
    assertThat(DebuggerWindow.describeCode(snapshot))
        .startsWith(" > 0100  INC A\n*  0101  INC B\n   0102  JR $0100");
    assertThat(DebuggerWindow.describeCpu(snapshot)).contains("AF 01B0", "Running", "0101");
    assertThat(snapshot.memory().dump(0x100, 1)).startsWith("0100  3C 04 18 FC 00");
  }

  @Test
  void tiles_are_drawn_from_video_ram_even_while_it_is_locked() {
    final byte[] memory = new byte[MemoryImage.SIZE];
    memory[0x8010] = (byte) 0x80;
    memory[0x8011] = (byte) 0x80;
    final BufferedImage tiles =
        new TileRenderer(Palette.GREY.toRgb()).renderTiles(new MemoryImage(memory));
    assertThat(tiles.getRGB(8, 0)).isEqualTo(BLACK);
    assertThat(tiles.getRGB(9, 0)).isEqualTo(WHITE);
    assertThat(tiles.getRGB(8, 1)).isEqualTo(WHITE);
  }
}
