package io.github.ghiloufibg.leikr.core;

import java.util.logging.ConsoleHandler;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Configures the JDK backend behind {@link System.Logger} for the whole application. */
public final class LeikrLogging {

  private static final String ROOT = "io.github.ghiloufibg.leikr";
  // Held strongly: the JDK only keeps weak references to configured loggers.
  private static final Logger ROOT_LOGGER = Logger.getLogger(ROOT);

  private LeikrLogging() {}

  public static synchronized void configure(final boolean debug) {
    final Level level = debug ? Level.FINE : Level.INFO;
    for (final var handler : ROOT_LOGGER.getHandlers()) {
      ROOT_LOGGER.removeHandler(handler);
    }
    final ConsoleHandler console = new ConsoleHandler();
    console.setLevel(level);
    ROOT_LOGGER.addHandler(console);
    ROOT_LOGGER.setLevel(level);
    ROOT_LOGGER.setUseParentHandlers(false);
  }

  public static System.Logger logger(final Class<?> type) {
    return System.getLogger(type.getName());
  }
}
