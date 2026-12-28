package io.github.ghiloufibg.leikr.system;

import io.github.ghiloufibg.leikr.apu.Apu;
import io.github.ghiloufibg.leikr.bus.MemoryBus;
import io.github.ghiloufibg.leikr.cartridge.Cartridge;
import io.github.ghiloufibg.leikr.core.CpuBus;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;
import io.github.ghiloufibg.leikr.core.Timing;
import io.github.ghiloufibg.leikr.ppu.Ppu;

/**
 * Keeps the machine in step with the CPU: every bus cycle first advances all other hardware by one
 * machine cycle and then performs the access.
 */
final class SystemBus implements CpuBus, Stateful {

  private final MemoryBus memory;
  private final Cartridge cartridge;
  private final Ppu ppu;
  private final Apu apu;
  private final Timer timer;
  private final ObjectDma dma;
  private final Joypad joypad;

  private long clock;
  private boolean stopped;

  SystemBus(
      final MemoryBus memory,
      final Cartridge cartridge,
      final Ppu ppu,
      final Apu apu,
      final Timer timer,
      final ObjectDma dma,
      final Joypad joypad) {
    this.memory = memory;
    this.cartridge = cartridge;
    this.ppu = ppu;
    this.apu = apu;
    this.timer = timer;
    this.dma = dma;
    this.joypad = joypad;
  }

  long clock() {
    return clock;
  }

  private void advance() {
    clock += Timing.CLOCKS_PER_MACHINE_CYCLE;
    if (!stopped) {
      timer.advanceMachineCycle();
    }
    dma.advanceMachineCycle();
    ppu.advance(Timing.CLOCKS_PER_MACHINE_CYCLE);
    apu.advanceMachineCycle();
    cartridge.advance(Timing.CLOCKS_PER_MACHINE_CYCLE);
  }

  @Override
  public int read(final int address) {
    advance();
    return dma.blocks(address) ? dma.blockedValue(address) : memory.read(address);
  }

  @Override
  public void write(final int address, final int value) {
    advance();
    if (!dma.blocks(address)) {
      memory.write(address, value);
    }
  }

  @Override
  public void idle() {
    advance();
  }

  @Override
  public void stop() {
    timer.write(Timer.DIVIDER, 0);
    stopped = true;
  }

  @Override
  public boolean isStopped() {
    if (stopped && joypad.isAnyPressed()) {
      stopped = false;
    }
    return stopped;
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putLong(clock);
    out.putBoolean(stopped);
  }

  @Override
  public void loadState(final StateReader in) {
    clock = in.getLong();
    stopped = in.getBoolean();
  }
}
