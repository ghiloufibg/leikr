package io.github.ghiloufibg.leikr.debugger;

public sealed interface DebuggerCommand {

  record Pause() implements DebuggerCommand {}

  record Resume() implements DebuggerCommand {}

  record StepInstruction() implements DebuggerCommand {}

  record StepFrame() implements DebuggerCommand {}

  record AddBreakpoint(int address) implements DebuggerCommand {

    public AddBreakpoint {
      requireAddress(address);
    }
  }

  record RemoveBreakpoint(int address) implements DebuggerCommand {

    public RemoveBreakpoint {
      requireAddress(address);
    }
  }

  private static void requireAddress(final int address) {
    if (address < 0 || address > 0xFFFF) {
      throw new IllegalArgumentException("Not a 16-bit address: " + address);
    }
  }
}
