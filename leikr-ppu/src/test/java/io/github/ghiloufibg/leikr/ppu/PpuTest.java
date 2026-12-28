package io.github.ghiloufibg.leikr.ppu;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ghiloufibg.leikr.core.Interrupts;
import io.github.ghiloufibg.leikr.core.Timing;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PpuTest {

  private static final int LCD_ON = 0x91;
  private static final int WITH_OBJECTS = 0x02;
  private static final int WITH_WINDOW = 0x60;
  private static final int IDENTITY_PALETTE = 0xE4;

  private final Interrupts interrupts = new Interrupts();
  private final Ppu ppu = new Ppu(interrupts);

  @BeforeEach
  void prepareTiles() {
    ppu.write(Ppu.BACKGROUND_PALETTE, IDENTITY_PALETTE);
    ppu.write(Ppu.OBJECT_PALETTE_0, IDENTITY_PALETTE);
    // Tile 1 is solid colour 1, tile 2 solid colour 2, tile 3 solid colour 3.
    for (int row = 0; row < 8; row++) {
      ppu.write(0x8010 + row * 2, 0xFF);
      ppu.write(0x8021 + row * 2, 0xFF);
      ppu.write(0x8030 + row * 2, 0xFF);
      ppu.write(0x8031 + row * 2, 0xFF);
    }
  }

  private void object(
      final int index, final int x, final int y, final int tile, final int attributes) {
    final int address = 0xFE00 + index * 4;
    ppu.write(address, y + 16);
    ppu.write(address + 1, x + 8);
    ppu.write(address + 2, tile);
    ppu.write(address + 3, attributes);
  }

  private int[] drawFirstLine(final int control) {
    ppu.write(Ppu.CONTROL, control);
    ppu.advance(Timing.CLOCKS_PER_FRAME);
    final int[] line = new int[Ppu.WIDTH];
    for (int x = 0; x < Ppu.WIDTH; x++) {
      line[x] = ppu.frame()[x];
    }
    return line;
  }

  @Test
  void a_frame_ends_with_a_vertical_blank_interrupt() {
    ppu.write(Ppu.CONTROL, LCD_ON);
    ppu.advance(143 * Timing.DOTS_PER_LINE);
    assertThat(interrupts.read(Interrupts.REQUEST_REGISTER) & Interrupts.VBLANK).isZero();
    ppu.advance(2 * Timing.DOTS_PER_LINE);
    assertThat(interrupts.read(Interrupts.REQUEST_REGISTER) & Interrupts.VBLANK).isNotZero();
    assertThat(ppu.completedFrames()).isEqualTo(1);
    assertThat(ppu.read(Ppu.STATUS) & 3).isEqualTo(1);
  }

  @Test
  void background_scrolls_by_single_pixels() {
    ppu.write(0x9801, 1);
    ppu.write(Ppu.SCROLL_X, 3);
    final int[] line = drawFirstLine(LCD_ON);
    assertThat(line[4]).isZero();
    assertThat(line[5]).isEqualTo(1);
    assertThat(line[12]).isEqualTo(1);
    assertThat(line[13]).isZero();
  }

  @Test
  void window_covers_the_background_from_its_position() {
    for (int column = 0; column < 32; column++) {
      ppu.write(0x9C00 + column, 2);
    }
    ppu.write(Ppu.WINDOW_X, 57);
    final int[] line = drawFirstLine(LCD_ON | WITH_WINDOW);
    assertThat(line[49]).isZero();
    assertThat(line[50]).isEqualTo(2);
    assertThat(line[159]).isEqualTo(2);
  }

  @Test
  void the_leftmost_object_is_drawn_on_top() {
    object(0, 14, 0, 3, 0);
    object(1, 10, 0, 1, 0);
    final int[] line = drawFirstLine(LCD_ON | WITH_OBJECTS);
    assertThat(line[10]).isEqualTo(1);
    assertThat(line[17]).isEqualTo(1);
    assertThat(line[18]).isEqualTo(3);
    assertThat(line[21]).isEqualTo(3);
    assertThat(line[22]).isZero();
  }

  @Test
  void only_ten_objects_fit_on_a_line() {
    for (int i = 0; i < 11; i++) {
      object(i, i * 10, 0, 3, 0);
    }
    final int[] line = drawFirstLine(LCD_ON | WITH_OBJECTS);
    assertThat(line[90]).isEqualTo(3);
    assertThat(line[100]).isZero();
  }

  @Test
  void an_object_behind_the_background_shows_only_through_colour_zero() {
    ppu.write(0x9800, 2);
    object(0, 4, 0, 3, 0x80);
    final int[] line = drawFirstLine(LCD_ON | WITH_OBJECTS);
    assertThat(line[7]).isEqualTo(2);
    assertThat(line[8]).isEqualTo(3);
  }

  @Test
  void video_ram_is_locked_while_drawing() {
    ppu.write(Ppu.CONTROL, LCD_ON);
    ppu.advance(100);
    assertThat(ppu.read(Ppu.STATUS) & 3).isEqualTo(3);
    ppu.write(0x8010, 0x12);
    assertThat(ppu.read(0x8010)).isEqualTo(0xFF);
    ppu.advance(200);
    assertThat(ppu.read(0x8010)).isEqualTo(0xFF);
    ppu.write(0x8010, 0x12);
    assertThat(ppu.read(0x8010)).isEqualTo(0x12);
  }

  @Test
  void switching_the_screen_off_blanks_it_and_resets_the_line() {
    ppu.write(0x9800, 3);
    assertThat(drawFirstLine(LCD_ON)[0]).isEqualTo(3);
    ppu.advance(5000);
    ppu.write(Ppu.CONTROL, 0);
    assertThat(ppu.read(Ppu.LINE)).isZero();
    assertThat(ppu.frame()).containsOnly(0);
  }

  @Test
  void line_compare_requests_an_interrupt_once() {
    ppu.write(Ppu.LINE_COMPARE, 5);
    ppu.write(Ppu.CONTROL, LCD_ON);
    ppu.write(Ppu.STATUS, 0x40);
    interrupts.write(Interrupts.REQUEST_REGISTER, 0);
    ppu.advance(5 * Timing.DOTS_PER_LINE + 8);
    assertThat(interrupts.read(Interrupts.REQUEST_REGISTER) & Interrupts.LCD_STATUS).isNotZero();
    interrupts.acknowledge(Interrupts.LCD_STATUS);
    ppu.advance(300);
    assertThat(interrupts.read(Interrupts.REQUEST_REGISTER) & Interrupts.LCD_STATUS).isZero();
  }
}
