package io.github.trysac.jfr_analyzer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Aggregates the events of an {@link EventSource} into a {@link Report}.
 *
 * <p>Grouping: CPU hotspots group by {@code Class.method} (the line number is dropped, so different
 * lines of one method merge); allocation sites group by class and the full top frame including its
 * line. Each section keeps the first {@code maxGroups} groups it sees (first come, not heaviest);
 * later new groups are added to the {@code other} row, which is appended after the {@code top} rows
 * and is not limited by {@code top}.
 */
public final class JfrAnalyzer {
  /** Event name of CPU samples. */
  public static final String CPU_EVENT = "jdk.ExecutionSample";

  /** Event name of allocation samples. */
  public static final String ALLOC_EVENT = "jdk.ObjectAllocationSample";

  /** Event name of monitor waits. */
  public static final String LOCK_EVENT = "jdk.JavaMonitorEnter";

  /** Event name of garbage collections. */
  public static final String GC_EVENT = "jdk.GarbageCollection";

  /** Name of the row that collects every group beyond the cap. */
  public static final String OTHER = "other";

  /** Default number of rows shown per section. */
  public static final int DEFAULT_TOP = 20;

  /** Default maximum number of groups kept per section. */
  public static final int DEFAULT_MAX_GROUPS = 1000;

  /** Maximum number of GC pauses kept for the percentiles. */
  public static final int MAX_GC_SAMPLES = 1_000_000;

  private final int top;
  private final int maxGroups;

  /** Creates an analyzer with the default limits. */
  public JfrAnalyzer() {
    this(DEFAULT_TOP, DEFAULT_MAX_GROUPS);
  }

  /**
   * Creates an analyzer.
   *
   * @param top the number of rows kept per section, at least 1
   * @param maxGroups the groups kept per section before the rest goes to {@code other}, at least 1
   * @throws JfrAnalyzerException when a limit is below 1
   */
  public JfrAnalyzer(int top, int maxGroups) {
    if (top < 1 || maxGroups < 1) {
      throw new JfrAnalyzerException(
          JfrAnalyzerException.BAD_ARGUMENT, "top and maxGroups must be at least 1");
    }
    this.top = top;
    this.maxGroups = maxGroups;
  }

  /**
   * Analyzes every event of the source.
   *
   * @param source the events
   * @return the report
   */
  public Report analyze(EventSource source) {
    Objects.requireNonNull(source, "source");
    State state = new State(maxGroups);
    source.read(state::accept);
    return state.finish(top);
  }

  private static String method(String frame) {
    int colon = frame.lastIndexOf(':');
    return colon > 0 ? frame.substring(0, colon) : frame;
  }

  private static long nearestRank(long[] sorted, int percent) {
    long rank = ((long) percent * sorted.length + 99) / 100;
    return sorted[(int) Math.max(1L, rank) - 1];
  }

  private static <T> List<T> rows(
      Groups groups, int sortIndex, int top, BiFunction<String, long[], T> make) {
    List<Map.Entry<String, long[]>> entries = new ArrayList<>(groups.map.entrySet());
    entries.sort(
        (a, b) -> {
          int c = Long.compare(b.getValue()[sortIndex], a.getValue()[sortIndex]);
          return c != 0 ? c : a.getKey().compareTo(b.getKey());
        });
    List<T> out = new ArrayList<>();
    for (Map.Entry<String, long[]> entry : entries) {
      if (out.size() >= top) {
        break;
      }
      out.add(make.apply(entry.getKey(), entry.getValue()));
    }
    if (groups.overflow) {
      out.add(make.apply(OTHER, groups.other));
    }
    return out;
  }

  /** Capped group table: slot 0 is a count, 1 a sum, 2 a maximum. */
  private static final class Groups {
    private final int max;
    private final Map<String, long[]> map = new HashMap<>();
    private final long[] other = new long[3];
    private boolean overflow;

    Groups(int max) {
      this.max = max;
    }

    long[] slot(String key) {
      long[] value = map.get(key);
      if (value != null) {
        return value;
      }
      if (map.size() < max) {
        value = new long[3];
        map.put(key, value);
        return value;
      }
      overflow = true;
      return other;
    }
  }

  private static final class State {
    private final Groups self;
    private final Groups total;
    private final Groups alloc;
    private final Groups lock;
    private long cpuSamples;
    private boolean allocSeen;
    private boolean lockSeen;
    private long gcCount;
    private long gcTotal;
    private long gcMax;
    private long[] gcDurations = new long[16];
    private int gcStored;

    State(int maxGroups) {
      self = new Groups(maxGroups);
      total = new Groups(maxGroups);
      alloc = new Groups(maxGroups);
      lock = new Groups(maxGroups);
    }

    void accept(Event e) {
      switch (e.name()) {
        case CPU_EVENT -> cpu(e);
        case ALLOC_EVENT -> alloc(e);
        case LOCK_EVENT -> lock(e);
        case GC_EVENT -> gc(e);
        default -> {}
      }
    }

    private void cpu(Event e) {
      cpuSamples++;
      List<String> frames = e.frames();
      String topMethod = frames.isEmpty() ? "unknown" : method(frames.get(0));
      self.slot(topMethod)[0]++;
      Set<String> seen = new HashSet<>();
      for (String frame : frames) {
        String m = method(frame);
        if (seen.add(m)) {
          total.slot(m)[0]++;
        }
      }
    }

    private void alloc(Event e) {
      allocSeen = true;
      String site = e.subject() + " @ " + (e.frames().isEmpty() ? "unknown" : e.frames().get(0));
      long[] v = alloc.slot(site);
      v[0]++;
      v[1] += Math.max(0L, e.weight());
    }

    private void lock(Event e) {
      lockSeen = true;
      long d = Math.max(0L, e.durationNanos());
      long[] v = lock.slot(e.subject());
      v[0]++;
      v[1] += d;
      v[2] = Math.max(v[2], d);
    }

    private void gc(Event e) {
      long d = Math.max(0L, e.durationNanos());
      gcCount++;
      gcTotal += d;
      gcMax = Math.max(gcMax, d);
      if (gcStored < MAX_GC_SAMPLES) {
        if (gcStored == gcDurations.length) {
          gcDurations = Arrays.copyOf(gcDurations, Math.min(MAX_GC_SAMPLES, gcStored * 2));
        }
        gcDurations[gcStored++] = d;
      }
    }

    Report finish(int top) {
      Report.Gc gc = new Report.Gc(0, 0, 0, 0, 0);
      if (gcCount > 0) {
        long[] sorted = Arrays.copyOf(gcDurations, gcStored);
        Arrays.sort(sorted);
        gc =
            new Report.Gc(
                gcCount, gcTotal, gcMax, nearestRank(sorted, 50), nearestRank(sorted, 99));
      }
      return new Report(
          cpuSamples > 0,
          cpuSamples,
          rows(self, 0, top, (k, v) -> new Report.Count(k, v[0])),
          rows(total, 0, top, (k, v) -> new Report.Count(k, v[0])),
          allocSeen,
          rows(alloc, 1, top, (k, v) -> new Report.Alloc(k, v[0], v[1])),
          lockSeen,
          rows(lock, 1, top, (k, v) -> new Report.Lock(k, v[0], v[1], v[2])),
          gcCount > 0,
          gc);
    }
  }
}
