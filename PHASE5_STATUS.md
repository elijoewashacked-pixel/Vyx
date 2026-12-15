# Phase 5 — Testing, Optimization and Release Status

**Status: static/core checks performed; production verification incomplete.**

## Completed in this environment

- Java 21 compilation of pure Java core and registry classes.
- Executed a custom core smoke harness for movement ring bounds/resize, impulse timing/future-tick rejection, teleport windows, combat ring ordering, packet ring overflow/draining, violation/evidence accumulation, signal bounds, registry saturation and null safety.
- XML parsing of the Maven POM.
- YAML parsing of all 13 bundled YAML resources (12 config files plus plugin.yml).
- Consistency checks for ConfigManager resources, plugin main class/version and CI artifact version.
- ZIP integrity check on the final source archive.
- Added JUnit test sources for player sessions, registry, movement, combat, packet tracker and violation engine.
- Added GitHub Actions workflow running `mvn clean verify` on Java 21.

## Not executed

- Maven `clean verify` and JUnit: Maven/dependency resolution is unavailable in this environment.
- Full compile against actual Paper 1.21.11 and PacketEvents artifacts.
- Live Paper 1.21.11 startup, shutdown, reload, permissions or plugin-conflict testing.
- PacketEvents on a live 1.21.11 server.
- SQLite concurrency/restart/retention runtime tests.
- Discord webhook delivery test.
- MSPT, CPU, allocation, heap/GC and concurrent player benchmarks.
- Controlled false-positive study across movement/combat/vehicle scenarios.

## Release decision

The project is packaged as **0.5.0-alpha source**, not a production JAR. It is not approved for automatic enforcement. Do not call Phase 5 complete until the Maven workflow passes and live-server/performance/false-positive testing has been recorded.
