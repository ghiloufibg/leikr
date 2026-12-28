package io.github.ghiloufibg.leikr.system;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import io.github.ghiloufibg.leikr.core.Button;
import io.github.ghiloufibg.leikr.core.Interrupts;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/** Eight buttons read as two groups of four; a pressed button reads as 0. */
final class Joypad implements AddressSpace, Stateful {

  static final int REGISTER = 0xFF00;

  private static final int UNUSED = 0xC0;
  private static final int SELECTION = 0x30;
  private static final int DIRECTIONS_OFF = 0x10;
  private static final int ACTIONS_OFF = 0x20;

  private final Interrupts interrupts;
  private int pressed;
  private int selection;

  Joypad(final Interrupts interrupts) {
    this.interrupts = interrupts;
  }

  void set(final Button button, final boolean isPressed) {
    final int before = lines();
    final int bit = 1 << button.ordinal();
    pressed = isPressed ? pressed | bit : pressed & ~bit;
    requestInterruptIfFalling(before);
  }

  boolean isAnyPressed() {
    return pressed != 0;
  }

  private int lines() {
    int down = 0;
    if ((selection & DIRECTIONS_OFF) == 0) {
      down |= pressed & 0xF;
    }
    if ((selection & ACTIONS_OFF) == 0) {
      down |= pressed >> 4;
    }
    return ~down & 0xF;
  }

  private void requestInterruptIfFalling(final int before) {
    if ((before & ~lines()) != 0) {
      interrupts.request(Interrupts.JOYPAD);
    }
  }

  @Override
  public int read(final int address) {
    return UNUSED | selection | lines();
  }

  @Override
  public void write(final int address, final int value) {
    final int before = lines();
    selection = value & SELECTION;
    requestInterruptIfFalling(before);
  }

  /** Held buttons are left out: they belong to the player, not to the machine. */
  @Override
  public void saveState(final StateWriter out) {
    out.putInt(selection);
  }

  @Override
  public void loadState(final StateReader in) {
    selection = in.getInt();
  }
}
