package io.github.ghiloufibg.leikr.cartridge;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import io.github.ghiloufibg.leikr.core.LeikrCartridgeException;
import io.github.ghiloufibg.leikr.core.Stateful;

/** The cartridge hardware behind 0x0000-0x7FFF (ROM) and 0xA000-0xBFFF (external RAM). */
public sealed interface Cartridge extends AddressSpace, Stateful
    permits RomOnly, Mbc1, Mbc2, Mbc3, Mbc5 {

  static Cartridge load(final byte[] rom) {
    final CartridgeHeader header = CartridgeHeader.parse(rom);
    final RomBanks romBanks = new RomBanks(rom, header.romSize());
    final RamBanks ramBanks = new RamBanks(header.ramSize());
    return switch (header.typeCode()) {
      case 0x00, 0x08, 0x09 -> new RomOnly(header, romBanks, ramBanks);
      case 0x01, 0x02, 0x03 -> new Mbc1(header, romBanks, ramBanks);
      // The header declares no RAM because it is not a separate chip.
      case 0x05, 0x06 -> new Mbc2(header, romBanks, new RamBanks(Mbc2.RAM_SIZE));
      case 0x0F, 0x10 -> new Mbc3(header, romBanks, ramBanks, new RealTimeClock());
      case 0x11, 0x12, 0x13 -> new Mbc3(header, romBanks, ramBanks, null);
      case 0x19, 0x1A, 0x1B, 0x1C, 0x1D, 0x1E -> new Mbc5(header, romBanks, ramBanks);
      default ->
          throw new LeikrCartridgeException(
              "Unsupported cartridge type %02X in \"%s\""
                  .formatted(header.typeCode(), header.title()));
    };
  }

  CartridgeHeader header();

  RamBanks ram();

  /** Lets clock hardware on the cartridge advance. */
  default void advance(final int clocks) {}
}
