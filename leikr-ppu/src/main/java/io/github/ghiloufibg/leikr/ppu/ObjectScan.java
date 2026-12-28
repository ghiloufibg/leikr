package io.github.ghiloufibg.leikr.ppu;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/** The up to ten objects (sprites) found on the current line, in drawing priority order. */
final class ObjectScan implements Stateful {

  static final int ENTRY_SIZE = 4;

  private static final int MAX_OBJECTS_PER_LINE = 10;
  private static final int Y_OFFSET = 16;

  private final byte[] objectMemory;
  private final int[] entries = new int[MAX_OBJECTS_PER_LINE];
  private int count;
  private int next;

  ObjectScan(final byte[] objectMemory) {
    this.objectMemory = objectMemory;
  }

  void scan(final int line, final int height) {
    count = 0;
    next = 0;
    for (int entry = 0;
        entry < objectMemory.length && count < MAX_OBJECTS_PER_LINE;
        entry += ENTRY_SIZE) {
      final int row = line + Y_OFFSET - (objectMemory[entry] & 0xFF);
      if (row >= 0 && row < height) {
        insert(entry);
      }
    }
  }

  /** Lower X wins, then lower position in object memory: a stable insertion sort by X. */
  private void insert(final int entry) {
    int slot = count++;
    while (slot > 0 && x(entries[slot - 1]) > x(entry)) {
      entries[slot] = entries[slot - 1];
      slot--;
    }
    entries[slot] = entry;
  }

  private int x(final int entry) {
    return objectMemory[entry + 1] & 0xFF;
  }

  boolean isNextAt(final int x) {
    return next < count && x(entries[next]) == x;
  }

  int takeNext() {
    return entries[next++];
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInts(entries);
    out.putInt(count);
    out.putInt(next);
  }

  @Override
  public void loadState(final StateReader in) {
    in.getInts(entries);
    count = in.getInt();
    next = in.getInt();
  }
}
