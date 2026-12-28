# Analyze through an EventSource with capped group tables

Status: accepted (generated, pending human review)

## Context

A flight recording can hold millions of events with unbounded distinct stacks and classes. The analysis must be testable with exact figures without real recordings, and the library must use only the JDK.

## Decision

The analysis reads a neutral Event record from an EventSource interface. JfrFileSource adapts RecordingFile.readEvent one event at a time, and ListSource feeds fixed events to tests. Each section keeps at most 1,000 groups and folds the rest into an `other` row. GC percentiles use the nearest-rank rule over up to 1,000,000 stored pauses. Reports are rendered by hand so JSON key order and bytes are deterministic and HTML carries no script or network address.

## Consequences

Memory is bounded by the group cap and the pause cap. Tests need no recording for exact figures, and a few real-recording tests cover the adapter. Groups beyond the cap lose their names. Percentiles are exact only up to 1,000,000 pauses. Hand-written JSON and HTML must be kept in step with the Report model.
