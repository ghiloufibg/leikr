package io.github.ghiloufibg.leikr.apu;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;

/** Plays 32 four-bit samples from wave RAM. */
final class WaveChannel extends Channel {

  private static final int MAX_LENGTH = 256;
  private static final int WAVE_RAM_SIZE = 16;
  private static final int SAMPLES = 32;
  private static final int CLOCKS_PER_SAMPLE_UNIT = 2;
  private static final int TRIGGER_DELAY = 6;
  private static final int CORRUPTIBLE_BYTES = 4;
  private static final int[] VOLUME_SHIFTS = {4, 0, 1, 2};

  private final byte[] waveRam = new byte[WAVE_RAM_SIZE];

  private boolean dacEnabled;
  private int volumeCode;
  private int frequency;
  private int timer = CLOCKS_PER_SAMPLE_UNIT;
  private int position;
  private int sampleByte;
  private boolean justFetched;

  WaveChannel() {
    super(MAX_LENGTH);
  }

  @Override
  int read(final int register) {
    return switch (register) {
      case 0 -> dacEnabled ? 0xFF : 0x7F;
      case 2 -> volumeCode << 5 | 0x9F;
      case 4 -> readControl();
      default -> 0xFF;
    };
  }

  @Override
  void write(final int register, final int value) {
    switch (register) {
      case 0 -> {
        dacEnabled = (value & 0x80) != 0;
        deactivateIfDacOff();
      }
      case 1 -> length.load(value);
      case 2 -> volumeCode = value >> 5 & 3;
      case 3 -> frequency = frequency & 0x700 | value;
      default -> frequency = frequency & 0xFF | (value & 7) << 8;
    }
  }

  /**
   * On the original Game Boy, triggering a playing channel exactly when it is about to read wave
   * RAM damages the first bytes: they are overwritten with the bytes being read.
   */
  void corruptIfAboutToFetch() {
    if (!isActive() || timer != CLOCKS_PER_SAMPLE_UNIT) {
      return;
    }
    final int offset = (position + 1 & SAMPLES - 1) >> 1;
    if (offset < CORRUPTIBLE_BYTES) {
      waveRam[0] = waveRam[offset];
    } else {
      System.arraycopy(waveRam, offset & ~3, waveRam, 0, CORRUPTIBLE_BYTES);
    }
  }

  @Override
  void trigger() {
    timer = period() + TRIGGER_DELAY;
    position = 0;
  }

  @Override
  boolean advance(final int clocks) {
    justFetched = false;
    if (!isActive()) {
      return false;
    }
    timer -= clocks;
    if (timer > 0) {
      return false;
    }
    while (timer <= 0) {
      justFetched = timer == 0;
      timer += period();
      position = position + 1 & SAMPLES - 1;
      sampleByte = waveRam[position >> 1] & 0xFF;
    }
    return true;
  }

  private int period() {
    return (2048 - frequency) * CLOCKS_PER_SAMPLE_UNIT;
  }

  /** While playing, the CPU only reaches the byte the channel is reading at that very moment. */
  int readWave(final int offset) {
    if (!isActive()) {
      return waveRam[offset] & 0xFF;
    }
    return justFetched ? waveRam[position >> 1] & 0xFF : AddressSpace.UNMAPPED;
  }

  void writeWave(final int offset, final int value) {
    if (!isActive()) {
      waveRam[offset] = (byte) value;
    } else if (justFetched) {
      waveRam[position >> 1] = (byte) value;
    }
  }

  void powerOff() {
    sampleByte = 0;
    position = 0;
  }

  @Override
  int level() {
    final int sample = (position & 1) == 0 ? sampleByte >> 4 : sampleByte & 0xF;
    return sample >> VOLUME_SHIFTS[volumeCode];
  }

  @Override
  boolean isDacEnabled() {
    return dacEnabled;
  }

  @Override
  public void saveState(final StateWriter out) {
    super.saveState(out);
    out.putBytes(waveRam);
    out.putBoolean(dacEnabled);
    out.putInt(volumeCode);
    out.putInt(frequency);
    out.putInt(timer);
    out.putInt(position);
    out.putInt(sampleByte);
    out.putBoolean(justFetched);
  }

  @Override
  public void loadState(final StateReader in) {
    super.loadState(in);
    in.getBytes(waveRam);
    dacEnabled = in.getBoolean();
    volumeCode = in.getInt();
    frequency = in.getInt();
    timer = in.getInt();
    position = in.getInt();
    sampleByte = in.getInt();
    justFetched = in.getBoolean();
  }
}
