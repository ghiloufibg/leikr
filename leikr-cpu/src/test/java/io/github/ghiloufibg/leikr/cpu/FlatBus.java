package io.github.ghiloufibg.leikr.cpu;

import io.github.ghiloufibg.leikr.core.CpuBus;

final class FlatBus implements CpuBus {

  final int[] memory = new int[0x10000];
  int cycles;
  boolean stopped;

  @Override
  public int read(final int address) {
    cycles++;
    return memory[address];
  }

  @Override
  public void write(final int address, final int value) {
    cycles++;
    memory[address] = value;
  }

  @Override
  public void idle() {
    cycles++;
  }

  @Override
  public void stop() {
    stopped = true;
  }

  @Override
  public boolean isStopped() {
    return stopped;
  }
}
