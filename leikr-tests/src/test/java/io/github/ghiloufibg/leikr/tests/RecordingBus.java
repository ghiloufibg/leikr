package io.github.ghiloufibg.leikr.tests;

import io.github.ghiloufibg.leikr.core.CpuBus;
import io.github.ghiloufibg.leikr.tests.InstructionVector.BusCycle;
import io.github.ghiloufibg.leikr.tests.InstructionVector.Kind;
import java.util.ArrayList;
import java.util.List;

/** 64 KiB of flat memory that records what the CPU does in each cycle. */
final class RecordingBus implements CpuBus {

  final int[] memory = new int[0x10000];
  final List<BusCycle> cycles = new ArrayList<>();
  private boolean stopped;

  @Override
  public int read(final int address) {
    cycles.add(new BusCycle(Kind.READ, address, memory[address]));
    return memory[address];
  }

  @Override
  public void write(final int address, final int value) {
    cycles.add(new BusCycle(Kind.WRITE, address, value));
    memory[address] = value;
  }

  @Override
  public void idle() {
    cycles.add(BusCycle.IDLE);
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
