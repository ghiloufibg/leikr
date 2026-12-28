package io.github.ghiloufibg.leikr.frontend;

import io.github.ghiloufibg.leikr.core.LeikrAudioException;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

final class SpeakerOutput implements AudioOutput {

  private static final int BITS_PER_SAMPLE = 16;
  private static final int CHANNELS = 2;
  private static final int BYTES_PER_FRAME = CHANNELS * BITS_PER_SAMPLE / Byte.SIZE;
  private static final int BUFFERS_PER_SECOND = 16;

  private final SourceDataLine line;
  private final byte[] bytes;

  SpeakerOutput(final int sampleRate) {
    final AudioFormat format = new AudioFormat(sampleRate, BITS_PER_SAMPLE, CHANNELS, true, false);
    final int bufferSize = sampleRate / BUFFERS_PER_SECOND * BYTES_PER_FRAME;
    try {
      line = AudioSystem.getSourceDataLine(format);
      line.open(format, bufferSize);
    } catch (final LineUnavailableException | IllegalArgumentException e) {
      throw new LeikrAudioException("No audio device is available", e);
    }
    bytes = new byte[bufferSize];
    line.start();
  }

  @Override
  public void write(final short[] samples, final int count) {
    int position = 0;
    while (position < count) {
      final int chunk = Math.min(count - position, bytes.length / Short.BYTES);
      for (int i = 0; i < chunk; i++) {
        final short sample = samples[position + i];
        bytes[2 * i] = (byte) sample;
        bytes[2 * i + 1] = (byte) (sample >> 8);
      }
      final int length = chunk * Short.BYTES;
      if (line.write(bytes, 0, length) < length) {
        throw new LeikrAudioException("The audio device stopped accepting sound");
      }
      position += chunk;
    }
  }

  @Override
  public void close() {
    line.close();
  }
}
