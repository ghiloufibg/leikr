# Leikr

A Game Boy emulator for the JVM, written from scratch in Java with zero runtime dependencies. *Leikr* is Old Norse for "game" and "play".

It emulates the original Game Boy (DMG): CPU, graphics, sound, timers, DMA, and ROM-only, MBC1, MBC2, MBC3 (with clock) and MBC5 cartridges with battery saves. No ROMs and no boot ROM are included.

## Build and run

Requires Java 25 and Maven.

```sh
mvn package
java -jar leikr-frontend/target/leikr.jar game.gb
```

Run it with `--help` for the options. Battery saves go to `game.sav` and save states to `game.state1` to `game.state9`, next to the ROM. Loading a state also brings back its battery memory, which then replaces the one in `game.sav`.

| Key | Button |
|---|---|
| Arrows | Direction pad |
| X / Z | A / B |
| Enter / Backspace | Start / Select |
| Shift+F1 to F9 / F1 to F9 | Save / load a state in slot 1 to 9 |
| Ctrl+O, Ctrl+R, Ctrl+D | Open, reset, debugger |

## Development

```sh
scripts/install-hooks.sh        # once, enables the Git hooks
scripts/download-test-roms.sh   # once, fetches the test ROMs
mvn verify                      # fast checks, also run before every commit
mvn verify -Pfull               # every instruction vector and test ROM
```

The CPU drives time: each of its memory accesses first advances all other hardware by one machine cycle. `leikr-core` holds the shared interfaces, each hardware component has its own module, and only `leikr-system` knows them all.

## Accuracy

| Suite | Result |
|---|---|
| SingleStepTests SM83 | all 500,000 vectors, including the bus activity of every cycle |
| Blargg `cpu_instrs`, `instr_timing`, `mem_timing`, `mem_timing-2`, `halt_bug` | pass |
| Blargg `dmg_sound` | 12 of 12 |
| `dmg-acid2` | identical to the reference image |
| `rtc3test`, `mbc3-tester` | pass |

Not emulated: Game Boy Color and Super Game Boy features, rarer cartridges, the object memory corruption bug, and link cable partners.

## Mooneye test suite

Tests written for other Game Boy models are left out. After an accuracy change, refresh the table with `mvn verify -Pfull -Dleikr.mooneye.update=true`.

<!-- mooneye:start -->
94 of 94 tests pass.

| Test | Result |
|---|---|
| `acceptance/add_sp_e_timing` | pass |
| `acceptance/bits/mem_oam` | pass |
| `acceptance/bits/reg_f` | pass |
| `acceptance/bits/unused_hwio-GS` | pass |
| `acceptance/boot_div-dmgABCmgb` | pass |
| `acceptance/boot_hwio-dmgABCmgb` | pass |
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
| `emulator-only/mbc2/bits_ramg` | pass |
| `emulator-only/mbc2/bits_romb` | pass |
| `emulator-only/mbc2/bits_unused` | pass |
| `emulator-only/mbc2/ram` | pass |
| `emulator-only/mbc2/rom_1Mb` | pass |
| `emulator-only/mbc2/rom_2Mb` | pass |
| `emulator-only/mbc2/rom_512kb` | pass |
| `emulator-only/mbc5/rom_16Mb` | pass |
| `emulator-only/mbc5/rom_1Mb` | pass |
| `emulator-only/mbc5/rom_2Mb` | pass |
| `emulator-only/mbc5/rom_32Mb` | pass |
| `emulator-only/mbc5/rom_4Mb` | pass |
| `emulator-only/mbc5/rom_512kb` | pass |
| `emulator-only/mbc5/rom_64Mb` | pass |
| `emulator-only/mbc5/rom_8Mb` | pass |
<!-- mooneye:end -->
