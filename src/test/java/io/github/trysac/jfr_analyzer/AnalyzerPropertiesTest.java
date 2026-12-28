package io.github.trysac.jfr_analyzer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.LongRange;
import net.jqwik.api.constraints.Size;

/** Properties checked against a simple, obviously correct version. */
class AnalyzerPropertiesTest {

  private static long reference(List<Long> values, int percent) {
    long best = Long.MAX_VALUE;
    for (long v : values) {
      long atMost = values.stream().filter(x -> x <= v).count();
      if (atMost * 100 >= (long) percent * values.size()) {
        best = Math.min(best, v);
      }
    }
    return best;
  }

  @Property
  void percentilesMatchTheDefinitionOfNearestRank(
      @ForAll @Size(min = 1, max = 60)
          List<@LongRange(min = 0, max = 1_000_000_000L) Long> pauses) {
    List<Event> events = new ArrayList<>();
    for (long p : pauses) {
      events.add(Event.gc(p));
    }
    Report.Gc gc = new JfrAnalyzer().analyze(new ListSource(events)).gc();
    assertEquals(reference(pauses, 50), gc.p50Nanos());
    assertEquals(reference(pauses, 99), gc.p99Nanos());
    assertTrue(gc.p50Nanos() <= gc.p99Nanos() && gc.p99Nanos() <= gc.maxNanos());
    assertEquals(pauses.stream().mapToLong(Long::longValue).sum(), gc.totalNanos());
  }

  @Property
  void jsonIsIdenticalForIdenticalInput(
      @ForAll @Size(max = 20) List<@LongRange(min = 0, max = 1000) Long> waits) {
    List<Event> events = new ArrayList<>();
    for (long w : waits) {
      events.add(Event.lock("M" + (w % 3), w));
      events.add(Event.cpu(List.of("A.f" + (w % 4) + ":1")));
    }
    String first = new JfrAnalyzer().analyze(new ListSource(events)).toJson();
    String second = new JfrAnalyzer().analyze(new ListSource(events)).toJson();
    assertEquals(first, second);
  }
}
