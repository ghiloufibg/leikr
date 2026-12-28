package io.github.ghiloufibg.leikr.cpu;

import io.github.ghiloufibg.leikr.core.CpuBus;
import io.github.ghiloufibg.leikr.core.Interrupts;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/**
 * The Sharp SM83.
 *
 * <p>Opcodes are decoded from their bit fields: bits 6-7 select a block, bits 3-5 and 0-2 select
 * operands. Besides being compact, this keeps every method small enough for the JIT compiler, which
 * refuses to compile one giant 256-case switch.
 */
public final class Cpu implements Stateful {

  private static final int MEMORY_OPERAND = 6;
  private static final int HIGH_PAGE = 0xFF00;
  private static final int FIRST_INTERRUPT_VECTOR = 0x40;

  private final CpuBus bus;
  private final Interrupts interrupts;
  private final Registers registers = new Registers();
  private final Alu alu = new Alu(registers);

  private boolean interruptsEnabled;
  private boolean interruptEnableScheduled;
  private boolean halted;
  private boolean repeatNextFetch;
  private boolean lockedUp;

  public Cpu(final CpuBus bus, final Interrupts interrupts) {
    this.bus = bus;
    this.interrupts = interrupts;
  }

  public Registers registers() {
    return registers;
  }

  public boolean interruptsEnabled() {
    return interruptsEnabled;
  }

  public void setInterruptsEnabled(final boolean enabled) {
    interruptsEnabled = enabled;
    interruptEnableScheduled = false;
  }

  public boolean isInterruptEnableScheduled() {
    return interruptEnableScheduled;
  }

  public boolean isHalted() {
    return halted;
  }

  /** True after an invalid opcode: the real CPU freezes until power-off. */
  public boolean isLockedUp() {
    return lockedUp;
  }

  /** Runs one instruction, one interrupt dispatch, or one idle machine cycle while sleeping. */
  public void step() {
    if (lockedUp || bus.isStopped()) {
      bus.idle();
      return;
    }
    // EI takes effect only after the instruction that follows it.
    final boolean enableAfterwards = interruptEnableScheduled;
    final int opcode = bus.read(registers.pc());
    if (halted) {
      // A sleeping CPU keeps fetching the next opcode until an interrupt is pending.
      if (interrupts.pending() == 0) {
        return;
      }
      halted = false;
    }
    // Interrupts are sampled while the next opcode is being fetched, which discards that opcode.
    if (interruptsEnabled && interrupts.pending() != 0) {
      dispatchInterrupt();
      return;
    }
    advancePastOpcode();
    execute(opcode);
    if (enableAfterwards && interruptEnableScheduled) {
      interruptsEnabled = true;
      interruptEnableScheduled = false;
    }
  }

  /** Runs the four cycles that follow the discarded opcode fetch. */
  private void dispatchInterrupt() {
    interruptsEnabled = false;
    bus.idle();
    pushByte(registers.pc() >> 8);
    // The vector is chosen after the first push: if that push overwrites IE and nothing is pending
    // any more, the CPU jumps to 0x0000 instead.
    final int pending = interrupts.pending();
    pushByte(registers.pc());
    bus.idle();
    if (pending == 0) {
      registers.setPc(0);
      return;
    }
    final int number = Integer.numberOfTrailingZeros(pending);
    interrupts.acknowledge(1 << number);
    registers.setPc(FIRST_INTERRUPT_VECTOR + 8 * number);
  }

  private void advancePastOpcode() {
    if (repeatNextFetch) {
      repeatNextFetch = false;
    } else {
      registers.setPc(registers.pc() + 1);
    }
  }

  private int fetchByte() {
    final int value = bus.read(registers.pc());
    registers.setPc(registers.pc() + 1);
    return value;
  }

  private int fetchWord() {
    final int low = fetchByte();
    return fetchByte() << 8 | low;
  }

  private void execute(final int opcode) {
    switch (opcode >> 6) {
      case 0 -> executeLowBlock(opcode);
      case 1 -> executeLoad(opcode);
      case 2 -> alu.accumulate(opcode >> 3 & 7, readOperand(opcode & 7));
      default -> executeHighBlock(opcode);
    }
  }

  private void executeLoad(final int opcode) {
    if (opcode == 0x76) {
      halt();
    } else {
      writeOperand(opcode >> 3 & 7, readOperand(opcode & 7));
    }
  }

  private void halt() {
    if (interruptsEnabled || interrupts.pending() == 0) {
      halted = true;
    } else if (interruptEnableScheduled) {
      // EI directly before HALT: the interrupt is taken now and returns to the HALT itself.
      registers.setPc(registers.pc() - 1);
    } else {
      // The HALT bug: the CPU does not sleep and reads the next opcode without advancing PC.
      repeatNextFetch = true;
    }
  }

