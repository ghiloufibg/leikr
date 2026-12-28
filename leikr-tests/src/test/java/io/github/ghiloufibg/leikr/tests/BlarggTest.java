package io.github.ghiloufibg.leikr.tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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

  @ParameterizedTest
  @Tag("full")
  @ValueSource(
      strings = {
        "01-registers",
        "02-len ctr",
        "03-trigger",
        "04-sweep",
        "05-sweep details",
        "06-overflow on trigger",
        "07-len sweep period sync",
        "08-len ctr during power",
        "09-wave read while on",
        "10-wave trigger while on",
        "11-regs after power",
        "12-wave write while on"
      })
  void dmgSoundPasses(final String test) {
    final Harness harness =
        new Harness(TestAssets.rom("blargg/dmg_sound/rom_singles/" + test + ".gb"));
    assertThat(harness.memoryResult(60)).contains("Passed");
  }

  @Test
  @Tag("full")
  void mem_timing_2_passes() {
    final Harness harness = new Harness(TestAssets.rom("blargg/mem_timing-2/mem_timing.gb"));
    assertThat(harness.memoryResult(10)).contains("Passed");
  }
}
