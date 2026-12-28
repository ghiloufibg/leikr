package io.github.ghiloufibg.leikr.system;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ghiloufibg.leikr.core.Button;
import io.github.ghiloufibg.leikr.core.Interrupts;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PeripheralsTest {

  private static final int FASTEST = 0x05;

  private final Interrupts interrupts = new Interrupts();
  private final Timer timer = new Timer(interrupts, bits -> {});

  private boolean isRequested(final int interrupt) {
    return (interrupts.read(Interrupts.REQUEST_REGISTER) & interrupt) != 0;
  }

  private void advanceTimer(final int machineCycles) {
    for (int i = 0; i < machineCycles; i++) {
      timer.advanceMachineCycle();
    }
  }

  @Test
  void timer_reloads_one_cycle_after_overflowing() {
    timer.write(Timer.MODULO, 0x80);
    timer.write(Timer.COUNTER, 0xFF);
    timer.write(Timer.CONTROL, FASTEST);

    advanceTimer(4);
    assertThat(timer.read(Timer.COUNTER)).isZero();
    assertThat(isRequested(Interrupts.TIMER)).isFalse();

    advanceTimer(1);
    assertThat(timer.read(Timer.COUNTER)).isEqualTo(0x80);
    assertThat(isRequested(Interrupts.TIMER)).isTrue();
  }

  @Test
  void writing_the_counter_in_the_overflow_cycle_cancels_the_reload() {
    timer.write(Timer.MODULO, 0x80);
    timer.write(Timer.COUNTER, 0xFF);
    timer.write(Timer.CONTROL, FASTEST);
    advanceTimer(4);

    timer.write(Timer.COUNTER, 0x10);
    advanceTimer(1);

    assertThat(timer.read(Timer.COUNTER)).isEqualTo(0x10);
    assertThat(isRequested(Interrupts.TIMER)).isFalse();
  }

  @Test
  void resetting_the_divider_can_count_the_timer() {
    timer.write(Timer.CONTROL, FASTEST);
    advanceTimer(2);
    timer.write(Timer.DIVIDER, 0x77);
    assertThat(timer.read(Timer.DIVIDER)).isZero();
    assertThat(timer.read(Timer.COUNTER)).isEqualTo(1);
  }

  @Test
  void joypad_reports_the_selected_group_with_pressed_as_zero() {
    final Joypad joypad = new Joypad(interrupts);
    joypad.set(Button.START, true);
    joypad.set(Button.LEFT, true);

    joypad.write(Joypad.REGISTER, 0x10);
    assertThat(joypad.read(Joypad.REGISTER) & 0xF).isEqualTo(0b0111);
    joypad.write(Joypad.REGISTER, 0x20);
    assertThat(joypad.read(Joypad.REGISTER) & 0xF).isEqualTo(0b1101);
    joypad.write(Joypad.REGISTER, 0x30);
    assertThat(joypad.read(Joypad.REGISTER) & 0xF).isEqualTo(0b1111);
  }

  @Test
  void pressing_a_button_of_the_selected_group_requests_an_interrupt() {
    final Joypad joypad = new Joypad(interrupts);
    joypad.write(Joypad.REGISTER, 0x10);
    joypad.set(Button.UP, true);
    assertThat(isRequested(Interrupts.JOYPAD)).isFalse();
    joypad.set(Button.A, true);
    assertThat(isRequested(Interrupts.JOYPAD)).isTrue();
  }

  @Test
  void a_transfer_without_a_partner_receives_all_ones() {
    final List<Integer> sent = new ArrayList<>();
    final SerialPort serial = new SerialPort(interrupts);
    serial.setListener(sent::add);
    serial.write(SerialPort.DATA, 0x42);
    serial.write(SerialPort.CONTROL, 0x81);

    for (int bit = 0; bit < 7; bit++) {
      serial.onClock();
    }
    assertThat(isRequested(Interrupts.SERIAL)).isFalse();
    serial.onClock();

    assertThat(sent).containsExactly(0x42);
    assertThat(serial.read(SerialPort.DATA)).isEqualTo(0xFF);
    assertThat(serial.read(SerialPort.CONTROL) & 0x80).isZero();
    assertThat(isRequested(Interrupts.SERIAL)).isTrue();
  }

  @Test
  void a_transfer_on_the_external_clock_never_completes() {
    final SerialPort serial = new SerialPort(interrupts);
    serial.write(SerialPort.CONTROL, 0x80);
    for (int bit = 0; bit < 100; bit++) {
      serial.onClock();
    }
    assertThat(serial.read(SerialPort.CONTROL) & 0x80).isNotZero();
  }
}
