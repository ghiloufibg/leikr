package io.github.ghiloufibg.leikr.core;

/** Battery-backed data cannot be loaded or stored. */
public final class LeikrSaveException extends LeikrException {

  public LeikrSaveException(final String message) {
    super(message);
  }

  public LeikrSaveException(final String message, final Throwable cause) {
    super(message, cause);
  }
}
