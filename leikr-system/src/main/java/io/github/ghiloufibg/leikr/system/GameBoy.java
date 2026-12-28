package io.github.ghiloufibg.leikr.system;

import io.github.ghiloufibg.leikr.apu.Apu;
import io.github.ghiloufibg.leikr.apu.SampleBuffer;
import io.github.ghiloufibg.leikr.bus.IoRegisters;
import io.github.ghiloufibg.leikr.bus.MemoryBus;
import io.github.ghiloufibg.leikr.cartridge.Cartridge;
import io.github.ghiloufibg.leikr.core.Button;
import io.github.ghiloufibg.leikr.core.Interrupts;
import io.github.ghiloufibg.leikr.core.Stateful;
import io.github.ghiloufibg.leikr.core.Timing;
import io.github.ghiloufibg.leikr.cpu.Cpu;
import io.github.ghiloufibg.leikr.cpu.Registers;
import io.github.ghiloufibg.leikr.ppu.Ppu;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * The complete machine, starting in the state the boot ROM of the original Game Boy (DMG) leaves
 * behind. Not thread-safe: all calls belong on one emulation thread.
 */
public final class GameBoy {

  private static final int DIVIDER_AFTER_BOOT = 0xABC8;

  private final Interrupts interrupts = new Interrupts();
  private final Ppu ppu = new Ppu(interrupts);
  private final SerialPort serial = new SerialPort(interrupts);
  private final Joypad joypad = new Joypad(interrupts);
  private final ObjectDma dma = new ObjectDma(ppu);
  private final Timer timer = new Timer(interrupts, this::onDividerBits);
  private final Apu apu;
  private final MemoryBus memory;
  private final SystemBus bus;
  private final Cpu cpu;
  private final long romChecksum;
  private final List<Stateful> components;

  public GameBoy(final Cartridge cartridge, final int sampleRate) {
    apu = new Apu(sampleRate);
    final IoRegisters ioRegisters =
        new IoRegisters()
            .map(Joypad.REGISTER, Joypad.REGISTER, joypad)
            .map(SerialPort.DATA, SerialPort.CONTROL, serial)
            .map(Timer.DIVIDER, Timer.CONTROL, timer)
            .map(Interrupts.REQUEST_REGISTER, Interrupts.REQUEST_REGISTER, interrupts)
            .map(Apu.FIRST_REGISTER, Apu.LAST_REGISTER, apu)
            .map(Ppu.CONTROL, Ppu.WINDOW_X, ppu)
            .map(ObjectDma.REGISTER, ObjectDma.REGISTER, dma);
    memory = new MemoryBus(cartridge, ppu, ioRegisters, interrupts);
    dma.connect(memory);
    bus = new SystemBus(memory, cartridge, ppu, apu, timer, dma, joypad);
    cpu = new Cpu(bus, interrupts);
    romChecksum = cartridge.header().romChecksum();
    components =
        List.of(interrupts, cpu, memory, ppu, apu, timer, serial, joypad, dma, bus, cartridge);
    skipBoot(cartridge.header().checksum());
  }

  private void skipBoot(final int headerChecksum) {
    final Registers registers = cpu.registers();
    // The boot ROM's last arithmetic is on the header checksum, which leaves its flags behind.
    registers.setAf(headerChecksum == 0 ? 0x0180 : 0x01B0);
    registers.setBc(0x0013);
    registers.setDe(0x00D8);
    registers.setHl(0x014D);
    registers.setSp(0xFFFE);
    registers.setPc(0x0100);
    timer.skipBoot(DIVIDER_AFTER_BOOT);
    ppu.skipBoot();
    apu.skipBoot();
    interrupts.request(Interrupts.VBLANK);
  }

  private void onDividerBits(final int fallingBits) {
    if ((fallingBits & SerialPort.CLOCK_BIT) != 0) {
      serial.onClock();
    }
    if ((fallingBits & Apu.SEQUENCER_CLOCK_BIT) != 0) {
      apu.clockSequencer();
    }
  }

  /** Runs one CPU instruction or, while the CPU sleeps, one machine cycle. */
  public void step() {
    cpu.step();
  }

  /** Runs for the duration of one frame, whether or not the screen is switched on. */
  public void runFrame() {
    runUntil(bus.clock() + Timing.CLOCKS_PER_FRAME);
  }

  public void runUntil(final long clock) {
    while (bus.clock() < clock) {
      cpu.step();
    }
  }

  /** Clocks elapsed since power-on, at {@link Timing#CLOCK_HZ}. */
  public long clock() {
    return bus.clock();
  }

  public Cpu cpu() {
    return cpu;
  }

  public Ppu ppu() {
    return ppu;
  }

  public SampleBuffer samples() {
    return apu.samples();
  }

  /** Captures the complete machine, including cartridge memory but not the ROM. */
  public byte[] saveState() {
    return SaveState.save(romChecksum, components);
  }

  /**
   * Returns to a captured state of the same game. If the state is not usable, this throws and the
   * machine keeps running from where it was.
   */
  public void loadState(final byte[] state) {
    SaveState.load(state, romChecksum, components);
  }

  /** Reads memory as the CPU would, without spending time. */
  public int peek(final int address) {
    return memory.read(address);
  }

  public void setButton(final Button button, final boolean pressed) {
    joypad.set(button, pressed);
  }

  public void setSerialListener(final IntConsumer listener) {
    serial.setListener(listener);
  }
}
