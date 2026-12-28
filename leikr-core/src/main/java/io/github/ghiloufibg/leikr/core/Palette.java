package io.github.ghiloufibg.leikr.core;

import java.util.List;

/** RGB colours of the four shades, from lightest to darkest. */
public record Palette(List<Integer> colours) {

  public static final Palette GREY = new Palette(List.of(0xFFFFFF, 0xAAAAAA, 0x555555, 0x000000));
  public static final Palette GREEN = new Palette(List.of(0xE0F8D0, 0x88C070, 0x346856, 0x081820));

  private static final int SHADES = 4;

  public Palette {
    if (colours.size() != SHADES) {
      throw new IllegalArgumentException("A palette has exactly 4 colours, got " + colours.size());
    }
    colours = List.copyOf(colours);
  }

  public int[] toRgb() {
    return colours.stream().mapToInt(Integer::intValue).toArray();
  }
}
