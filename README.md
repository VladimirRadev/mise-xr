# Potlight

Every pot gets its own timer, and you hear which one is ready. A cooking app for PICO OS 6, built natively with the
PICO Spatial SDK 6.3 (Kotlin + Compose). Entry for the PICO Space Program, Track A.

Cooking keeps your hands busy, wet or greasy, yet recipes and timers usually sit on a small touch screen. And small
text and touch screens are not easy for everyone. Potlight takes them off the phone: the recipe hangs in front of you,
one large step at a time, and every timer is a glass ball of glowing liquid that you put at its pot. The liquid sinks as
the time runs out. When a timer is done, the chime comes from its place in the room, so you know which pot is ready
before you look.

## What it does

- **Timers in your kitchen (mixed stage, passthrough).** Press Start on a step and a glass timer appears within reach.
  Drag it to its pot and let go. High over a pot it stays in the air; close to a worktop or a table that the headset
  found (plane detection) it sits down on it. A spatial anchor keeps it there.
- **A timer you can read without its colour.** The height of the liquid is the time left, with marks at a quarter, half
  and three quarters. In the last ten seconds it boils. When the time is up the glass is empty, pulses and steams. The
  time also stands above the glass in large digits. Colours repeat the same message: teal, amber in the last minute,
  red when done, grey when paused.
- **The chime comes from the pot.** Each timer plays its chime through its own `ObjectAudioComponent` and repeats it
  every five seconds until you quiet it.
- **Look, then press.** Look at a timer and its large controls open: +1 min, Pause / Go on, Step (the recipe jumps back
  to the step that started this timer) and cancel. The look is the direction of the head, not the eyes, so it needs no
  eye-tracking permission. Or simply tap the glass: a ringing timer goes quiet, a running one pauses.
- **One big step.** The recipe window shows one step in large letters. The first step also shows the ingredients as a
  list to tick off. Four bundled recipes, one of them a one-minute tour that teaches the whole app.
- No network, no camera images, no account, no API keys. The only permission is the room data for worktops, asked for
  the first time you let go of a timer; without it everything else works and timers stay where you leave them.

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
./gradlew testDebugUnitTest assembleDebug        # 52 JVM tests + debug APK
pico-cli emulator start Pico_Emulator_6_3
./gradlew connectedDebugAndroidTest              # on the device: every bundled recipe parses, a second timer still chimes
pico-cli app install app/build/outputs/apk/debug/app-debug.apk
pico-cli app launch com.vladimirradev.potlight
```

GitHub Actions runs the JVM tests and builds the APK on every push and pull request.

## Code layout

- `core/` plain Kotlin, no Android, fully unit-tested with an injected clock: `Recipe` (parser), `TimerBoard`
  (several timers, pause, +time, repeat-until-silenced ringing), `CookSession` (steps, checklist, one timer per
  step), `Room` (where a new timer appears, where it settles, which one the cook looks at), `Liquid` (the mesh for a
  fill level).
- `content/` Compose UI on PICO Spatial UI: `HomePage` (recipe window), `RoomStage` (the timers in the room: gestures,
  head pose, planes, anchors, the label panel of each timer), `GlassTimer` (the glass, its liquid mesh, particles and
  sound), `TimerStrip`, `Look` (colours and the one button), `Kitchen` (state shared by the window and the room).
- `Main.kt` declares both with the Spatial DSL: a `DefaultWindowContainer` for the recipe and a `Stage` for the room.

## Built with AI tools

Built by Vladimir Radev with Claude Code (Anthropic) as the coding agent and the PICO CLI as its toolchain, device
driver and knowledge source. The workflow is written up in [docs/AGENTIC.md](docs/AGENTIC.md).

## Credits

The kitchen in the demo video is our own 3D scene, rendered in Blender as a 360 degree background for the emulator, with
models and textures from Poly Haven (CC0).
The chime is a two-tone bell synthesized with ffmpeg for this project.

## License

MIT, see [LICENSE](LICENSE).
