package io.github.ghiloufibg.leikr.frontend;

import io.github.ghiloufibg.leikr.core.EmulatorConfig;
import io.github.ghiloufibg.leikr.core.Palette;
import java.nio.file.Path;
import java.util.Optional;

/** The parsed program arguments. */
record CommandLine(Optional<Path> rom, EmulatorConfig config, boolean debugLogging, boolean help) {

  static final String USAGE =
      """
      Usage: java -jar leikr.jar [options] [rom]
        --scale=N         window scale, 1 to 16 (default 4)
        --palette=NAME    green or grey (default green)
        --mute            run without sound
        --debug           log debug messages
        --help            show this text""";

  static CommandLine parse(final String... arguments) {
    Optional<Path> rom = Optional.empty();
    EmulatorConfig config = EmulatorConfig.DEFAULT;
    boolean debugLogging = false;
    boolean help = false;
    for (final String argument : arguments) {
      final String name = argument.split("=", 2)[0];
      switch (name) {
        case "--scale" -> config = config.withWindowScale(parseNumber(valueOf(argument)));
        case "--palette" -> config = config.withPalette(parsePalette(valueOf(argument)));
        case "--mute" -> config = config.withMuted(true);
        case "--debug" -> debugLogging = true;
        case "--help" -> help = true;
        default -> {
          if (argument.startsWith("--")) {
            throw new IllegalArgumentException("Unknown option " + argument);
          }
          if (rom.isPresent()) {
            throw new IllegalArgumentException("Only one ROM can be opened");
          }
          rom = Optional.of(Path.of(argument));
        }
      }
    }
    return new CommandLine(rom, config, debugLogging, help);
  }

  private static String valueOf(final String argument) {
    final int separator = argument.indexOf('=');
    if (separator < 0) {
      throw new IllegalArgumentException(argument + " needs a value");
    }
    return argument.substring(separator + 1);
  }

  private static int parseNumber(final String text) {
    try {
      return Integer.parseInt(text);
    } catch (final NumberFormatException e) {
      throw new IllegalArgumentException("Not a number: " + text, e);
    }
  }

  private static Palette parsePalette(final String name) {
    return switch (name) {
      case "green" -> Palette.GREEN;
      case "grey" -> Palette.GREY;
      default -> throw new IllegalArgumentException("Unknown palette " + name);
    };
  }
}
