package io.github.ghiloufibg.leikr.debugger;

import io.github.ghiloufibg.leikr.core.Timing;
import io.github.ghiloufibg.leikr.cpu.Cpu;
import io.github.ghiloufibg.leikr.cpu.Registers;
import io.github.ghiloufibg.leikr.debugger.DebuggerSnapshot.CpuState;
import io.github.ghiloufibg.leikr.debugger.DebuggerSnapshot.ObjectEntry;
import io.github.ghiloufibg.leikr.system.GameBoy;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Controls how a machine runs: freely, up to a breakpoint, or step by step. Belongs to the
 * emulation thread; only the snapshots it creates may be handed to other threads.
 */
public final class Debugger {

  private static final int CODE_LINES = 24;
  private static final int VIDEO_RAM = 0x8000;
  private static final int OBJECT_MEMORY = 0xFE00;
  private static final int OBJECT_SIZE = 4;

  private final GameBoy gameBoy;
  private final BitSet breakpoints = new BitSet();
  private boolean paused;

  public Debugger(final GameBoy gameBoy) {
    this.gameBoy = gameBoy;
  }

  public boolean isPaused() {
    return paused;
  }

  public void execute(final DebuggerCommand command) {
    switch (command) {
      case DebuggerCommand.Pause() -> paused = true;
      case DebuggerCommand.Resume() -> resume();
      case DebuggerCommand.StepInstruction() -> {
        paused = true;
        gameBoy.step();
      }
      case DebuggerCommand.StepFrame() -> {
        resume();
        runFrame();
        paused = true;
      }
      case DebuggerCommand.AddBreakpoint(final int address) -> breakpoints.set(address);
      case DebuggerCommand.RemoveBreakpoint(final int address) -> breakpoints.clear(address);
    }
  }

  /** Leaves the instruction at the current breakpoint behind so that it does not trigger again. */
  private void resume() {
    if (paused) {
      paused = false;
      gameBoy.step();
      pauseAtBreakpoint();
    }
  }

  /** Runs one frame, or less if a breakpoint is reached. Does nothing while paused. */
  public void runFrame() {
    if (paused) {
      return;
    }
    if (breakpoints.isEmpty()) {
      gameBoy.runFrame();
      return;
    }
    final long end = gameBoy.clock() + Timing.CLOCKS_PER_FRAME;
    while (!paused && gameBoy.clock() < end) {
      gameBoy.step();
      pauseAtBreakpoint();
    }
  }

  private void pauseAtBreakpoint() {
    final Cpu cpu = gameBoy.cpu();
    paused |= !cpu.isHalted() && breakpoints.get(cpu.registers().pc());
  }

  public DebuggerSnapshot snapshot() {
    final MemoryImage memory = copyMemory();
    final int pc = gameBoy.cpu().registers().pc();
    return new DebuggerSnapshot(
        paused,
        cpuState(),
        new Disassembler(memory::read).disassemble(pc, CODE_LINES),
        memory,
        objects(memory),
        breakpoints.stream().boxed().toList());
  }

  private CpuState cpuState() {
    final Cpu cpu = gameBoy.cpu();
    final Registers registers = cpu.registers();
    return new CpuState(
        registers.af(),
        registers.bc(),
        registers.de(),
        registers.hl(),
        registers.sp(),
        registers.pc(),
        cpu.interruptsEnabled(),
        cpu.isHalted(),
        cpu.isLockedUp());
  }

  /** Video and object memory are read directly because the CPU's view is locked during drawing. */
  private MemoryImage copyMemory() {
    final byte[] bytes = new byte[MemoryImage.SIZE];
    for (int address = 0; address < bytes.length; address++) {
      bytes[address] = (byte) gameBoy.peek(address);
    }
    final byte[] video = gameBoy.ppu().videoRamCopy();
    System.arraycopy(video, 0, bytes, VIDEO_RAM, video.length);
    final byte[] objects = gameBoy.ppu().objectMemoryCopy();
    System.arraycopy(objects, 0, bytes, OBJECT_MEMORY, objects.length);
    return new MemoryImage(bytes);
  }

  private static List<ObjectEntry> objects(final MemoryImage memory) {
    final List<ObjectEntry> entries = new ArrayList<>();
    for (int index = 0; index < 40; index++) {
      final int address = OBJECT_MEMORY + index * OBJECT_SIZE;
      entries.add(
          new ObjectEntry(
              index,
              memory.read(address + 1) - 8,
              memory.read(address) - 16,
              memory.read(address + 2),
              memory.read(address + 3)));
    }
    return entries;
  }
}
