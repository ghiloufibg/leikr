package io.github.ghiloufibg.leikr.debugger;

import io.github.ghiloufibg.leikr.core.Palette;
import io.github.ghiloufibg.leikr.debugger.DebuggerSnapshot.CpuState;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/** Displays snapshots and turns clicks into commands. Lives on the Swing event thread. */
public final class DebuggerWindow extends JFrame {

  private static final Font CODE_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 13);
  private static final int MEMORY_ROWS = 24;
  private static final int ADDRESS_COLUMNS = 5;
  private static final int HEXADECIMAL = 16;

  private final transient Consumer<DebuggerCommand> commands;
  private final transient TileRenderer renderer = new TileRenderer(Palette.GREY.toRgb());

  private final JTextArea code = textArea(26, 40);
  private final JTextArea registers = textArea(26, 18);
  private final JTextArea memory = textArea(MEMORY_ROWS, 74);
  private final JTextArea objectList = textArea(20, 40);
  private final ImageView tiles = new ImageView();
  private final ImageView objects = new ImageView();
  private final JTextField breakpointField = new JTextField(ADDRESS_COLUMNS);
  private final JTextField memoryField = new JTextField("C000", ADDRESS_COLUMNS);
  private final JLabel message = new JLabel(" ");

  private transient DebuggerSnapshot snapshot;

  public DebuggerWindow(final Consumer<DebuggerCommand> commands) {
    super("Leikr debugger");
    this.commands = commands;
    final JTabbedPane tabs = new JTabbedPane();
    tabs.addTab("CPU", cpuTab());
    tabs.addTab("Memory", memoryTab());
    tabs.addTab("Tiles", new JScrollPane(tiles));
    tabs.addTab("Sprites", spritesTab());
    add(toolbar(), BorderLayout.NORTH);
    add(tabs, BorderLayout.CENTER);
    add(message, BorderLayout.SOUTH);
    setPreferredSize(new Dimension(760, 580));
    pack();
  }

  private static JTextArea textArea(final int rows, final int columns) {
    final JTextArea area = new JTextArea(rows, columns);
    area.setEditable(false);
    area.setFont(CODE_FONT);
    return area;
  }

  private JComponent toolbar() {
    final JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
    panel.add(button("Pause", new DebuggerCommand.Pause()));
    panel.add(button("Continue", new DebuggerCommand.Resume()));
    panel.add(button("Step", new DebuggerCommand.StepInstruction()));
    panel.add(button("Step frame", new DebuggerCommand.StepFrame()));
    panel.add(new JLabel("Breakpoint $"));
    panel.add(breakpointField);
    panel.add(breakpointButton("Add", DebuggerCommand.AddBreakpoint::new));
    panel.add(breakpointButton("Remove", DebuggerCommand.RemoveBreakpoint::new));
    return panel;
  }

  private JButton button(final String text, final DebuggerCommand command) {
    final JButton button = new JButton(text);
    button.addActionListener(event -> commands.accept(command));
    return button;
  }

  private JButton breakpointButton(
      final String text, final IntFunction<DebuggerCommand> commandFactory) {
    final JButton button = new JButton(text);
    button.addActionListener(
        event ->
            withAddress(
                breakpointField, address -> commands.accept(commandFactory.apply(address))));
    return button;
  }

  private JComponent cpuTab() {
    final JPanel panel = new JPanel(new BorderLayout());
    panel.add(new JScrollPane(code), BorderLayout.CENTER);
    panel.add(registers, BorderLayout.EAST);
    return panel;
  }

  private JComponent memoryTab() {
    final JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
    top.add(new JLabel("Address $"));
    top.add(memoryField);
    memoryField.addActionListener(event -> showMemory());
    final JPanel panel = new JPanel(new BorderLayout());
    panel.add(top, BorderLayout.NORTH);
    panel.add(new JScrollPane(memory), BorderLayout.CENTER);
    return panel;
  }

  private JComponent spritesTab() {
    final JPanel panel = new JPanel(new BorderLayout());
    panel.add(new JScrollPane(objectList), BorderLayout.CENTER);
    panel.add(objects, BorderLayout.EAST);
    return panel;
  }

  private void withAddress(final JTextField field, final Consumer<Integer> action) {
    try {
      action.accept(Integer.parseInt(field.getText().strip(), HEXADECIMAL) & 0xFFFF);
      message.setText(" ");
    } catch (final NumberFormatException e) {
      message.setText("Not a hexadecimal address: " + field.getText());
    }
  }

  public void show(final DebuggerSnapshot newSnapshot) {
    snapshot = newSnapshot;
    code.setText(describeCode(newSnapshot));
    code.setCaretPosition(0);
    registers.setText(describeCpu(newSnapshot));
    objectList.setText(describeObjects(newSnapshot));
    objectList.setCaretPosition(0);
    tiles.show(renderer.renderTiles(newSnapshot.memory()));
    objects.show(renderer.renderObjects(newSnapshot));
    showMemory();
  }

  private void showMemory() {
    if (snapshot != null) {
      withAddress(
          memoryField,
          address -> {
            memory.setText(snapshot.memory().dump(address, MEMORY_ROWS));
            memory.setCaretPosition(0);
          });
    }
  }

  static String describeCode(final DebuggerSnapshot snapshot) {
    final int pc = snapshot.cpu().pc();
    return snapshot.code().stream()
        .map(
            instruction ->
                "%s%s %04X  %s"
                    .formatted(
                        snapshot.breakpoints().contains(instruction.address()) ? "*" : " ",
                        instruction.address() == pc ? ">" : " ",
                        instruction.address(),
                        instruction.text()))
        .collect(Collectors.joining("\n"));
  }

  static String describeCpu(final DebuggerSnapshot snapshot) {
    final CpuState cpu = snapshot.cpu();
    final String breakpoints =
        snapshot.breakpoints().stream().map("  %04X"::formatted).collect(Collectors.joining("\n"));
    return """
        AF %04X  %s
        BC %04X
        DE %04X
        HL %04X
        SP %04X
        PC %04X

        IME %s
        %s

        Breakpoints
        %s"""
        .formatted(
            cpu.af(),
            cpu.flags(),
            cpu.bc(),
            cpu.de(),
            cpu.hl(),
            cpu.sp(),
            cpu.pc(),
            cpu.interruptsEnabled() ? "on" : "off",
            describeActivity(snapshot),
            breakpoints);
  }

  private static String describeActivity(final DebuggerSnapshot snapshot) {
    if (snapshot.cpu().lockedUp()) {
      return "Locked up";
    }
    if (snapshot.paused()) {
      return "Paused";
    }
    return snapshot.cpu().halted() ? "Halted" : "Running";
  }

  private static String describeObjects(final DebuggerSnapshot snapshot) {
    return snapshot.objects().stream()
        .map(
            object ->
                "%2d  x %4d  y %4d  tile %02X  attributes %02X"
                    .formatted(
                        object.index(), object.x(), object.y(), object.tile(), object.attributes()))
        .collect(Collectors.joining("\n"));
  }
}
