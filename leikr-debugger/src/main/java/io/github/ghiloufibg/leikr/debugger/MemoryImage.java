package io.github.ghiloufibg.leikr.debugger;

/** An immutable copy of the 64 KiB address space. */
public final class MemoryImage {

  static final int SIZE = 0x10000;

  private static final int BYTES_PER_ROW = 16;

  private final byte[] bytes;

  MemoryImage(final byte[] bytes) {
    if (bytes.length != SIZE) {
      throw new IllegalArgumentException("Expected 64 KiB, got " + bytes.length);
    }
    this.bytes = bytes.clone();
  }

  public int read(final int address) {
    return bytes[address & SIZE - 1] & 0xFF;
  }

  /** Classic hex dump: address, 16 bytes, and the same bytes as text. */
  public String dump(final int start, final int rows) {
    final StringBuilder text = new StringBuilder();
    for (int row = 0; row < rows; row++) {
      final int address = start + row * BYTES_PER_ROW & SIZE - 1;
      text.append("%04X  ".formatted(address));
      final StringBuilder characters = new StringBuilder();
      for (int i = 0; i < BYTES_PER_ROW; i++) {
        final int value = read(address + i);
        text.append("%02X ".formatted(value));
        characters.append(value >= 0x20 && value < 0x7F ? (char) value : '.');
      }
      text.append(' ').append(characters).append('\n');
    }
    return text.toString();
  }
}
