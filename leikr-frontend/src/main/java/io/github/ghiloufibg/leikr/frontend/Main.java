package io.github.ghiloufibg.leikr.frontend;

import io.github.ghiloufibg.leikr.core.LeikrLogging;
import javax.swing.SwingUtilities;

public final class Main {

  private static final int USAGE_ERROR = 2;

  private Main() {}

  public static void main(final String[] arguments) {
    final CommandLine commandLine;
    try {
      commandLine = CommandLine.parse(arguments);
    } catch (final IllegalArgumentException e) {
      System.err.println(e.getMessage());
      System.err.println(CommandLine.USAGE);
      System.exit(USAGE_ERROR);
      return;
    }
    if (commandLine.help()) {
      System.out.println(CommandLine.USAGE);
      return;
    }
    LeikrLogging.configure(commandLine.debugLogging());
    SwingUtilities.invokeLater(
        () -> {
          final EmulatorWindow window = new EmulatorWindow(commandLine.config());
          window.setVisible(true);
          commandLine.rom().ifPresent(window::open);
        });
  }
}
