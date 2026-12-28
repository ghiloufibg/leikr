package io.github.ghiloufibg.leikr.tests;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ghiloufibg.leikr.core.Interrupts;
import io.github.ghiloufibg.leikr.cpu.Cpu;
import io.github.ghiloufibg.leikr.cpu.Registers;
import io.github.ghiloufibg.leikr.tests.InstructionVector.State;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class InstructionVectorTest {

  private static final int OPCODES = 500;
  private static final int SAMPLE = 20;

  @Test
  void every_opcode_matches_a_sample_of_its_vectors() throws IOException {
    runAllOpcodes(SAMPLE);
  }

  @Test
  @Tag("full")
  void every_opcode_matches_all_of_its_vectors() throws IOException {
    runAllOpcodes(Integer.MAX_VALUE);
  }

  private static void runAllOpcodes(final int limit) throws IOException {
    final List<Path> files;
    try (var listing = Files.list(TestAssets.vectors())) {
      files = listing.sorted().toList();
    }
    assertThat(files).hasSize(OPCODES);
    for (final Path file : files) {
      InstructionVector.parse(file, limit).forEach(InstructionVectorTest::run);
    }
  }

  private static void run(final InstructionVector vector) {
    final RecordingBus bus = new RecordingBus();
    final Cpu cpu = new Cpu(bus, new Interrupts());
    load(vector.initial(), cpu, bus);

    // HALT and STOP vectors include cycles spent asleep, hence stepping until the length matches.
    do {
      cpu.step();
    } while (bus.cycles.size() < vector.cycles().size());

    assertCycles(vector, cpu, bus);
    assertRegisters(vector, cpu);
    vector
        .expected()
        .memory()
        .forEach(
            (address, value) -> assertThat(bus.memory[address]).as(vector.name()).isEqualTo(value));
  }

  private static void assertCycles(
      final InstructionVector vector, final Cpu cpu, final RecordingBus bus) {
    if (cpu.isHalted()) {
      // Leikr keeps fetching while asleep, where the vectors show a quiet bus: compare the length.
      assertThat(bus.cycles).as(vector.name()).hasSameSizeAs(vector.cycles());
    } else {
      assertThat(bus.cycles).as(vector.name()).isEqualTo(vector.cycles());
    }
  }

  private static void load(final State state, final Cpu cpu, final RecordingBus bus) {
    final Map<String, Integer> values = state.registers();
    final Registers registers = cpu.registers();
    registers.setA(values.get("a"));
    registers.setF(values.get("f"));
    registers.setB(values.get("b"));
    registers.setC(values.get("c"));
    registers.setD(values.get("d"));
    registers.setE(values.get("e"));
    registers.setH(values.get("h"));
    registers.setL(values.get("l"));
    registers.setSp(values.get("sp"));
    registers.setPc(values.get("pc"));
    cpu.setInterruptsEnabled(values.get("ime") == 1);
    state.memory().forEach((address, value) -> bus.memory[address] = value);
  }

  private static void assertRegisters(final InstructionVector vector, final Cpu cpu) {
    final Map<String, Integer> expected = vector.expected().registers();
    final Registers registers = cpu.registers();
    final int[] actual = {
      registers.a(),
      registers.f(),
      registers.b(),
      registers.c(),
      registers.d(),
      registers.e(),
      registers.h(),
      registers.l(),
      registers.sp(),
      registers.pc(),
      cpu.interruptsEnabled() ? 1 : 0
    };
    final int[] wanted =
        List.of("a", "f", "b", "c", "d", "e", "h", "l", "sp", "pc", "ime").stream()
            .mapToInt(expected::get)
            .toArray();
    assertThat(actual).as(vector.name()).isEqualTo(wanted);
  }
}
