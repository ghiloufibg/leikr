package io.github.ghiloufibg.leikr.ppu;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/**
 * Draws one line, one dot at a time, the way the hardware does: a fetcher reads tiles into a queue
 * of eight background pixels while a second queue of eight object pixels is mixed in on output.
 *
 * <p>The length of mode 3 is not computed anywhere. It follows from the stalls: fine scrolling
 * drops pixels, a window start refills the queue, and each object pauses the output.
 */
final class PixelPipeline implements Stateful {

  private static final int WIDTH = Ppu.WIDTH;
  private static final int TILE_WIDTH = 8;
  private static final int WINDOW_OFFSET = 7;
  private static final int OBJECT_FETCH_DOTS = 6;

  private static final int TILE_NUMBER_READY = 1;
  private static final int LOW_BYTE_READY = 3;
  private static final int HIGH_BYTE_READY = 5;
  private static final int PUSH = 6;

  private static final int OBJECT_BEHIND = 0x80;
  private static final int OBJECT_FLIP_Y = 0x40;
  private static final int OBJECT_FLIP_X = 0x20;
  private static final int OBJECT_PALETTE_1 = 0x10;

  private final LcdRegisters registers;
  private final byte[] videoRam;
  private final byte[] objectMemory;
  private final ObjectScan objects;

  // Pixel queues: one bit per pixel, the next pixel in bit 7.
  private int backgroundLow;
  private int backgroundHigh;
  private int backgroundCount;
  private int objectLow;
  private int objectHigh;
  private int objectUsesPalette1;
  private int objectIsBehind;

  private int fetchStep;
  private int fetchColumn;
  private int fetchTile;
  private int fetchLow;
  private int fetchHigh;

  private int position;
  private int pixelsToDrop;
  private int objectStall;
  private boolean windowReached;
  private boolean drawingWindow;
  private int windowLine;

  PixelPipeline(final LcdRegisters registers, final byte[] videoRam, final byte[] objectMemory) {
    this.registers = registers;
    this.videoRam = videoRam;
    this.objectMemory = objectMemory;
    objects = new ObjectScan(objectMemory);
  }

  void startFrame() {
    windowReached = false;
    windowLine = 0;
  }

  void startLine() {
    checkWindowLine();
    objects.scan(registers.ly, registers.objectHeight());
    // Output starts one tile left of the screen, with a queue of blank pixels.
    position = -TILE_WIDTH;
    pixelsToDrop = registers.scrollX & TILE_WIDTH - 1;
    backgroundLow = 0;
    backgroundHigh = 0;
    backgroundCount = TILE_WIDTH;
    objectLow = 0;
    objectHigh = 0;
    objectStall = 0;
    fetchStep = 0;
    fetchColumn = 0;
    drawingWindow = false;
  }

  void checkWindowLine() {
    windowReached |= registers.ly == registers.windowY;
  }

  /** Advances one dot and returns whether the line is complete. */
  boolean step(final byte[] frame, final int lineOffset) {
    if (pixelsToDrop > 0) {
      pixelsToDrop--;
      dropBackgroundPixel();
      advanceFetcher();
      return false;
    }
    if (isWindowStart()) {
      startWindow();
    }
    if (isStalledByObject()) {
      advanceFetcher();
      return false;
    }
    if (backgroundCount > 0) {
      outputPixel(frame, lineOffset);
    }
    advanceFetcher();
    return position == WIDTH;
  }

  private boolean isWindowStart() {
    return !drawingWindow
        && windowReached
        && position + WINDOW_OFFSET == registers.windowX
        && registers.isSet(LcdRegisters.WINDOW_ENABLED)
        && registers.isSet(LcdRegisters.BACKGROUND_ENABLED);
  }

  private void startWindow() {
    drawingWindow = true;
    backgroundCount = 0;
    fetchStep = 0;
    fetchColumn = 0;
  }

  private boolean isStalledByObject() {
    if (objectStall == 0) {
      if (!objects.isNextAt(position + TILE_WIDTH)
          || !registers.isSet(LcdRegisters.OBJECTS_ENABLED)) {
        return false;
      }
      // The background fetch in progress must first get as far as its second data byte.
      if (fetchStep < HIGH_BYTE_READY || backgroundCount == 0) {
        return true;
      }
      objectStall = OBJECT_FETCH_DOTS;
    }
    if (--objectStall == 0) {
      queueObject(objects.takeNext());
    }
    return true;
  }

  private void queueObject(final int entry) {
    final int attributes = objectMemory[entry + 3];
    final int address = objectRowAddress(entry, attributes);
    int low = videoRam[address] & 0xFF;
    int high = videoRam[address + 1] & 0xFF;
    if ((attributes & OBJECT_FLIP_X) != 0) {
      low = reverseBits(low);
      high = reverseBits(high);
    }
    // Pixels of earlier objects stay on top, so only transparent places are filled.
    final int free = ~(objectLow | objectHigh);
    objectLow |= low & free;
    objectHigh |= high & free;
    objectUsesPalette1 = merge(objectUsesPalette1, attributes & OBJECT_PALETTE_1, free);
    objectIsBehind = merge(objectIsBehind, attributes & OBJECT_BEHIND, free);
  }

