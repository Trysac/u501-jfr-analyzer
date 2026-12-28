# Architecture

`jfr-analyzer` is a small pipeline over the JDK only.

```
JfrFileSource / ListSource  ->  Event  ->  JfrAnalyzer  ->  Report  ->  text | HTML | JSON
```

- `EventSource` is the only input the analysis knows. `JfrFileSource` maps each `RecordedEvent` to the neutral `Event` record one at a time with `RecordingFile.readEvent`. Events of kinds other than the four analyzed are skipped. `ListSource` feeds fixed events to tests.
- `JfrAnalyzer` keeps one capped group table per section (1,000 groups by default). Beyond the cap every new group is added to a single `other` row, so memory stays bounded by the group cap. GC pauses are stored up to 1,000,000 values for the nearest-rank percentiles.
- `Report` is an immutable record that renders itself. HTML has no script and no network address and escapes every name. JSON is written by hand in a fixed key order, so identical input gives identical bytes.
- `Main` is the command line. Every failure is a `JfrAnalyzerException` with a stable code, and the command exits with 2.

CPU hotspots are grouped by method with the line number dropped. Allocation sites keep the line.
