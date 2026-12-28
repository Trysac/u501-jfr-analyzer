package io.github.trysac.jfr_analyzer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the aggregation with exact figures. */
class AnalyzerTest {

  private static Report run(Event... events) {
    return new JfrAnalyzer().analyze(ListSource.of(events));
  }

  @Test
  void recursiveMethodCountsOncePerSampleInTotal() {
    List<String> stack =
        List.of("A.fib:10", "A.fib:10", "A.fib:10", "A.fib:10", "A.fib:10", "A.main:3");
    Report report = run(Event.cpu(stack));
    assertTrue(report.cpuRecorded());
    assertEquals(1, report.cpuSamples());
    assertEquals(List.of(new Report.Count("A.fib", 1)), report.selfHotspots());
    assertEquals(
        List.of(new Report.Count("A.fib", 1), new Report.Count("A.main", 1)),
        report.totalHotspots());
  }

  @Test
  void ranksBySelfAndByTotal() {
    Report report =
        run(
            Event.cpu(List.of("B.run:1", "A.main:3")),
            Event.cpu(List.of("A.fib:2", "A.main:3")),
            Event.cpu(List.of("A.fib:2", "A.main:3")));
    assertEquals(
        List.of(new Report.Count("A.fib", 2), new Report.Count("B.run", 1)), report.selfHotspots());
    assertEquals(
        List.of(
            new Report.Count("A.main", 3),
            new Report.Count("A.fib", 2),
            new Report.Count("B.run", 1)),
        report.totalHotspots());
  }

  @Test
  void sampleWithoutStackIsUnknown() {
    Report report = run(Event.cpu(List.of()));
    assertEquals(List.of(new Report.Count("unknown", 1)), report.selfHotspots());
    assertTrue(report.totalHotspots().isEmpty());
  }

  @Test
  void allocationWeightsAreJoinedByClassAndFrame() {
    Report report =
        run(
            Event.alloc("byte[]", 1000, List.of("Foo.bar:42")),
            Event.alloc("byte[]", 500, List.of("Foo.bar:42")),
            Event.alloc("byte[]", 7, List.of("Foo.bar:43")),
            Event.alloc("java.lang.String", 1, List.of()));
    assertTrue(report.allocRecorded());
    assertEquals(new Report.Alloc("byte[] @ Foo.bar:42", 2, 1500), report.allocations().get(0));
    assertEquals(new Report.Alloc("byte[] @ Foo.bar:43", 1, 7), report.allocations().get(1));
    assertEquals("java.lang.String @ unknown", report.allocations().get(3 - 1).site());
    assertTrue(report.toText().contains("1500"));
  }

  @Test
  void lockWaitsGiveCountTotalAndLongest() {
    Report report =
        run(
            Event.lock("java.lang.Object", 20_000_000L),
            Event.lock("java.lang.Object", 30_000_000L),
            Event.lock("java.lang.Object", 50_000_000L));
    Report.Lock lock = report.locks().get(0);
    assertEquals(3, lock.count());
    assertEquals("100 ms", Report.formatMillis(lock.totalNanos()));
    assertEquals("50 ms", Report.formatMillis(lock.maxNanos()));
    assertTrue(report.toText().contains("100 ms"));
    assertTrue(report.toText().contains("50 ms"));
  }

  @Test
  void pausesUseNearestRankPercentiles() {
    List<Event> events = new ArrayList<>();
    for (int i = 1; i <= 10; i++) {
      events.add(Event.gc(i * 1_000_000L));
    }
    Report report = new JfrAnalyzer().analyze(new ListSource(events));
    assertTrue(report.gcRecorded());
    assertEquals(new Report.Gc(10, 55_000_000L, 10_000_000L, 5_000_000L, 10_000_000L), report.gc());
  }

  @Test
  void ninetyNinthPercentileOfHundredIsTheNinetyNinthValue() {
    List<Event> events = new ArrayList<>();
    for (int i = 100; i >= 1; i--) {
      events.add(Event.gc(i));
    }
    Report.Gc gc = new JfrAnalyzer().analyze(new ListSource(events)).gc();
    assertEquals(50, gc.p50Nanos());
    assertEquals(99, gc.p99Nanos());
    assertEquals(100, gc.maxNanos());
  }

