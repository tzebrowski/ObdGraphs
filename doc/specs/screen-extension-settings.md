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
| `Query.setExtension(pids, commandFrequency)`, `Query.getCommandFrequency()` | new; `QueryStrategy.commandFrequency()` (null by default) |
| global `ExtensionQuery` object | removed: the extension's PIDs live in its query (`ExtensionQueryStrategy`) |
| Preference screen key `pref.extension.<id>` | new navigation key (not stored): the extension's settings screen |
| Keys inside an extension's XML | owned by the extension; should carry its own prefix |

No stored value is added by ObdGraphs itself.

## Implementation

* `:screen_renderer` `api/ScreenExtension.kt`: `commandFrequency()`, `preferences()` (KDoc: one level only;
  a nested `PreferenceScreen` would be looked up in the app's own XML).
* `:datalogger` `bl/query/`: each `QueryStrategy` may name its rate (`commandFrequency()`): `ExtensionQueryStrategy`
  holds the PIDs and rate set through `Query.setExtension()`, `DragRacingQueryStrategy` returns
  `pref.drag_race.vehicle_speed.freq` (moved out of `AdjustmentsStrategy`). `QueryStrategyOrchestrator.getCommandFrequency()`
  = the current strategy's.
* `bl/datalogger/AdjustmentsStrategy.findAdjustmentFor(query, preferences)` (was: the strategy type): rate =
  `query.getCommandFrequency()` when positive, else the adapter setting (ObdMetrics divides 1000 by it); drag racing
  keeps its own adjustments otherwise. `WorkflowOrchestrator` passes the query on `start`, restart and
  `updateQuery`; ObdMetrics builds a new `AdaptiveTimeout` on each, so the rate applies when the screen's query is
  sent and is dropped when another screen's query replaces it.
* Why per query and not a global: each screen behavior (phone, Android Auto) has its own `Query`, and the query
  reaches `DataLoggerService` as a Serializable Intent extra, so the PIDs and rate travel with it. A global object
  (the first version) let a second extension screen overwrite the first one's PIDs and rate, and made the
  adjustments depend on what a screen wrote earlier.
* `:screen_behavior` `ExtensionScreenBehavior.syncFilters()`: `query.setExtension(extension.queryPids(),
  extension.commandFrequency())`, so an extension can read the rate from its settings each time.
* `:app` `preferences/ExtensionPreferences.kt` (keys), `PreferencesFragment`: `pref.views` gets the entries
  (`addExtensionEntries()`); key `pref.extension.<id>` inflates the extension's XML (`setExtensionPreferences()`),
  title = the extension's title; an extension no longer in the build falls back to the root settings screen.
* Extension modules use plain androidx.preference widgets (the app's `ExtendedSeekBar` etc. live in `:app`).

## Backward compatibility

Defaults keep every existing extension as it was (no rate, no settings). Nothing stored changes meaning.
A rate change made while the extension's screen is shown applies the next time its query is sent (screen
reopened or adapter reconnected): `updateQuery` skips a query with the same PIDs.

## Tests

* `:datalogger` `AdjustmentsStrategyTest`: an extension query's rate is used (the shared query keeps the adapter
  setting); null and 0 fall back to the adapter setting; two extension queries keep their own rates; drag racing
  still gets its own setting.
* `:datalogger` `QueryStrategyOrchestratorTest`: PIDs and rate per query (collector updates don't change them), the
  rate follows the current strategy, a serialized query keeps both.
* `:screen_behavior` `ScreenBehaviorControllerTest`: the fake extension's PIDs and rate reach its query.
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