  private void executeLowBlock(final int opcode) {
    final int field = opcode >> 3 & 7;
    switch (opcode & 7) {
      case 0 -> executeRelativeJump(opcode, field);
      case 1 -> executeWordLoadOrAdd(opcode);
      case 2 -> executeIndirectLoad(opcode);
      case 3 -> {
        final int pair = opcode >> 4 & 3;
        writePair(pair, readPair(pair) + ((opcode & 8) == 0 ? 1 : -1));
        bus.idle();
      }
      case 4 -> writeOperand(field, alu.increment(readOperand(field)));
      case 5 -> writeOperand(field, alu.decrement(readOperand(field)));
      case 6 -> writeOperand(field, fetchByte());
      default -> executeAccumulatorOperation(field);
    }
  }

  private void executeRelativeJump(final int opcode, final int field) {
    switch (field) {
      case 0 -> {}
      case 1 -> storeStackPointer();
      case 2 -> bus.stop();
      case 3 -> jumpRelative(true);
      default -> jumpRelative(isConditionMet(opcode));
    }
  }

  private void storeStackPointer() {
    final int address = fetchWord();
    bus.write(address, registers.sp() & 0xFF);
    bus.write(address + 1 & 0xFFFF, registers.sp() >> 8);
  }

  private void jumpRelative(final boolean taken) {
    final int offset = (byte) fetchByte();
    if (taken) {
      bus.idle();
      registers.setPc(registers.pc() + offset);
    }
  }

  private void executeWordLoadOrAdd(final int opcode) {
    final int pair = opcode >> 4 & 3;
    if ((opcode & 8) == 0) {
      writePair(pair, fetchWord());
    } else {
      bus.idle();
      alu.addToHl(readPair(pair));
    }
  }

  private void executeIndirectLoad(final int opcode) {
    final int address = indirectAddress(opcode >> 4 & 3);
    if ((opcode & 8) == 0) {
      bus.write(address, registers.a());
    } else {
      registers.setA(bus.read(address));
    }
  }

  private int indirectAddress(final int mode) {
    final int hl = registers.hl();
    return switch (mode) {
      case 0 -> registers.bc();
      case 1 -> registers.de();
      case 2 -> {
        registers.setHl(hl + 1);
        yield hl;
      }
      default -> {
        registers.setHl(hl - 1);
        yield hl;
      }
    };
  }

  private void executeAccumulatorOperation(final int operation) {
    switch (operation) {
      case 4 -> alu.decimalAdjust();
      case 5 -> alu.complement();
      case 6 -> alu.setCarry(true);
      case 7 -> alu.setCarry(!registers.isSet(Registers.CARRY));
      default -> alu.rotateAccumulator(operation);
    }
  }

  private void executeHighBlock(final int opcode) {
    final int field = opcode >> 3 & 7;
    switch (opcode & 7) {
      case 0 -> executeReturnOrHighLoad(opcode, field);
      case 1 -> executePopOrReturn(opcode);
      case 2 -> executeJumpOrAbsoluteLoad(opcode, field);
      case 3 -> executeControl(field);
      case 4 -> {
        if (field < 4) {
          call(isConditionMet(opcode));
        } else {
          lockedUp = true;
        }
      }
      case 5 -> executePushOrCall(opcode);
      case 6 -> alu.accumulate(field, fetchByte());
      default -> {
        bus.idle();
        push(registers.pc());
        registers.setPc(opcode & 0x38);
      }
    }
  }

  private void executeReturnOrHighLoad(final int opcode, final int field) {
    switch (field) {
      case 4 -> bus.write(HIGH_PAGE | fetchByte(), registers.a());
      case 5 -> {
        final int offset = (byte) fetchByte();
        bus.idle();
        bus.idle();
        registers.setSp(alu.addToSp(offset));
      }
      case 6 -> registers.setA(bus.read(HIGH_PAGE | fetchByte()));
      case 7 -> {
        final int offset = (byte) fetchByte();
        bus.idle();
        registers.setHl(alu.addToSp(offset));
      }
      default -> {
        bus.idle();
        if (isConditionMet(opcode)) {
          returnFromCall();
        }
      }
    }
  }

  private void executePopOrReturn(final int opcode) {
    switch (opcode) {
      case 0xC9 -> returnFromCall();
      case 0xD9 -> {
        returnFromCall();
        setInterruptsEnabled(true);
      }
      case 0xE9 -> registers.setPc(registers.hl());
      case 0xF9 -> {
        bus.idle();
        registers.setSp(registers.hl());
      }
      default -> writeStackPair(opcode >> 4 & 3, pop());
    }
  }

