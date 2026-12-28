package io.github.ghiloufibg.leikr.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.ghiloufibg.leikr.core.Button;
import io.github.ghiloufibg.leikr.core.LeikrSaveException;
import io.github.ghiloufibg.leikr.system.GameBoy;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.CRC32;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SaveStateTest {

  private static final String PACKAGE = "io.github.ghiloufibg.leikr";

  /** Not machine state: sound waiting for the host, and buttons the player is holding. */
  private static final Set<String> NOT_SAVED =
      Set.of("SampleBuffer.samples", "SampleBuffer.size", "Joypad.pressed");

  private static GameBoy playedMachine(final Path rom, final int extraSteps) {
    final Harness harness = new Harness(rom);
    RegressionTest.playLibbet(harness);
    for (int i = 0; i < extraSteps; i++) {
      harness.gameBoy().step();
    }
    return harness.gameBoy();
  }

  private static long fingerprintOfNextFrames(final GameBoy gameBoy) {
    final CRC32 crc = new CRC32();
    final short[] samples = new short[gameBoy.samples().capacity()];
    gameBoy.samples().drainTo(samples);
    for (int frame = 0; frame < 240; frame++) {
      gameBoy.setButton(Button.RIGHT, frame % 40 < 8);
      gameBoy.setButton(Button.DOWN, frame % 60 > 50);
      gameBoy.runFrame();
      crc.update(gameBoy.ppu().frame());
      final int count = gameBoy.samples().drainTo(samples);
      for (int i = 0; i < count; i++) {
        crc.update(samples[i]);
        crc.update(samples[i] >> 8);
      }
    }
    return crc.getValue();
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 1_234, 4_321, 7_777})
  void aLoadedGameContinuesExactlyLikeTheOriginal(final int extraSteps) {
    final Path rom = TestAssets.homebrew("libbet.gb");
    final GameBoy original = playedMachine(rom, extraSteps);
    final byte[] state = original.saveState();
    final long expected = fingerprintOfNextFrames(original);

    final GameBoy fresh = new Harness(rom).gameBoy();
    fresh.loadState(state);
    assertThat(fingerprintOfNextFrames(fresh)).isEqualTo(expected);

    original.loadState(state);
    assertThat(fingerprintOfNextFrames(original)).isEqualTo(expected);
  }

  /** Compares every field of both machines, so that a newly added one cannot be forgotten. */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "blargg/cpu_instrs/cpu_instrs.gb",
        "mooneye-test-suite/emulator-only/mbc2/ram.gb",
        "rtc3test/rtc3test.gb",
        "blargg/dmg_sound/dmg_sound.gb",
        "mooneye-test-suite/acceptance/oam_dma/sources-GS.gb"
      })
  void everyFieldOfTheMachineIsRestored(final String name) throws IllegalAccessException {
    final Path rom = TestAssets.rom(name);
    final Harness played = new Harness(rom);
    played.runFrames(61);
    played.tap(Button.A);
    played.runFrames(200);
    for (int i = 0; i < 999; i++) {
      played.gameBoy().step();
    }

    final GameBoy fresh = new Harness(rom).gameBoy();
    assertThat(fieldsOf(fresh)).isNotEqualTo(fieldsOf(played.gameBoy()));
    fresh.loadState(played.gameBoy().saveState());
    assertThat(fieldsOf(fresh)).isEqualTo(fieldsOf(played.gameBoy()));
  }

  private static Map<String, String> fieldsOf(final GameBoy gameBoy) throws IllegalAccessException {
    final Map<String, String> values = new TreeMap<>();
    collect("gameBoy", gameBoy, values, new IdentityHashMap<>());
    return values;
  }

  private static void collect(
      final String path,
      final Object owner,
      final Map<String, String> values,
      final Map<Object, Boolean> visited)
      throws IllegalAccessException {
    if (visited.put(owner, true) != null) {
      return;
    }
    for (Class<?> type = owner.getClass();
        type != null && type != Object.class;
        type = type.getSuperclass()) {
      for (final Field field : type.getDeclaredFields()) {
        final String name = type.getSimpleName() + "." + field.getName();
        if (Modifier.isStatic(field.getModifiers())
            || type.isHidden()
            || type.isSynthetic()
            || NOT_SAVED.contains(name)) {
          continue;
        }
        field.setAccessible(true);
        collectValue(path + "." + field.getName(), field, field.get(owner), values, visited);
      }
    }
  }

  private static void collectValue(
      final String path,
      final Field field,
      final Object value,
      final Map<String, String> values,
      final Map<Object, Boolean> visited)
      throws IllegalAccessException {
    if (value == null || field.getType().isPrimitive()) {
      values.put(path, String.valueOf(value));
    } else if (value.getClass().isArray()) {
      final boolean primitive = value.getClass().getComponentType().isPrimitive();
      for (int i = 0; i < Array.getLength(value); i++) {
        final Object element = Array.get(value, i);
        if (primitive) {
          values.put(path + "[" + i + "]", element.toString());
        } else if (element.getClass().getName().startsWith(PACKAGE)) {
          collect(path + "[" + i + "]", element, values, visited);
        }
      }
    } else if (value.getClass().getName().startsWith(PACKAGE)) {
      collect(path, value, values, visited);
    }
  }

  @Test
  void unusable_states_are_rejected_without_touching_the_machine() {
    final GameBoy gameBoy = new Harness(TestAssets.homebrew("libbet.gb")).gameBoy();
    gameBoy.runFrame();
    final byte[] state = gameBoy.saveState();
    final GameBoy otherGame = new Harness(TestAssets.homebrew("gb240p.gb")).gameBoy();

    final byte[] damaged = state.clone();
    damaged[state.length / 2] ^= 1;
    final byte[] newer = state.clone();
    newer[7]++;
    final byte[] foreign = state.clone();
    foreign[0]++;

    gameBoy.runFrame();
    final byte[] before = gameBoy.saveState();
    assertRejected(gameBoy, damaged, "checksum");
    assertRejected(gameBoy, newer, "format");
    assertRejected(gameBoy, foreign, "not a Leikr save state");
    assertRejected(gameBoy, new byte[5], "too short");
    assertRejected(gameBoy, otherGame.saveState(), "different game");
    assertThat(gameBoy.saveState()).isEqualTo(before);
  }

  private static void assertRejected(
      final GameBoy gameBoy, final byte[] state, final String reason) {
    assertThatThrownBy(() -> gameBoy.loadState(state))
        .isInstanceOf(LeikrSaveException.class)
        .hasMessageContaining(reason);
  }
}
