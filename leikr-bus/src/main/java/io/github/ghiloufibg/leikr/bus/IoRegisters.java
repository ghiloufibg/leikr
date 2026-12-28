package io.github.ghiloufibg.leikr.bus;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import java.util.Arrays;

/** Routes 0xFF00-0xFF7F to the component that owns each hardware register. */
public final class IoRegisters implements AddressSpace {

  static final int FIRST = 0xFF00;
  static final int LAST = 0xFF7F;

  private static final AddressSpace UNUSED =
      new AddressSpace() {
        @Override
        public int read(final int address) {
          return UNMAPPED;
        }

        @Override
        public void write(final int address, final int value) {}
      };

  private final AddressSpace[] owners = new AddressSpace[LAST - FIRST + 1];

  public IoRegisters() {
    Arrays.fill(owners, UNUSED);
  }

  public IoRegisters map(final int first, final int last, final AddressSpace owner) {
    if (first < FIRST || last > LAST || first > last) {
      throw new IllegalArgumentException(
          "Not an I/O register range: %04X-%04X".formatted(first, last));
    }
    Arrays.fill(owners, first - FIRST, last - FIRST + 1, owner);
    return this;
  }

  @Override
  public int read(final int address) {
    return owners[address - FIRST].read(address);
  }

  @Override
  public void write(final int address, final int value) {
    owners[address - FIRST].write(address, value);
  }
}
