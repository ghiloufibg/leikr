package io.github.ghiloufibg.leikr.cpu;

/** Arithmetic, logic and bit operations together with the flags they set. */
final class Alu {

  private final Registers registers;

  Alu(final Registers registers) {
    this.registers = registers;
  }

  /** Runs one of the eight accumulator operations, numbered as encoded in opcode bits 3 to 5. */
  void accumulate(final int operation, final int operand) {
    switch (operation) {
      case 0 -> add(operand, 0);
      case 1 -> add(operand, registers.carryBit());
      case 2 -> registers.setA(subtract(operand, 0));
      case 3 -> registers.setA(subtract(operand, registers.carryBit()));
      case 4 -> logic(registers.a() & operand, true);
      case 5 -> logic(registers.a() ^ operand, false);
      case 6 -> logic(registers.a() | operand, false);
      default -> subtract(operand, 0);
    }
  }

  private void add(final int operand, final int carry) {
    final int a = registers.a();
    final int result = a + operand + carry;
    // Half-carry is the carry out of bit 3: add only the low nibbles and see whether they overflow.
    final boolean halfCarry = (a & 0xF) + (operand & 0xF) + carry > 0xF;
    registers.setA(result);
    registers.setFlags(registers.a() == 0, false, halfCarry, result > 0xFF);
  }

  private int subtract(final int operand, final int carry) {
    final int a = registers.a();
    final int result = a - operand - carry;
    // Here half-carry is a borrow from bit 4: the low nibble alone goes below zero.
    final boolean halfBorrow = (a & 0xF) - (operand & 0xF) - carry < 0;
    registers.setFlags((result & 0xFF) == 0, true, halfBorrow, result < 0);
    return result;
  }

  private void logic(final int result, final boolean halfCarry) {
    registers.setA(result);
    registers.setFlags(result == 0, false, halfCarry, false);
  }

  int increment(final int value) {
    final int result = value + 1 & 0xFF;
    registers.setFlags(result == 0, false, (result & 0xF) == 0, registers.isSet(Registers.CARRY));
    return result;
  }

  int decrement(final int value) {
    final int result = value - 1 & 0xFF;
    registers.setFlags(result == 0, true, (result & 0xF) == 0xF, registers.isSet(Registers.CARRY));
    return result;
  }

  void addToHl(final int operand) {
    final int hl = registers.hl();
    final int result = hl + operand;
    // 16-bit addition runs as two 8-bit additions, so half-carry reports the carry out of bit 11.
    final boolean halfCarry = (hl & 0xFFF) + (operand & 0xFFF) > 0xFFF;
    registers.setHl(result);
    registers.setFlags(registers.isSet(Registers.ZERO), false, halfCarry, result > 0xFFFF);
  }

  int addToSp(final int signedOffset) {
    final int sp = registers.sp();
    final int low = signedOffset & 0xFF;
    // Both flags come from the unsigned addition of the low bytes, even for negative offsets.
    registers.setFlags(false, false, (sp & 0xF) + (low & 0xF) > 0xF, (sp & 0xFF) + low > 0xFF);
    return sp + signedOffset;
  }

  /**
   * Turns the result of a binary addition or subtraction into packed decimal by adding or removing
   * 6 in each nibble that went past 9, as recorded by the flags of the previous operation.
   */
  void decimalAdjust() {
    final boolean subtracted = registers.isSet(Registers.SUBTRACT);
    final int a = registers.a();
    int correction = 0;
    boolean carry = registers.isSet(Registers.CARRY);
    if (registers.isSet(Registers.HALF_CARRY) || !subtracted && (a & 0xF) > 9) {
      correction |= 0x06;
    }
    if (carry || !subtracted && a > 0x99) {
      correction |= 0x60;
      carry = true;
    }
    registers.setA(subtracted ? a - correction : a + correction);
    registers.setFlags(registers.a() == 0, subtracted, false, carry);
  }

  void complement() {
    registers.setA(~registers.a());
    registers.setFlags(
        registers.isSet(Registers.ZERO), true, true, registers.isSet(Registers.CARRY));
  }

  void setCarry(final boolean carry) {
    registers.setFlags(registers.isSet(Registers.ZERO), false, false, carry);
  }

  /** Runs one of the eight shift operations, numbered as encoded in CB opcode bits 3 to 5. */
  int shift(final int operation, final int value) {
    final int carryIn = registers.carryBit();
    return switch (operation) {
      case 0 -> shifted(value << 1 | value >> 7, value >> 7);
      case 1 -> shifted(value >> 1 | value << 7, value & 1);
      case 2 -> shifted(value << 1 | carryIn, value >> 7);
      case 3 -> shifted(value >> 1 | carryIn << 7, value & 1);
      case 4 -> shifted(value << 1, value >> 7);
      case 5 -> shifted(value >> 1 | value & 0x80, value & 1);
      case 6 -> shifted(value << 4 | value >> 4, 0);
      default -> shifted(value >> 1, value & 1);
    };
  }

  private int shifted(final int result, final int carryOut) {
    final int value = result & 0xFF;
    registers.setFlags(value == 0, false, false, carryOut != 0);
    return value;
  }

  /** The one-byte accumulator rotations always clear the zero flag, unlike their CB versions. */
  void rotateAccumulator(final int operation) {
    registers.setA(shift(operation, registers.a()));
    registers.setFlags(false, false, false, registers.isSet(Registers.CARRY));
  }

  void testBit(final int bit, final int value) {
    registers.setFlags((value >> bit & 1) == 0, false, true, registers.isSet(Registers.CARRY));
  }
}
