# ADR-0013: Deliberate, documented exceptions

- Status: Accepted
- Date: 2026-12-04

Being current has costs. Each exception below is deliberate and scoped, with an exit condition.

1. **Coil 3.6.3 vs Skiko.** Coil is built against Skiko 0.150 while Compose 1.13 resolves 0.156.
   The Compose plugin's compatibility check fails the build. We exclude only `io.coil-kt.coil3`
   from that check (not disable it). Risk: a runtime linkage error inside Coil on desktop/iOS.
   Mitigation: the E2E journey renders product images through Coil on every CI run. **Exit:** remove when Coil publishes a build
   on Skiko ≥ 0.156.
2. **detekt 2.0.0-alpha.** The 2.x line is the one developed against the K2 compiler (1.x was
   not evaluated against Kotlin 2.5). The alpha runs cleanly here; risk is limited to the quality gate, not shipped code. **Exit:** stable 2.0.
3. **iOS is linked and tested only on macOS CI.** iOS klibs compile on Linux (verified), but
   linking needs Xcode. **Exit:** none needed; this is how Kotlin/Native works.
4. **Gradle distribution checksum is not pinned yet** (the checksum host was unreachable from
   the build environment used to create the repo). `setup-gradle` validates the wrapper JAR in
   CI. **Exit:** add `distributionSha256Sum` to `gradle-wrapper.properties`.
