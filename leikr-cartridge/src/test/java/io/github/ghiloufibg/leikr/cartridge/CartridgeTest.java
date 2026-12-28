package io.github.ghiloufibg.leikr.cartridge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.ghiloufibg.leikr.core.LeikrCartridgeException;
import io.github.ghiloufibg.leikr.core.LeikrRomException;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class CartridgeTest {

  private static final int ENABLE_RAM = 0x0A;

  private static int bankAt(final Cartridge cartridge, final int address) {
    return cartridge.read(address + 1) << 8 | cartridge.read(address);
  }

  @Test
  void header_fields_are_decoded() {
    final CartridgeHeader header = CartridgeHeader.parse(TestRom.create(0x03, 2, 3));
    assertThat(header.title()).isEqualTo("TEST");
    assertThat(header.romSize()).isEqualTo(0x20000);
    assertThat(header.ramSize()).isEqualTo(0x8000);
    assertThat(header.hasBattery()).isTrue();
  }

  @Test
  void a_file_too_short_for_a_header_is_rejected() {
    assertThatThrownBy(() -> Cartridge.load(new byte[0x100]))
        .isInstanceOf(LeikrRomException.class)
        .hasMessageContaining("truncated");
  }

  @Test
  void a_file_shorter_than_declared_is_rejected() {
    final byte[] rom = Arrays.copyOf(TestRom.create(0x01, 3, 0), 0x8000);
    assertThatThrownBy(() -> Cartridge.load(rom))
        .isInstanceOf(LeikrRomException.class)
        .hasMessageContaining("truncated");
  }

  @Test
  void a_wrong_header_checksum_is_rejected() {
    final byte[] rom = TestRom.create(0x00, 0, 0);
    rom[0x134] ^= 1;
    assertThatThrownBy(() -> Cartridge.load(rom))
        .isInstanceOf(LeikrRomException.class)
        .hasMessageContaining("corrupt");
  }

  @Test
  void unknown_size_codes_are_rejected() {
    final byte[] badRom = TestRom.create(0x00, 0, 0);
    badRom[0x148] = 0x52;
    TestRom.updateChecksum(badRom);
    assertThatThrownBy(() -> Cartridge.load(badRom)).hasMessageContaining("ROM size code 52");

    final byte[] badRam = TestRom.create(0x00, 0, 9);
    assertThatThrownBy(() -> Cartridge.load(badRam)).hasMessageContaining("RAM size code 09");
  }

  @Test
  void an_unknown_cartridge_type_is_rejected_by_name() {
    assertThatThrownBy(() -> Cartridge.load(TestRom.create(0xFC, 0, 0)))
        .isInstanceOf(LeikrCartridgeException.class)
        .hasMessageContaining("FC")
        .hasMessageContaining("TEST");
  }

  @Test
  void rom_only_ignores_writes_to_rom() {
    final Cartridge cartridge = Cartridge.load(TestRom.create(0x00, 0, 0));
    cartridge.write(0x4000, 0x55);
    assertThat(bankAt(cartridge, 0x4000)).isEqualTo(1);
    assertThat(cartridge.read(0xA000)).isEqualTo(0xFF);
  }

  @Test
  void mbc1_never_selects_bank_zero_in_the_upper_area() {
    final Cartridge cartridge = Cartridge.load(TestRom.create(0x01, 6, 0));
    assertThat(cartridge).isInstanceOf(Mbc1.class);
    cartridge.write(0x2000, 0);
    assertThat(bankAt(cartridge, 0x4000)).isEqualTo(1);
    cartridge.write(0x4000, 1);
    assertThat(bankAt(cartridge, 0x4000)).isEqualTo(0x21);
  }

  @Test
  void mbc1_advanced_mode_banks_the_lower_area() {
    final Cartridge cartridge = Cartridge.load(TestRom.create(0x01, 6, 0));
    cartridge.write(0x4000, 2);
    assertThat(bankAt(cartridge, 0x0000)).isZero();
    cartridge.write(0x6000, 1);
    assertThat(bankAt(cartridge, 0x0000)).isEqualTo(0x40);
  }

  @Test
  void ram_is_only_accessible_while_enabled() {
    final Cartridge cartridge = Cartridge.load(TestRom.create(0x03, 0, 2));
    cartridge.write(0xA000, 0x42);
    assertThat(cartridge.read(0xA000)).isEqualTo(0xFF);

    cartridge.write(0x0000, ENABLE_RAM);
    cartridge.write(0xA000, 0x42);
    assertThat(cartridge.read(0xA000)).isEqualTo(0x42);

    cartridge.write(0x0000, 0);
    assertThat(cartridge.read(0xA000)).isEqualTo(0xFF);
  }

  @Test
  void mbc2_address_bit_8_chooses_between_bank_and_ram_registers() {
    final Cartridge cartridge = Cartridge.load(TestRom.create(0x05, 3, 0));
    cartridge.write(0x2100, 5);
    assertThat(bankAt(cartridge, 0x4000)).isEqualTo(5);
    cartridge.write(0x2000, 7);
    assertThat(bankAt(cartridge, 0x4000)).isEqualTo(5);
    cartridge.write(0x0100, 0);
    assertThat(bankAt(cartridge, 0x4000)).isEqualTo(1);
  }

  @Test
  void mbc2_ram_holds_512_mirrored_half_bytes() {
    final Cartridge cartridge = Cartridge.load(TestRom.create(0x05, 0, 0));
    cartridge.write(0xA000, 0x35);
    assertThat(cartridge.read(0xA000)).isEqualTo(0xFF);
    cartridge.write(0x0000, ENABLE_RAM);
    cartridge.write(0xA000, 0x35);
    assertThat(cartridge.read(0xA000)).isEqualTo(0xF5);
    assertThat(cartridge.read(0xA200)).isEqualTo(0xF5);
    assertThat(cartridge.read(0xA1FF)).isEqualTo(0xF0);
  }

  @Test
  void mbc3_banks_rom_and_ram() {
    final Cartridge cartridge = Cartridge.load(TestRom.create(0x13, 6, 3));
    cartridge.write(0x2000, 0x7F);
    assertThat(bankAt(cartridge, 0x4000)).isEqualTo(0x7F);
    cartridge.write(0x2000, 0);
    assertThat(bankAt(cartridge, 0x4000)).isEqualTo(1);

    cartridge.write(0x0000, ENABLE_RAM);
    cartridge.write(0x4000, 3);
    cartridge.write(0xA000, 0x33);
    cartridge.write(0x4000, 0);
    assertThat(cartridge.read(0xA000)).isZero();
    cartridge.write(0x4000, 3);
    assertThat(cartridge.read(0xA000)).isEqualTo(0x33);
  }

  @Test
  void mbc5_reaches_all_512_banks_including_zero() {
    final Cartridge cartridge = Cartridge.load(TestRom.create(0x19, 8, 0));
    cartridge.write(0x3000, 1);
    cartridge.write(0x2000, 0xFF);
    assertThat(bankAt(cartridge, 0x4000)).isEqualTo(0x1FF);
    cartridge.write(0x3000, 0);
    cartridge.write(0x2000, 0);
    assertThat(bankAt(cartridge, 0x4000)).isZero();
  }

  @Test
  void mbc5_rumble_bit_does_not_change_the_ram_bank() {
    final Cartridge cartridge = Cartridge.load(TestRom.create(0x1E, 0, 3));
    cartridge.write(0x0000, ENABLE_RAM);
    cartridge.write(0x4000, 1);
    cartridge.write(0xA000, 0x77);
    cartridge.write(0x4000, 9);
    assertThat(cartridge.read(0xA000)).isEqualTo(0x77);
  }
}
