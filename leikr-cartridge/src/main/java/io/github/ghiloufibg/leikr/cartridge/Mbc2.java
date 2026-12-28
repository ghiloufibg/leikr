package io.github.ghiloufibg.leikr.cartridge;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;

/** MBC2: up to 256 KiB of ROM, and 512 half-bytes of RAM built into the controller itself. */
final class Mbc2 implements Cartridge {

  static final int RAM_SIZE = 0x200;

  private static final int ROM_BANK_SELECT = 0x100;
  private static final int UNUSED_RAM_BITS = 0xF0;

  private final CartridgeHeader header;
  private final RomBanks rom;
  private final RamBanks ram;

  private boolean ramEnabled;
  private int romBank = 1;

  Mbc2(final CartridgeHeader header, final RomBanks rom, final RamBanks ram) {
    this.header = header;
    this.rom = rom;
    this.ram = ram;
  }

  @Override
  public CartridgeHeader header() {
    return header;
  }

  @Override
  public RamBanks ram() {
    return ram;
  }

  @Override
  public int read(final int address) {
    if (address < 0x4000) {
      return rom.read(0, address);
    }
    if (address < 0x8000) {
      return rom.read(romBank, address);
    }
    return ramEnabled ? ram.read(0, address) | UNUSED_RAM_BITS : UNMAPPED;
  }

  @Override
  public void write(final int address, final int value) {
    if (address < 0x4000) {
      writeRegister(address, value & 0xF);
    } else if (address >= 0x8000 && ramEnabled) {
      ram.write(0, address, value & 0xF);
    }
  }

  /** Both registers share the whole area; address bit 8 tells them apart. */
  private void writeRegister(final int address, final int value) {
    if ((address & ROM_BANK_SELECT) != 0) {
      romBank = Math.max(1, value);
    } else {
      ramEnabled = value == 0xA;
    }
  }

  @Override
  public void saveState(final StateWriter out) {
    ram.saveState(out);
    out.putBoolean(ramEnabled);
    out.putInt(romBank);
  }

  @Override
  public void loadState(final StateReader in) {
    ram.loadState(in);
    ramEnabled = in.getBoolean();
    romBank = in.getInt();
  }
}
