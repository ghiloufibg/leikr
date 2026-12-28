package io.github.ghiloufibg.leikr.core;

/**
 * The bus as the CPU sees it. Every call takes one machine cycle (4 clocks), during which the rest
 * of the machine advances; this is what gives memory accesses their exact timing.
 */
public interface CpuBus {

  int read(int address);

  void write(int address, int value);

  void idle();

  /** Enters the low-power state of the STOP instruction. Takes no time by itself. */
  void stop();

  boolean isStopped();
}
