package io.github.trysac.jfr_analyzer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the renderings. */
class ReportTest {

  private static Report full() {
    return new JfrAnalyzer()
        .analyze(
            ListSource.of(
                Event.cpu(List.of("Foo.<init>:1", "Main.main:2")),
                Event.alloc("byte[]", 1000, List.of("Foo.<init>:1")),
                Event.lock("Foo<T>", 20_000_000L),
                Event.gc(3_000_000L)));
  }

  @Test
  void htmlEscapesNamesAndHasNoScriptOrNetworkAddress() {
    String html = full().toHtml();
    assertTrue(html.contains("Foo.&lt;init&gt;"));
    assertTrue(html.contains("Foo&lt;T&gt;"));
    assertFalse(html.contains("<init>"));
    assertFalse(html.toLowerCase(java.util.Locale.ROOT).contains("<script"));
    assertFalse(html.contains("http"));
    assertFalse(html.contains("src="));
    assertFalse(html.contains("href="));
    assertTrue(html.startsWith("<!DOCTYPE html>"));
  }

  @Test
  void htmlEscapesQuotesAndAmpersands() {
    String html = new JfrAnalyzer().analyze(ListSource.of(Event.lock("a&b'c\"d", 1))).toHtml();
    assertTrue(html.contains("a&amp;b&#39;c&quot;d"));
  }

  @Test
  void jsonHasTheKeysInOrderAndIsStable() {
    String json = full().toJson();
    int hot = json.indexOf("\"hotspots\"");
    int alloc = json.indexOf("\"allocations\"");
    int locks = json.indexOf("\"locks\"");
    int gc = json.indexOf("\"gc\"");
    assertTrue(json.startsWith("{\"hotspots\":"));
    assertTrue(hot < alloc && alloc < locks && locks < gc);
    assertEquals(json, full().toJson());
    assertEquals(
        full().toJson().getBytes(java.nio.charset.StandardCharsets.UTF_8).length,
        json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
  }

  @Test
  void jsonEscapesSpecialCharacters() {
    String name = "a\"b\\c\n\r\t" + (char) 1 + "z";
    String json = new JfrAnalyzer().analyze(ListSource.of(Event.lock(name, 1))).toJson();
    assertTrue(json.contains("a\\\"b\\\\c\\n\\r\\t\\u0001z"));
  }

  @Test
  void jsonOfAnEmptyReportNamesEverySection() {
    String json = new JfrAnalyzer().analyze(ListSource.of()).toJson();
    assertTrue(json.contains("not recorded: jdk.ExecutionSample"));
    assertTrue(json.contains("not recorded: jdk.ObjectAllocationSample"));
    assertTrue(json.contains("not recorded: jdk.JavaMonitorEnter"));
    assertTrue(json.contains("not recorded: jdk.GarbageCollection"));
  }

  @Test
  void textShowsEverySection() {
    String text = full().toText();
    assertTrue(text.contains("CPU hotspots"));
    assertTrue(text.contains("Foo.<init>"));
    assertTrue(text.contains("Allocation sites"));
    assertTrue(text.contains("Lock contention"));
    assertTrue(text.contains("GC pauses"));
    assertTrue(text.contains("3 ms"));
  }
}
