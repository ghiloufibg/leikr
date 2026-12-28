package io.github.ghiloufibg.leikr.frontend;

import io.github.ghiloufibg.leikr.core.Button;
import io.github.ghiloufibg.leikr.system.GameBoy;
import java.util.concurrent.atomic.AtomicInteger;

/** Hands button changes from the Swing event thread over to the emulation thread. */
final class ButtonState {

  private static final Button[] BUTTONS = Button.values();

  private final AtomicInteger pressed = new AtomicInteger();

  void set(final Button button, final boolean isPressed) {
    final int bit = 1 << button.ordinal();
    pressed.updateAndGet(state -> isPressed ? state | bit : state & ~bit);
  }

  void releaseAll() {
    pressed.set(0);
  }

  /**
   * Applies what changed since the previous call, whose result the emulation thread passes back in.
   */
  int applyTo(final GameBoy gameBoy, final int previous) {
    final int current = pressed.get();
    final int changed = current ^ previous;
    for (int i = 0; changed >> i != 0; i++) {
      if ((changed >> i & 1) != 0) {
        gameBoy.setButton(BUTTONS[i], (current >> i & 1) != 0);
      }
    }
    return current;
  }
}
