package io.github.ghiloufibg.leikr.cartridge;

import java.nio.charset.StandardCharsets;

/** Builds ROM images whose every bank starts with its own number. */
final class TestRom {

  private TestRom() {}

  static byte[] create(final int type, final int romSizeCode, final int ramSizeCode) {
    final byte[] rom = new byte[0x8000 << romSizeCode];
    for (int bank = 0; bank < rom.length / 0x4000; bank++) {
      rom[bank * 0x4000] = (byte) bank;
      rom[bank * 0x4000 + 1] = (byte) (bank >> 8);
    }
    final byte[] title = "TEST".getBytes(StandardCharsets.US_ASCII);
    System.arraycopy(title, 0, rom, 0x134, title.length);
    rom[0x147] = (byte) type;
    rom[0x148] = (byte) romSizeCode;
    rom[0x149] = (byte) ramSizeCode;
    updateChecksum(rom);
    return rom;
  }

  static void updateChecksum(final byte[] rom) {
    int checksum = 0;
    for (int i = 0x134; i < 0x14D; i++) {
      checksum = checksum - rom[i] - 1;
    }
    rom[0x14D] = (byte) checksum;
  }
}
