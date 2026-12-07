# Spec: Screen extension settings and query rate

2026-12-07 · branch `feat/extension-settings` · Status: implemented, live check on a phone pending

## Summary

**Problem.** A screen extension (`doc/specs/screen-extensions.md`) polls a fixed PID set, but every query ran
with the adapter's command frequency (`pref.adapter.command.freq`, default 6). That value sets the pause
between query rounds (ObdMetrics `AdaptiveTimeoutPolicy.commandFrequency`: 1000 / value ms, applied even with
adaptive timing off). It is tuned for the mixed dashboard query; a screen reading a few PIDs one request at a
time can be held back by it. Extensions also had no place for settings ("Extension settings screens" was out
of scope).

**Scope.** Two optional `ScreenExtension` methods: a query rate used while the extension's query runs, and a
settings XML listed under Settings > Views. Phone settings only; the rate applies on the phone and in Android
Auto (same query). Built-in screens and builds without extensions are unchanged.

## Behaviour changes

| Area | Before | After |
| --- | --- | --- |
| Extension query, command frequency | adapter setting | `ScreenExtension.commandFrequency()` when it returns a positive value, else the adapter setting |
| Other queries (dashboard, drag racing, …) | as before | unchanged |
| Settings > Views | built-in views only | plus one entry per extension whose `preferences()` is not null, titled with its `title()` |
| Opening that entry | – | the extension's own settings screen (its XML), values in the default shared preferences |

## Settings / keys touched

| Key / item | Change |
| --- | --- |
| `ScreenExtension.commandFrequency(): Long?` | new, default null (adapter setting) |
| `ScreenExtension.preferences(): Int?` | new, default null (no entry): XML resource of a one-level `PreferenceScreen` |
| `ExtensionQuery.commandFrequency` | new, set with `ExtensionQuery.pids` by the extension's screen behavior |
| Preference screen key `pref.extension.<id>` | new navigation key (not stored): the extension's settings screen |
| Keys inside an extension's XML | owned by the extension; should carry its own prefix |

No stored value is added by ObdGraphs itself.

## Implementation

* `:screen_renderer` `api/ScreenExtension.kt`: `commandFrequency()`, `preferences()` (KDoc: one level only;
  a nested `PreferenceScreen` would be looked up in the app's own XML).
* `:datalogger` `bl/query/ExtensionQueryStrategy.kt`: `ExtensionQuery.commandFrequency`.
  `bl/datalogger/AdjustmentsStrategy.kt`: `EXTENSION_QUERY` gets the default adjustments with that rate (null or
  ≤ 0 → the adapter setting; ObdMetrics divides 1000 by it). The adjustments go with every `start` and
  `updateQuery`, and ObdMetrics builds a new `AdaptiveTimeout` on each, so the rate applies when the screen's
  query is sent and is dropped when another screen's query replaces it.
* `:screen_behavior` `ExtensionScreenBehavior.syncFilters()`: sets the rate with the PIDs, so an extension can
  read it from its settings each time.
* `:app` `preferences/ExtensionPreferences.kt` (keys), `PreferencesFragment`: `pref.views` gets the entries
  (`addExtensionEntries()`); key `pref.extension.<id>` inflates the extension's XML (`setExtensionPreferences()`),
  title = the extension's title; an extension no longer in the build falls back to the root settings screen.
* Extension modules use plain androidx.preference widgets (the app's `ExtendedSeekBar` etc. live in `:app`).

## Backward compatibility

Defaults keep every existing extension as it was (no rate, no settings). Nothing stored changes meaning.
A rate change made while the extension's screen is shown applies the next time its query is sent (screen
reopened or adapter reconnected): `updateQuery` skips a query with the same PIDs.

## Tests

* `:datalogger` `AdjustmentsStrategyTest`: an extension rate is used for `EXTENSION_QUERY` only (the shared
  query keeps the adapter setting); null and 0 fall back to the adapter setting. Fails without the change (15
  instead of 20).
* `:screen_behavior` `ScreenBehaviorControllerTest`: the fake extension's rate reaches `ExtensionQuery`.
* `:app` `ExtensionPreferencesTest`: settings keys map back to extension ids; other keys don't.

## Risks and verification checklist

- [x] Unit suites above pass; `:app` compiles with an extension module providing settings.
- [ ] Phone: Settings > Views lists the extension; its screen opens, values persist, back navigation works.
- [ ] Car: the extension's query runs at its rate (adapter log / sample interval), other screens at theirs.
- [ ] Theme: the extension's androidx widgets look like the app's.

## Out of scope

* Settings in Android Auto.
* Nested settings screens inside an extension's XML.
* Applying a rate change to the running query immediately.
