package io.github.ghiloufibg.leikr.debugger;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DisassemblerTest {

  private static Disassembler over(final int... program) {
    return new Disassembler(address -> address < program.length ? program[address] : 0);
  }

  private static int[] parse(final String hex) {
    return java.util.Arrays.stream(hex.split(" "))
        .mapToInt(text -> Integer.parseInt(text, 16))
        .toArray();
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          00       | 1 | NOP
          01 34 12 | 3 | LD BC,$1234
          08 00 C0 | 3 | LD ($C000),SP
          18 FE    | 2 | JR $0000
          20 05    | 2 | JR NZ,$0007
          2A       | 1 | LD A,(HL+)
          36 42    | 2 | LD (HL),$42
          76       | 1 | HALT
          7E       | 1 | LD A,(HL)
          9F       | 1 | SBC A,A
          C3 50 01 | 3 | JP $0150
          CB 7C    | 2 | BIT 7,H
          CB 37    | 2 | SWAP A
          CD 00 40 | 3 | CALL $4000
          D3       | 1 | DB $D3
          E0 40    | 2 | LDH ($40),A
          E8 FE    | 2 | ADD SP,-2
          EA 00 D0 | 3 | LD ($D000),A
          F1       | 1 | POP AF
          F8 05    | 2 | LD HL,SP+5
          FE 90    | 2 | CP $90
          FF       | 1 | RST $38
          """)
  void decodesInstructions(final String bytes, final int length, final String text) {
    assertThat(over(parse(bytes)).decode(0)).isEqualTo(new Instruction(0, length, text));
  }

  @Test
  void consecutive_instructions_follow_each_other() {
    assertThat(over(0x3E, 0x01, 0xEA, 0x00, 0xC0, 0x00).disassemble(0, 3))
        .extracting(Instruction::address)
        .containsExactly(0, 2, 5);
  }

  @Test
  void every_opcode_can_be_decoded() {
    for (int opcode = 0; opcode < 0x100; opcode++) {
      assertThat(over(opcode, opcode, opcode).decode(0).text()).isNotBlank();
      assertThat(over(0xCB, opcode).decode(0).text()).isNotBlank();
    }
  }
}
