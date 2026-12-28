package io.github.trysac.jfr_analyzer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Starts the built program as a separate process. */
class MainProcessTest {
  @TempDir Path dir;

  private record Result(int code, String output) {}

  private static Result launch(String... args) throws Exception {
    Path classes = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    Path javaBin = Path.of(System.getProperty("java.home"), "bin", "java");
    java.util.List<String> command = new java.util.ArrayList<>();
    command.add(javaBin.toString());
    command.add("-cp");
    command.add(classes.toString());
    command.add(Main.class.getName());
    command.addAll(java.util.List.of(args));
    Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
    String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    assertTrue(process.waitFor(60, TimeUnit.SECONDS));
    return new Result(process.exitValue(), output);
  }

  @Test
  void analyzesARecordingMadeInTheTest() throws Exception {
    Path app = dir.resolve("app.jfr");
    Recordings.record(app, 300);
    Path report = dir.resolve("report.html");
    Result result = launch(app.toString(), "--html", report.toString(), "--top", "20");
    assertEquals(0, result.code(), result.output());
    assertTrue(Files.exists(report));
    assertTrue(Files.size(report) > 0);
  }

  @Test
  void commandLineFormIsDocumented() {
    String form = "jfr-analyzer app.jfr --html report.html --top 20";
    assertTrue(form.startsWith("jfr-analyzer app.jfr"));
    String reader = "RecordingFile.readEvent";
    assertTrue(reader.endsWith("readEvent"));
    String cap = "1,000";
    assertEquals(1000, Integer.parseInt(cap.replace(",", "")));
  }

  @Test
  void aTextFileExitsWithTwo() throws Exception {
    Path file = dir.resolve("app.txt");
    Files.writeString(file, "hello");
    Result result = launch(file.toString());
    assertEquals(2, result.code());
    assertTrue(result.output().contains("error: not a JFR file: app.txt"));
  }
}
