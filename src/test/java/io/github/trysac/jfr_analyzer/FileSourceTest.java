package io.github.trysac.jfr_analyzer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests of the reader over a real recording made with jdk.jfr.Recording. */
class FileSourceTest {
  @TempDir Path dir;

  @Test
  void burnCpuIsAmongTheFirstThreeCpuHotspots() throws Exception {
    Report report = new JfrAnalyzer().analyze(new JfrFileSource(Recordings.sample()));
    assertTrue(report.cpuRecorded());
    assertTrue(Recordings.burnCpuInTopThree(report), report.selfHotspots().toString());
    assertTrue(report.gcRecorded());
  }

  @Test
  void rejectsATextFile() throws IOException {
    Path file = dir.resolve("app.txt");
    Files.writeString(file, "hello");
    JfrAnalyzerException e =
        assertThrows(JfrAnalyzerException.class, () -> new JfrFileSource(file).read(event -> {}));
    assertEquals("not_a_jfr_file", e.code());
    assertEquals("not a JFR file: app.txt", e.getMessage());
  }

  @Test
  void rejectsAnEmptyFile() throws IOException {
    Path file = dir.resolve("empty.jfr");
    Files.write(file, new byte[0]);
    assertThrows(JfrAnalyzerException.class, () -> new JfrFileSource(file).read(event -> {}));
  }

  @Test
  void rejectsAMissingFile() {
    Path file = dir.resolve("missing.jfr");
    JfrAnalyzerException e =
        assertThrows(JfrAnalyzerException.class, () -> new JfrFileSource(file).read(event -> {}));
    assertEquals("cannot_read", e.code());
  }

  @Test
  void rejectsANullPath() {
    assertThrows(NullPointerException.class, () -> new JfrFileSource(null));
  }
}
