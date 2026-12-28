package io.github.ghiloufibg.leikr.cpu;

import io.github.ghiloufibg.leikr.core.StateReader;
import io.github.ghiloufibg.leikr.core.StateWriter;
import io.github.ghiloufibg.leikr.core.Stateful;

/** The CPU registers. Every setter keeps its register within its hardware width. */
public final class Registers implements Stateful {

  static final int ZERO = 0x80;
  static final int SUBTRACT = 0x40;
  static final int HALF_CARRY = 0x20;
  static final int CARRY = 0x10;

  private static final int USED_FLAG_BITS = 0xF0;

  private int a;
  private int f;
  private int b;
  private int c;
  private int d;
  private int e;
  private int h;
  private int l;
  private int sp;
  private int pc;

  public int a() {
    return a;
  }

  public int f() {
    return f;
  }

  public int b() {
    return b;
  }

  public int c() {
    return c;
  }

  public int d() {
    return d;
  }

  public int e() {
    return e;
  }

  public int h() {
    return h;
  }

  public int l() {
    return l;
  }

  public int sp() {
    return sp;
  }

  public int pc() {
    return pc;
  }

  public int af() {
    return a << 8 | f;
  }

  public int bc() {
    return b << 8 | c;
  }

  public int de() {
    return d << 8 | e;
  }

  public int hl() {
    return h << 8 | l;
  }

  public void setA(final int value) {
    a = value & 0xFF;
  }

  public void setF(final int value) {
    f = value & USED_FLAG_BITS;
  }

  public void setB(final int value) {
    b = value & 0xFF;
  }

  public void setC(final int value) {
    c = value & 0xFF;
  }

  public void setD(final int value) {
    d = value & 0xFF;
  }

  public void setE(final int value) {
    e = value & 0xFF;
  }

  public void setH(final int value) {
    h = value & 0xFF;
  }

  public void setL(final int value) {
    l = value & 0xFF;
  }

  public void setSp(final int value) {
    sp = value & 0xFFFF;
  }

  public void setPc(final int value) {
    pc = value & 0xFFFF;
  }

  public void setAf(final int value) {
    setA(value >> 8);
    setF(value);
  }

  public void setBc(final int value) {
    setB(value >> 8);
    setC(value);
  }

  public void setDe(final int value) {
    setD(value >> 8);
    setE(value);
  }

  public void setHl(final int value) {
    setH(value >> 8);
    setL(value);
  }

  boolean isSet(final int flag) {
    return (f & flag) != 0;
  }

  int carryBit() {
    return f >> 4 & 1;
  }

  void setFlags(
      final boolean zero, final boolean subtract, final boolean halfCarry, final boolean carry) {
    f =
        (zero ? ZERO : 0)
            | (subtract ? SUBTRACT : 0)
            | (halfCarry ? HALF_CARRY : 0)
            | (carry ? CARRY : 0);
  }

  @Override
  public void saveState(final StateWriter out) {
    out.putInt(a);
    out.putInt(f);
    out.putInt(b);
    out.putInt(c);
    out.putInt(d);
    out.putInt(e);
    out.putInt(h);
    out.putInt(l);
    out.putInt(sp);
    out.putInt(pc);
  }

  @Override
  public void loadState(final StateReader in) {
    a = in.getInt();
    f = in.getInt();
    b = in.getInt();
    c = in.getInt();
    d = in.getInt();
    e = in.getInt();
    h = in.getInt();
    l = in.getInt();
    sp = in.getInt();
    pc = in.getInt();
  }
}
