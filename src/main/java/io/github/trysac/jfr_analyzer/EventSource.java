package io.github.trysac.jfr_analyzer;

import java.util.function.Consumer;

/** A producer of events; the analysis only depends on this interface. */
@FunctionalInterface
public interface EventSource {

  /**
   * Pushes every event to the sink, one by one.
   *
   * @param sink receives each event
   */
  void read(Consumer<Event> sink);
}
