package io.github.ghiloufibg.leikr.cartridge;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import java.util.Optional;

/** MBC3: up to 4 MiB of ROM, 64 KiB of RAM and an optional real-time clock. */
final class Mbc3 implements Cartridge {

  private static final int LARGE_ROM_BANKS = 256;
  private static final int FIRST_CLOCK_REGISTER = 0x08;
  private static final int LAST_CLOCK_REGISTER = 0x0C;

  private final CartridgeHeader header;
  private final RomBanks rom;
  private final RamBanks ram;
  private final RealTimeClock clock;
  private final int romBankMask;

  private boolean ramEnabled;
  private int romBank = 1;
  private int selection;
  private int lastLatchWrite = 0xFF;

  Mbc3(
      final CartridgeHeader header,
      final RomBanks rom,
      final RamBanks ram,
      final RealTimeClock clock) {
    this.header = header;
    this.rom = rom;
    this.ram = ram;
    this.clock = clock;
    romBankMask = rom.bankCount() == LARGE_ROM_BANKS ? 0xFF : 0x7F;
  }

  @Override
  public CartridgeHeader header() {
    return header;
  }

  @Override
  public RamBanks ram() {
    return ram;
  }

  Optional<RealTimeClock> clock() {
    return Optional.ofNullable(clock);
  }

  @Override
  public void advance(final int clocks) {
    if (clock != null) {
      clock.advance(clocks);
    }
  }

  @Override
  public int read(final int address) {
    if (address < 0x4000) {
      return rom.read(0, address);
    }
    if (address < 0x8000) {
      return rom.read(romBank, address);
    }
    if (!ramEnabled) {
      return UNMAPPED;
    }
    if (selection < FIRST_CLOCK_REGISTER) {
      return ram.read(selection, address);
    }
    return isClockSelected() ? clock.read(selection - FIRST_CLOCK_REGISTER) : UNMAPPED;
  }

  @Override
  public void write(final int address, final int value) {
    switch (address >> 13) {
      case 0 -> ramEnabled = (value & 0xF) == 0xA;
      case 1 -> romBank = Math.max(1, value & romBankMask);
      case 2 -> selection = value & 0xF;
      case 3 -> writeLatch(value);
      default -> writeSelected(address, value);
    }
  }

  private void writeLatch(final int value) {
    if (clock != null && lastLatchWrite == 0 && value == 1) {
      clock.latch();
    }
    lastLatchWrite = value;
  }

  private void writeSelected(final int address, final int value) {
    if (!ramEnabled) {
      return;
    }
    if (selection < FIRST_CLOCK_REGISTER) {
      ram.write(selection, address, value);
    } else if (isClockSelected()) {
      clock.write(selection - FIRST_CLOCK_REGISTER, value);
    }
  }

  private boolean isClockSelected() {
    return clock != null && selection >= FIRST_CLOCK_REGISTER && selection <= LAST_CLOCK_REGISTER;
  }

  @Override
  public void saveState(final StateWriter out) {
    ram.saveState(out);
    if (clock != null) {
      clock.saveState(out);
    }
    out.putBoolean(ramEnabled);
    out.putInt(romBank);
    out.putInt(selection);
    out.putInt(lastLatchWrite);
  }

  @Override
  public void loadState(final StateReader in) {
    ram.loadState(in);
    if (clock != null) {
      clock.loadState(in);
    }
    ramEnabled = in.getBoolean();
    romBank = in.getInt();
    selection = in.getInt();
    lastLatchWrite = in.getInt();
  }
}
