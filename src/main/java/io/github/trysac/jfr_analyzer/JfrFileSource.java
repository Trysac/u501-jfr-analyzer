package io.github.trysac.jfr_analyzer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import jdk.jfr.consumer.RecordedClass;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedMethod;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordingFile;

/** Reads a real flight recording, one event at a time with {@code RecordingFile.readEvent}. */
public final class JfrFileSource implements EventSource {
  private static final int MAX_FRAMES = 2048;
  private static final byte[] MAGIC = {0x46, 0x4C, 0x52, 0};

  private final Path path;

  /**
   * Creates the source.
   *
   * @param path the recording file
   */
  public JfrFileSource(Path path) {
    this.path = Objects.requireNonNull(path, "path");
  }

  @Override
  public void read(Consumer<Event> sink) {
    String name = String.valueOf(path.getFileName());
    if (!Files.isRegularFile(path)) {
      throw new JfrAnalyzerException(JfrAnalyzerException.CANNOT_READ, "cannot read file: " + name);
    }
    if (!hasMagic(name)) {
      throw notJfr(name);
    }
    try (RecordingFile file = new RecordingFile(path)) {
      while (file.hasMoreEvents()) {
        Event event = convert(file.readEvent());
        if (event != null) {
          sink.accept(event);
        }
      }
    } catch (IOException e) {
      throw notJfr(name);
    }
  }

  private boolean hasMagic(String name) {
    try (InputStream in = Files.newInputStream(path)) {
      return Arrays.equals(in.readNBytes(MAGIC.length), MAGIC);
    } catch (IOException e) {
      throw new JfrAnalyzerException(JfrAnalyzerException.CANNOT_READ, "cannot read file: " + name);
    }
  }

  private static JfrAnalyzerException notJfr(String name) {
    return new JfrAnalyzerException(JfrAnalyzerException.NOT_A_JFR_FILE, "not a JFR file: " + name);
  }

  private static Event convert(RecordedEvent e) {
    String name = e.getEventType().getName();
    return switch (name) {
      case JfrAnalyzer.CPU_EVENT -> new Event(name, 0, frames(e), "", 0);
      case JfrAnalyzer.ALLOC_EVENT ->
          new Event(name, 0, frames(e), className(e.getClass("objectClass")), e.getLong("weight"));
      case JfrAnalyzer.LOCK_EVENT ->
          new Event(
              name, e.getDuration().toNanos(), frames(e), className(e.getClass("monitorClass")), 0);
      case JfrAnalyzer.GC_EVENT -> new Event(name, pauseNanos(e), List.of(), "", 0);
      default -> null;
    };
  }

  private static long pauseNanos(RecordedEvent e) {
    if (e.hasField("sumOfPauses")) {
      return e.getDuration("sumOfPauses").toNanos();
    }
    return e.getDuration().toNanos();
  }

  private static String className(RecordedClass type) {
    return type == null ? "unknown" : type.getName();
  }

  private static List<String> frames(RecordedEvent e) {
    RecordedStackTrace trace = e.getStackTrace();
    List<String> out = new ArrayList<>();
    if (trace == null) {
      return out;
    }
    for (RecordedFrame frame : trace.getFrames()) {
      if (out.size() >= MAX_FRAMES) {
        break;
      }
      RecordedMethod method = frame.getMethod();
      out.add(method.getType().getName() + "." + method.getName() + ":" + frame.getLineNumber());
    }
    return out;
  }
}
