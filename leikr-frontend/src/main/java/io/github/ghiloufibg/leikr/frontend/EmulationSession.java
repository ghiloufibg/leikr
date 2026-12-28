package io.github.ghiloufibg.leikr.frontend;

import io.github.ghiloufibg.leikr.apu.SampleBuffer;
import io.github.ghiloufibg.leikr.cartridge.BatterySave;
import io.github.ghiloufibg.leikr.cartridge.Cartridge;
import io.github.ghiloufibg.leikr.core.EmulatorConfig;
import io.github.ghiloufibg.leikr.core.LeikrAudioException;
import io.github.ghiloufibg.leikr.core.LeikrException;
import io.github.ghiloufibg.leikr.core.LeikrLogging;
import io.github.ghiloufibg.leikr.core.LeikrRomException;
import io.github.ghiloufibg.leikr.core.LeikrSaveException;
import io.github.ghiloufibg.leikr.core.SaveFiles;
import io.github.ghiloufibg.leikr.debugger.Debugger;
import io.github.ghiloufibg.leikr.debugger.DebuggerCommand;
import io.github.ghiloufibg.leikr.debugger.DebuggerSnapshot;
import io.github.ghiloufibg.leikr.system.GameBoy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;

/** One running game. The machine is only ever touched by this session's own thread. */
final class EmulationSession {

  /** Where the session reports to. All calls come from the emulation thread. */
  interface Listener {

    /** The array is reused for later frames and must be copied before returning. */
    void onFrame(byte[] shades);

    void onError(LeikrException error);

    void onStateSaved(int slot);
  }

  private static final System.Logger LOGGER = LeikrLogging.logger(EmulationSession.class);
  private static final int FRAMES_BETWEEN_SAVES = 300;
  private static final int FRAMES_BETWEEN_SNAPSHOTS = 30;
  private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(10);

  private final EmulatorConfig config;
  private final Cartridge cartridge;
  private final BatterySave save;
  private final GameBoy gameBoy;
  private final Debugger debugger;
  private final ButtonState buttons;
  private final Listener listener;
  private final Thread thread;
  private final Path rom;
  private final Queue<Runnable> commands = new ConcurrentLinkedQueue<>();

  private volatile boolean running = true;
  private volatile Consumer<DebuggerSnapshot> snapshots;

  private EmulationSession(
      final EmulatorConfig config,
      final Path rom,
      final ButtonState buttons,
      final Listener listener) {
    this.config = config;
    this.rom = rom;
    this.buttons = buttons;
    this.listener = listener;
    cartridge = Cartridge.load(readRom(rom));
    save = new BatterySave(SaveFiles.besideRom(rom, ".sav"), InstantSource.system());
    save.load(cartridge);
    gameBoy = new GameBoy(cartridge, config.sampleRate());
    debugger = new Debugger(gameBoy);
    thread = new Thread(this::run, "leikr-emulation");
  }

  /** Loads the game and its save and starts playing. Throws if either cannot be used. */
  static EmulationSession start(
      final EmulatorConfig config,
      final Path rom,
      final ButtonState buttons,
      final Listener listener) {
    final EmulationSession session = new EmulationSession(config, rom, buttons, listener);
    session.thread.start();
    return session;
  }

  private static byte[] readRom(final Path rom) {
    try {
      return Files.readAllBytes(rom);
    } catch (final IOException e) {
      throw new LeikrRomException("Cannot read the ROM file " + rom, e);
    }
  }

  String title() {
    return cartridge.header().title();
  }

  void send(final DebuggerCommand command) {
    commands.add(() -> debugger.execute(command));
  }

  void saveState(final int slot) {
    commands.add(
        () -> {
          SaveFiles.write(stateFile(slot), gameBoy.saveState());
          listener.onStateSaved(slot);
        });
  }

  void loadState(final int slot) {
    commands.add(
        () -> {
          final Path file = stateFile(slot);
          if (!Files.exists(file)) {
            throw new LeikrSaveException("There is no saved state in slot " + slot);
          }
          gameBoy.loadState(SaveFiles.read(file));
        });
  }

  private Path stateFile(final int slot) {
    return SaveFiles.besideRom(rom, ".state" + slot);
  }

  /** Delivers debugger snapshots to the consumer until it is replaced; null switches them off. */
  void observe(final Consumer<DebuggerSnapshot> consumer) {
    snapshots = consumer;
  }

  /** Stops the game and waits until its save file is written. */
  void stop() {
    running = false;
    LockSupport.unpark(thread);
    try {
      thread.join();
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private void run() {
    LOGGER.log(System.Logger.Level.INFO, "Playing \"{0}\"", title());
    AudioOutput audio = AudioOutput.open(config);
    try {
      final SampleBuffer samples = gameBoy.samples();
      final short[] drained = new short[samples.capacity()];
      int pressed = 0;
      for (long frame = 0; running; frame++) {
        final boolean commanded = executeCommands();
        if (debugger.isPaused()) {
          if (commanded) {
            listener.onFrame(gameBoy.ppu().frame());
          }
          publishSnapshot(commanded);
          LockSupport.parkNanos(PAUSE_NANOS);
          continue;
        }
        pressed = buttons.applyTo(gameBoy, pressed);
        debugger.runFrame();
        listener.onFrame(gameBoy.ppu().frame());
        publishSnapshot(debugger.isPaused() || frame % FRAMES_BETWEEN_SNAPSHOTS == 0);
        audio = play(audio, drained, samples.drainTo(drained));
        if (frame % FRAMES_BETWEEN_SAVES == FRAMES_BETWEEN_SAVES - 1) {
          store();
        }
      }
    } finally {
      audio.close();
      store();
    }
  }

  private boolean executeCommands() {
    boolean any = false;
    for (Runnable command = commands.poll(); command != null; command = commands.poll()) {
      runReportingErrors(command);
      any = true;
    }
    return any;
  }

  /** A failed command, such as loading an empty slot, must not end the game. */
  private void runReportingErrors(final Runnable command) {
    try {
      command.run();
    } catch (final LeikrException e) {
      LOGGER.log(System.Logger.Level.ERROR, "The command failed", e);
      listener.onError(e);
    }
  }

  private void publishSnapshot(final boolean due) {
    final Consumer<DebuggerSnapshot> consumer = snapshots;
    if (due && consumer != null) {
      consumer.accept(debugger.snapshot());
    }
  }

  /** Falls back to silence if the audio device disappears, for example when it is unplugged. */
  private AudioOutput play(final AudioOutput audio, final short[] samples, final int count) {
    try {
      audio.write(samples, count);
      return audio;
    } catch (final LeikrAudioException e) {
      LOGGER.log(System.Logger.Level.WARNING, "Continuing without sound", e);
      audio.close();
      return new SilentOutput(config.sampleRate());
    }
  }

  private void store() {
    try {
      save.storeIfChanged(cartridge);
    } catch (final LeikrException e) {
      LOGGER.log(System.Logger.Level.ERROR, "The game could not be saved", e);
      listener.onError(e);
    }
  }
}
