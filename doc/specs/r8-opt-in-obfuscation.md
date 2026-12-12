# Spec: opt-in obfuscation with R8

2026-12-01 · branch `feat/resource-providers` · Status: implemented, live check pending

## Summary

**Problem.** Release and play builds ran without R8 (`minifyEnabled false`), so a decompiled APK shows every class
under its source name. A module that wants some of its code harder to read had no way to get it renamed.

**Scope.** Release and play build types of every flavour. Debug builds are unchanged (no R8).

R8 now runs, but it renames only classes in a package named `obfuscated`. Nothing is shrunk or optimized, and every
other class keeps its name and members. Whole-app shrinking was rejected: much of the app and its libraries use
reflection, so it would need keep rules and a device test of every screen.

## Behaviour changes

| Area | Before | After |
| --- | --- | --- |
| Release/play build | D8 only | R8: `-dontshrink -dontoptimize`, keep everything but `**.obfuscated.**` |
| Classes in a package named `obfuscated` | Source names | Renamed, package included (e.g. `m.a`) |
| Every other class and member | Source names | Same names. Only compiler-generated synthetic classes (`$$ExternalSynthetic…`, `-IA`) get short names |
| Crashlytics | No mapping file | Mapping upload off |
| Missing library classes (Swing/AWT, JUnit, javax.mail: 211) | Not reported | Reported by R8, silenced with `-dontwarn` |

## Settings / keys touched

None. The R8 mapping file is written to `app/build/outputs/mapping/<variant>/mapping.txt` and is not uploaded.

## Implementation

- `app/build.gradle`, release and play: `minifyEnabled true`, `firebaseCrashlytics { mappingFileUploadEnabled false }`.
  Crashlytics plugin 3 refuses to upload with google-services 4.3.15 (it needs 4.4.1+). Only `obfuscated` classes are
  renamed, so stack traces from everything else stay readable without the mapping.
- `app/proguard-rules.pro`: `-dontshrink`, `-dontoptimize`, `-keep class !**.obfuscated.**, ** { *; }`,
  `-keepattributes *`, `-dontwarn **`.
- `gradle.properties`: `android.enableR8.fullMode=false` (compat mode). Added 2026-12-12 after a release-only bug:
  full mode (the AGP 8 default) removed every runtime `@kotlin.Metadata` annotation (0 left in the DEX; 4825 in
  compat mode), even with `-keepattributes *` and an explicit `-keep class kotlin.Metadata { *; }`. Jackson's
  `KotlinModule` needs it to call Kotlin constructors, so every read failed with "Cannot construct instance of
  `org.obd.graphs.ItemPreference` (no Creators ...)": no PID sort order applied on any screen in release builds
  (reported as "AA sort order works on the emulator, not in the car"). The other `KotlinModule` users
  (`PidDefinitionSerializer`, `VehicleCapabilitiesManager`, `DtcHistoryStore`, `TripModelSerializer`) were exposed
  the same way. Compat mode still renames the `obfuscated` packages.

## Backward compatibility

No data or preference changes. Behaviour should be identical: no class, member or annotation is removed or renamed
outside `obfuscated` packages. The build still runs a different tool (R8 instead of D8), so section "Risks" applies.

## Tests

- Built giuliaPerformanceMonitor release and play. In `mapping.txt`, the only renamed non-synthetic classes are those in
  `obfuscated` packages.
- Unit tests don't run R8. `app/.../R8ConfigurationTest` pins compat mode (fails without it).
- Check of the metadata on a release DEX: `dexdump -a classes*.dex | grep -c "VISIBILITY_RUNTIME Lkotlin/Metadata;"`
  must be in the thousands, not 0.

## Risks and verification checklist

- **R8 instead of D8.** Even with nothing shrunk, R8 desugars and lays out DEX differently. A reflection or
  `ServiceLoader` difference would only show on a device.
- **"Works in debug, not in release"** = check the logcat for a reflection error first (Jackson "no Creators",
  ServiceLoader, Gson). The debug build / emulator never runs R8.
- **A class referenced by name from text** (manifest, XML, JSON `codecClass`, reflection) must not sit in an
  `obfuscated` package.
- [x] Release and play build; the mapping renames only `obfuscated` classes.
- [ ] Phone: start, connect, the Giulia/Gauge/Trip info/Drag racing screens, DTC read, trip upload, Drive backup.
- [ ] Android Auto: screens and DTC.

## Out of scope

Whole-app shrinking and optimization, upgrading google-services, debug builds.
