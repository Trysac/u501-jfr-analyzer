# jfr-analyzer

Reads Java Flight Recorder files and reports CPU hotspots, allocation sites, lock contention and garbage collection pauses as text, HTML or JSON. It uses only the JDK (`jdk.jfr`), makes no network access and writes one report file that can be kept with the build.

A flight recording holds the answer to most performance questions, but reading it normally needs a desktop program and knowing where to look. This tool reads the file, ranks the causes and writes one report.

## Install

The package is not published. Build it from the repository with JDK 21 and Maven:

```
git clone https://github.com/Trysac/u501-jfr-analyzer
cd u501-jfr-analyzer
mvn -q -DskipTests package
```

## Usage

Record a file, then analyze it from the command line:

```
java -XX:StartFlightRecording=filename=app.jfr,duration=10s -jar yourapp.jar
java -cp target/classes io.github.trysac.jfr_analyzer.Main app.jfr --html report.html --top 20
```

From Java:

```java
import io.github.trysac.jfr_analyzer.JfrAnalyzer;
import io.github.trysac.jfr_analyzer.JfrFileSource;
import io.github.trysac.jfr_analyzer.Report;
import java.nio.file.Path;

Report report = new JfrAnalyzer().analyze(new JfrFileSource(Path.of("app.jfr")));
System.out.println(report.toText());
```

## Public API

- `JfrAnalyzer()` uses the defaults (20 rows per section, 1,000 groups per section). `JfrAnalyzer(int top, int maxGroups)` sets both limits; each must be at least 1, otherwise it throws `JfrAnalyzerException` with code `bad_argument`.
- `analyze(EventSource)` returns a `Report`. A null source throws `NullPointerException`.
- `EventSource` is the input interface: `read(Consumer<Event>)`. `JfrFileSource(Path)` reads a real recording one event at a time with `RecordingFile.readEvent`. `ListSource.of(Event...)` gives fixed events, for tests.
- `Event` is a neutral record with factories `Event.cpu`, `Event.alloc`, `Event.lock` and `Event.gc`.
- `Report` renders with `toText()`, `toHtml()` and `toJson()`. Its records are `Count`, `Alloc`, `Lock` and `Gc`.
- `Main.run(String[], PrintStream, PrintStream)` runs the command line and returns the exit code.

Command line options: `--html PATH`, `--json PATH` and `--top N` (1 to 100000, default 20). Without an output option the text report goes to standard output. Exit code 0 means success and 2 means any error.

## Events read

| Event | Used for |
|---|---|
| `jdk.ExecutionSample` | CPU hotspots by top frame (self) and by total. A method counts once per sample even when it recurses. CPU time is the sample count. |
| `jdk.ObjectAllocationSample` | Allocation sites: object class and top frame with its line, weights summed in bytes. |
| `jdk.JavaMonitorEnter` | Lock contention by monitor class: count, total wait and longest wait. |
| `jdk.GarbageCollection` | Pauses: count, total, longest, p50 and p99. The pause is the field `sumOfPauses` when present, otherwise the event duration. |

A kind with no events gives the section text `not recorded: <event name>`, never a zero.

## Percentiles

Nearest rank: sort the pauses ascending; for n values the p-th percentile is the value at 1-based rank ceil(p / 100 * n). For 10 pauses of 1 to 10 ms, p50 is 5 ms and p99 is 10 ms. At most 1,000,000 pauses are kept for the percentiles; count, total and longest stay exact beyond that.

## Errors

Every failure is a `JfrAnalyzerException` with a stable `code()`:

- `not_a_jfr_file`: the file does not start with the JFR magic bytes or cannot be parsed as a recording.
- `cannot_read`: the path is not a regular file or cannot be read.
- `bad_argument`: an invalid limit or command line argument.
- `io_error`: an output file cannot be written.

Messages are cut to 200 characters.

## Limits

Each section keeps at most 1,000 groups by default; the first groups seen keep their rows and every further group is added to one row named `other`. The rows shown per section are cut to `top`. Stacks are read up to 2,048 frames. CPU hotspots group by method (the line number is dropped); allocation sites keep the line.

## Reports

- HTML: one file with inline style, no script and no network address. Names are escaped, so `<init>` is written as `&lt;init&gt;`.
- JSON: keys `hotspots`, `allocations`, `locks` and `gc`, in that order. The same input gives identical bytes.

## Security

See [docs/SECURITY.md](docs/SECURITY.md) for the threat model and its limits.

## How to verify

```
mvn test
```

The tests record real files with `jdk.jfr.Recording` at test time, so the recordings are made by the JDK that runs the tests. One test starts the built program as a separate process.

## License

MIT.
