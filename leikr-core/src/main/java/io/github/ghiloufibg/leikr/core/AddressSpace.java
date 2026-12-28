package io.github.ghiloufibg.leikr.core;

/** A component mapped into the 16-bit address space. Addresses are always absolute. */
public interface AddressSpace {

  int UNMAPPED = 0xFF;

  int read(int address);

  void write(int address, int value);
}
