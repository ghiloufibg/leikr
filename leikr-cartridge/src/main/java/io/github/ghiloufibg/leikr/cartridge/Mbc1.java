package io.github.ghiloufibg.leikr.cartridge;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;

/**
 * MBC1: up to 2 MiB of ROM or 32 KiB of RAM.
 *
 * <p>Two registers form the bank number. The first can never be 0, which makes banks 0x20, 0x40 and
 * 0x60 unreachable at 0x4000. The second supplies the upper ROM bits, and in mode 1 it also applies
 * to 0x0000-0x3FFF and to the RAM bank.
 */
final class Mbc1 implements Cartridge {

  private static final int MULTICART_BANKS = 64;
  private static final int SECOND_GAME_BANK = 0x10;

  private final CartridgeHeader header;
  private final RomBanks rom;
  private final RamBanks ram;
  private final int upperShift;

  private boolean ramEnabled;
  private int lowerBank = 1;
  private int upperBank;
  private boolean advancedMode;

  Mbc1(final CartridgeHeader header, final RomBanks rom, final RamBanks ram) {
    this.header = header;
    this.rom = rom;
    this.ram = ram;
    // Multi-game carts leave one bank pin unconnected, so each game has 16 banks instead of 32.
    final boolean multicart =
        rom.bankCount() == MULTICART_BANKS && rom.hasLogoInBank(SECOND_GAME_BANK);
    upperShift = multicart ? 4 : 5;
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
      return rom.read(advancedMode ? upperBank << upperShift : 0, address);
    }
    if (address < 0x8000) {
      final int lower = lowerBank & (1 << upperShift) - 1;
      return rom.read(upperBank << upperShift | lower, address);
    }
    return ramEnabled ? ram.read(ramBank(), address) : UNMAPPED;
  }

  @Override
  public void write(final int address, final int value) {
    switch (address >> 13) {
      case 0 -> ramEnabled = (value & 0xF) == 0xA;
      case 1 -> lowerBank = Math.max(1, value & 0x1F);
      case 2 -> upperBank = value & 3;
      case 3 -> advancedMode = (value & 1) != 0;
      default -> {
        if (ramEnabled) {
          ram.write(ramBank(), address, value);
        }
      }
    }
  }

  private int ramBank() {
    return advancedMode ? upperBank : 0;
  }

  @Override
  public void saveState(final StateWriter out) {
    ram.saveState(out);
    out.putBoolean(ramEnabled);
    out.putInt(lowerBank);
    out.putInt(upperBank);
    out.putBoolean(advancedMode);
  }

  @Override
  public void loadState(final StateReader in) {
    ram.loadState(in);
    ramEnabled = in.getBoolean();
    lowerBank = in.getInt();
    upperBank = in.getInt();
    advancedMode = in.getBoolean();
  }
}