  private void executeJumpOrAbsoluteLoad(final int opcode, final int field) {
    switch (field) {
      case 4 -> bus.write(HIGH_PAGE | registers.c(), registers.a());
      case 5 -> bus.write(fetchWord(), registers.a());
      case 6 -> registers.setA(bus.read(HIGH_PAGE | registers.c()));
      case 7 -> registers.setA(bus.read(fetchWord()));
      default -> jump(isConditionMet(opcode));
    }
  }

  private void executeControl(final int field) {
    switch (field) {
      case 0 -> jump(true);
      case 1 -> executePrefixed(fetchByte());
      case 6 -> setInterruptsEnabled(false);
      case 7 -> interruptEnableScheduled = !interruptsEnabled;
      default -> lockedUp = true;
    }
  }

  private void executePushOrCall(final int opcode) {
    if ((opcode & 8) == 0) {
      bus.idle();
      push(readStackPair(opcode >> 4 & 3));
    } else if (opcode == 0xCD) {
      call(true);
    } else {
      lockedUp = true;
    }
  }

  private void executePrefixed(final int opcode) {
    final int operand = opcode & 7;
    final int field = opcode >> 3 & 7;
    final int value = readOperand(operand);
    switch (opcode >> 6) {
      case 0 -> writeOperand(operand, alu.shift(field, value));
      case 1 -> alu.testBit(field, value);
      case 2 -> writeOperand(operand, value & ~(1 << field));
      default -> writeOperand(operand, value | 1 << field);
    }
  }

  private void jump(final boolean taken) {
    final int address = fetchWord();
    if (taken) {
      bus.idle();
      registers.setPc(address);
    }
  }

  private void call(final boolean taken) {
    final int address = fetchWord();
    if (taken) {
      bus.idle();
      push(registers.pc());
      registers.setPc(address);
    }
  }

  private void returnFromCall() {
    final int address = pop();
    bus.idle();
    registers.setPc(address);
  }

  private void push(final int value) {
    pushByte(value >> 8);
    pushByte(value);
  }

  private void pushByte(final int value) {
    registers.setSp(registers.sp() - 1);
    bus.write(registers.sp(), value & 0xFF);
  }

  private int pop() {
    final int low = popByte();
    return popByte() << 8 | low;
  }

  private int popByte() {
    final int value = bus.read(registers.sp());
    registers.setSp(registers.sp() + 1);
    return value;
  }

  private boolean isConditionMet(final int opcode) {
    return switch (opcode >> 3 & 3) {
      case 0 -> !registers.isSet(Registers.ZERO);
      case 1 -> registers.isSet(Registers.ZERO);
      case 2 -> !registers.isSet(Registers.CARRY);
      default -> registers.isSet(Registers.CARRY);
    };
  }

  private int readOperand(final int operand) {
    return switch (operand) {
      case 0 -> registers.b();
      case 1 -> registers.c();
      case 2 -> registers.d();
      case 3 -> registers.e();
      case 4 -> registers.h();
      case 5 -> registers.l();
      case MEMORY_OPERAND -> bus.read(registers.hl());
      default -> registers.a();
    };
  }

  private void writeOperand(final int operand, final int value) {
    switch (operand) {
      case 0 -> registers.setB(value);
      case 1 -> registers.setC(value);
      case 2 -> registers.setD(value);
      case 3 -> registers.setE(value);
      case 4 -> registers.setH(value);
      case 5 -> registers.setL(value);
      case MEMORY_OPERAND -> bus.write(registers.hl(), value);
      default -> registers.setA(value);
    }
  }

  private int readPair(final int pair) {
    return switch (pair) {
      case 0 -> registers.bc();
      case 1 -> registers.de();
      case 2 -> registers.hl();
      default -> registers.sp();
    };
  }

  private void writePair(final int pair, final int value) {
    switch (pair) {
      case 0 -> registers.setBc(value);
      case 1 -> registers.setDe(value);
      case 2 -> registers.setHl(value);
      default -> registers.setSp(value);
    }
  }

  private int readStackPair(final int pair) {
    return pair == 3 ? registers.af() : readPair(pair);
  }

  private void writeStackPair(final int pair, final int value) {
    if (pair == 3) {
      registers.setAf(value);
    } else {
      writePair(pair, value);
    }
  }

  @Override
  public void saveState(final StateWriter out) {
    registers.saveState(out);
    out.putBoolean(interruptsEnabled);
    out.putBoolean(interruptEnableScheduled);
    out.putBoolean(halted);
    out.putBoolean(repeatNextFetch);
    out.putBoolean(lockedUp);
  }

  @Override
  public void loadState(final StateReader in) {
    registers.loadState(in);
    interruptsEnabled = in.getBoolean();
    interruptEnableScheduled = in.getBoolean();
    halted = in.getBoolean();
    repeatNextFetch = in.getBoolean();
    lockedUp = in.getBoolean();
  }
}
