package io.github.trysac.jfr_analyzer;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/** Command line: {@code jfr-analyzer FILE [--html PATH] [--json PATH] [--top N]}. */
public final class Main {
  private static final int MAX_TOP = 100_000;

  private Main() {}

  /**
   * Entry point; exits with the code of {@link #run}.
   *
   * @param args the command line
   */
  public static void main(String[] args) {
    System.exit(run(args, System.out, System.err));
  }

  /**
   * Runs the command.
   *
   * @param args the command line
   * @param out receives the text report and notices
   * @param err receives {@code error: ...} lines
   * @return 0 on success, 2 on any error
   */
  public static int run(String[] args, PrintStream out, PrintStream err) {
    try {
      execute(args, out);
      return 0;
    } catch (JfrAnalyzerException e) {
      err.println("error: " + e.getMessage());
      return 2;
    } catch (InvalidPathException e) {
      err.println("error: invalid path");
      return 2;
    }
  }

  private static void execute(String[] args, PrintStream out) {
    String file = null;
    Path html = null;
    Path json = null;
    int top = JfrAnalyzer.DEFAULT_TOP;
    for (int i = 0; i < args.length; i++) {
      String arg = args[i];
      switch (arg) {
        case "--html" -> html = Path.of(value(args, ++i, arg));
        case "--json" -> json = Path.of(value(args, ++i, arg));
        case "--top" -> top = parseTop(value(args, ++i, arg));
        default -> {
          if (arg.startsWith("--") || file != null) {
            throw bad("unexpected argument: " + arg);
          }
          file = arg;
        }
      }
    }
    if (file == null) {
      throw bad("usage: jfr-analyzer FILE [--html PATH] [--json PATH] [--top N]");
    }
    Report report =
        new JfrAnalyzer(top, JfrAnalyzer.DEFAULT_MAX_GROUPS)
            .analyze(new JfrFileSource(Path.of(file)));
    if (html != null) {
      write(html, report.toHtml());
      out.println("wrote " + html.getFileName());
    }
    if (json != null) {
      write(json, report.toJson());
      out.println("wrote " + json.getFileName());
    }
    if (html == null && json == null) {
      out.print(report.toText());
    }
  }

  private static String value(String[] args, int index, String option) {
    if (index >= args.length) {
      throw bad("missing value for " + option);
    }
    return args[index];
  }

  private static int parseTop(String text) {
    try {
      int top = Integer.parseInt(text);
      if (top >= 1 && top <= MAX_TOP) {
        return top;
      }
    } catch (NumberFormatException e) {
      throw bad("invalid --top value: " + text);
    }
    throw bad("invalid --top value: " + text);
  }

  private static JfrAnalyzerException bad(String message) {
    return new JfrAnalyzerException(JfrAnalyzerException.BAD_ARGUMENT, message);
  }

  private static void write(Path path, String content) {
    try {
      Files.writeString(path, content, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new JfrAnalyzerException(
          JfrAnalyzerException.IO_ERROR, "cannot write file: " + path.getFileName());
    }
  }
}
