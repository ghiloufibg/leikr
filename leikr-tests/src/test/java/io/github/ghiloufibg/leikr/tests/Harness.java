package io.github.ghiloufibg.leikr.tests;

import io.github.ghiloufibg.leikr.cartridge.Cartridge;
import io.github.ghiloufibg.leikr.core.Button;
import io.github.ghiloufibg.leikr.core.Timing;
import io.github.ghiloufibg.leikr.cpu.Registers;
import io.github.ghiloufibg.leikr.system.GameBoy;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;

/** Runs a ROM without a window and exposes what test ROMs use to report their result. */
final class Harness {

  private static final int BREAKPOINT_OPCODE = 0x40;
  private static final int BUTTON_FRAMES = 6;
  private static final int SAMPLE_RATE = 48_000;
  private static final int RESULT_SIGNATURE = 0xDEB061;
  private static final int RESULT_RUNNING = 0x80;

  private final GameBoy gameBoy;
  private final StringBuilder serialOutput = new StringBuilder();

  Harness(final Path rom) {
    try {
      gameBoy = new GameBoy(Cartridge.load(Files.readAllBytes(rom)), SAMPLE_RATE);
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
    gameBoy.setSerialListener(value -> serialOutput.append((char) value));
  }

  GameBoy gameBoy() {
    return gameBoy;
  }

  String serialOutput() {
    return serialOutput.toString();
  }

  void runSeconds(final double seconds) {
    gameBoy.runUntil(gameBoy.clock() + (long) (seconds * Timing.CLOCK_HZ));
  }

  /** Runs frame by frame until the condition holds; returns false if time runs out first. */
  boolean runUntil(final BooleanSupplier condition, final int maxSeconds) {
    final long deadline = gameBoy.clock() + (long) maxSeconds * Timing.CLOCK_HZ;
    while (!condition.getAsBoolean()) {
      if (gameBoy.clock() >= deadline) {
        return false;
      }
      gameBoy.runFrame();
    }
    return true;
  }

  /** Runs until the {@code LD B,B} instruction that many test ROMs execute when finished. */
  boolean runToBreakpoint(final int maxSeconds) {
    final long deadline = gameBoy.clock() + (long) maxSeconds * Timing.CLOCK_HZ;
    while (gameBoy.clock() < deadline) {
      if (gameBoy.peek(gameBoy.cpu().registers().pc()) == BREAKPOINT_OPCODE) {
        return true;
      }
      gameBoy.step();
    }
    return false;
  }

  boolean hasFibonacciSignature() {
    final Registers registers = gameBoy.cpu().registers();
    return registers.bc() == 0x0305 && registers.de() == 0x080D && registers.hl() == 0x1522;
  }

  /**
   * Reads the result some of Blargg's ROMs leave in cartridge RAM: a status byte, a signature that
   * tells the area is valid, and a text.
   */
  String memoryResult(final int maxSeconds) {
    final boolean finished =
        runUntil(
            () ->
                (gameBoy.peek(0xA001) << 16 | gameBoy.peek(0xA002) << 8 | gameBoy.peek(0xA003))
                        == RESULT_SIGNATURE
                    && gameBoy.peek(0xA000) != RESULT_RUNNING,
            maxSeconds);
    final StringBuilder text = new StringBuilder(finished ? "" : "[timeout] ");
    for (int address = 0xA004; gameBoy.peek(address) != 0 && address < 0xB000; address++) {
      text.append((char) gameBoy.peek(address));
    }
    return text.toString();
  }

  void tap(final Button button) {
    hold(button, BUTTON_FRAMES);
    runFrames(BUTTON_FRAMES);
  }

  void hold(final Button button, final int frames) {
    gameBoy.setButton(button, true);
    runFrames(frames);
    gameBoy.setButton(button, false);
  }

  void runFrames(final int frames) {
    for (int i = 0; i < frames; i++) {
      gameBoy.runFrame();
    }
  }
}
