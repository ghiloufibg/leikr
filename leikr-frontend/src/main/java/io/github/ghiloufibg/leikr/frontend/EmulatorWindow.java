package io.github.ghiloufibg.leikr.frontend;

import io.github.ghiloufibg.leikr.core.EmulatorConfig;
import io.github.ghiloufibg.leikr.core.LeikrException;
import io.github.ghiloufibg.leikr.debugger.DebuggerCommand;
import io.github.ghiloufibg.leikr.debugger.DebuggerWindow;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.function.ObjIntConsumer;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.filechooser.FileNameExtensionFilter;

/** The main window. Lives on the Swing event thread. */
final class EmulatorWindow extends JFrame implements EmulationSession.Listener {

  private static final String NAME = "Leikr";
  private static final int STATE_SLOTS = 9;
  private static final int NOTICE_MILLISECONDS = 2_000;

  private final transient EmulatorConfig config;
  private final transient ButtonState buttons = new ButtonState();
  private final ScreenPanel screen;

  private transient EmulationSession session;
  private transient Path rom;
  private DebuggerWindow debuggerWindow;

  EmulatorWindow(final EmulatorConfig config) {
    super(NAME);
    this.config = config;
    screen = new ScreenPanel(config.palette(), config.windowScale());
    add(screen);
    setJMenuBar(menuBar());
    addKeyListener(new Keyboard(buttons));
    addWindowListener(new Lifecycle());
    setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
    pack();
    setLocationByPlatform(true);
  }

  private final class Lifecycle extends WindowAdapter {

    @Override
    public void windowClosing(final WindowEvent event) {
      stopSession();
      if (debuggerWindow != null) {
        debuggerWindow.dispose();
      }
      dispose();
    }

    /** Key releases go to the newly focused window, so nothing may stay pressed. */
    @Override
    public void windowDeactivated(final WindowEvent event) {
      buttons.releaseAll();
    }
  }

  private JMenuBar menuBar() {
    final JMenu game = new JMenu("Game");
    game.add(item("Open...", KeyEvent.VK_O, this::chooseRom));
    game.add(item("Reset", KeyEvent.VK_R, this::reset));
    final JMenu states = new JMenu("States");
    for (int slot = 1; slot <= STATE_SLOTS; slot++) {
      states.add(stateItem("Load state ", slot, 0, EmulationSession::loadState));
    }
    states.addSeparator();
    for (int slot = 1; slot <= STATE_SLOTS; slot++) {
      states.add(
          stateItem("Save state ", slot, InputEvent.SHIFT_DOWN_MASK, EmulationSession::saveState));
    }
    final JMenu tools = new JMenu("Tools");
    tools.add(item("Debugger", KeyEvent.VK_D, this::openDebugger));
    final JMenuBar bar = new JMenuBar();
    bar.add(game);
    bar.add(states);
    bar.add(tools);
    return bar;
  }

  private JMenuItem stateItem(
      final String text,
      final int slot,
      final int modifiers,
      final ObjIntConsumer<EmulationSession> action) {
    return item(
        text + slot,
        KeyStroke.getKeyStroke(KeyEvent.VK_F1 + slot - 1, modifiers),
        () -> {
          if (session != null) {
            action.accept(session, slot);
          }
        });
  }

  private static JMenuItem item(final String text, final int key, final Runnable action) {
    return item(text, KeyStroke.getKeyStroke(key, InputEvent.CTRL_DOWN_MASK), action);
  }

  private static JMenuItem item(
      final String text, final KeyStroke shortcut, final Runnable action) {
    final JMenuItem item = new JMenuItem(text);
    item.setAccelerator(shortcut);
    item.addActionListener(event -> action.run());
    return item;
  }

  private void chooseRom() {
    final JFileChooser chooser =
        new JFileChooser(rom == null ? null : rom.toAbsolutePath().getParent().toFile());
    chooser.setFileFilter(new FileNameExtensionFilter("Game Boy ROMs", "gb", "gbc"));
    if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
      open(chooser.getSelectedFile().toPath());
    }
  }

  private void reset() {
    if (rom != null) {
      open(rom);
    }
  }

  void open(final Path newRom) {
    stopSession();
    try {
      session = EmulationSession.start(config, newRom, buttons, this);
      rom = newRom;
      setTitle(gameTitle());
      observeSession();
    } catch (final LeikrException e) {
      setTitle(NAME);
      showError(e);
    }
  }

  private String gameTitle() {
    return session == null || session.title().isEmpty() ? NAME : session.title() + " - " + NAME;
  }

  private void stopSession() {
    if (session != null) {
      session.stop();
      session = null;
    }
  }

  private void openDebugger() {
    if (debuggerWindow == null) {
      debuggerWindow = new DebuggerWindow(this::sendToSession);
      debuggerWindow.addWindowListener(
          new WindowAdapter() {
            @Override
            public void windowClosing(final WindowEvent event) {
              closeDebugger();
            }
          });
    }
    debuggerWindow.setVisible(true);
    observeSession();
  }

  /** A game must not stay frozen once the window that could resume it is gone. */
  private void closeDebugger() {
    if (session != null) {
      session.observe(null);
      session.send(new DebuggerCommand.Resume());
    }
  }

  private void observeSession() {
    if (session != null && debuggerWindow != null && debuggerWindow.isVisible()) {
      session.observe(snapshot -> SwingUtilities.invokeLater(() -> debuggerWindow.show(snapshot)));
    }
  }

  private void sendToSession(final DebuggerCommand command) {
    if (session != null) {
      session.send(command);
    }
  }

  @Override
  public void onFrame(final byte[] shades) {
    screen.showFrame(shades);
  }

  @Override
  public void onError(final LeikrException error) {
    SwingUtilities.invokeLater(() -> showError(error));
  }

  /** Saving changes nothing on the screen, so the title confirms it for a moment. */
  @Override
  public void onStateSaved(final int slot) {
    SwingUtilities.invokeLater(
        () -> {
          setTitle(gameTitle() + " - state " + slot + " saved");
          final Timer timer = new Timer(NOTICE_MILLISECONDS, event -> setTitle(gameTitle()));
          timer.setRepeats(false);
          timer.start();
        });
  }

  private void showError(final LeikrException error) {
    JOptionPane.showMessageDialog(this, error.getMessage(), NAME, JOptionPane.ERROR_MESSAGE);
  }
}
