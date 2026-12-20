# Mise

A spatial kitchen companion for PICO OS 6, built natively with the PICO Spatial SDK (Kotlin + Compose).

When you cook from a phone, the phone ends up greasy, the timer is buried under the recipe and nobody remembers
which pot the second timer was for. Mise puts the recipe in a window at eye level over the counter and turns every
timer into a glowing orb in a volume you can park next to the stove.

## What it does

- **Recipe window (planar).** Pick one of the bundled recipes, then follow it one large step at a time
  (Back / Next).
- **Mise en place board.** The ingredient list is a checklist; the first step tells you what is still missing.
- **Timer shelf (volumetric window).** A step with a time shows a "Start" button. Each started timer becomes an orb:
  green while running, amber in its last minute, grey when paused, red when done. The orb shrinks as time runs out.
  Several timers run at once; each card has +1 min, Pause / Go and dismiss.
- **Alarm.** A timer that reaches zero rings once through the alarm stream.
- No network, no camera, no account, no API keys. Recipes are plain text files in `app/src/main/assets/recipes/`.

## Recipe format

```
# Spaghetti aglio e olio
serves: 2

## Ingredients
- 200 g spaghetti

## Steps
1. Add the spaghetti and stir for the first minute. {9m pasta}
```

A step ends with an optional `{duration label}`: `45s`, `9m`, `1h30m`.

## Build and run

Requirements: JDK 21, Android SDK 35, the PICO CLI (`npm i -g @picoxr/pico-cli`).

```
./gradlew testDebugUnitTest assembleDebug        # 24 JVM tests + debug APK
pico-cli emulator install && pico-cli emulator create && pico-cli emulator start
pico-cli app install app/build/outputs/apk/debug/app-debug.apk
pico-cli app launch com.vladimirradev.mise
```

## Code layout

- `core/` plain Kotlin, no Android: `RecipeParser`, `TimerBoard` (several timers, pause, +time, fire-once polling,
  injected clock), `CookSession` (step navigation, ingredient checklist, one timer per step). Fully unit-tested.
- `content/` Compose UI on PICO Spatial UI: `HomePage` (recipe window), `TimerShelf` (volumetric window with
  `SpatialView` sphere entities), `Kitchen` (state shared by both windows).
- `Main.kt` declares the two windows with the Spatial DSL (`DefaultWindowContainer` + a `Form.Volumetric`
  `WindowContainer`).

## Built with AI tools

Built by Vladimir Radev with Claude Code (Anthropic) as the coding agent and the PICO CLI as its toolchain and
knowledge source. The workflow is written up in [docs/AGENTIC.md](docs/AGENTIC.md).

## License

MIT, see [LICENSE](LICENSE).
