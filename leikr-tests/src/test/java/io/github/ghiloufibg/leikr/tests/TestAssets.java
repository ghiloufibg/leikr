package io.github.ghiloufibg.leikr.tests;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Assumptions;

/** Locates files fetched by {@code scripts/download-test-roms.sh}. */
final class TestAssets {

  private static final Path ROOT = Path.of("roms").toAbsolutePath();
  private static final String HINT =
      "Test ROMs are missing; run scripts/download-test-roms.sh (looked for %s)";

  private TestAssets() {}

  static Path vectors() {
    return require(ROOT.resolve("sm83"));
  }

  static Path rom(final String relativePath) {
    return require(ROOT.resolve("suite").resolve(relativePath));
  }

  static Path homebrew(final String name) {
    return require(ROOT.resolve("homebrew").resolve(name));
  }

  /** Missing files skip the test on a fresh clone but fail it in CI. */
  private static Path require(final Path path) {
    if (!Files.exists(path)) {
      final String message = HINT.formatted(path);
      if (Boolean.parseBoolean(System.getenv("LEIKR_REQUIRE_ROMS"))) {
        throw new IllegalStateException(message);
      }
      Assumptions.abort(message);
    }
    return path;
  }
}
