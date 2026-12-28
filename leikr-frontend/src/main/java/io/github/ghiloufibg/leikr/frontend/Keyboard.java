package io.github.ghiloufibg.leikr.frontend;

import io.github.ghiloufibg.leikr.core.Button;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.Map;

/** Maps keys to Game Boy buttons. */
final class Keyboard extends KeyAdapter {

  static final Map<Integer, Button> KEYS =
      Map.of(
          KeyEvent.VK_RIGHT, Button.RIGHT,
          KeyEvent.VK_LEFT, Button.LEFT,
          KeyEvent.VK_UP, Button.UP,
          KeyEvent.VK_DOWN, Button.DOWN,
          KeyEvent.VK_X, Button.A,
          KeyEvent.VK_Z, Button.B,
          KeyEvent.VK_BACK_SPACE, Button.SELECT,
          KeyEvent.VK_ENTER, Button.START);

  private final ButtonState buttons;

  Keyboard(final ButtonState buttons) {
    this.buttons = buttons;
  }

  @Override
  public void keyPressed(final KeyEvent event) {
    update(event, true);
  }

  @Override
  public void keyReleased(final KeyEvent event) {
    update(event, false);
  }

  private void update(final KeyEvent event, final boolean pressed) {
    final Button button = KEYS.get(event.getKeyCode());
    if (button != null) {
      buttons.set(button, pressed);
    }
  }
}
