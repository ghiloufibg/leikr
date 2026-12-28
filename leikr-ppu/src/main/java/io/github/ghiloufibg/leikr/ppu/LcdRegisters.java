package io.github.ghiloufibg.leikr.ppu;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/** Registers shared by the mode timing and the pixel pipeline. */
final class LcdRegisters implements Stateful {

  static final int LCD_ENABLED = 0x80;
  static final int WINDOW_MAP_HIGH = 0x40;
  static final int WINDOW_ENABLED = 0x20;
  static final int UNSIGNED_TILES = 0x10;
  static final int BACKGROUND_MAP_HIGH = 0x08;
  static final int TALL_OBJECTS = 0x04;
  static final int OBJECTS_ENABLED = 0x02;
  static final int BACKGROUND_ENABLED = 0x01;

  int control;
  int scrollY;
  int scrollX;
  int ly;
  int lyCompare;
  int backgroundPalette;
  int objectPalette0;
  int objectPalette1;
  int windowY;
  int windowX;

  boolean isSet(final int controlFlag) {
    return (control & controlFlag) != 0;
  }

  int objectHeight() {
    return isSet(TALL_OBJECTS) ? 16 : 8;
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInt(control);
    out.putInt(scrollY);
    out.putInt(scrollX);
    out.putInt(ly);
    out.putInt(lyCompare);
    out.putInt(backgroundPalette);
    out.putInt(objectPalette0);
    out.putInt(objectPalette1);
    out.putInt(windowY);
    out.putInt(windowX);
  }

  @Override
  public void loadState(final StateReader in) {
    control = in.getInt();
    scrollY = in.getInt();
    scrollX = in.getInt();
    ly = in.getInt();
    lyCompare = in.getInt();
    backgroundPalette = in.getInt();
    objectPalette0 = in.getInt();
    objectPalette1 = in.getInt();
    windowY = in.getInt();
    windowX = in.getInt();
  }
}
