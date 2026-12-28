package io.github.ghiloufibg.leikr.debugger;

import io.github.ghiloufibg.leikr.debugger.DebuggerSnapshot.ObjectEntry;
import java.awt.image.BufferedImage;

/** Draws tile data as images, independently of what is on the screen. */
final class TileRenderer {

  static final int TILE_SIZE = 8;
  static final int TILES_PER_ROW = 16;
  static final int TILE_COUNT = 384;

  static final int OBJECTS_PER_ROW = 10;
  static final int OBJECT_CELL_HEIGHT = 16;

  private static final int VIDEO_RAM = 0x8000;
  private static final int BYTES_PER_TILE = 16;
  private static final int LCD_CONTROL = 0xFF40;
  private static final int TALL_OBJECTS = 0x04;
  private static final int FLIP_X = 0x20;
  private static final int FLIP_Y = 0x40;

  private final int[] colours;

  TileRenderer(final int[] colours) {
    this.colours = colours.clone();
  }

  BufferedImage renderTiles(final MemoryImage memory) {
    final BufferedImage image =
        new BufferedImage(
            TILES_PER_ROW * TILE_SIZE,
            TILE_COUNT / TILES_PER_ROW * TILE_SIZE,
            BufferedImage.TYPE_INT_RGB);
    for (int tile = 0; tile < TILE_COUNT; tile++) {
      final int x = tile % TILES_PER_ROW * TILE_SIZE;
      final int y = tile / TILES_PER_ROW * TILE_SIZE;
      drawTile(image, memory, tile, x, y, 0);
    }
    return image;
  }

  BufferedImage renderObjects(final DebuggerSnapshot snapshot) {
    final int rows = Math.ceilDiv(snapshot.objects().size(), OBJECTS_PER_ROW);
    final BufferedImage image =
        new BufferedImage(
            OBJECTS_PER_ROW * TILE_SIZE, rows * OBJECT_CELL_HEIGHT, BufferedImage.TYPE_INT_RGB);
    final MemoryImage memory = snapshot.memory();
    final boolean tall = (memory.read(LCD_CONTROL) & TALL_OBJECTS) != 0;
    for (final ObjectEntry object : snapshot.objects()) {
      final int x = object.index() % OBJECTS_PER_ROW * TILE_SIZE;
      final int y = object.index() / OBJECTS_PER_ROW * OBJECT_CELL_HEIGHT;
      if (tall) {
        final int swap = (object.attributes() & FLIP_Y) != 0 ? 1 : 0;
        final int top = object.tile() & 0xFE;
        drawTile(image, memory, top | swap, x, y, object.attributes());
        drawTile(image, memory, top | 1 - swap, x, y + TILE_SIZE, object.attributes());
      } else {
        drawTile(image, memory, object.tile(), x, y, object.attributes());
      }
    }
    return image;
  }

  private void drawTile(
      final BufferedImage image,
      final MemoryImage memory,
      final int tile,
      final int left,
      final int top,
      final int attributes) {
    for (int y = 0; y < TILE_SIZE; y++) {
      final int row = (attributes & FLIP_Y) != 0 ? TILE_SIZE - 1 - y : y;
      final int address = VIDEO_RAM + tile * BYTES_PER_TILE + row * 2;
      final int low = memory.read(address);
      final int high = memory.read(address + 1);
      for (int x = 0; x < TILE_SIZE; x++) {
        final int bit = (attributes & FLIP_X) != 0 ? x : TILE_SIZE - 1 - x;
        image.setRGB(left + x, top + y, colours[(high >> bit & 1) << 1 | low >> bit & 1]);
      }
    }
  }
}
