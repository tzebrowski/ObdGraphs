# Spec: Per-screen PID sort order on Android Auto

2026-12-09 · branch `fix/aa-pid-sort-order` · Status: implemented, DHU / car check pending

## Summary

A user report: the PID order set by drag-and-drop on the phone was not applied to the AA Gauge screen, whatever
they did. Before that, the order held only until a car notification (e.g. parking sensors) came up; tapping the
virtual screen button brought it back until the next notification.

Cause: `CarSettings` kept one `itemsSortOrder` field shared by the AA Giulia and Gauge screens.
- It was loaded with the right screen's order only in `setVirtualScreenById` (picking a virtual screen, or a PID
  list change for the current one).
- `NavTemplateCarScreen.onGetTemplate()` called `initItemsSortOrder()`, which always loaded the **Giulia** screen's
  current virtual screen order. The host asks for a template whenever it needs one (overlays, refresh events).
- The next filter sync (`VirtualScreenBehavior.syncFilters()` → `applyFilter(order = …)`, run by every query update)
  applied that order to the gauges; their ids were missing from it, so they fell back to id order.
- The Gauge screen's default virtual screen key was Giulia's (`pref.aa.pids.profile_1`), so with no gauge screen
  ever picked the gauges read Giulia's order too.

Scope: `:automotive` (`CarSettings`, `NavTemplateCarScreen`). Phone screens already read their order this way.

## Behaviour changes

| Case | Before | After |
| --- | --- | --- |
| AA Gauge screen with a phone-defined order | Giulia's order applied after any template refresh; gauges in id order | Gauge screen's own order, always |
| Car / AA notification, template refresh | Gauge order lost until the virtual screen is tapped again | No effect on the order |
| Gauge screen, no gauge virtual screen ever picked | Read `pref.aa.pids.profile_1` (Giulia) | Reads `pref.aa.gauge.pids.profile_1` |

## Settings / keys touched

- `pref.aa.virtual_screens.sort_order.enabled` (unchanged, default off): gate for both AA screens. Since replaced by the
  shared `pref.pids.custom_order.enabled`, see `pid-custom-order-setting.md`.
- Orders: `pref.aa.pids.profile_<n>.view.settings` (Giulia), `pref.aa.gauge.pids.profile_<n>.view.settings` (Gauge),
  written by the phone PID dialogs. Unchanged format.
- Summary string `pref.aa.virtual_screens.sort_order.enabled_summary` (EN, PL): restart note replaced by "each
  virtual screen keeps its own order".

## Implementation

- `CarSettings`: no cached order. Each screen's `getPIDsSortOrder()` = `sortOrderOf(dataPrefs)`, which reads the
  order of *its own* current virtual screen from prefs. It is called only from `syncFilters()`, never per frame.
- `getCurrentVirtualScreen(dataPrefs)` defaults to `<prefix>1` of that screen.
- `initItemsSortOrder()` and its call in `NavTemplateCarScreen.onGetTemplate()` removed.

## Backward compatibility

Stored orders and selections are unchanged. `getCurrentVirtualScreenId` gives the same id with the new default
(last digit `1` either way).

## Tests

`automotive/src/test/.../CarSettingsSortOrderTest` (new plain JUnit suite in `:automotive`,
`./gradlew :automotive:testDebugUnitTest`): gauge order survives the Giulia screen loading its own, gauge order read
without picking a virtual screen, a re-dragged order applies without reselecting, gauge default virtual screen,
disabled gate. Four of the five fail against the old `CarSettings`.

## Risks and verification checklist

- [ ] DHU / car: enable sort order, order a gauge virtual screen on the phone, check AA follows it.
- [ ] Switch Giulia ↔ Gauge screens and virtual screens; each keeps its order.
- [ ] Trigger a car notification / AA overlay on the Gauge screen; order stays.
- [ ] Re-drag on the phone while the screen is shown; order updates.

## Out of scope

- The IOT template (`IotTemplateCarScreen`) applies no order.
- Alert thresholds and the stale-dial grey (other points of the same report).
