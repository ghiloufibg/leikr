package io.github.ghiloufibg.leikr.ppu;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import io.github.ghiloufibg.leikr.core.Interrupts;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;
import io.github.ghiloufibg.leikr.core.Timing;
import java.util.Arrays;

/**
 * The graphics chip: line and mode timing, registers, and access to video and object memory.
 *
 * <p>Outside mode 3 nothing changes between a handful of fixed dots, so time jumps from one event
 * to the next. Within mode 3 the pixel pipeline runs every dot.
 */
public final class Ppu implements AddressSpace, Stateful {

  public static final int WIDTH = 160;
  public static final int HEIGHT = 144;

  public static final int CONTROL = 0xFF40;
  public static final int STATUS = 0xFF41;
  public static final int SCROLL_Y = 0xFF42;
  public static final int SCROLL_X = 0xFF43;
  public static final int LINE = 0xFF44;
  public static final int LINE_COMPARE = 0xFF45;
  public static final int BACKGROUND_PALETTE = 0xFF47;
  public static final int OBJECT_PALETTE_0 = 0xFF48;
  public static final int OBJECT_PALETTE_1 = 0xFF49;
  public static final int WINDOW_Y = 0xFF4A;
  public static final int WINDOW_X = 0xFF4B;

  private static final int VIDEO_RAM = 0x8000;
  private static final int VIDEO_RAM_SIZE = 0x2000;
  private static final int OBJECT_MEMORY = 0xFE00;
  private static final int OBJECT_MEMORY_SIZE = 0xA0;

  private static final int MODE_HBLANK = 0;
  private static final int MODE_VBLANK = 1;
  private static final int MODE_OBJECT_SCAN = 2;
  private static final int MODE_DRAWING = 3;
  private static final int NO_MODE = -1;

  // Dots at which a line changes state, as measured by the Mooneye timing tests.
  private static final int DOT_MODE_VISIBLE = 4;
  private static final int DOT_SCAN_INTERRUPT_END = 5;
  private static final int DOT_LAST_LINE_NO_COMPARE = 8;
  private static final int DOT_LAST_LINE_COMPARE_ZERO = 12;
  private static final int DOT_VIDEO_RAM_LOCK = 80;
  private static final int DOT_DRAWING = 84;
  private static final int HBLANK_INTERRUPT_DELAY = 3;

  private static final int LAST_LINE = Timing.LINES_PER_FRAME - 1;
  private static final int NO_LINE = -1;

  private static final int STATUS_UNUSED = 0x80;
  private static final int STATUS_INTERRUPT_SOURCES = 0x78;
  private static final int STATUS_LINE_COMPARE_INTERRUPT = 0x40;
  private static final int STATUS_LINES_EQUAL = 0x04;
  private static final int FIRST_MODE_INTERRUPT_BIT = 3;

  private final Interrupts interrupts;
  private final LcdRegisters registers = new LcdRegisters();
  private final byte[] videoRam = new byte[VIDEO_RAM_SIZE];
  private final byte[] objectMemory = new byte[OBJECT_MEMORY_SIZE];
  private final PixelPipeline pipeline = new PixelPipeline(registers, videoRam, objectMemory);

  private byte[] visibleFrame = new byte[WIDTH * HEIGHT];
  private byte[] drawnFrame = new byte[WIDTH * HEIGHT];
  private long completedFrames;

  private int line;
  private int dot;
  private int nextEvent;
  private boolean drawing;

  private int mode;
  private int interruptMode = NO_MODE;
  private int comparedLine;
  private boolean linesEqual;
  private int enabledSources;
  private boolean interruptLine;

  private boolean videoRamReadable = true;
  private boolean videoRamWritable = true;
  private boolean objectMemoryReadable = true;
  private boolean objectMemoryWritable = true;

  public Ppu(final Interrupts interrupts) {
    this.interrupts = interrupts;
  }

