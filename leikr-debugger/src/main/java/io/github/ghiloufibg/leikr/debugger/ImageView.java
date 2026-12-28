package io.github.ghiloufibg.leikr.debugger;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;

/** Shows an image enlarged by a whole factor. */
final class ImageView extends JComponent {

  private static final int SCALE = 2;

  private transient BufferedImage image;

  void show(final BufferedImage newImage) {
    image = newImage;
    setPreferredSize(new Dimension(newImage.getWidth() * SCALE, newImage.getHeight() * SCALE));
    revalidate();
    repaint();
  }

  @Override
  protected void paintComponent(final Graphics graphics) {
    if (image != null) {
      graphics.drawImage(image, 0, 0, image.getWidth() * SCALE, image.getHeight() * SCALE, null);
    }
  }
}
