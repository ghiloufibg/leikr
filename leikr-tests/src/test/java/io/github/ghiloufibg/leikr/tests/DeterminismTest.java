package io.github.ghiloufibg.leikr.tests;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ghiloufibg.leikr.apu.SampleBuffer;
import io.github.ghiloufibg.leikr.core.Button;
import io.github.ghiloufibg.leikr.system.GameBoy;
import java.util.zip.CRC32;
import org.junit.jupiter.api.Test;

class DeterminismTest {

  private static final int FRAMES = 900;
  private static final int ADDRESS_SPACE = 0x10000;

  private record Fingerprint(long frames, long sound, long memory, long clock, int pc) {}

  private static Fingerprint play() {
    final Harness harness = new Harness(TestAssets.homebrew("libbet.gb"));
    final GameBoy gameBoy = harness.gameBoy();
    final SampleBuffer samples = gameBoy.samples();
    final short[] drained = new short[samples.capacity()];
    final CRC32 frames = new CRC32();
    final CRC32 sound = new CRC32();
    final Button[] buttons = Button.values();
    for (int frame = 0; frame < FRAMES; frame++) {
      gameBoy.setButton(buttons[frame / 20 % buttons.length], frame % 20 < 8);
      gameBoy.runFrame();
      frames.update(gameBoy.ppu().frame());
      final int count = samples.drainTo(drained);
      for (int i = 0; i < count; i++) {
        sound.update(drained[i] & 0xFF);
        sound.update(drained[i] >> 8);
      }
    }
    final CRC32 memory = new CRC32();
    for (int address = 0; address < ADDRESS_SPACE; address++) {
      memory.update(gameBoy.peek(address));
    }
    return new Fingerprint(
        frames.getValue(),
        sound.getValue(),
        memory.getValue(),
        gameBoy.clock(),
        gameBoy.cpu().registers().pc());
  }

  @Test
  void the_same_input_gives_the_same_frames_sound_and_state() {
    assertThat(play()).isEqualTo(play());
  }
}