  /** Puts the chip in the state the boot ROM leaves it in. */
  public void skipBoot() {
    registers.control = 0x91;
    registers.backgroundPalette = 0xFC;
    registers.objectPalette0 = 0xFF;
    registers.objectPalette1 = 0xFF;
    line = LAST_LINE;
    dot = 400;
    nextEvent = Timing.DOTS_PER_LINE;
    mode = MODE_VBLANK;
    compareWith(0);
  }

  /** The last complete frame: one shade from 0 (lightest) to 3 (darkest) per pixel. */
  public byte[] frame() {
    return visibleFrame;
  }

  public long completedFrames() {
    return completedFrames;
  }

  public void advance(final int clocks) {
    if (!registers.isSet(LcdRegisters.LCD_ENABLED)) {
      return;
    }
    int remaining = clocks;
    while (remaining > 0) {
      if (drawing) {
        remaining--;
        drawDot();
      } else {
        final int elapsed = Math.min(remaining, nextEvent - dot);
        remaining -= elapsed;
        dot += elapsed;
        if (dot == nextEvent) {
          handleEvent();
        }
      }
    }
  }

  private void drawDot() {
    dot++;
    if (pipeline.step(drawnFrame, line * WIDTH)) {
      drawing = false;
      nextEvent = dot + 1;
    }
  }

  private void handleEvent() {
    if (dot == Timing.DOTS_PER_LINE) {
      dot = 0;
      line = line == LAST_LINE ? 0 : line + 1;
      startLine();
    } else if (line < HEIGHT) {
      handleVisibleLineEvent();
    } else {
      handleBlankLineEvent();
    }
  }

  private void startLine() {
    registers.ly = line;
    compareWith(line == 0 ? 0 : NO_LINE);
    if (line < HEIGHT) {
      mode = MODE_HBLANK;
      objectMemoryReadable = false;
    }
    nextEvent = DOT_MODE_VISIBLE;
  }

  private void handleVisibleLineEvent() {
    switch (dot) {
      case DOT_MODE_VISIBLE -> {
        mode = MODE_OBJECT_SCAN;
        objectMemoryWritable = false;
        pipeline.checkWindowLine();
        setInterruptMode(MODE_OBJECT_SCAN);
        compareWith(line);
        nextEvent = DOT_SCAN_INTERRUPT_END;
      }
      case DOT_SCAN_INTERRUPT_END -> {
        setInterruptMode(NO_MODE);
        nextEvent = DOT_VIDEO_RAM_LOCK;
      }
      case DOT_VIDEO_RAM_LOCK -> {
        videoRamReadable = false;
        objectMemoryWritable = true;
        nextEvent = DOT_DRAWING;
      }
      case DOT_DRAWING -> startDrawing();
      default -> endDrawing();
    }
  }

  private void startDrawing() {
    mode = MODE_DRAWING;
    setInterruptMode(NO_MODE);
    videoRamReadable = false;
    videoRamWritable = false;
    objectMemoryReadable = false;
    objectMemoryWritable = false;
    pipeline.startLine();
    drawing = true;
  }

  /** The interrupt trails the visible mode change by a few dots. */
  private void endDrawing() {
    if (mode == MODE_DRAWING) {
      mode = MODE_HBLANK;
      unlockMemory();
      nextEvent = dot + HBLANK_INTERRUPT_DELAY;
    } else {
      setInterruptMode(MODE_HBLANK);
      nextEvent = Timing.DOTS_PER_LINE;
    }
  }

  private void handleBlankLineEvent() {
    switch (dot) {
      case DOT_MODE_VISIBLE -> {
        if (line == HEIGHT) {
          startVerticalBlank();
        }
        if (line == LAST_LINE) {
          // LY reads 0 for almost all of the last line, although the comparison lags behind.
          registers.ly = 0;
          nextEvent = DOT_LAST_LINE_NO_COMPARE;
        } else {
          nextEvent = Timing.DOTS_PER_LINE;
        }
        compareWith(line);
      }
      case DOT_LAST_LINE_NO_COMPARE -> {
        compareWith(NO_LINE);
        nextEvent = DOT_LAST_LINE_COMPARE_ZERO;
      }
      default -> {
        compareWith(0);
        nextEvent = Timing.DOTS_PER_LINE;
      }
    }
  }

