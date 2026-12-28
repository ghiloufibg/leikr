package io.github.ghiloufibg.leikr.cartridge;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;

/** MBC5: up to 8 MiB of ROM and 128 KiB of RAM. Unlike MBC1 and MBC3, ROM bank 0 is selectable. */
final class Mbc5 implements Cartridge {

  private static final int FIRST_RUMBLE_TYPE = 0x1C;

  private final CartridgeHeader header;
  private final RomBanks rom;
  private final RamBanks ram;
  private final int ramBankMask;

  private boolean ramEnabled;
  private int romBank = 1;
  private int ramBank;

  Mbc5(final CartridgeHeader header, final RomBanks rom, final RamBanks ram) {
    this.header = header;
    this.rom = rom;
    this.ram = ram;
    // On rumble cartridges bit 3 drives the motor instead of the RAM.
    ramBankMask = header.typeCode() >= FIRST_RUMBLE_TYPE ? 0x7 : 0xF;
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
    return ramEnabled ? ram.read(ramBank, address) : UNMAPPED;
  }

  @Override
  public void write(final int address, final int value) {
    switch (address >> 12) {
      case 0, 1 -> ramEnabled = value == 0x0A;
      case 2 -> romBank = romBank & 0x100 | value;
      case 3 -> romBank = romBank & 0xFF | (value & 1) << 8;
      case 4, 5 -> ramBank = value & ramBankMask;
      case 6, 7 -> {}
      default -> {
        if (ramEnabled) {
          ram.write(ramBank, address, value);
        }
      }
    }
  }

  @Override
  public void saveState(final StateWriter out) {
    ram.saveState(out);
    out.putBoolean(ramEnabled);
    out.putInt(romBank);
    out.putInt(ramBank);
  }

  @Override
  public void loadState(final StateReader in) {
    ram.loadState(in);
    ramEnabled = in.getBoolean();
    romBank = in.getInt();
    ramBank = in.getInt();
  }
}
