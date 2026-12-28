# Project record

## Objective

A flight recording answers most performance questions, but reading it needs a desktop program and knowing where to look. jfr-analyzer reads Java Flight Recorder files and reports CPU hotspots, allocation sites, lock contention and garbage collection pauses as text, HTML or JSON, using only the JDK.

## Scope

- In scope: reading recordings with `jdk.jfr`; the four event kinds `jdk.ExecutionSample`, `jdk.ObjectAllocationSample`, `jdk.JavaMonitorEnter` and `jdk.GarbageCollection`; the `EventSource` input interface; the `Report` text, HTML and JSON renderings; the command line (`java -cp target/classes io.github.trysac.jfr_analyzer.Main`; no installed launcher).
- Out of scope: live connection to a running process, flame graphs, comparing recordings, and native memory.

## Timeline

| Date | Event                                                 |
| ---- | ----------------------------------------------------- |
| 2026 | Repository created from the factory utility template. |

## Effort metrics

Measured values only; a value that has not been measured stays "pending measurement".

| Metric                  | Value               |
| ----------------------- | ------------------- |
| Tokens (input / output) | 269353 / 68781      |
| Hours (human)           | pending measurement |
| Cost (USD)              | 0.5056              |
