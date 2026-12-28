package io.github.ghiloufibg.leikr.tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.management.ThreadMXBean;
import io.github.ghiloufibg.leikr.apu.SampleBuffer;
import io.github.ghiloufibg.leikr.core.Timing;
import io.github.ghiloufibg.leikr.system.GameBoy;
import java.lang.management.ManagementFactory;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PerformanceTest {

  private static final int WARM_UP_FRAMES = 3_000;
  private static final int MEASURED_FRAMES = 1_000;
  private static final int MEASUREMENT_OVERHEAD_BYTES = 15_000;
  private static final double REQUIRED_SPEED = 10;

  private final GameBoy gameBoy = startGame();
  private final SampleBuffer samples = gameBoy.samples();
  private final short[] drained = new short[samples.capacity()];

  private static GameBoy startGame() {
    final Harness harness = new Harness(TestAssets.homebrew("libbet.gb"));
    RegressionTest.playLibbet(harness);
    return harness.gameBoy();
  }

  private void run(final int frames) {
    for (int i = 0; i < frames; i++) {
      gameBoy.runFrame();
      samples.drainTo(drained);
    }
  }

  @Test
  void running_frames_allocates_nothing() {
    final ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    run(WARM_UP_FRAMES);
    final long before = threads.getCurrentThreadAllocatedBytes();
    run(MEASURED_FRAMES);
    final long allocated = threads.getCurrentThreadAllocatedBytes() - before;
    // Even one small object per frame would exceed what the measurement itself may cost.
    assertThat(allocated).isLessThan(MEASUREMENT_OVERHEAD_BYTES);
  }

  @Test
  @Tag("full")
  void runs_ten_times_faster_than_the_hardware() {
    run(WARM_UP_FRAMES);
    final long start = System.nanoTime();
    run(MEASURED_FRAMES);
    final double seconds = (System.nanoTime() - start) / 1e9;
    final double emulatedSeconds =
        (double) MEASURED_FRAMES * Timing.CLOCKS_PER_FRAME / Timing.CLOCK_HZ;
    assertThat(emulatedSeconds / seconds).isGreaterThan(REQUIRED_SPEED);
  }
}