  private static int merge(final int queue, final int attribute, final int free) {
    return attribute == 0 ? queue & ~free : queue | free & 0xFF;
  }

  private int objectRowAddress(final int entry, final int attributes) {
    final int height = registers.objectHeight();
    int row = registers.ly + 16 - (objectMemory[entry] & 0xFF) & height - 1;
    if ((attributes & OBJECT_FLIP_Y) != 0) {
      row = height - 1 - row;
    }
    final int tile = objectMemory[entry + 2] & (height == 16 ? 0xFE : 0xFF);
    return tile * 16 + row * 2;
  }

  private static int reverseBits(final int value) {
    return Integer.reverse(value) >>> 24;
  }

  private void outputPixel(final byte[] frame, final int lineOffset) {
    final int background =
        registers.isSet(LcdRegisters.BACKGROUND_ENABLED)
            ? backgroundHigh >> 6 & 2 | backgroundLow >> 7 & 1
            : 0;
    if (position >= 0) {
      frame[lineOffset + position] = (byte) mix(background);
    }
    dropBackgroundPixel();
    dropObjectPixel();
    position++;
    if (position == WIDTH && drawingWindow) {
      windowLine++;
    }
  }

  private int mix(final int background) {
    final int object = objectHigh >> 6 & 2 | objectLow >> 7 & 1;
    if (object == 0
        || !registers.isSet(LcdRegisters.OBJECTS_ENABLED)
        || (objectIsBehind & 0x80) != 0 && background != 0) {
      return registers.backgroundPalette >> background * 2 & 3;
    }
    final int palette =
        (objectUsesPalette1 & 0x80) != 0 ? registers.objectPalette1 : registers.objectPalette0;
    return palette >> object * 2 & 3;
  }

  private void dropBackgroundPixel() {
    backgroundLow <<= 1;
    backgroundHigh <<= 1;
    backgroundCount--;
  }

  private void dropObjectPixel() {
    objectLow = objectLow << 1 & 0xFF;
    objectHigh = objectHigh << 1 & 0xFF;
    objectUsesPalette1 <<= 1;
    objectIsBehind <<= 1;
  }

  private void advanceFetcher() {
    switch (fetchStep) {
      case TILE_NUMBER_READY -> fetchTile = videoRam[mapAddress()] & 0xFF;
      case LOW_BYTE_READY -> fetchLow = videoRam[tileRowAddress()] & 0xFF;
      case HIGH_BYTE_READY -> fetchHigh = videoRam[tileRowAddress() + 1] & 0xFF;
      default -> {}
    }
    if (fetchStep < PUSH) {
      fetchStep++;
    }
    if (fetchStep == PUSH && backgroundCount == 0) {
      backgroundLow = fetchLow;
      backgroundHigh = fetchHigh;
      backgroundCount = TILE_WIDTH;
      fetchColumn++;
      fetchStep = 0;
    }
  }

  private int mapAddress() {
    final boolean highMap;
    final int column;
    if (drawingWindow) {
      highMap = registers.isSet(LcdRegisters.WINDOW_MAP_HIGH);
      column = fetchColumn;
    } else {
      highMap = registers.isSet(LcdRegisters.BACKGROUND_MAP_HIGH);
      column = (registers.scrollX >> 3) + fetchColumn;
    }
    return (highMap ? 0x1C00 : 0x1800) + (sourceRow() >> 3) * 32 + (column & 31);
  }

  private int tileRowAddress() {
    final int tile =
        registers.isSet(LcdRegisters.UNSIGNED_TILES) ? fetchTile : 256 + (byte) fetchTile;
    return tile * 16 + (sourceRow() & 7) * 2;
  }

  private int sourceRow() {
    return drawingWindow ? windowLine : registers.ly + registers.scrollY & 0xFF;
  }

  @Override
  public void saveState(final StateWriter out) {
    objects.saveState(out);
    out.putInt(backgroundLow);
    out.putInt(backgroundHigh);
    out.putInt(backgroundCount);
    out.putInt(objectLow);
    out.putInt(objectHigh);
    out.putInt(objectUsesPalette1);
    out.putInt(objectIsBehind);
    out.putInt(fetchStep);
    out.putInt(fetchColumn);
    out.putInt(fetchTile);
    out.putInt(fetchLow);
    out.putInt(fetchHigh);
    out.putInt(position);
    out.putInt(pixelsToDrop);
    out.putInt(objectStall);
    out.putBoolean(windowReached);
    out.putBoolean(drawingWindow);
    out.putInt(windowLine);
  }

  @Override
  public void loadState(final StateReader in) {
    objects.loadState(in);
    backgroundLow = in.getInt();
    backgroundHigh = in.getInt();
    backgroundCount = in.getInt();
    objectLow = in.getInt();
    objectHigh = in.getInt();
    objectUsesPalette1 = in.getInt();
    objectIsBehind = in.getInt();
    fetchStep = in.getInt();
    fetchColumn = in.getInt();
    fetchTile = in.getInt();
    fetchLow = in.getInt();
    fetchHigh = in.getInt();
    position = in.getInt();
    pixelsToDrop = in.getInt();
    objectStall = in.getInt();
    windowReached = in.getBoolean();
    drawingWindow = in.getBoolean();
    windowLine = in.getInt();
  }
}
