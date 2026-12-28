package io.github.ghiloufibg.leikr.tests;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ghiloufibg.leikr.core.Button;
import java.nio.file.Path;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** Plays homebrew with scripted input and compares the final frame with a stored image. */
class RegressionTest {

  private static final Path REFERENCES = Path.of("src", "test", "resources", "regression");

  private static void check(final String name, final Consumer<Harness> script) {
    final Harness harness = new Harness(TestAssets.homebrew(name + ".gb"));
    script.accept(harness);
    final byte[] frame = harness.gameBoy().ppu().frame();
    final Path reference = REFERENCES.resolve(name + ".png");
    if (Boolean.getBoolean("leikr.regression.update")) {
      Screenshot.write(frame, reference);
    }
    final int differences = Screenshot.differingPixels(frame, reference);
    if (differences != 0) {
      Screenshot.write(frame, Path.of("target", "regression", name + ".png"));
    }
    assertThat(differences).as("differing pixels, see target/regression").isZero();
  }

  static void playLibbet(final Harness harness) {
    harness.runFrames(240);
    harness.tap(Button.START);
    harness.runFrames(120);
    harness.tap(Button.START);
    harness.runFrames(120);
    harness.tap(Button.UP);
    harness.runFrames(60);
    harness.tap(Button.LEFT);
    harness.runFrames(60);
  }

  @Test
  void libbet_is_playable() {
    check("libbet", RegressionTest::playLibbet);
  }

  @Test
  void test_suite_draws_its_menu() {
    check(
        "gb240p",
        harness -> {
          harness.runFrames(180);
          harness.tap(Button.A);
          harness.runFrames(60);
          harness.tap(Button.DOWN);
          harness.runFrames(30);
        });
  }
}
