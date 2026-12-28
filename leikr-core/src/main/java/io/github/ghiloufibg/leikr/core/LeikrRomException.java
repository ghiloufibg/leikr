package io.github.ghiloufibg.leikr.core;

/** A ROM image cannot be read or has an invalid header. */
public final class LeikrRomException extends LeikrException {

  public LeikrRomException(final String message) {
    super(message);
  }

  public LeikrRomException(final String message, final Throwable cause) {
    super(message, cause);
  }
}
