# Testing

## Running

```sh
mvn test
```

## Test files

All tests are in `src/test/java/io/github/trysac/jfr_analyzer/`.

- `AnalyzerTest`: exact figures for hotspots (self and total, recursion counted once per sample), unknown stacks, allocation weights, lock wait totals, nearest-rank GC percentiles, missing kinds shown as `not recorded`, unknown events ignored, the 1,000-group cap with the `other` row on 200,000 synthetic events, the `top` limit, invalid limits and input validation.
- `AnalyzerPropertiesTest` (jqwik): the percentiles match a simple reference definition of nearest rank, and the JSON is identical for identical input.
- `FileSourceTest`: a real recording made with `jdk.jfr.Recording` has `burnCpu` among the first three CPU hotspots; a text file, an empty file, a missing file and a null path are rejected with the expected codes.
- `ReportTest`: HTML escaping and absence of script and network addresses, JSON key order and escaping, and the text sections.
- `MainTest`: the command line called in process, including the output file, the JSON output, and the exit code 2 for bad arguments, a non-recording file, a missing file, an invalid path and an unwritable output.
- `MainProcessTest`: starts the built program as a separate process on a recording made in the test, and checks exit code 0 and the created HTML file.
- `Recordings`: a helper that makes real recordings with `jdk.jfr.Recording`, with a CPU-burning method and a monitor contention case.

## Conventions

- Tests use only the public API and the JDK. They make no network access.
- Tests that need exact figures use `ListSource`; tests of real files use `JfrFileSource`.
