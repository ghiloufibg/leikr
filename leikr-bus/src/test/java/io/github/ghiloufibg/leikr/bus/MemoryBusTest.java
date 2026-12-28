package io.github.ghiloufibg.leikr.bus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.ghiloufibg.leikr.core.AddressSpace;
import io.github.ghiloufibg.leikr.core.Interrupts;
import org.junit.jupiter.api.Test;

class MemoryBusTest {

  private static final class Recorder implements AddressSpace {
    int lastWrite = -1;

    @Override
    public int read(final int address) {
      return address & 0xFF;
    }

    @Override
    public void write(final int address, final int value) {
      lastWrite = address;
    }
  }

  private final Recorder cartridge = new Recorder();
  private final Recorder video = new Recorder();
  private final Recorder device = new Recorder();
  private final IoRegisters ioRegisters = new IoRegisters().map(0xFF40, 0xFF4B, device);
  private final MemoryBus bus = new MemoryBus(cartridge, video, ioRegisters, new Interrupts());

  @Test
  void addresses_reach_the_component_that_owns_them() {
    bus.write(0x7FFF, 1);
    assertThat(cartridge.lastWrite).isEqualTo(0x7FFF);
    bus.write(0xA000, 1);
    assertThat(cartridge.lastWrite).isEqualTo(0xA000);
    bus.write(0x8000, 1);
    assertThat(video.lastWrite).isEqualTo(0x8000);
    bus.write(0xFE9F, 1);
    assertThat(video.lastWrite).isEqualTo(0xFE9F);
    bus.write(0xFF44, 1);
    assertThat(device.lastWrite).isEqualTo(0xFF44);
  }

  @Test
  void echo_ram_mirrors_work_ram() {
    bus.write(0xC123, 0x42);
    assertThat(bus.read(0xE123)).isEqualTo(0x42);
    bus.write(0xFDFF, 0x99);
    assertThat(bus.read(0xDDFF)).isEqualTo(0x99);
  }

  @Test
  void high_ram_and_interrupt_enable_do_not_overlap() {
    bus.write(0xFFFE, 0x12);
    bus.write(0xFFFF, 0x1F);
    assertThat(bus.read(0xFFFE)).isEqualTo(0x12);
    assertThat(bus.read(0xFFFF)).isEqualTo(0x1F);
  }

  @Test
  void unmapped_registers_read_as_all_ones_and_ignore_writes() {
    bus.write(0xFF7F, 0);
    assertThat(bus.read(0xFF7F)).isEqualTo(0xFF);
    bus.write(0xFEA0, 0x55);
    assertThat(bus.read(0xFEA0)).isZero();
  }

  @Test
  void registers_cannot_be_mapped_outside_the_io_area() {
    assertThatIllegalArgumentException().isThrownBy(() -> ioRegisters.map(0xFF80, 0xFF81, device));
    assertThatIllegalArgumentException().isThrownBy(() -> ioRegisters.map(0xFF10, 0xFF0F, device));
  }
}
