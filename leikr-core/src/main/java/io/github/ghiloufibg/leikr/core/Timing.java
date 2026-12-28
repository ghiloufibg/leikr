package io.github.ghiloufibg.leikr.core;

public final class Timing {

  public static final int CLOCK_HZ = 4_194_304;
  public static final int CLOCKS_PER_MACHINE_CYCLE = 4;
  public static final int DOTS_PER_LINE = 456;
  public static final int LINES_PER_FRAME = 154;
  public static final int CLOCKS_PER_FRAME = DOTS_PER_LINE * LINES_PER_FRAME;

  private Timing() {}
}