  @Test
  void singlePauseIsEveryPercentile() {
    Report.Gc gc = run(Event.gc(7)).gc();
    assertEquals(7, gc.p50Nanos());
    assertEquals(7, gc.p99Nanos());
  }

  @Test
  void missingKindsAreReportedAsNotRecorded() {
    Report report = run();
    assertFalse(report.cpuRecorded());
    assertFalse(report.allocRecorded());
    assertFalse(report.lockRecorded());
    assertFalse(report.gcRecorded());
    assertEquals(0, report.gc().count());
    String notRecorded = "not recorded: jdk.JavaMonitorEnter";
    assertEquals(notRecorded, Report.notRecorded("jdk.JavaMonitorEnter"));
    assertTrue(report.toText().contains(notRecorded));
    assertTrue(report.toHtml().contains(notRecorded));
    assertTrue(report.toJson().contains(notRecorded));
    assertTrue(report.toText().contains("not recorded: jdk.GarbageCollection"));
  }

  @Test
  void unknownEventsAreIgnored() {
    Report report = run(new Event("jdk.Other", 5, List.of(), "", 0));
    assertFalse(report.cpuRecorded());
  }

  @Test
  void keepsAtMostOneThousandGroupsPerSectionAndTheRestGoesToOther() {
    EventSource source =
        sink -> {
          for (int i = 0; i < 200_000; i++) {
            sink.accept(Event.cpu(List.of("C" + i + ".m:1")));
            sink.accept(Event.alloc("K" + i, 1, List.of("X.y:1")));
            sink.accept(Event.lock("M" + i, 1));
          }
        };
    Report report = new JfrAnalyzer(5000, 1000).analyze(source);
    assertEquals(1001, report.selfHotspots().size());
    assertEquals(new Report.Count("other", 199_000), last(report.selfHotspots()));
    assertEquals(new Report.Count("other", 199_000), last(report.totalHotspots()));
    assertEquals(199_000, last(report.allocations()).samples());
    assertEquals("other", last(report.allocations()).site());
    assertEquals(1001, report.locks().size());
    assertEquals(199_000, last(report.locks()).count());
    assertEquals("other", last(report.locks()).monitor());
  }

  private static <T> T last(List<T> list) {
    return list.get(list.size() - 1);
  }

  @Test
  void topLimitsTheRows() {
    Report report =
        new JfrAnalyzer(2, 1000)
            .analyze(
                ListSource.of(
                    Event.cpu(List.of("A.a:1")),
                    Event.cpu(List.of("B.b:1")),
                    Event.cpu(List.of("C.c:1"))));
    assertEquals(2, report.selfHotspots().size());
  }

  @Test
  void invalidLimitsAreRejected() {
    JfrAnalyzerException e = assertThrows(JfrAnalyzerException.class, () -> new JfrAnalyzer(0, 10));
    assertEquals("bad_argument", e.code());
    assertThrows(JfrAnalyzerException.class, () -> new JfrAnalyzer(10, 0));
    assertThrows(NullPointerException.class, () -> new JfrAnalyzer().analyze(null));
  }

  @Test
  void eventsAndErrorsValidateInput() {
    assertThrows(NullPointerException.class, () -> new Event(null, 0, List.of(), "", 0));
    assertThrows(NullPointerException.class, () -> new Event("x", 0, List.of(), null, 0));
    String longText = "x".repeat(500);
    JfrAnalyzerException e = new JfrAnalyzerException("code", longText);
    assertEquals(200, e.getMessage().length());
    assertNotNull(e.code());
  }

  @Test
  void formatsMilliseconds() {
    assertEquals("0 ms", Report.formatMillis(0));
    assertEquals("1.5 ms", Report.formatMillis(1_500_000));
    assertEquals("0.000001 ms", Report.formatMillis(1));
  }
}
