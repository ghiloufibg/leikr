package io.github.ghiloufibg.leikr.tests;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ghiloufibg.leikr.core.LeikrCartridgeException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Runs the Mooneye suite and keeps the results table in the README truthful. */
@Tag("full")
class MooneyeTest {

  private static final Path README = Path.of("..", "README.md");
  private static final String TABLE_START = "<!-- mooneye:start -->\n";
  private static final String TABLE_END = "<!-- mooneye:end -->";

  /** Suffixes of tests written for hardware other than the original Game Boy (DMG-CPU A, B, C). */
  private static final Pattern OTHER_MODELS =
      Pattern.compile(".*-(dmg0|mgb|sgb2?|S|A|C|cgb.*)\\.gb");

  private static final int MAX_SECONDS = 120;

  private record Result(String test, String outcome) {}

  @Test
  void results_match_the_table_in_the_readme() throws IOException {
    final String table = render(runAll());
    if (Boolean.getBoolean("leikr.mooneye.update")) {
      writeTable(table);
    }
    assertThat(readTable()).isEqualTo(table);
  }

  private static List<Result> runAll() throws IOException {
    final Path suite = TestAssets.rom("mooneye-test-suite");
    try (Stream<Path> files =
        Stream.concat(
            Files.walk(suite.resolve("acceptance")), Files.walk(suite.resolve("emulator-only")))) {
      return files
          .filter(file -> file.toString().endsWith(".gb"))
          .filter(file -> !OTHER_MODELS.matcher(file.getFileName().toString()).matches())
          .sorted()
          .map(file -> new Result(nameOf(suite, file), run(file)))
          .toList();
    }
  }

  private static String nameOf(final Path suite, final Path file) {
    return suite.relativize(file).toString().replace('\\', '/').replace(".gb", "");
  }

  private static String run(final Path rom) {
    final Harness harness;
    try {
      harness = new Harness(rom);
    } catch (final LeikrCartridgeException e) {
      return "unsupported cartridge";
    }
    return harness.runToBreakpoint(MAX_SECONDS) && harness.hasFibonacciSignature()
        ? "pass"
        : "**fail**";
  }

  private static String render(final List<Result> results) {
    final long passed = results.stream().filter(result -> result.outcome().equals("pass")).count();
    return results.stream()
        .map(result -> "| `%s` | %s |\n".formatted(result.test(), result.outcome()))
        .collect(
            Collectors.joining(
                "",
                "%d of %d tests pass.\n\n| Test | Result |\n|---|---|\n"
                    .formatted(passed, results.size()),
                ""));
  }

  private static String readTable() throws IOException {
    final String readme = Files.readString(README);
    return readme.substring(
        readme.indexOf(TABLE_START) + TABLE_START.length(), readme.indexOf(TABLE_END));
  }

  private static void writeTable(final String table) throws IOException {
    final String readme = Files.readString(README);
    Files.writeString(
        README,
        readme.substring(0, readme.indexOf(TABLE_START) + TABLE_START.length())
            + table
            + readme.substring(readme.indexOf(TABLE_END)));
  }
}