  private void startVerticalBlank() {
    // The object scan interrupt also fires once here, although no scan takes place.
    setInterruptMode(MODE_OBJECT_SCAN);
    mode = MODE_VBLANK;
    setInterruptMode(MODE_VBLANK);
    interrupts.request(Interrupts.VBLANK);
    pipeline.startFrame();
    final byte[] finished = drawnFrame;
    drawnFrame = visibleFrame;
    visibleFrame = finished;
    completedFrames++;
  }

  private void unlockMemory() {
    videoRamReadable = true;
    videoRamWritable = true;
    objectMemoryReadable = true;
    objectMemoryWritable = true;
  }

  private void compareWith(final int newLine) {
    comparedLine = newLine;
    updateLineComparison();
  }

  private void updateLineComparison() {
    linesEqual = comparedLine == registers.lyCompare;
    updateInterruptLine();
  }

  private void setInterruptMode(final int newMode) {
    interruptMode = newMode;
    updateInterruptLine();
  }

  /** All sources share one line; the CPU only notices when it rises. */
  private void updateInterruptLine() {
    final boolean modeActive =
        interruptMode != NO_MODE
            && (enabledSources >> FIRST_MODE_INTERRUPT_BIT + interruptMode & 1) != 0;
    final boolean raised =
        modeActive || linesEqual && (enabledSources & STATUS_LINE_COMPARE_INTERRUPT) != 0;
    if (raised && !interruptLine) {
      interrupts.request(Interrupts.LCD_STATUS);
    }
    interruptLine = raised;
  }

  @Override
  public int read(final int address) {
    if (address < VIDEO_RAM + VIDEO_RAM_SIZE) {
      return videoRamReadable ? videoRam[address - VIDEO_RAM] & 0xFF : UNMAPPED;
    }
    if (address < OBJECT_MEMORY + OBJECT_MEMORY_SIZE) {
      return objectMemoryReadable ? objectMemory[address - OBJECT_MEMORY] & 0xFF : UNMAPPED;
    }
    return readRegister(address);
  }

  private int readRegister(final int address) {
    return switch (address) {
      case CONTROL -> registers.control;
      case STATUS -> STATUS_UNUSED | enabledSources | (linesEqual ? STATUS_LINES_EQUAL : 0) | mode;
      case SCROLL_Y -> registers.scrollY;
      case SCROLL_X -> registers.scrollX;
      case LINE -> registers.ly;
      case LINE_COMPARE -> registers.lyCompare;
      case BACKGROUND_PALETTE -> registers.backgroundPalette;
      case OBJECT_PALETTE_0 -> registers.objectPalette0;
      case OBJECT_PALETTE_1 -> registers.objectPalette1;
      case WINDOW_Y -> registers.windowY;
      case WINDOW_X -> registers.windowX;
      default -> UNMAPPED;
    };
  }

  @Override
  public void write(final int address, final int value) {
    if (address < VIDEO_RAM + VIDEO_RAM_SIZE) {
      if (videoRamWritable) {
        videoRam[address - VIDEO_RAM] = (byte) value;
      }
    } else if (address < OBJECT_MEMORY + OBJECT_MEMORY_SIZE) {
      if (objectMemoryWritable) {
        objectMemory[address - OBJECT_MEMORY] = (byte) value;
      }
    } else {
      writeRegister(address, value);
    }
  }

