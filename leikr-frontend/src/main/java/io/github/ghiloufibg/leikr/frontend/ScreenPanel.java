package io.github.ghiloufibg.leikr.frontend;

import io.github.ghiloufibg.leikr.core.Palette;
import io.github.ghiloufibg.leikr.ppu.Ppu;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import javax.swing.JComponent;

/** Shows frames at the largest whole multiple that fits, so that every pixel stays square. */
final class ScreenPanel extends JComponent {

  private final int[] colours;
  private final transient BufferedImage image =
      new BufferedImage(Ppu.WIDTH, Ppu.HEIGHT, BufferedImage.TYPE_INT_RGB);
  private final int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();

  ScreenPanel(final Palette palette, final int scale) {
    colours = palette.toRgb();
    setPreferredSize(new Dimension(Ppu.WIDTH * scale, Ppu.HEIGHT * scale));
    setOpaque(true);
    showFrame(new byte[Ppu.WIDTH * Ppu.HEIGHT]);
  }

  /** May be called from any thread. */
  void showFrame(final byte[] shades) {
    synchronized (image) {
      for (int i = 0; i < pixels.length; i++) {
        pixels[i] = colours[shades[i]];
      }
    }
    repaint();
  }

  @Override
  protected void paintComponent(final Graphics graphics) {
    final int scale = Math.max(1, Math.min(getWidth() / Ppu.WIDTH, getHeight() / Ppu.HEIGHT));
    final int width = Ppu.WIDTH * scale;
    final int height = Ppu.HEIGHT * scale;
    graphics.setColor(Color.BLACK);
    graphics.fillRect(0, 0, getWidth(), getHeight());
    synchronized (image) {
      graphics.drawImage(
          image, (getWidth() - width) / 2, (getHeight() - height) / 2, width, height, null);
    }
  }
}
