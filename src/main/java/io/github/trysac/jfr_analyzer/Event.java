package io.github.trysac.jfr_analyzer;

import java.util.List;
import java.util.Objects;

/**
 * A neutral, already extracted flight recorder event.
 *
 * @param name the JFR event name, for example {@code jdk.ExecutionSample}
 * @param durationNanos the duration in nanoseconds (lock wait or GC pause)
 * @param frames the stack, top frame first, each as {@code Class.method:line}
 * @param subject the object class (allocation) or monitor class (lock), else empty
 * @param weight the allocation weight in bytes, else 0
 */
public record Event(
    String name, long durationNanos, List<String> frames, String subject, long weight) {

  /** Validates the components and copies the frame list. */
  public Event {
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(subject, "subject");
    frames = List.copyOf(frames);
  }

  /**
   * Creates a {@code jdk.ExecutionSample} event.
   *
   * @param frames the stack, top frame first
   * @return the event
   */
  public static Event cpu(List<String> frames) {
    return new Event(JfrAnalyzer.CPU_EVENT, 0, frames, "", 0);
  }

  /**
   * Creates a {@code jdk.ObjectAllocationSample} event.
   *
   * @param objectClass the allocated class
   * @param weight the weight in bytes
   * @param frames the stack, top frame first
   * @return the event
   */
  public static Event alloc(String objectClass, long weight, List<String> frames) {
    return new Event(JfrAnalyzer.ALLOC_EVENT, 0, frames, objectClass, weight);
  }

  /**
   * Creates a {@code jdk.JavaMonitorEnter} event.
   *
   * @param monitorClass the monitor class
   * @param waitNanos the wait in nanoseconds
   * @return the event
   */
  public static Event lock(String monitorClass, long waitNanos) {
    return new Event(JfrAnalyzer.LOCK_EVENT, waitNanos, List.of(), monitorClass, 0);
  }

  /**
   * Creates a {@code jdk.GarbageCollection} event.
   *
   * @param pauseNanos the pause in nanoseconds
   * @return the event
   */
  public static Event gc(long pauseNanos) {
    return new Event(JfrAnalyzer.GC_EVENT, pauseNanos, List.of(), "", 0);
  }
}
