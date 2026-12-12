# Spec: One "Custom PID order" setting for phone and Android Auto

2026-12-12 · branch `fix/r8-keep-kotlin-metadata` · Status: implemented, device check pending

## Summary

**Problem.** Two switches controlled drag-and-drop PID order: "Enable custom PID order"
(`pref.pids.custom_order.enabled`, Manage OBD2 PIDs settings) for the phone Graph, Gauge and Giulia screens, and
"Enable PIDs sort order" (`pref.aa.virtual_screens.sort_order.enabled`, Android Auto settings) for the AA Giulia and
Gauge screens. Users set one and expected the other screens to follow.

**Scope.** One switch, "Custom PID order", under Manage OBD2 PIDs settings, for all of those screens. The AA checkbox is
gone. Dashboard, Trip Info and Performance keep their own always-on drag order (unchanged).

## Behaviour changes

| Case | Before | After |
| --- | --- | --- |
| AA Giulia / Gauge order applied | AA switch | Shared switch |
| Phone Graph / Gauge / Giulia order applied | Phone switch | Shared switch (unchanged key) |
| Dragging in the AA virtual screen PID dialogs | Always allowed, applied only if the AA switch was on | Allowed only while the shared switch is on, like the phone dialogs |
| AA switch on, phone switch off (upgrade) | AA ordered, phone not | Both ordered (migration turns the shared switch on) |
| AA switch off or unset (upgrade) | — | Shared switch untouched |
| Setting title | "Enable custom PID order" / "Enable PIDs sort order" | "Custom PID order" (PL "Własna kolejność PID") |

## Settings / keys touched

- `pref.pids.custom_order.enabled` (default off): the one switch. Constant `PREF_PIDS_CUSTOM_ORDER_ENABLED`.
- `pref.aa.virtual_screens.sort_order.enabled`: removed from the UI; migrated and deleted on first read.
- Strings: `pref.pids.custom_order.enabled[_summary]` reworded (EN, PL); `pref.aa.virtual_screens.sort_order.enabled[_summary]`
  removed.
- Stored orders (`<virtual screen key>.view.settings`) unchanged.

## Implementation

- `common/.../preferences/PidCustomOrder.kt`: `isPidCustomOrderEnabled()` (every reader goes through it) and
  `migrateLegacyPidOrderSetting()`: if the old key exists, `true` turns the shared one on, then the old key is removed.
  It runs on each read, not once per install: a profile saved before the merge can bring the old key back when loaded.
- `CarSettings` (AA), `GaugeSettings`, `GiuliaSettings`, `GraphPreferences` read `isPidCustomOrderEnabled()`.
- `PidDefinitionDialogMode.dragOrderFollowsCustomOrderSetting` (Graph, Gauge, Giulia, AA): `PreferencesFragment.openPIDsDialog`
  allows dragging in those dialogs only while the switch is on; other dialogs always allow it. Replaces six call-site arguments.
- `PreferencesFragment.onCreatePreferences` migrates first, so the checkbox shows the merged value the first time.

## Backward compatibility

Nobody loses an order they use: on in either switch ⇒ on. A user who had only the AA switch on now also gets their phone
Graph / Gauge / Giulia orders applied; those orders exist only if they dragged there, otherwise the screens keep id order.

## Tests

- `CarSettingsSortOrderTest` (`:automotive`): AA follows the shared key; old switch on ⇒ shared on and old key removed;
  old switch off ⇒ shared unchanged, old key removed; old switch off alone does not enable.
- `PidDefinitionDialogModeTest` (`:app`): exactly Graph, Gauge, Giulia and AA gate dragging.

## Risks and verification checklist

- [ ] Upgrade a phone that had only the AA switch on: Manage OBD2 PIDs settings shows "Custom PID order" checked, AA keeps its order.
- [ ] Switch off: the AA Giulia / Gauge and phone dialogs offer no drag handle; screens fall back to id order.
- [ ] Load a profile exported before the change: the setting still reflects the old AA switch.
- Release builds only apply any order with R8 compat mode (`r8-opt-in-obfuscation.md`).

## Out of scope

Dashboard, Trip Info and Performance order (always on), the IOT template.
