package io.github.ghiloufibg.leikr.cartridge;

import java.util.Arrays;

/** ROM split into 16 KiB banks. Bank numbers past the end wrap, as the unused pins do. */
final class RomBanks {

  static final int BANK_SIZE = 0x4000;

  private static final int LOGO = 0x104;
  private static final int LOGO_END = 0x134;

  private final byte[] data;
  private final int bankMask;

  RomBanks(final byte[] rom, final int declaredSize) {
    data = Arrays.copyOf(rom, declaredSize);
    bankMask = declaredSize / BANK_SIZE - 1;
  }

  int read(final int bank, final int address) {
    return data[(bank & bankMask) * BANK_SIZE + (address & BANK_SIZE - 1)] & 0xFF;
  }

  int bankCount() {
    return bankMask + 1;
  }

  boolean hasLogoInBank(final int bank) {
    final int start = bank * BANK_SIZE;
    return start < data.length
        && Arrays.equals(data, start + LOGO, start + LOGO_END, data, LOGO, LOGO_END);
  }
}
