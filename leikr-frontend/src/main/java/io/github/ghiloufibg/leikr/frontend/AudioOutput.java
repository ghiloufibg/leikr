package io.github.ghiloufibg.leikr.frontend;

import io.github.ghiloufibg.leikr.core.EmulatorConfig;
import io.github.ghiloufibg.leikr.core.LeikrAudioException;
import io.github.ghiloufibg.leikr.core.LeikrLogging;

/**
 * Consumes samples at the speed they are played. {@link #write} blocks while enough sound is
 * queued, and that is what paces the whole emulator.
 */
sealed interface AudioOutput extends AutoCloseable permits SpeakerOutput, SilentOutput {

  void write(short[] samples, int count);

  @Override
  void close();

  /** Opens the speakers, or a silent output of the same speed if there are none. */
  static AudioOutput open(final EmulatorConfig config) {
    if (config.muted()) {
      return new SilentOutput(config.sampleRate());
    }
    try {
      return new SpeakerOutput(config.sampleRate());
    } catch (final LeikrAudioException e) {
      LeikrLogging.logger(AudioOutput.class)
          .log(System.Logger.Level.WARNING, "Running without sound: " + e.getMessage());
      return new SilentOutput(config.sampleRate());
    }
  }
}
