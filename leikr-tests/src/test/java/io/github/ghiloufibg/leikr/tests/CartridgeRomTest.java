package io.github.ghiloufibg.leikr.tests;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ghiloufibg.leikr.core.Button;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CartridgeRomTest {

  private static final int MENU_FRAMES = 60;

  private static void assertScreen(final Harness harness, final String reference) {
    assertThat(
            Screenshot.differingPixels(harness.gameBoy().ppu().frame(), TestAssets.rom(reference)))
        .isZero();
  }

  private static void runClockTest(final int menuEntry, final int seconds, final String name) {
    final Harness harness = new Harness(TestAssets.rom("rtc3test/rtc3test.gb"));
    harness.runFrames(MENU_FRAMES);
    for (int i = 0; i < menuEntry; i++) {
      harness.tap(Button.DOWN);
    }
    harness.tap(Button.A);
    harness.runSeconds(seconds);
    assertScreen(harness, "rtc3test/rtc3test-" + name + "-dmg.png");
  }

  @Test
  void mbc3_reaches_every_bank() {
    final Harness harness = new Harness(TestAssets.rom("mbc3-tester/mbc3-tester.gb"));
    harness.runFrames(60);
    assertScreen(harness, "mbc3-tester/mbc3-tester-dmg.png");
  }

  @Test
  @Tag("full")
  void clock_basic_tests_pass() {
    runClockTest(0, 14, "basic-tests");
  }

  @Test
  @Tag("full")
  void clock_range_tests_pass() {
    runClockTest(1, 9, "range-tests");
  }

  @Test
  @Tag("full")
  void clock_sub_second_tests_pass() {
    runClockTest(2, 27, "sub-second-writes");
  }
}
