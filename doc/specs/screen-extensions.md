# Spec: Screen extensions

2026-11-28 · branch `feat/screen-extensions` · Status: implemented, live check on a phone and Android Auto pending

## Summary

**Problem.** Every surface screen (Giulia, Gauge, Drag racing, Trip info, Performance) is hard-wired: an
enum value, a renderer branch, a behavior class, a query strategy, a navigation destination, menu XML and an
Android Auto entry. A screen kept in a separate (for example private) module cannot be added without editing
all of them.

**Scope.** A generic extension point: a module on the app's classpath registers screens through
`java.util.ServiceLoader`. They appear on the phone (left drawer, bottom bar views menu) and in Android Auto
(Available screens), are drawn by the usual surface pipeline and poll a fixed PID set. A build without such a
module behaves exactly as before. Includes a fix: an unknown stored Android Auto screen id no longer crashes.

## Behaviour changes

| Area | Before | After, no extension registered | After, extension registered |
| --- | --- | --- | --- |
| Phone left drawer, bottom views menu | static XML | unchanged | one entry per extension (`phone()`), added at runtime |
| Android Auto, Available screens | built-in list | unchanged | plus each extension (`androidAuto()`) |
| PID modules | profile list | unchanged | plus the extension's `registryModules()`: listed in the picker and always loaded |
| Last visited AA screen with an unknown id | `SurfaceRendererType.fromInt` threw (`first {}`) | Giulia | the extension, else Giulia |
| Last visited phone screen = an extension no longer in the build | – | – | stays on the start screen |

## Settings / keys touched

| Key / item | Change |
| --- | --- |
| Gradle property `obdgraphs.private.dir` | new: path to a checkout with a `modules.txt` (one module folder per line); `settings.gradle` includes those modules and `:app` depends on them. Set it in `~/.gradle/gradle.properties` or with `-P`, **never in `local.properties`** (tracked in this repo). Unset = public build |
| `pref.navigation.screen_extension.last` | new: id of the extension shown last (phone) |
| `pref.navigation.last_visited.screen` | may now hold `nav_extension` |
| `pref.aa.screen.last_used` | may now hold an extension id (≥ 100) |
| `QueryStrategyType.EXTENSION_QUERY` | new |

## Implementation

* `:screen_renderer` `api/ScreenExtension.kt`: `ScreenExtension` (identity, title, icon, `queryPids()`,
  `registryModules()`, `phone()`, `androidAuto()`, `frameRate()`, `createRenderer()`) and `ScreenExtensions`
  (ServiceLoader, loaded once; drops ids < 100, the reserved AA ids 222/223 and duplicates; sorted by id;
  registers the modules with `Modules`). `api/ScreenChrome.kt`: background, status panel, area, landscape
  check and localized strings for extension renderers (the drawer base classes stay `internal`).
  `SurfaceRenderer.allocateExtension()`; `SurfaceRendererType.find()`, `fromInt()` falls back to Giulia.
* `:datalogger`: `ExtensionQueryStrategy` (fixed PIDs set by `Query.setExtension()`, collector updates ignored; was a global `ExtensionQuery`, see `screen-extension-settings.md`);
  `WorkflowOrchestrator.pids()` loads `Modules.getExtensionModules()` with the selected modules.
* `:common` `Modules`: `registerExtensionModules()`, `getExtensionModules()`; `getDefaultModules()` includes them.
* `:screen_behavior`: `ScreenBehavior` gets a constructor taking a ready renderer; `ExtensionScreenBehavior`
  sets its query's PIDs (`setExtension`) in `syncFilters()`; `ScreenBehaviorController` resolves extension ids (cache keyed
  by id; settings = new `extensionSettings`, else the first of the map).
* `:app`: destination `nav_extension` → `ui/extension/ExtensionRendererFragment` (argument
  `screen.extension.id`, else the last shown); `SurfaceRendererFragment` takes its screen and settings as
  overridable properties. `Navigation.kt` adds the menu items (`ExtensionMenus.kt`: ids `0xE00000 + id` drawer,
  `0xE10000 + id` views), `NavigationRouter.navigateToExtension()`. `MainActivity.onCreate` loads the extensions.
* `:automotive`: `SurfaceRendererScreen` (controller `extensionSettings`, `isSurfaceRendererScreen()`, feature
  list), `CarSettings.lastVisitedScreen()`, `CarSession` loads the extensions.
* An extension module ships `META-INF/services/org.obd.graphs.renderer.api.ScreenExtension` and keeps its
  class in R8 (consumer rules); release builds currently have `minifyEnabled false`.

## Backward compatibility

No stored value changes meaning. Public builds register nothing. A stored AA id of a screen no longer present
opens Giulia instead of crashing.

## Tests

* `:screen_renderer` `ScreenExtensionsTest`: id validation; `fromInt` of an unknown id (failed on the old
  code with `NoSuchElementException`).
* `:screen_behavior` `ScreenBehaviorControllerTest`: a fake extension from a test service file gets its
  renderer, a cached behavior, `EXTENSION_QUERY` with its PIDs, and its module registered.
* `:app` `ExtensionMenusTest`: menu item ids map back to extension ids, resource ids do not.
* Build check: with an extension module, the APK holds the service file and the class (debug and release);
  without one, no service file.

## Risks and verification checklist

- [x] Public build unchanged: unit suites pass (`screen_renderer`, `screen_behavior`, `datalogger`, `app`), APK has no service file.
- [x] Build with an extension module: its tests pass, its class and service file are in debug and release APKs.
- [ ] Phone: entries in the left drawer and views menu, screen draws, last visited screen restored.
- [ ] Android Auto: entry in Available screens, switching to and from it, last visited screen.
- [ ] Toolbar label on the phone reads "Extension", not the screen's title.
- [ ] If minify is turned on: the consumer keep rule keeps the extension class.

## Out of scope

* User-selectable PIDs. (Extension settings screens and the query rate: `doc/specs/screen-extension-settings.md`.)
* Loading extensions at runtime from outside the APK (not allowed by Play policy).
