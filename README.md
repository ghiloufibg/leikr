# Leikr

A Game Boy emulator for the JVM, written from scratch in Java with zero runtime dependencies.

## Build

Requires Java 25 and Maven.

```sh
scripts/install-hooks.sh        # once, enables the Git hooks
scripts/download-test-roms.sh   # once, fetches the test ROMs
mvn verify                      # fast checks
mvn verify -Pfull               # every instruction vector and test ROM
```

## Mooneye test suite

Tests written for other Game Boy models are left out.

<!-- mooneye:start -->
86 of 94 tests pass.

| Test | Result |
|---|---|
| `acceptance/add_sp_e_timing` | pass |
| `acceptance/bits/mem_oam` | pass |
| `acceptance/bits/reg_f` | pass |
| `acceptance/bits/unused_hwio-GS` | pass |
| `acceptance/boot_div-dmgABCmgb` | pass |
| `acceptance/boot_hwio-dmgABCmgb` | **fail** |
| `acceptance/boot_regs-dmgABC` | pass |
| `acceptance/call_cc_timing` | pass |
| `acceptance/call_cc_timing2` | pass |
| `acceptance/call_timing` | pass |
| `acceptance/call_timing2` | pass |
| `acceptance/di_timing-GS` | pass |
| `acceptance/div_timing` | pass |
| `acceptance/ei_sequence` | pass |
| `acceptance/ei_timing` | pass |
| `acceptance/halt_ime0_ei` | pass |
| `acceptance/halt_ime0_nointr_timing` | pass |
| `acceptance/halt_ime1_timing` | pass |
| `acceptance/halt_ime1_timing2-GS` | pass |
| `acceptance/if_ie_registers` | pass |
| `acceptance/instr/daa` | pass |
| `acceptance/interrupts/ie_push` | pass |
| `acceptance/intr_timing` | pass |
| `acceptance/jp_cc_timing` | pass |
| `acceptance/jp_timing` | pass |
| `acceptance/ld_hl_sp_e_timing` | pass |
| `acceptance/oam_dma/basic` | pass |
| `acceptance/oam_dma/reg_read` | pass |
| `acceptance/oam_dma/sources-GS` | pass |
| `acceptance/oam_dma_restart` | pass |
| `acceptance/oam_dma_start` | pass |
| `acceptance/oam_dma_timing` | pass |
| `acceptance/pop_timing` | pass |
| `acceptance/ppu/hblank_ly_scx_timing-GS` | pass |
| `acceptance/ppu/intr_1_2_timing-GS` | pass |
| `acceptance/ppu/intr_2_0_timing` | pass |
| `acceptance/ppu/intr_2_mode0_timing` | pass |
| `acceptance/ppu/intr_2_mode0_timing_sprites` | pass |
| `acceptance/ppu/intr_2_mode3_timing` | pass |
| `acceptance/ppu/intr_2_oam_ok_timing` | pass |
| `acceptance/ppu/lcdon_timing-GS` | pass |
| `acceptance/ppu/lcdon_write_timing-GS` | pass |
| `acceptance/ppu/stat_irq_blocking` | pass |
| `acceptance/ppu/stat_lyc_onoff` | pass |
| `acceptance/ppu/vblank_stat_intr-GS` | pass |
| `acceptance/push_timing` | pass |
| `acceptance/rapid_di_ei` | pass |
| `acceptance/ret_cc_timing` | pass |
| `acceptance/ret_timing` | pass |
| `acceptance/reti_intr_timing` | pass |
| `acceptance/reti_timing` | pass |
| `acceptance/rst_timing` | pass |
| `acceptance/serial/boot_sclk_align-dmgABCmgb` | pass |
| `acceptance/timer/div_write` | pass |
| `acceptance/timer/rapid_toggle` | pass |
| `acceptance/timer/tim00` | pass |
| `acceptance/timer/tim00_div_trigger` | pass |
| `acceptance/timer/tim01` | pass |
| `acceptance/timer/tim01_div_trigger` | pass |
| `acceptance/timer/tim10` | pass |
| `acceptance/timer/tim10_div_trigger` | pass |
| `acceptance/timer/tim11` | pass |
| `acceptance/timer/tim11_div_trigger` | pass |
| `acceptance/timer/tima_reload` | pass |
| `acceptance/timer/tima_write_reloading` | pass |
| `acceptance/timer/tma_write_reloading` | pass |
| `emulator-only/mbc1/bits_bank1` | pass |
| `emulator-only/mbc1/bits_bank2` | pass |
| `emulator-only/mbc1/bits_mode` | pass |
| `emulator-only/mbc1/bits_ramg` | pass |
| `emulator-only/mbc1/multicart_rom_8Mb` | pass |
| `emulator-only/mbc1/ram_256kb` | pass |
| `emulator-only/mbc1/ram_64kb` | pass |
| `emulator-only/mbc1/rom_16Mb` | pass |
| `emulator-only/mbc1/rom_1Mb` | pass |
| `emulator-only/mbc1/rom_2Mb` | pass |
| `emulator-only/mbc1/rom_4Mb` | pass |
| `emulator-only/mbc1/rom_512kb` | pass |
| `emulator-only/mbc1/rom_8Mb` | pass |
| `emulator-only/mbc2/bits_ramg` | unsupported cartridge |
| `emulator-only/mbc2/bits_romb` | unsupported cartridge |
| `emulator-only/mbc2/bits_unused` | unsupported cartridge |
| `emulator-only/mbc2/ram` | unsupported cartridge |
| `emulator-only/mbc2/rom_1Mb` | unsupported cartridge |
| `emulator-only/mbc2/rom_2Mb` | unsupported cartridge |
| `emulator-only/mbc2/rom_512kb` | unsupported cartridge |
| `emulator-only/mbc5/rom_16Mb` | pass |
| `emulator-only/mbc5/rom_1Mb` | pass |
| `emulator-only/mbc5/rom_2Mb` | pass |
| `emulator-only/mbc5/rom_32Mb` | pass |
| `emulator-only/mbc5/rom_4Mb` | pass |
| `emulator-only/mbc5/rom_512kb` | pass |
| `emulator-only/mbc5/rom_64Mb` | pass |
| `emulator-only/mbc5/rom_8Mb` | pass |
<!-- mooneye:end -->
