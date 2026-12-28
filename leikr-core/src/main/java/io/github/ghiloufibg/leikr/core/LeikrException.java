package io.github.ghiloufibg.leikr.core;

public abstract sealed class LeikrException extends RuntimeException
    permits LeikrRomException, LeikrCartridgeException, LeikrSaveException, LeikrAudioException {

  protected LeikrException(final String message) {
    super(message);
  }

  protected LeikrException(final String message, final Throwable cause) {
    super(message, cause);
  }
}
