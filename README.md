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
