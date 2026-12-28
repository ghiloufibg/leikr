package io.github.ghiloufibg.leikr.cartridge;

record RomOnly(CartridgeHeader header, RomBanks rom, RamBanks ram) implements Cartridge {

  @Override
  public int read(final int address) {
    return address < 0x8000
        ? rom.read(address / RomBanks.BANK_SIZE, address)
        : ram.read(0, address);
  }

  @Override
  public void write(final int address, final int value) {
    if (address >= 0x8000) {
      ram.write(0, address, value);
    }
  }
}
