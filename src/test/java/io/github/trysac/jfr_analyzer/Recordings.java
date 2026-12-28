package io.github.trysac.jfr_analyzer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import jdk.jfr.Recording;

/** Makes real recordings for the tests. */
final class Recordings {
  static volatile long sink;
  private static Path cached;

  private Recordings() {}

  static synchronized Path sample() throws IOException, InterruptedException {
    if (cached == null) {
      Path file = Files.createTempFile("jfr-analyzer-test", ".jfr");
      file.toFile().deleteOnExit();
      record(file, 1200);
      cached = file;
    }
    return cached;
  }

  static void record(Path file, long burnMillis) throws IOException, InterruptedException {
    try (Recording rec = new Recording()) {
      rec.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(10));
      rec.enable("jdk.ObjectAllocationSample");
      rec.enable("jdk.JavaMonitorEnter").withThreshold(Duration.ZERO);
      rec.enable("jdk.GarbageCollection");
      rec.start();
      contend();
      System.gc();
      burnCpu(burnMillis);
      rec.stop();
      rec.dump(file);
    }
  }

  static void burnCpu(long millis) {
    long end = System.nanoTime() + millis * 1_000_000L;
    long x = 1;
    byte[] last = new byte[0];
    while (System.nanoTime() < end) {
      for (int i = 0; i < 1_000_000; i++) {
        x = x * 31 + (x >>> 7) + i;
      }
      last = new byte[1024];
      x += last.length;
    }
    sink = x + last.length;
  }

  private static void contend() throws InterruptedException {
    Object lock = new Object();
    Thread holder =
        new Thread(
            () -> {
              synchronized (lock) {
                long end = System.nanoTime() + 100_000_000L;
                while (System.nanoTime() < end) {
                  Thread.onSpinWait();
                }
              }
            });
    holder.start();
    Thread.sleep(30);
    synchronized (lock) {
      Thread.onSpinWait();
    }
    holder.join();
  }

  static boolean burnCpuInTopThree(Report report) {
    return report.selfHotspots().stream().limit(3).anyMatch(c -> c.name().endsWith(".burnCpu"));
  }
}
