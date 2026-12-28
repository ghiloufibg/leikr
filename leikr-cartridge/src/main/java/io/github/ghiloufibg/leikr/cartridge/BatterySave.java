package io.github.ghiloufibg.leikr.cartridge;

import io.github.ghiloufibg.leikr.core.LeikrSaveException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.InstantSource;
import java.util.Arrays;
import java.util.Optional;

/**
 * Keeps battery-backed cartridge memory in a {@code .sav} file: the raw RAM, followed for clock
 * cartridges by the 48-byte clock block that other emulators use as well.
 */
public final class BatterySave {

  private static final int CLOCK_BLOCK_SIZE =
      2 * RealTimeClock.REGISTERS * Integer.BYTES + Long.BYTES;

  private final Path file;
  private final InstantSource time;
  private byte[] lastStoredRam;

  public BatterySave(final Path file, final InstantSource time) {
    this.file = file;
    this.time = time;
  }

  /** Replaces the extension of the ROM file with {@code .sav}. */
  public static Path fileFor(final Path rom) {
    final String name = rom.getFileName().toString();
    final int dot = name.lastIndexOf('.');
    return rom.resolveSibling((dot > 0 ? name.substring(0, dot) : name) + ".sav");
  }

  /** Restores the cartridge. Does nothing if it has no battery or was never saved. */
  public void load(final Cartridge cartridge) {
    if (!cartridge.header().hasBattery() || !Files.exists(file)) {
      return;
    }
    final byte[] content = readFile();
    final int ramSize = cartridge.ram().size();
    final Optional<RealTimeClock> clock = clockOf(cartridge);
    final boolean hasClockBlock = clock.isPresent() && content.length == ramSize + CLOCK_BLOCK_SIZE;
    if (content.length != ramSize && !hasClockBlock) {
      throw new LeikrSaveException(
          "The save file %s is corrupt: %d bytes do not fit a cartridge with %d bytes of RAM"
              .formatted(file, content.length, ramSize));
    }
    cartridge.ram().restore(content);
    lastStoredRam = cartridge.ram().copy();
    if (hasClockBlock) {
      restoreClock(clock.get(), ByteBuffer.wrap(content, ramSize, CLOCK_BLOCK_SIZE));
    }
  }

  private void restoreClock(final RealTimeClock clock, final ByteBuffer block) {
    block.order(ByteOrder.LITTLE_ENDIAN);
    clock.restore(readRegisters(block), readRegisters(block));
    clock.advanceSeconds(time.instant().getEpochSecond() - block.getLong());
  }

  private static int[] readRegisters(final ByteBuffer block) {
    final int[] registers = new int[RealTimeClock.REGISTERS];
    for (int i = 0; i < registers.length; i++) {
      registers[i] = block.getInt();
    }
    return registers;
  }

  /**
   * Writes the cartridge memory unless it still equals the last saved one. Clock cartridges are
   * always written, because their file also records when the game was last running.
   */
  public void storeIfChanged(final Cartridge cartridge) {
    if (clockOf(cartridge).isPresent() || !Arrays.equals(cartridge.ram().copy(), lastStoredRam)) {
      store(cartridge);
    }
  }

  /** Writes the cartridge memory. The previous file survives if anything goes wrong. */
  public void store(final Cartridge cartridge) {
    if (!cartridge.header().hasBattery()) {
      return;
    }
    final byte[] ram = cartridge.ram().copy();
    final Optional<RealTimeClock> clock = clockOf(cartridge);
    final ByteBuffer content =
        ByteBuffer.allocate(ram.length + (clock.isPresent() ? CLOCK_BLOCK_SIZE : 0))
            .order(ByteOrder.LITTLE_ENDIAN)
            .put(ram);
    clock.ifPresent(present -> writeClock(present, content));
    writeFile(content.array());
    lastStoredRam = ram;
  }

  private void writeClock(final RealTimeClock clock, final ByteBuffer content) {
    for (final int register : clock.liveRegisters()) {
      content.putInt(register);
    }
    for (final int register : clock.latchedRegisters()) {
      content.putInt(register);
    }
    content.putLong(time.instant().getEpochSecond());
  }

  private static Optional<RealTimeClock> clockOf(final Cartridge cartridge) {
    return cartridge instanceof final Mbc3 mbc3 ? mbc3.clock() : Optional.empty();
  }

  private byte[] readFile() {
    try {
      return Files.readAllBytes(file);
    } catch (final IOException e) {
      throw new LeikrSaveException("Cannot read the save file " + file, e);
    }
  }

  private void writeFile(final byte[] content) {
    final Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
    try {
      Files.write(temporary, content);
      try {
        Files.move(
            temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (final AtomicMoveNotSupportedException e) {
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
      }
    } catch (final IOException e) {
      throw new LeikrSaveException("Cannot write the save file " + file, e);
    }
  }
}
