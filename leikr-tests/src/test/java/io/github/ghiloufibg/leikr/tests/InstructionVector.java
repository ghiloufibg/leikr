package io.github.ghiloufibg.leikr.tests;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One SingleStepTests case: state before, state after and the bus activity of each cycle. */
record InstructionVector(String name, State initial, State expected, List<BusCycle> cycles) {

  record State(Map<String, Integer> registers, Map<Integer, Integer> memory) {}

  record BusCycle(Kind kind, int address, int value) {

    static final BusCycle IDLE = new BusCycle(Kind.IDLE, 0, 0);
  }

  enum Kind {
    READ,
    WRITE,
    IDLE
  }

  private static final JsonFactory JSON = new JsonFactory();

  static List<InstructionVector> parse(final Path file, final int limit) {
    final List<InstructionVector> vectors = new ArrayList<>();
    try (JsonParser parser = JSON.createParser(file.toFile())) {
      parser.nextToken();
      while (vectors.size() < limit && parser.nextToken() == JsonToken.START_OBJECT) {
        vectors.add(parseVector(parser));
      }
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
    return vectors;
  }

  private static InstructionVector parseVector(final JsonParser parser) throws IOException {
    String name = "";
    State initial = null;
    State expected = null;
    List<BusCycle> cycles = List.of();
    while (parser.nextToken() != JsonToken.END_OBJECT) {
      final String field = parser.currentName();
      parser.nextToken();
      switch (field) {
        case "name" -> name = parser.getText();
        case "initial" -> initial = parseState(parser);
        case "final" -> expected = parseState(parser);
        case "cycles" -> cycles = parseCycles(parser);
        default -> throw new IOException("Unknown field " + field);
      }
    }
    return new InstructionVector(name, initial, expected, cycles);
  }

  private static State parseState(final JsonParser parser) throws IOException {
    final Map<String, Integer> registers = new HashMap<>();
    final Map<Integer, Integer> memory = new HashMap<>();
    while (parser.nextToken() != JsonToken.END_OBJECT) {
      final String field = parser.currentName();
      if (parser.nextToken() == JsonToken.START_ARRAY) {
        while (parser.nextToken() == JsonToken.START_ARRAY) {
          memory.put(parser.nextIntValue(0), parser.nextIntValue(0));
          parser.nextToken();
        }
      } else {
        registers.put(field, parser.getIntValue());
      }
    }
    return new State(registers, memory);
  }

  private static List<BusCycle> parseCycles(final JsonParser parser) throws IOException {
    final List<BusCycle> cycles = new ArrayList<>();
    while (parser.nextToken() == JsonToken.START_ARRAY) {
      final int address = parser.nextIntValue(0);
      final int value = parser.nextIntValue(0);
      final String pins = parser.nextTextValue();
      parser.nextToken();
      cycles.add(
          switch (pins.charAt(0) == 'r'
              ? Kind.READ
              : pins.charAt(1) == 'w' ? Kind.WRITE : Kind.IDLE) {
            case READ -> new BusCycle(Kind.READ, address, value);
            case WRITE -> new BusCycle(Kind.WRITE, address, value);
            case IDLE -> BusCycle.IDLE;
          });
    }
    return cycles;
  }
}
