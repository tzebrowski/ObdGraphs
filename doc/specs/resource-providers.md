# Spec: Resource providers

2026-12-01 · branch `feat/resource-providers` · Status: implemented, live check pending

## Summary

**Problem.** PID modules (registry files such as `mode01.json`) are always read as plain classpath resources. A
module kept on the classpath in another form, for example one that has to be turned back into the file when it is
opened, cannot be loaded.

**Scope.** A generic extension point. A module on the app's classpath may supply a PID module's stream in place of the
classpath resource, using `java.util.ServiceLoader`. A build without one behaves exactly as before. This applies to the
phone and Android Auto alike, since both build the registry in `WorkflowOrchestrator.pids()`.

A supplied module is **private**: the app never shows or stores its PIDs' definitions (formula, PID code, mode, CAN
header, length). The PID editor only lets the user change their alert thresholds.

## Behaviour changes

| Area | Before | After, no provider | After, provider registered |
| --- | --- | --- | --- |
| Loading a PID module by name | classpath resource | unchanged | the first provider's URL for that name, else the classpath resource |
| Module from external storage, user custom PIDs | file URL | unchanged | unchanged (never asked) |
| A provider that throws | – | – | logged and skipped; the next provider or the classpath answers |
| PID editor list, a private module's PID | – | – | no formula row |
| PID editor, Edit on a private module's PID | – | – | alert thresholds only (the Alert form); the definition never reaches the view, not even its hidden fields |
| Stored override of a private module's PID (`pref.pid.registry.overrides.pid.<id>`, part of the profile backup) | – | – | `{id, alert}` only; an older full entry is rewritten that way on the next registry load, and only its alert thresholds are applied |

## Settings / keys touched

- `pref.pid.registry.overrides.pid.<id>`: for a private module's PID it holds only `{id, alert}`. An older full entry
  is rewritten on the next registry load, and its stored formula, PID code, mode etc. are no longer applied.
- Profiles keep naming modules by file name.

## Implementation

- `:common` `ResourceProvider.kt`:
  - `ResourceProvider.url(name): URL?`.
  - `ResourceProviders.urlFor(name)`: ServiceLoader, loaded once; returns the first non-null URL; a failing provider
    is skipped.
- `:common` `ResourceProviders.isPrivate(name)`: a provider supplies the module (cached per name); `testProviders`
  replaces the ServiceLoader in unit tests.
- `:datalogger` `WorkflowOrchestrator.pids()`: `ResourceProviders.urlFor(it) ?: Urls.resourceToUrl(it)`.
- `:datalogger` `PidDefinition.isPrivate` (`ObdMetricExt.kt`). In `PidDefinitionSerializer`, `serialize()` stores
  `{id, alert}` for a private PID, and `scrubPrivateOverride()` rewrites an older full entry.
  `WorkflowOrchestrator.applySavedOverrides()` applies only the alert thresholds of a private PID, then scrubs.
- `:app` PID editor:
  - `PidDefinitionViewAdapter`: no formula for a private PID;
  - `PidDefinitionDialogFragment.showEditBottomSheet()`: opens the Alert form for a private PID;
  - `EditPidBottomSheet`: fills the definition fields only for a non-private PID.
- ObdMetrics `Resources.convert()` opens the URL and takes the module name from its path. A provider returns a URL
  whose path ends with the module name, usually with its own `URLStreamHandler`, as `Urls.stringToUrl` does.
- A provider module ships `META-INF/services/org.obd.graphs.ResourceProvider`.

## Backward compatibility

Without a provider, every URL is the same as before.

## Tests

`:datalogger` `ResourceProvidersTest`:
- no provider holds the name → null, so the classpath is used;
- the first provider holding the name wins;
- a throwing provider is skipped.

`PidDefinitionSerializerTest`:
- a private PID stores no formula, PID code, mode, overrides or description, and its alert thresholds read back;
- an older full entry is scrubbed.

No unit test covers the editor views.

## Risks and verification checklist

- [x] Unit tests pass.
- [ ] Phone and Android Auto: a build with a provider loads its modules, and a build without one loads as before.
- [ ] Phone, PID editor on a private PID: no formula in the list; Edit shows only the alert thresholds, and they are
  saved and applied after a reconnect.
- [ ] Profile backup file: no formula for a private PID with an alert set.

## Out of scope

Providers for user custom PIDs or external-storage modules. Hiding private PIDs' names or descriptions (shown as
usual).
