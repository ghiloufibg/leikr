package io.github.ghiloufibg.leikr.apu;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;
import io.github.ghiloufibg.leikr.core.Timing;

/** The sound chip: four channels, the sequencer that modulates them, and the output mixer. */
public final class Apu implements AddressSpace, Stateful {

  public static final int FIRST_REGISTER = 0xFF10;
  public static final int LAST_REGISTER = 0xFF3F;

  /** The 512 Hz sequencer clock is a tap on the timer's divider. */
  public static final int SEQUENCER_CLOCK_BIT = 1 << 12;

  private static final int MASTER_VOLUME = 0xFF24;
  private static final int PANNING = 0xFF25;
  private static final int POWER = 0xFF26;
  private static final int WAVE_RAM = 0xFF30;

  private static final int POWERED = 0x80;
  private static final int POWER_UNUSED = 0x70;
  private static final int REGISTERS_PER_CHANNEL = 5;
  private static final int LENGTH_REGISTER = 1;
  private static final int CONTROL_REGISTER = 4;
  private static final int SEQUENCER_STEPS = 8;
  private static final int BUFFER_FRAMES_PER_SECOND = 10;

  private final SquareChannel square1 = new SquareChannel(true);
  private final SquareChannel square2 = new SquareChannel(false);
  private final WaveChannel wave = new WaveChannel();
  private final NoiseChannel noise = new NoiseChannel();
  private final Channel[] channels = {square1, square2, wave, noise};

  private final SampleBuffer samples;
  private final Mixer mixer;

  private boolean powered;
  private int masterVolume;
  private int panning;
  private int nextSequencerStep;

  public Apu(final int sampleRate) {
    samples = new SampleBuffer(sampleRate / BUFFER_FRAMES_PER_SECOND);
    mixer = new Mixer(sampleRate, samples);
  }

  public SampleBuffer samples() {
    return samples;
  }

  /** Puts the chip in the state left by the boot jingle, whose last note has faded out. */
  public void skipBoot() {
    write(POWER, POWERED);
    write(MASTER_VOLUME, 0x77);
    write(PANNING, 0xF3);
    write(FIRST_REGISTER + 1, 0x80);
    write(FIRST_REGISTER + 2, 0xF3);
    write(FIRST_REGISTER + 3, 0xC1);
    write(FIRST_REGISTER + 4, 0x87);
    square1.mute();
    updateMix();
  }

  public void advanceMachineCycle() {
    if (powered) {
      final int clocks = Timing.CLOCKS_PER_MACHINE_CYCLE;
      final boolean changed =
          square1.advance(clocks)
              | square2.advance(clocks)
              | wave.advance(clocks)
              | noise.advance(clocks);
      if (changed) {
        updateMix();
      }
    }
    mixer.advanceMachineCycle();
  }

  /** Clocks lengths at 256 Hz, the sweep at 128 Hz and envelopes at 64 Hz. */
  public void clockSequencer() {
    if (!powered) {
      return;
    }
    final int step = nextSequencerStep;
    nextSequencerStep = (step + 1) % SEQUENCER_STEPS;
    if ((step & 1) == 0) {
      square1.clockLength();
      square2.clockLength();
      wave.clockLength();
      noise.clockLength();
    }
    if ((step & 3) == 2) {
      square1.clockSweep();
    }
    if (step == SEQUENCER_STEPS - 1) {
      square1.clockEnvelope();
      square2.clockEnvelope();
      noise.clockEnvelope();
    }
    updateMix();
  }

  private void updateMix() {
    int left = 0;
    int right = 0;
    if (powered) {
      for (int i = 0; i < channels.length; i++) {
        final int amplitude = channels[i].amplitude();
        left += (panning >> 4 + i & 1) * amplitude;
        right += (panning >> i & 1) * amplitude;
      }
    }
    mixer.setLevels(left * ((masterVolume >> 4 & 7) + 1), right * ((masterVolume & 7) + 1));
  }

  @Override
  public int read(final int address) {
    if (address >= WAVE_RAM) {
      return wave.readWave(address - WAVE_RAM);
    }
    return switch (address) {
      case MASTER_VOLUME -> masterVolume;
      case PANNING -> panning;
      case POWER -> readPower();
      default ->
          address > POWER
              ? UNMAPPED
              : channelAt(address).read((address - FIRST_REGISTER) % REGISTERS_PER_CHANNEL);
    };
  }

  private int readPower() {
    int value = POWER_UNUSED | (powered ? POWERED : 0);
    for (int i = 0; i < channels.length; i++) {
      value |= channels[i].isActive() ? 1 << i : 0;
    }
    return value;
  }

  private Channel channelAt(final int address) {
    return channels[(address - FIRST_REGISTER) / REGISTERS_PER_CHANNEL];
  }

  @Override
  public void write(final int address, final int value) {
    if (address >= WAVE_RAM) {
      wave.writeWave(address - WAVE_RAM, value);
    } else if (address == POWER) {
      writePower((value & POWERED) != 0);
    } else if (powered) {
      writeRegister(address, value);
      updateMix();
    } else if (address < MASTER_VOLUME) {
      writeLengthWhileOff(address, value);
    }
  }

  private void writeRegister(final int address, final int value) {
    if (address == MASTER_VOLUME) {
      masterVolume = value;
    } else if (address == PANNING) {
      panning = value;
    } else if (address < POWER) {
      writeChannel(channelAt(address), (address - FIRST_REGISTER) % REGISTERS_PER_CHANNEL, value);
    }
  }

  private void writeChannel(final Channel channel, final int register, final int value) {
    if (register == CONTROL_REGISTER) {
      if (channel == wave && (value & 0x80) != 0) {
        wave.corruptIfAboutToFetch();
      }
      channel.write(register, value);
      channel.control(value, isLengthAlreadyClocked());
    } else {
      channel.write(register, value);
    }
  }

  private boolean isLengthAlreadyClocked() {
    return (nextSequencerStep & 1) == 1;
  }

  /** On the original Game Boy the length counters stay writable while the chip is off. */
  private void writeLengthWhileOff(final int address, final int value) {
    final int register = (address - FIRST_REGISTER) % REGISTERS_PER_CHANNEL;
    if (register == LENGTH_REGISTER) {
      final Channel channel = channelAt(address);
      channel.length.load(channel == wave ? value : value & 0x3F);
    }
  }

  private void writePower(final boolean on) {
    if (powered && !on) {
      switchOff();
    } else if (!powered && on) {
      nextSequencerStep = 0;
    }
    powered = on;
    updateMix();
  }

  private void switchOff() {
    for (final Channel channel : channels) {
      for (int register = 0; register < REGISTERS_PER_CHANNEL; register++) {
        if (register != LENGTH_REGISTER) {
          channel.write(register, 0);
        }
      }
      channel.length.powerOff();
      channel.deactivate();
    }
    square1.clearDuty();
    square2.clearDuty();
    wave.powerOff();
    masterVolume = 0;
    panning = 0;
  }

  @Override
  public void saveState(final StateWriter out) {
    square1.saveState(out);
    square2.saveState(out);
    wave.saveState(out);
    noise.saveState(out);
    mixer.saveState(out);
    out.putBoolean(powered);
    out.putInt(masterVolume);
    out.putInt(panning);
    out.putInt(nextSequencerStep);
  }

  @Override
  public void loadState(final StateReader in) {
    square1.loadState(in);
    square2.loadState(in);
    wave.loadState(in);
    noise.loadState(in);
    mixer.loadState(in);
    powered = in.getBoolean();
    masterVolume = in.getInt();
    panning = in.getInt();
    nextSequencerStep = in.getInt();
  }
}
