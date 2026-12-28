package io.github.ghiloufibg.leikr.cpu;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ghiloufibg.leikr.core.Interrupts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CpuTest {

  private static final int NOP = 0x00;
  private static final int INC_A = 0x3C;
  private static final int HALT = 0x76;
  private static final int DI = 0xF3;
  private static final int EI = 0xFB;
  private static final int START = 0xC000;

  private final FlatBus bus = new FlatBus();
  private final Interrupts interrupts = new Interrupts();
  private final Cpu cpu = new Cpu(bus, interrupts);

  private void load(final int... program) {
    System.arraycopy(program, 0, bus.memory, START, program.length);
    cpu.registers().setPc(START);
    cpu.registers().setSp(0xD000);
  }

  private void raise(final int interrupt) {
    interrupts.write(Interrupts.ENABLE_REGISTER, 0x1F);
    interrupts.request(interrupt);
  }

  private void step(final int count) {
    for (int i = 0; i < count; i++) {
      cpu.step();
    }
  }

  @Test
  void interrupt_dispatch_takes_five_cycles_and_pushes_pc() {
    load(NOP);
    cpu.setInterruptsEnabled(true);
    raise(Interrupts.TIMER);

    cpu.step();

    assertThat(bus.cycles).isEqualTo(5);
    assertThat(cpu.registers().pc()).isEqualTo(0x50);
    assertThat(cpu.interruptsEnabled()).isFalse();
    assertThat(bus.memory[0xCFFF]).isEqualTo(0xC0);
    assertThat(bus.memory[0xCFFE]).isEqualTo(0x00);
    assertThat(interrupts.pending()).isZero();
  }

  @Test
  void lowest_interrupt_bit_has_priority() {
    load(NOP);
    cpu.setInterruptsEnabled(true);
    raise(Interrupts.JOYPAD | Interrupts.LCD_STATUS);

    cpu.step();

    assertThat(cpu.registers().pc()).isEqualTo(0x48);
    assertThat(interrupts.pending()).isEqualTo(Interrupts.JOYPAD);
  }

  @Test
  void ei_takes_effect_after_the_following_instruction() {
    load(EI, INC_A, INC_A);
    raise(Interrupts.VBLANK);

    step(2);
    assertThat(cpu.registers().pc()).isEqualTo(START + 2);
    step(1);
    assertThat(cpu.registers().pc()).isEqualTo(0x40);
  }

  @Test
  void di_directly_after_ei_cancels_it() {
    load(EI, DI, NOP, NOP);
    raise(Interrupts.VBLANK);

    step(4);

    assertThat(cpu.registers().pc()).isEqualTo(START + 4);
  }

  @Test
  void halt_sleeps_until_an_interrupt_is_pending() {
    load(HALT, INC_A);
    step(10);
    assertThat(cpu.isHalted()).isTrue();

    raise(Interrupts.SERIAL);
    step(1);

    assertThat(cpu.isHalted()).isFalse();
    assertThat(cpu.registers().a()).isEqualTo(1);
  }

  @Test
  void halt_bug_reads_the_next_opcode_twice() {
    load(HALT, INC_A, NOP);
    raise(Interrupts.SERIAL);

    step(3);

    assertThat(cpu.registers().a()).isEqualTo(2);
    assertThat(cpu.registers().pc()).isEqualTo(START + 2);
  }

  @Test
  void stop_freezes_the_cpu_until_the_bus_wakes_it() {
    load(0x10, INC_A);
    step(5);
    assertThat(cpu.registers().a()).isZero();

    bus.stopped = false;
    step(1);
    assertThat(cpu.registers().a()).isEqualTo(1);
  }

  @ParameterizedTest
  @ValueSource(ints = {0xD3, 0xDB, 0xDD, 0xE3, 0xE4, 0xEB, 0xEC, 0xED, 0xF4, 0xFC, 0xFD})
  void invalidOpcodesLockUpTheCpu(final int opcode) {
    load(opcode, INC_A);
    cpu.setInterruptsEnabled(true);
    step(1);
    raise(Interrupts.VBLANK);
    step(10);

    assertThat(cpu.isLockedUp()).isTrue();
    assertThat(cpu.registers().a()).isZero();
    assertThat(cpu.registers().pc()).isEqualTo(START + 1);
  }
}
