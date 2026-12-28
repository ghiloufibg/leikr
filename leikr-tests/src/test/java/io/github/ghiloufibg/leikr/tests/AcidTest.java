package io.github.ghiloufibg.leikr.tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AcidTest {

  @Test
  void dmg_acid2_matches_the_reference_image() {
    final Harness harness = new Harness(TestAssets.rom("dmg-acid2/dmg-acid2.gb"));
    assertThat(harness.runToBreakpoint(10)).isTrue();
    harness.runFrames(2);
    assertThat(
            Screenshot.differingPixels(
                harness.gameBoy().ppu().frame(), TestAssets.rom("dmg-acid2/dmg-acid2-dmg.png")))
        .isZero();
  }
}
