package io.github.trysac.jfr_analyzer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * The result of an analysis, renderable as text, HTML or JSON.
 *
 * @param cpuRecorded whether any {@code jdk.ExecutionSample} was read
 * @param cpuSamples the number of CPU samples
 * @param selfHotspots methods by samples whose top frame they are
 * @param totalHotspots methods by samples that contain them, once per sample
 * @param allocRecorded whether any {@code jdk.ObjectAllocationSample} was read
 * @param allocations allocation sites by weight
 * @param lockRecorded whether any {@code jdk.JavaMonitorEnter} was read
 * @param locks monitor classes by total wait
 * @param gcRecorded whether any {@code jdk.GarbageCollection} was read
 * @param gc the pause figures
 */
public record Report(
    boolean cpuRecorded,
    long cpuSamples,
    List<Count> selfHotspots,
    List<Count> totalHotspots,
    boolean allocRecorded,
    List<Alloc> allocations,
    boolean lockRecorded,
    List<Lock> locks,
    boolean gcRecorded,
    Gc gc) {

  private static final char QUOTE = 34;
  private static final char BS = 92;

  /** Validates the components and copies the lists. */
  public Report {
    selfHotspots = List.copyOf(selfHotspots);
    totalHotspots = List.copyOf(totalHotspots);
    allocations = List.copyOf(allocations);
    locks = List.copyOf(locks);
    Objects.requireNonNull(gc, "gc");
  }

  /**
   * A named count.
   *
   * @param name the method name, or {@code other}
   * @param count the number of samples
   */
  public record Count(String name, long count) {}

  /**
   * An allocation site.
   *
   * @param site the class and frame, or {@code other}
   * @param samples the number of samples
   * @param weight the summed weight in bytes
   */
  public record Alloc(String site, long samples, long weight) {}

  /**
   * Contention of one monitor class.
   *
   * @param monitor the monitor class, or {@code other}
   * @param count the number of waits
   * @param totalNanos the total wait in nanoseconds
   * @param maxNanos the longest wait in nanoseconds
   */
  public record Lock(String monitor, long count, long totalNanos, long maxNanos) {}

  /**
   * Garbage collection pauses; percentiles use the nearest-rank rule.
   *
   * @param count the number of collections
   * @param totalNanos the total pause in nanoseconds
   * @param maxNanos the longest pause in nanoseconds
   * @param p50Nanos the 50th percentile in nanoseconds
   * @param p99Nanos the 99th percentile in nanoseconds
   */
  public record Gc(long count, long totalNanos, long maxNanos, long p50Nanos, long p99Nanos) {}

  /**
   * Returns the section text of a kind that has no events.
   *
   * @param event the event name
   * @return {@code not recorded: } followed by the event name
   */
  public static String notRecorded(String event) {
    return "not recorded: " + event;
  }

  /**
   * Formats nanoseconds as milliseconds, for example {@code 100 ms} or {@code 1.5 ms}.
   *
   * @param nanos the duration in nanoseconds
   * @return the text
   */
  public static String formatMillis(long nanos) {
    long whole = nanos / 1_000_000L;
    long frac = nanos % 1_000_000L;
    if (frac == 0) {
      return whole + " ms";
    }
    String digits = String.format(Locale.ROOT, "%06d", frac);
    int end = digits.length();
    while (digits.charAt(end - 1) == '0') {
      end--;
    }
    return whole + "." + digits.substring(0, end) + " ms";
  }

  private List<String[]> countRows(List<Count> counts) {
    List<String[]> rows = new ArrayList<>();
    for (Count c : counts) {
      rows.add(new String[] {c.name(), String.valueOf(c.count())});
    }
    return rows;
  }

  private List<String[]> allocRows() {
    List<String[]> rows = new ArrayList<>();
    for (Alloc a : allocations) {
      rows.add(new String[] {a.site(), String.valueOf(a.samples()), String.valueOf(a.weight())});
    }
    return rows;
  }

  private List<String[]> lockRows() {
    List<String[]> rows = new ArrayList<>();
    for (Lock l : locks) {
      rows.add(
          new String[] {
            l.monitor(),
            String.valueOf(l.count()),
            formatMillis(l.totalNanos()),
            formatMillis(l.maxNanos())
          });
    }
    return rows;
  }

  private List<String[]> gcRows() {
    List<String[]> rows = new ArrayList<>();
    rows.add(
        new String[] {
          String.valueOf(gc.count()),
          formatMillis(gc.totalNanos()),
          formatMillis(gc.maxNanos()),
          formatMillis(gc.p50Nanos()),
          formatMillis(gc.p99Nanos())
        });
    return rows;
  }

  private static final String[] COUNT_HEADS = {"Method", "Samples"};
  private static final String[] ALLOC_HEADS = {"Site", "Samples", "Weight (bytes)"};
  private static final String[] LOCK_HEADS = {"Monitor class", "Count", "Total", "Longest"};
  private static final String[] GC_HEADS = {"Count", "Total", "Longest", "p50", "p99"};

  /**
   * Renders the report as plain text.
   *
   * @return the text
   */
  public String toText() {
    StringBuilder b = new StringBuilder();
    b.append("== CPU hotspots ==\n");
    if (cpuRecorded) {
      b.append(cpuSamples).append(" samples\nTop frame\n");
      text(b, COUNT_HEADS, countRows(selfHotspots));
      b.append("Total time\n");
      text(b, COUNT_HEADS, countRows(totalHotspots));
    } else {
      b.append(notRecorded(JfrAnalyzer.CPU_EVENT)).append('\n');
    }
    b.append("== Allocation sites ==\n");
    if (allocRecorded) {
      text(b, ALLOC_HEADS, allocRows());
    } else {
      b.append(notRecorded(JfrAnalyzer.ALLOC_EVENT)).append('\n');
    }
    b.append("== Lock contention ==\n");
    if (lockRecorded) {
      text(b, LOCK_HEADS, lockRows());
    } else {
      b.append(notRecorded(JfrAnalyzer.LOCK_EVENT)).append('\n');
    }
    b.append("== GC pauses ==\n");
    if (gcRecorded) {
      text(b, GC_HEADS, gcRows());
    } else {
      b.append(notRecorded(JfrAnalyzer.GC_EVENT)).append('\n');
    }
    return b.toString();
  }

  /**
   * Renders the report as one self-contained HTML file without script or network address.
   *
   * @return the HTML
   */
  public String toHtml() {
    StringBuilder b = new StringBuilder();
    b.append("<!DOCTYPE html>\n<html lang=en>\n<head>\n<meta charset=utf-8>\n");
    b.append("<title>JFR analysis</title>\n<style>");
    b.append("body{font-family:sans-serif;margin:2em}table{border-collapse:collapse}");
    b.append("th,td{border:1px solid #999;padding:2px 8px;text-align:left}");
    b.append("</style>\n</head>\n<body>\n<h1>JFR analysis</h1>\n");
    b.append("<h2>CPU hotspots</h2>\n");
    if (cpuRecorded) {
      b.append("<p>").append(cpuSamples).append(" samples</p>\n<h3>Top frame</h3>\n");
      table(b, COUNT_HEADS, countRows(selfHotspots));
      b.append("<h3>Total time</h3>\n");
      table(b, COUNT_HEADS, countRows(totalHotspots));
    } else {
      b.append("<p>").append(escape(notRecorded(JfrAnalyzer.CPU_EVENT))).append("</p>\n");
    }
    b.append("<h2>Allocation sites</h2>\n");
    if (allocRecorded) {
      table(b, ALLOC_HEADS, allocRows());
    } else {
      b.append("<p>").append(escape(notRecorded(JfrAnalyzer.ALLOC_EVENT))).append("</p>\n");
    }
    b.append("<h2>Lock contention</h2>\n");
    if (lockRecorded) {
      table(b, LOCK_HEADS, lockRows());
    } else {
      b.append("<p>").append(escape(notRecorded(JfrAnalyzer.LOCK_EVENT))).append("</p>\n");
    }
    b.append("<h2>GC pauses</h2>\n");
    if (gcRecorded) {
      table(b, GC_HEADS, gcRows());
    } else {
      b.append("<p>").append(escape(notRecorded(JfrAnalyzer.GC_EVENT))).append("</p>\n");
    }
    b.append("</body>\n</html>\n");
    return b.toString();
  }

  /**
   * Renders the report as JSON with the keys hotspots, allocations, locks and gc in that order.
   *
   * @return the JSON, identical for identical input
   */
  public String toJson() {
    StringBuilder b = new StringBuilder("{");
    key(b, "hotspots");
    if (cpuRecorded) {
      b.append("{");
      key(b, "recorded");
      b.append("true,");
      key(b, "samples");
      b.append(cpuSamples).append(',');
      key(b, "top");
      countsJson(b, selfHotspots);
      b.append(',');
      key(b, "total");
      countsJson(b, totalHotspots);
      b.append('}');
    } else {
      missingJson(b, JfrAnalyzer.CPU_EVENT);
    }
    b.append(',');
    key(b, "allocations");
    if (allocRecorded) {
      b.append("{");
      key(b, "recorded");
      b.append("true,");
      key(b, "sites");
      b.append('[');
      for (int i = 0; i < allocations.size(); i++) {
        Alloc a = allocations.get(i);
        b.append(i > 0 ? ",{" : "{");
        key(b, "site");
        quote(b, a.site());
        b.append(',');
        key(b, "samples");
        b.append(a.samples()).append(',');
        key(b, "weight");
        b.append(a.weight()).append('}');
      }
      b.append("]}");
    } else {
      missingJson(b, JfrAnalyzer.ALLOC_EVENT);
    }
    b.append(',');
    key(b, "locks");
    if (lockRecorded) {
      b.append("{");
      key(b, "recorded");
      b.append("true,");
      key(b, "monitors");
      b.append('[');
      for (int i = 0; i < locks.size(); i++) {
        Lock l = locks.get(i);
        b.append(i > 0 ? ",{" : "{");
        key(b, "monitor");
        quote(b, l.monitor());
        b.append(',');
        key(b, "count");
        b.append(l.count()).append(',');
        key(b, "totalNanos");
        b.append(l.totalNanos()).append(',');
        key(b, "maxNanos");
        b.append(l.maxNanos()).append('}');
      }
      b.append("]}");
    } else {
      missingJson(b, JfrAnalyzer.LOCK_EVENT);
    }
    b.append(',');
    key(b, "gc");
    if (gcRecorded) {
      b.append("{");
      key(b, "recorded");
      b.append("true,");
      key(b, "count");
      b.append(gc.count()).append(',');
      key(b, "totalNanos");
      b.append(gc.totalNanos()).append(',');
      key(b, "maxNanos");
      b.append(gc.maxNanos()).append(',');
      key(b, "p50Nanos");
      b.append(gc.p50Nanos()).append(',');
      key(b, "p99Nanos");
      b.append(gc.p99Nanos()).append('}');
    } else {
      missingJson(b, JfrAnalyzer.GC_EVENT);
    }
    b.append("}\n");
    return b.toString();
  }

  private static void countsJson(StringBuilder b, List<Count> counts) {
    b.append('[');
    for (int i = 0; i < counts.size(); i++) {
      b.append(i > 0 ? ",{" : "{");
      key(b, "name");
      quote(b, counts.get(i).name());
      b.append(',');
      key(b, "samples");
      b.append(counts.get(i).count()).append('}');
    }
    b.append(']');
  }

  private static void missingJson(StringBuilder b, String event) {
    b.append("{");
    key(b, "recorded");
    b.append("false,");
    key(b, "note");
    quote(b, notRecorded(event));
    b.append('}');
  }

  private static void key(StringBuilder b, String name) {
    b.append(QUOTE).append(name).append(QUOTE).append(':');
  }

  private static void quote(StringBuilder b, String s) {
    b.append(QUOTE);
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case QUOTE -> b.append(BS).append(QUOTE);
        case BS -> b.append(BS).append(BS);
        case '\n' -> b.append(BS).append('n');
        case '\r' -> b.append(BS).append('r');
        case '\t' -> b.append(BS).append('t');
        default -> {
          if (c < 0x20) {
            b.append(BS)
                .append("u00")
                .append(Character.forDigit(c >> 4, 16))
                .append(Character.forDigit(c & 15, 16));
          } else {
            b.append(c);
          }
        }
      }
    }
    b.append(QUOTE);
  }

  private static String escape(String s) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case '&' -> b.append("&amp;");
        case '<' -> b.append("&lt;");
        case '>' -> b.append("&gt;");
        case QUOTE -> b.append("&quot;");
        case '\'' -> b.append("&#39;");
        default -> b.append(c);
      }
    }
    return b.toString();
  }

  private static void table(StringBuilder b, String[] heads, List<String[]> rows) {
    b.append("<table><tr>");
    for (String h : heads) {
      b.append("<th>").append(escape(h)).append("</th>");
    }
    b.append("</tr>\n");
    for (String[] row : rows) {
      b.append("<tr>");
      for (String cell : row) {
        b.append("<td>").append(escape(cell)).append("</td>");
      }
      b.append("</tr>\n");
    }
    b.append("</table>\n");
  }

  private static void text(StringBuilder b, String[] heads, List<String[]> rows) {
    b.append("  ").append(String.join(" | ", heads)).append('\n');
    for (String[] row : rows) {
      b.append("  ").append(String.join(" | ", row)).append('\n');
    }
  }
}
