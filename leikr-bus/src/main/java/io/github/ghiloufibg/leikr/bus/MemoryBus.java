package io.github.ghiloufibg.leikr.bus;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import io.github.ghiloufibg.leikr.core.Interrupts;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/** The memory map: work RAM and high RAM, plus routing to every other component. */
public final class MemoryBus implements AddressSpace, Stateful {

  private static final int WORK_RAM_SIZE = 0x2000;
  private static final int OBJECT_MEMORY = 0xFE00;
  private static final int UNUSABLE_AREA = 0xFEA0;
  private static final int HIGH_RAM = 0xFF80;

  private final AddressSpace cartridge;
  private final AddressSpace video;
  private final AddressSpace ioRegisters;
  private final Interrupts interrupts;
  private final byte[] workRam = new byte[WORK_RAM_SIZE];
  private final byte[] highRam = new byte[Interrupts.ENABLE_REGISTER - HIGH_RAM];

  public MemoryBus(
      final AddressSpace cartridge,
      final AddressSpace video,
      final AddressSpace ioRegisters,
      final Interrupts interrupts) {
    this.cartridge = cartridge;
    this.video = video;
    this.ioRegisters = ioRegisters;
    this.interrupts = interrupts;
  }

  @Override
  public int read(final int address) {
    return switch (address >> 13) {
      case 0, 1, 2, 3, 5 -> cartridge.read(address);
      case 4 -> video.read(address);
      case 6 -> workRam[address & WORK_RAM_SIZE - 1] & 0xFF;
      default -> readTop(address);
    };
  }

  private int readTop(final int address) {
    if (address < OBJECT_MEMORY) {
      return workRam[address & WORK_RAM_SIZE - 1] & 0xFF;
    }
    if (address < UNUSABLE_AREA) {
      return video.read(address);
    }
    if (address < IoRegisters.FIRST) {
      return 0;
    }
    if (address < HIGH_RAM) {
      return ioRegisters.read(address);
    }
    return address == Interrupts.ENABLE_REGISTER
        ? interrupts.read(address)
        : highRam[address - HIGH_RAM] & 0xFF;
  }

  @Override
  public void write(final int address, final int value) {
    switch (address >> 13) {
      case 0, 1, 2, 3, 5 -> cartridge.write(address, value);
      case 4 -> video.write(address, value);
      case 6 -> workRam[address & WORK_RAM_SIZE - 1] = (byte) value;
      default -> writeTop(address, value);
    }
  }

  private void writeTop(final int address, final int value) {
    if (address < OBJECT_MEMORY) {
      workRam[address & WORK_RAM_SIZE - 1] = (byte) value;
    } else if (address < UNUSABLE_AREA) {
      video.write(address, value);
    } else if (address >= IoRegisters.FIRST) {
      writeHighPage(address, value);
    }
  }

  private void writeHighPage(final int address, final int value) {
    if (address < HIGH_RAM) {
      ioRegisters.write(address, value);
    } else if (address == Interrupts.ENABLE_REGISTER) {
      interrupts.write(address, value);
    } else {
      highRam[address - HIGH_RAM] = (byte) value;
    }
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putBytes(workRam);
    out.putBytes(highRam);
  }

  @Override
  public void loadState(final StateReader in) {
    in.getBytes(workRam);
    in.getBytes(highRam);
  }
}
