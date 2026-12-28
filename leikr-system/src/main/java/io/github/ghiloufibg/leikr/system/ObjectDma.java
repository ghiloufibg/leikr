package io.github.ghiloufibg.leikr.system;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;
import io.github.ghiloufibg.leikr.ppu.Ppu;

/** Copies 160 bytes into object memory, one per machine cycle, sharing the buses with the CPU. */
final class ObjectDma implements AddressSpace, Stateful {

  static final int REGISTER = 0xFF46;

  private static final int LENGTH = 0xA0;
  private static final int START_DELAY = 2;
  private static final int VIDEO_BUS_START = 0x8000;
  private static final int VIDEO_BUS_END = 0xA000;
  private static final int ECHO_RAM = 0xE000;
  private static final int ECHO_DISTANCE = 0x2000;
  private static final int OBJECT_MEMORY = 0xFE00;
  private static final int HIGH_PAGE = 0xFF00;

  private final Ppu ppu;
  private AddressSpace source;
  private int register = 0xFF;
  private int startDelay;
  private boolean active;
  private int base;
  private int position;
  private int transferredValue;

  ObjectDma(final Ppu ppu) {
    this.ppu = ppu;
  }

  void connect(final AddressSpace memory) {
    source = memory;
  }

  void advanceMachineCycle() {
    if (startDelay > 0 && --startDelay == 0) {
      active = true;
      position = 0;
      final int address = register << 8;
      base = address >= ECHO_RAM ? address - ECHO_DISTANCE : address;
    }
    if (active) {
      transferByte();
    }
  }

  private void transferByte() {
    if (position == LENGTH) {
      active = false;
      return;
    }
    transferredValue = source.read(base + position);
    ppu.writeObjectMemory(position, transferredValue);
    position++;
  }

  /** Whether a CPU access collides: object memory is busy, and so is the bus being read. */
  boolean blocks(final int address) {
    if (!active || address >= HIGH_PAGE) {
      return false;
    }
    return address >= OBJECT_MEMORY || isOnVideoBus(address) == isOnVideoBus(base);
  }

  /** What the CPU sees on a collision: the byte being copied, or 0xFF from object memory. */
  int blockedValue(final int address) {
    return address >= OBJECT_MEMORY ? UNMAPPED : transferredValue;
  }

  private static boolean isOnVideoBus(final int address) {
    return address >= VIDEO_BUS_START && address < VIDEO_BUS_END;
  }

  @Override
  public int read(final int address) {
    return register;
  }

  @Override
  public void write(final int address, final int value) {
    register = value;
    startDelay = START_DELAY;
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInt(register);
    out.putInt(startDelay);
    out.putBoolean(active);
    out.putInt(base);
    out.putInt(position);
    out.putInt(transferredValue);
  }

  @Override
  public void loadState(final StateReader in) {
    register = in.getInt();
    startDelay = in.getInt();
    active = in.getBoolean();
    base = in.getInt();
    position = in.getInt();
    transferredValue = in.getInt();
  }
}
