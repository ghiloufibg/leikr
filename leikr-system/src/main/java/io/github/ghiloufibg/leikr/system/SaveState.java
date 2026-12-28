package io.github.ghiloufibg.leikr.system;

import io.github.ghiloufibg.leikr.core.LeikrSaveException;
import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;
import java.util.List;
import java.util.zip.CRC32;

/**
 * The container of a save state: signature, format version, checksum of the ROM, the state of every
 * component, and a checksum over all of it. Everything is verified before the machine is touched.
 */
final class SaveState {

  /** Must be raised whenever a component saves different values. */
  private static final int VERSION = 1;

  private static final int SIGNATURE = 0x4C454B52;
  private static final int HEADER_SIZE = 2 * Integer.BYTES + Long.BYTES;

  private SaveState() {}

  static byte[] save(final long romChecksum, final List<Stateful> components) {
    final StateWriter out = new StateWriter();
    out.putInt(SIGNATURE);
    out.putInt(VERSION);
    out.putLong(romChecksum);
    components.forEach(component -> component.saveState(out));
    final byte[] content = out.toByteArray();
    out.putLong(checksum(content, content.length));
    return out.toByteArray();
  }

  static void load(final byte[] state, final long romChecksum, final List<Stateful> components) {
    final int contentLength = state.length - Long.BYTES;
    if (contentLength < HEADER_SIZE) {
      throw new LeikrSaveException("The save state is corrupt: it is too short");
    }
    final StateReader in = new StateReader(state, 0, contentLength);
    if (in.getInt() != SIGNATURE) {
      throw new LeikrSaveException("This is not a Leikr save state");
    }
    final int version = in.getInt();
    if (version != VERSION) {
      throw new LeikrSaveException(
          "The save state has format %d, but this version of Leikr reads format %d"
              .formatted(version, VERSION));
    }
    if (new StateReader(state, contentLength, Long.BYTES).getLong()
        != checksum(state, contentLength)) {
      throw new LeikrSaveException("The save state is corrupt: its checksum does not match");
    }
    if (in.getLong() != romChecksum) {
      throw new LeikrSaveException("The save state belongs to a different game");
    }
    components.forEach(component -> component.loadState(in));
  }

  private static long checksum(final byte[] content, final int length) {
    final CRC32 crc = new CRC32();
    crc.update(content, 0, length);
    return crc.getValue();
  }
}
