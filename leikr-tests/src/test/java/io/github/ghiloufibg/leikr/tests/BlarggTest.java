package io.github.ghiloufibg.leikr.tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class BlarggTest {

  private static void assertPassesOverSerial(final String rom, final int maxSeconds) {
    final Harness harness = new Harness(TestAssets.rom("blargg/" + rom));
    harness.runUntil(
        () ->
            harness.serialOutput().contains("Passed") || harness.serialOutput().contains("Failed"),
        maxSeconds);
    assertThat(harness.serialOutput()).contains("Passed").doesNotContain("Failed");
  }

  @Test
  @Tag("full")
  void cpu_instrs_passes() {
    assertPassesOverSerial("cpu_instrs/cpu_instrs.gb", 60);
  }

  @Test
  void cpu_instrs_interrupts_passes() {
    assertPassesOverSerial("cpu_instrs/individual/02-interrupts.gb", 5);
  }

  @Test
  void instr_timing_passes() {
    assertPassesOverSerial("instr_timing/instr_timing.gb", 5);
  }

  @Test
  void mem_timing_passes() {
    assertPassesOverSerial("mem_timing/mem_timing.gb", 10);
  }

  @Test
  void halt_bug_matches_the_reference_screen() {
    final Harness harness = new Harness(TestAssets.rom("blargg/halt_bug.gb"));
    harness.runSeconds(3);
    assertThat(
            Screenshot.differingPixels(
                harness.gameBoy().ppu().frame(), TestAssets.rom("blargg/halt_bug-dmg-cgb.png")))
        .isZero();
  }
}
