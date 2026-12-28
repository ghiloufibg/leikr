package io.github.ghiloufibg.leikr.core;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Reads and writes the files that keep a player's progress. */
public final class SaveFiles {

  private SaveFiles() {}

  /** Replaces the extension of a ROM file, for example {@code .gb} with {@code .sav}. */
  public static Path besideRom(final Path rom, final String extension) {
    final String name = rom.getFileName().toString();
    final int dot = name.lastIndexOf('.');
    return rom.resolveSibling((dot > 0 ? name.substring(0, dot) : name) + extension);
  }

  public static byte[] read(final Path file) {
    try {
      return Files.readAllBytes(file);
    } catch (final IOException e) {
      throw new LeikrSaveException("Cannot read the save file " + file, e);
    }
  }

  /** Replaces the file in one step, so the previous one survives if anything goes wrong. */
  public static void write(final Path file, final byte[] content) {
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
