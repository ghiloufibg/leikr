package io.github.ghiloufibg.leikr.cartridge;

import io.github.ghiloufibg.leikr.core.LeikrRomException;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

/**
 * The ROM header at 0x0100-0x014F.
 *
 * @param romChecksum covers the whole ROM, to tell games apart reliably
 */
public record CartridgeHeader(
    String title, int typeCode, int romSize, int ramSize, int checksum, long romChecksum) {

  private static final int HEADER_END = 0x150;
  private static final int TITLE = 0x134;
  private static final int TITLE_LENGTH = 16;
  private static final int TYPE = 0x147;
  private static final int ROM_SIZE = 0x148;
  private static final int RAM_SIZE = 0x149;
  private static final int CHECKSUM = 0x14D;
  private static final int MAX_ROM_SIZE_CODE = 8;
  private static final int SMALLEST_ROM = 0x8000;

  public static CartridgeHeader parse(final byte[] rom) {
    if (rom.length < HEADER_END) {
      throw new LeikrRomException(
          "The ROM is truncated: %d bytes hold no header".formatted(rom.length));
    }
    verifyChecksum(rom);
    final int romSize = decodeRomSize(rom[ROM_SIZE] & 0xFF);
    if (rom.length < romSize) {
      throw new LeikrRomException(
          "The ROM is truncated: the header declares %d bytes but the file has %d"
              .formatted(romSize, rom.length));
    }
    return new CartridgeHeader(
        decodeTitle(rom),
        rom[TYPE] & 0xFF,
        romSize,
        decodeRamSize(rom[RAM_SIZE] & 0xFF),
        rom[CHECKSUM] & 0xFF,
        checksumOf(rom));
  }

  private static long checksumOf(final byte[] rom) {
    final CRC32 crc = new CRC32();
    crc.update(rom);
    return crc.getValue();
  }

  private static void verifyChecksum(final byte[] rom) {
    int checksum = 0;
    for (int address = TITLE; address < CHECKSUM; address++) {
      checksum = checksum - rom[address] - 1;
    }
    if ((checksum & 0xFF) != (rom[CHECKSUM] & 0xFF)) {
      throw new LeikrRomException(
          "The ROM header is corrupt: checksum is %02X, expected %02X"
              .formatted(rom[CHECKSUM] & 0xFF, checksum & 0xFF));
    }
  }

  private static int decodeRomSize(final int code) {
    if (code > MAX_ROM_SIZE_CODE) {
      throw new LeikrRomException("Unknown ROM size code %02X".formatted(code));
    }
    return SMALLEST_ROM << code;
  }

  private static int decodeRamSize(final int code) {
    return switch (code) {
      case 0 -> 0;
      case 1 -> 0x800;
      case 2 -> 0x2000;
      case 3 -> 0x8000;
      case 4 -> 0x20000;
      case 5 -> 0x10000;
      default -> throw new LeikrRomException("Unknown RAM size code %02X".formatted(code));
    };
  }

  private static String decodeTitle(final byte[] rom) {
    final String raw = new String(rom, TITLE, TITLE_LENGTH, StandardCharsets.US_ASCII);
    final int end = raw.indexOf('\0');
    return (end < 0 ? raw : raw.substring(0, end)).replaceAll("\\P{Print}", "").strip();
  }

  public boolean hasBattery() {
    return switch (typeCode) {
      case 0x03, 0x06, 0x09, 0x0F, 0x10, 0x13, 0x1B, 0x1E -> true;
      default -> false;
    };
  }
}
