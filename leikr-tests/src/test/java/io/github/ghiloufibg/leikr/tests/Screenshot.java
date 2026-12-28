package io.github.ghiloufibg.leikr.tests;

import io.github.ghiloufibg.leikr.core.Palette;
import io.github.ghiloufibg.leikr.ppu.Ppu;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Compares frames with the reference images that accompany the test ROMs. */
final class Screenshot {

  private static final int RGB = 0xFFFFFF;

  private Screenshot() {}

  static int differingPixels(final byte[] frame, final Path reference) {
    final int[] palette = Palette.GREY.toRgb();
    final BufferedImage expected = read(reference);
    if (expected.getWidth() != Ppu.WIDTH || expected.getHeight() != Ppu.HEIGHT) {
      throw new IllegalArgumentException("Not a Game Boy screenshot: " + reference);
    }
    int differences = 0;
    for (int i = 0; i < frame.length; i++) {
      if ((expected.getRGB(i % Ppu.WIDTH, i / Ppu.WIDTH) & RGB) != palette[frame[i]]) {
        differences++;
      }
    }
    return differences;
  }

  static void write(final byte[] frame, final Path target) {
    final int[] palette = Palette.GREY.toRgb();
    final BufferedImage image =
        new BufferedImage(Ppu.WIDTH, Ppu.HEIGHT, BufferedImage.TYPE_INT_RGB);
    for (int i = 0; i < frame.length; i++) {
      image.setRGB(i % Ppu.WIDTH, i / Ppu.WIDTH, palette[frame[i]]);
    }
    try {
      Files.createDirectories(target.getParent());
      ImageIO.write(image, "png", target.toFile());
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static BufferedImage read(final Path file) {
    try {
      return ImageIO.read(file.toFile());
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
