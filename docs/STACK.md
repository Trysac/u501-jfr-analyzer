# Stack

## Used

| Tool | Why |
|---|---|
| Java 21 | The build targets Java 21. The code uses records, switch expressions and `InputStream.readNBytes`. |
| `jdk.jfr` (JDK) | Reads recordings with `RecordingFile` and `RecordedEvent`; the only runtime dependency. |
| Maven | Builds the project; the README uses `mvn -q -DskipTests package` and `mvn test`. |
| JUnit 5 | Example-based tests of the aggregation, renderings, file reading and command line. |
| jqwik | Property-based tests of the nearest-rank percentiles and of JSON stability. |

## Discarded

No alternative is recorded for this project.
