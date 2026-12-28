package io.github.trysac.jfr_analyzer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests of the command line, called in process. */
class MainTest {
  @TempDir Path dir;

  private final ByteArrayOutputStream out = new ByteArrayOutputStream();
  private final ByteArrayOutputStream err = new ByteArrayOutputStream();

  private int run(String... args) {
    return Main.run(
        args,
        new PrintStream(out, true, StandardCharsets.UTF_8),
        new PrintStream(err, true, StandardCharsets.UTF_8));
  }

  private String errText() {
    return err.toString(StandardCharsets.UTF_8).strip();
  }

  @Test
  void writesTheHtmlReport() throws Exception {
    Path app = dir.resolve("app.jfr");
    Files.copy(Recordings.sample(), app);
    Path report = dir.resolve("report.html");
    int code = run(app.toString(), "--html", report.toString(), "--top", "20");
    assertEquals(0, code, errText());
    assertTrue(Files.readString(report).contains("<h1>JFR analysis</h1>"));
    assertTrue(out.toString(StandardCharsets.UTF_8).contains("wrote report.html"));
  }

  @Test
  void writesTheJsonReport() throws Exception {
    Path json = dir.resolve("report.json");
    assertEquals(0, run(Recordings.sample().toString(), "--json", json.toString()));
    assertTrue(Files.readString(json).startsWith("{\"hotspots\":"));
  }

  @Test
  void printsTextWithoutOutputOption() throws Exception {
    assertEquals(0, run(Recordings.sample().toString()));
    assertTrue(out.toString(StandardCharsets.UTF_8).contains("CPU hotspots"));
  }

  @Test
  void aFileThatIsNotARecordingExitsWithTwo() throws IOException {
    Path file = dir.resolve("app.txt");
    Files.writeString(file, "hello");
    assertEquals(2, run(file.toString()));
    assertEquals("error: not a JFR file: app.txt", errText());
  }

  @Test
  void aMissingFileExitsWithTwo() {
    assertEquals(2, run(dir.resolve("nothing.jfr").toString()));
    assertTrue(errText().startsWith("error: cannot read file"));
  }

  @Test
  void badArgumentsExitWithTwo() {
    assertEquals(2, run());
    assertEquals(2, run("a.jfr", "--top", "abc"));
    assertEquals(2, run("a.jfr", "--top", "0"));
    assertEquals(2, run("a.jfr", "--top", "100001"));
    assertEquals(2, run("a.jfr", "--html"));
    assertEquals(2, run("a.jfr", "--bogus"));
    assertEquals(2, run("a.jfr", "b.jfr"));
    assertTrue(errText().contains("error: unexpected argument: b.jfr"));
  }

  @Test
  void anInvalidPathExitsWithTwo() {
    assertEquals(2, run("a\0b"));
    assertTrue(errText().contains("invalid path"));
  }

  @Test
  void anUnwritableOutputExitsWithTwo() throws Exception {
    assertEquals(2, run(Recordings.sample().toString(), "--html", dir.toString()));
    assertTrue(errText().contains("cannot write file"));
  }
}
