package io.github.ghiloufibg.leikr.debugger;

import java.util.List;

/** Everything the debugger window shows, copied so that it can leave the emulation thread. */
public record DebuggerSnapshot(
    boolean paused,
    CpuState cpu,
    List<Instruction> code,
    MemoryImage memory,
    List<ObjectEntry> objects,
    List<Integer> breakpoints) {

  public DebuggerSnapshot {
    code = List.copyOf(code);
    objects = List.copyOf(objects);
    breakpoints = List.copyOf(breakpoints);
  }

  public record CpuState(
      int af,
      int bc,
      int de,
      int hl,
      int sp,
      int pc,
      boolean interruptsEnabled,
      boolean halted,
      boolean lockedUp) {

    private static final String FLAG_NAMES = "ZNHC";

    /** The flags in reading order, with a dash for each one that is clear. */
    public String flags() {
      final StringBuilder text = new StringBuilder();
      for (int i = 0; i < FLAG_NAMES.length(); i++) {
        text.append((af >> 7 - i & 1) != 0 ? FLAG_NAMES.charAt(i) : '-');
      }
      return text.toString();
    }
  }

  /** An object (sprite) as stored in object memory, with screen coordinates. */
  public record ObjectEntry(int index, int x, int y, int tile, int attributes) {}
}
