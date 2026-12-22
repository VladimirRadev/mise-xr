# Potlight

Kitchen timers that live where the food is. A spatial cooking assistant for PICO OS 6, built natively with the
PICO Spatial SDK 6.3 (Kotlin + Compose). Entry for the PICO Space Program, Track A.

Cooking keeps your hands busy, wet or greasy, yet recipes and timers usually sit on a small touch screen. And small
text and touch screens are not easy for everyone. Potlight takes them off the phone: the recipe stays in one window
at eye level, one large step at a time, and every timer becomes its own small 3D window, a glowing orb that you set
next to its pot. You read an orb by its colour. When a timer is done, its orb turns red and the chime plays from the
orb itself, so you hear which pot is ready without touching or reading anything.

## What it does

- **Recipe window (planar).** Pick a bundled recipe, then follow it one large step at a time (Back / Next).
  The ingredient list on the left is a mise en place checklist; the first step lists what is still missing.
- **One orb window per timer (volumetric).** A step with a time shows a Start button. Each started timer opens its
  own volumetric window. The first two orbs open on both sides of the recipe window; each later one opens beside
  the last orb on its side, alternating sides, so no orb covers the recipe. Grab the bar under an orb to move it
  next to its pot. Restarting a finished step timer keeps its orb where you put it.
- **The orb.** A lit, glossy sphere with a point light: green while running, amber in its last minute (in its
  second half for a timer under two minutes), grey when paused, red and pulsing when done. It shrinks as time runs
  out.
- **Spatial chime.** A done timer chimes through an audio source on the orb entity, and repeats until silenced.
- **Direct control.** Tap a running orb to pause or resume it; tap a ringing orb to silence it. Every orb also has
  +1m, Pause / Go (Quiet while ringing), Step (jump the recipe back to the step that started this timer) and X
  (cancel the timer and close its orb).
- **Timer strip.** The recipe window lists every running timer; tapping one brings its orb back to the front.
- **A one-minute tour** as the first recipe, with two short timers, so a new user tries every control in a minute.
- No network, no camera, no account, no API keys. The app declares no Android permissions. Recipes are plain text
  files in `app/src/main/assets/recipes/`.

## Try it

Download `potlight.apk` from the [latest release](https://github.com/VladimirRadev/potlight/releases) and install it
on a PICO 4 Ultra or the PICO emulator:

```
pico-cli app install potlight.apk
pico-cli app launch com.vladimirradev.potlight
```

Then open "Try it first: a one-minute tour" and follow the four steps.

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

## Build and test

Requirements: JDK 21, Android SDK 35, the PICO CLI (`npm i -g @picoxr/pico-cli`).

```
./gradlew testDebugUnitTest assembleDebug        # 39 JVM tests + debug APK
pico-cli emulator start Pico_Emulator_6_3
./gradlew connectedDebugAndroidTest              # parses every bundled recipe on the device
pico-cli app install app/build/outputs/apk/debug/app-debug.apk
pico-cli app launch com.vladimirradev.potlight
```

GitHub Actions runs the JVM tests and builds the APK on every push and pull request.

## Code layout

- `core/` plain Kotlin, no Android, fully unit-tested with an injected clock: `Recipe` (parser), `TimerBoard`
  (several timers, pause, +time, repeat-until-silenced ringing), `CookSession` (steps, checklist, one timer per
  step), `OrbSpot` (where the next orb window opens).
- `content/` Compose UI on PICO Spatial UI: `HomePage` (recipe window), `OrbWindow` (one volumetric window per
  timer: `SpatialView` with a `PhysicallyBasedMaterial` sphere, `PointLightComponent`, `ObjectAudioComponent`, a
  spatial tap gesture), `TimerStrip`, `Kitchen` (state shared by all windows).
- `Main.kt` declares the windows with the Spatial DSL: a `DefaultWindowContainer` for the recipe and a
  `Form.Volumetric` `WindowContainer` for the orbs, with a placement rule from `OrbSpot`.

## Built with AI tools

Built by Vladimir Radev with Claude Code (Anthropic) as the coding agent and the PICO CLI as its toolchain, device
driver and knowledge source. The workflow is written up in [docs/AGENTIC.md](docs/AGENTIC.md).

## Credits

The demo video's kitchen backdrop in the emulator is the "blinds" HDRI by Greg Zaal, Poly Haven (CC0).
The chime is a two-tone bell synthesized with ffmpeg for this project.

## License

MIT, see [LICENSE](LICENSE).
