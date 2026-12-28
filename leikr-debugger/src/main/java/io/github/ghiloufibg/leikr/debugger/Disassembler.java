package io.github.ghiloufibg.leikr.debugger;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** Turns machine code into text, decoding the same opcode bit fields as the CPU. */
public final class Disassembler {

  private static final String[] OPERANDS = {"B", "C", "D", "E", "H", "L", "(HL)", "A"};
  private static final String[] PAIRS = {"BC", "DE", "HL", "SP"};
  private static final String[] STACK_PAIRS = {"BC", "DE", "HL", "AF"};
  private static final String[] INDIRECT = {"(BC)", "(DE)", "(HL+)", "(HL-)"};
  private static final String[] CONDITIONS = {"NZ", "Z", "NC", "C"};
  private static final String[] ARITHMETIC = {
    "ADD A,", "ADC A,", "SUB ", "SBC A,", "AND ", "XOR ", "OR ", "CP "
  };
  private static final String[] ACCUMULATOR = {
    "RLCA", "RRCA", "RLA", "RRA", "DAA", "CPL", "SCF", "CCF"
  };
  private static final String[] SHIFTS = {"RLC", "RRC", "RL", "RR", "SLA", "SRA", "SWAP", "SRL"};
  private static final String[] BIT_OPERATIONS = {"", "BIT", "RES", "SET"};

  private static final int ADDRESS_MASK = 0xFFFF;

  private final IntUnaryOperator memory;

  public Disassembler(final IntUnaryOperator memory) {
    this.memory = memory;
  }

  public List<Instruction> disassemble(final int start, final int count) {
    final List<Instruction> instructions = new ArrayList<>(count);
    int address = start;
    for (int i = 0; i < count; i++) {
      final Instruction instruction = decode(address);
      instructions.add(instruction);
      address = address + instruction.length() & ADDRESS_MASK;
    }
    return List.copyOf(instructions);
  }

  public Instruction decode(final int address) {
    final int opcode = byteAt(address);
    return switch (opcode >> 6) {
      case 0 -> decodeLowBlock(address, opcode);
      case 1 ->
          simple(
              address,
              opcode == 0x76
                  ? "HALT"
                  : "LD " + OPERANDS[opcode >> 3 & 7] + "," + OPERANDS[opcode & 7]);
      case 2 -> simple(address, ARITHMETIC[opcode >> 3 & 7] + OPERANDS[opcode & 7]);
      default -> decodeHighBlock(address, opcode);
    };
  }

  private Instruction decodeLowBlock(final int address, final int opcode) {
    final int field = opcode >> 3 & 7;
    final int pair = opcode >> 4 & 3;
    final boolean second = (opcode & 8) != 0;
    return switch (opcode & 7) {
      case 0 -> decodeRelativeJump(address, field);
      case 1 ->
          second
              ? simple(address, "ADD HL," + PAIRS[pair])
              : withWord(address, "LD " + PAIRS[pair] + ",%s");
      case 2 -> simple(address, second ? "LD A," + INDIRECT[pair] : "LD " + INDIRECT[pair] + ",A");
      case 3 -> simple(address, (second ? "DEC " : "INC ") + PAIRS[pair]);
      case 4 -> simple(address, "INC " + OPERANDS[field]);
      case 5 -> simple(address, "DEC " + OPERANDS[field]);
      case 6 -> withByte(address, "LD " + OPERANDS[field] + ",%s");
      default -> simple(address, ACCUMULATOR[field]);
    };
  }

  private Instruction decodeRelativeJump(final int address, final int field) {
    return switch (field) {
      case 0 -> simple(address, "NOP");
      case 1 -> withWord(address, "LD (%s),SP");
      case 2 -> simple(address, "STOP");
      default -> {
        final int target = address + 2 + (byte) byteAt(address + 1) & ADDRESS_MASK;
        final String condition = field == 3 ? "" : CONDITIONS[field & 3] + ",";
        yield new Instruction(address, 2, "JR " + condition + word(target));
      }
    };
  }