  private void writeRegister(final int address, final int value) {
    switch (address) {
      case CONTROL -> writeControl(value);
      case STATUS -> writeStatus(value);
      case SCROLL_Y -> registers.scrollY = value;
      case SCROLL_X -> registers.scrollX = value;
      case LINE_COMPARE -> {
        registers.lyCompare = value;
        if (registers.isSet(LcdRegisters.LCD_ENABLED)) {
          updateLineComparison();
        }
      }
      case BACKGROUND_PALETTE -> registers.backgroundPalette = value;
      case OBJECT_PALETTE_0 -> registers.objectPalette0 = value;
      case OBJECT_PALETTE_1 -> registers.objectPalette1 = value;
      case WINDOW_Y -> registers.windowY = value;
      case WINDOW_X -> registers.windowX = value;
      default -> {}
    }
  }

  private void writeStatus(final int value) {
    // On the original Game Boy a write briefly enables every source, whatever the value.
    if (registers.isSet(LcdRegisters.LCD_ENABLED)) {
      enabledSources = STATUS_INTERRUPT_SOURCES;
      updateInterruptLine();
    }
    enabledSources = value & STATUS_INTERRUPT_SOURCES;
    updateInterruptLine();
  }

  private void writeControl(final int value) {
    final boolean wasEnabled = registers.isSet(LcdRegisters.LCD_ENABLED);
    registers.control = value;
    final boolean isEnabled = registers.isSet(LcdRegisters.LCD_ENABLED);
    if (wasEnabled && !isEnabled) {
      switchOff();
    } else if (!wasEnabled && isEnabled) {
      switchOn();
    }
  }

  private void switchOff() {
    drawing = false;
    line = 0;
    registers.ly = 0;
    mode = MODE_HBLANK;
    interruptMode = NO_MODE;
    unlockMemory();
    Arrays.fill(visibleFrame, (byte) 0);
    Arrays.fill(drawnFrame, (byte) 0);
  }

  /** The first line after switching on is 4 dots shorter and has no object scan. */
  private void switchOn() {
    dot = DOT_MODE_VISIBLE;
    nextEvent = DOT_DRAWING;
    pipeline.startFrame();
    compareWith(0);
  }

  /** Writes object memory on behalf of the DMA unit, which is never locked out. */
  public void writeObjectMemory(final int offset, final int value) {
    objectMemory[offset] = (byte) value;
  }

  /** Copies of the memories for inspection, ignoring the locks that apply to the CPU. */
  public byte[] videoRamCopy() {
    return videoRam.clone();
  }

  public byte[] objectMemoryCopy() {
    return objectMemory.clone();
  }

  @Override
  public void saveState(final StateWriter out) {
    registers.saveState(out);
    out.putBytes(videoRam);
    out.putBytes(objectMemory);
    pipeline.saveState(out);
    out.putBytes(visibleFrame);
    out.putBytes(drawnFrame);
    out.putLong(completedFrames);
    out.putInt(line);
    out.putInt(dot);
    out.putInt(nextEvent);
    out.putBoolean(drawing);
    out.putInt(mode);
    out.putInt(interruptMode);
    out.putInt(comparedLine);
    out.putBoolean(linesEqual);
    out.putInt(enabledSources);
    out.putBoolean(interruptLine);
    out.putBoolean(videoRamReadable);
    out.putBoolean(videoRamWritable);
    out.putBoolean(objectMemoryReadable);
    out.putBoolean(objectMemoryWritable);
  }

  @Override
  public void loadState(final StateReader in) {
    registers.loadState(in);
    in.getBytes(videoRam);
    in.getBytes(objectMemory);
    pipeline.loadState(in);
    in.getBytes(visibleFrame);
    in.getBytes(drawnFrame);
    completedFrames = in.getLong();
    line = in.getInt();
    dot = in.getInt();
    nextEvent = in.getInt();
    drawing = in.getBoolean();
    mode = in.getInt();
    interruptMode = in.getInt();
    comparedLine = in.getInt();
    linesEqual = in.getBoolean();
    enabledSources = in.getInt();
    interruptLine = in.getBoolean();
    videoRamReadable = in.getBoolean();
    videoRamWritable = in.getBoolean();
    objectMemoryReadable = in.getBoolean();
    objectMemoryWritable = in.getBoolean();
  }
}
