package io.github.ghiloufibg.leikr.core;

/** The cartridge hardware is not supported. */
public final class LeikrCartridgeException extends LeikrException {

  public LeikrCartridgeException(final String message) {
    super(message);
  }

  public LeikrCartridgeException(final String message, final Throwable cause) {
    super(message, cause);
  }
}
