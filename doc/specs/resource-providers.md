# Spec: Resource providers

2026-12-01 · branch `feat/resource-providers` · Status: implemented, live check pending

## Summary

**Problem.** PID modules (registry files such as `mode01.json`) are always read as plain classpath resources. A
module kept on the classpath in another form, for example one that has to be turned back into the file when it is
opened, cannot be loaded.

**Scope.** A generic extension point. A module on the app's classpath may supply a PID module's stream in place of the
classpath resource, using `java.util.ServiceLoader`. A build without one behaves exactly as before. This applies to the
phone and Android Auto alike, since both build the registry in `WorkflowOrchestrator.pids()`.

## Behaviour changes

| Area | Before | After, no provider | After, provider registered |
| --- | --- | --- | --- |
| Loading a PID module by name | classpath resource | unchanged | the first provider's URL for that name, else the classpath resource |
| Module from external storage, user custom PIDs | file URL | unchanged | unchanged (never asked) |
| A provider that throws | – | – | logged and skipped; the next provider or the classpath answers |

## Settings / keys touched

None. Profiles keep naming modules by file name.

## Implementation

- `:common` `ResourceProvider.kt`:
  - `ResourceProvider.url(name): URL?`.
  - `ResourceProviders.urlFor(name)`: ServiceLoader, loaded once; returns the first non-null URL; a failing provider
    is skipped.
- `:datalogger` `WorkflowOrchestrator.pids()`: `ResourceProviders.urlFor(it) ?: Urls.resourceToUrl(it)`.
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

## Risks and verification checklist

- [x] Unit tests pass.
- [ ] Phone and Android Auto: a build with a provider loads its modules, and a build without one loads as before.

## Out of scope

Providers for user custom PIDs or external-storage modules.
