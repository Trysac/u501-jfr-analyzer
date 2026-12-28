package io.github.trysac.jfr_analyzer;

import java.util.List;
import java.util.function.Consumer;

/** An event source over a fixed list, used by tests that need exact figures. */
public final class ListSource implements EventSource {
  private final List<Event> events;

  /**
   * Creates the source.
   *
   * @param events the events, in order
   */
  public ListSource(List<Event> events) {
    this.events = List.copyOf(events);
  }

  /**
   * Creates the source from events.
   *
   * @param events the events, in order
   * @return the source
   */
  public static ListSource of(Event... events) {
    return new ListSource(List.of(events));
  }

  @Override
  public void read(Consumer<Event> sink) {
    for (Event event : events) {
      sink.accept(event);
    }
  }
}
