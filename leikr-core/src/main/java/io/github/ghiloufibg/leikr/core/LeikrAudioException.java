package io.github.ghiloufibg.leikr.core;

/** The audio device cannot be used. */
public final class LeikrAudioException extends LeikrException {

  public LeikrAudioException(final String message) {
    super(message);
  }

  public LeikrAudioException(final String message, final Throwable cause) {
    super(message, cause);
  }
}
