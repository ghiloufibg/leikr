package io.github.ghiloufibg.leikr.core;

/** A part of the machine whose state can be captured. Both methods must use the same order. */
public interface Stateful {

  void saveState(StateWriter out);

  void loadState(StateReader in);
}