  private Instruction decodeHighBlock(final int address, final int opcode) {
    final int field = opcode >> 3 & 7;
    return switch (opcode & 7) {
      case 0 -> decodeReturnOrHighLoad(address, field);
      case 1 -> decodePopOrReturn(address, opcode);
      case 2 -> decodeJumpOrAbsoluteLoad(address, field);
      case 3 -> decodeControl(address, opcode, field);
      case 4 ->
          field < 4
              ? withWord(address, "CALL " + CONDITIONS[field] + ",%s")
              : invalid(address, opcode);
      case 5 -> {
        if ((opcode & 8) == 0) {
          yield simple(address, "PUSH " + STACK_PAIRS[opcode >> 4 & 3]);
        }
        yield opcode == 0xCD ? withWord(address, "CALL %s") : invalid(address, opcode);
      }
      case 6 -> withByte(address, ARITHMETIC[field] + "%s");
      default -> simple(address, "RST $%02X".formatted(opcode & 0x38));
    };
  }

  private Instruction decodeReturnOrHighLoad(final int address, final int field) {
    return switch (field) {
      case 4 -> withByte(address, "LDH (%s),A");
      case 5 -> new Instruction(address, 2, "ADD SP," + (byte) byteAt(address + 1));
      case 6 -> withByte(address, "LDH A,(%s)");
      case 7 -> new Instruction(address, 2, "LD HL,SP%+d".formatted((byte) byteAt(address + 1)));
      default -> simple(address, "RET " + CONDITIONS[field]);
    };
  }

  private Instruction decodePopOrReturn(final int address, final int opcode) {
    return simple(
        address,
        switch (opcode) {
          case 0xC9 -> "RET";
          case 0xD9 -> "RETI";
          case 0xE9 -> "JP HL";
          case 0xF9 -> "LD SP,HL";
          default -> "POP " + STACK_PAIRS[opcode >> 4 & 3];
        });
  }

  private Instruction decodeJumpOrAbsoluteLoad(final int address, final int field) {
    return switch (field) {
      case 4 -> simple(address, "LDH (C),A");
      case 5 -> withWord(address, "LD (%s),A");
      case 6 -> simple(address, "LDH A,(C)");
      case 7 -> withWord(address, "LD A,(%s)");
      default -> withWord(address, "JP " + CONDITIONS[field] + ",%s");
    };
  }

  private Instruction decodeControl(final int address, final int opcode, final int field) {
    return switch (field) {
      case 0 -> withWord(address, "JP %s");
      case 1 -> decodePrefixed(address, byteAt(address + 1));
      case 6 -> simple(address, "DI");
      case 7 -> simple(address, "EI");
      default -> invalid(address, opcode);
    };
  }

  private static Instruction decodePrefixed(final int address, final int opcode) {
    final int field = opcode >> 3 & 7;
    final String operand = OPERANDS[opcode & 7];
    final int block = opcode >> 6;
    final String text =
        block == 0
            ? SHIFTS[field] + " " + operand
            : BIT_OPERATIONS[block] + " " + field + "," + operand;
    return new Instruction(address, 2, text);
  }

  private static Instruction simple(final int address, final String text) {
    return new Instruction(address, 1, text);
  }

  private static Instruction invalid(final int address, final int opcode) {
    return simple(address, "DB $%02X".formatted(opcode));
  }

  private Instruction withByte(final int address, final String format) {
    return new Instruction(address, 2, format.formatted("$%02X".formatted(byteAt(address + 1))));
  }

  private Instruction withWord(final int address, final String format) {
    final int value = byteAt(address + 2) << 8 | byteAt(address + 1);
    return new Instruction(address, 3, format.formatted(word(value)));
  }

  private static String word(final int value) {
    return "$%04X".formatted(value);
  }

  private int byteAt(final int address) {
    return memory.applyAsInt(address & ADDRESS_MASK);
  }
}
