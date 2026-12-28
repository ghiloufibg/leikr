package io.github.ghiloufibg.leikr.core;

/** The IF and IE registers. */
public final class Interrupts implements AddressSpace, Stateful {

  public static final int VBLANK = 0x01;
  public static final int LCD_STATUS = 0x02;
  public static final int TIMER = 0x04;
  public static final int SERIAL = 0x08;
  public static final int JOYPAD = 0x10;

  public static final int REQUEST_REGISTER = 0xFF0F;
  public static final int ENABLE_REGISTER = 0xFFFF;

  private static final int ALL = 0x1F;
  private static final int UNUSED_REQUEST_BITS = 0xE0;

  private int requested;
  private int enabled;

  public void request(final int interrupt) {
    requested |= interrupt;
  }

  public void acknowledge(final int interrupt) {
    requested &= ~interrupt;
  }

  public int pending() {
    return requested & enabled & ALL;
  }

  @Override
  public int read(final int address) {
    return address == ENABLE_REGISTER ? enabled : requested | UNUSED_REQUEST_BITS;
  }

  @Override
  public void write(final int address, final int value) {
    if (address == ENABLE_REGISTER) {
      enabled = value;
    } else {
      requested = value & ALL;
    }
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInt(requested);
    out.putInt(enabled);
  }

  @Override
  public void loadState(final StateReader in) {
    requested = in.getInt();
    enabled = in.getInt();
  }
}
