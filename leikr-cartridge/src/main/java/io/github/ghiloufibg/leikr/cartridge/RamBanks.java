package io.github.ghiloufibg.leikr.cartridge;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/** External RAM split into 8 KiB banks. */
public final class RamBanks implements Stateful {

  static final int BANK_SIZE = 0x2000;

  private final byte[] data;

  RamBanks(final int size) {
    data = new byte[size];
  }

  int read(final int bank, final int address) {
    return data.length == 0 ? AddressSpace.UNMAPPED : data[index(bank, address)] & 0xFF;
  }

  void write(final int bank, final int address, final int value) {
    if (data.length != 0) {
      data[index(bank, address)] = (byte) value;
    }
  }

  // Sizes are powers of two, so masking mirrors small chips exactly like missing address lines do.
  private int index(final int bank, final int address) {
    return bank * BANK_SIZE + (address & BANK_SIZE - 1) & data.length - 1;
  }

  int size() {
    return data.length;
  }

  byte[] copy() {
    return data.clone();
  }

  void restore(final byte[] source) {
    System.arraycopy(source, 0, data, 0, data.length);
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putBytes(data);
  }

  @Override
  public void loadState(final StateReader in) {
    in.getBytes(data);
  }
}
