# How Potlight was built: PICO CLI + Claude Code

Potlight was written by a coding agent (Claude Code) driving the PICO CLI. A person set the goal and reviewed the
result; the agent did the setup, the API discovery, the tests, the code, the on-device checks and the demo footage.
This file records the steps.

## 1. Toolchain from one CLI

| Step | Command | What it gave the agent |
|---|---|---|
| Project | `pico-cli project create` (planar template) | Gradle project on Spatial SDK 6.3.4, AGP 8.13, Kotlin 2.1 |
| Environment | `pico-cli doctor --fix` | JDK 21, Android SDK 35, build-tools, platform-tools, emulator |
| Knowledge | `pico-cli knowledge pull` | 718 Markdown files: API reference per package, sample snippets, pitfalls |

The agent ran the CLI with telemetry turned off and checked the npm package before installing it.

## 2. API discovery without guessing

The Spatial SDK is new, so the agent did not rely on memory. It answered each question from a primary source:

- **Which window types exist?** `api-reference/com.pico.spatial.ui.foundation.dsl.md` (`Form.Planar`,
  `Form.Volumetric`, `WindowContainerSize`).
- **How do samples open a second window?** `sample-snippets/sample_container_stage.md`
  (`LocalSpatialNavigator.current.openWindowContainer(id)`).
- **How do I put 3D objects in a window?** `sample-snippets/sample_opacity_visual.md` (`SpatialView`,
  `ModelEntity`, `MeshResource.createSphere`).
- **Exact parameter names and order?** `javap` on the SDK's AAR classes, for signatures the Markdown omits
  (for example `SpatialView(modifier, update, attachments, make)`).

## 3. Test-first core

The kitchen logic is plain Kotlin with an injected clock, so the tests run on the JVM in seconds, with no headset
or emulator:

1. For the recipe and timer core the agent wrote the tests first: `RecipeParserTest`, `TimerBoardTest`, `CookSessionTest`,
   `ClockTextTest`, and `BundledRecipesTest`, which parses every shipped recipe. It ran them, saw them fail (red), and then
   wrote the code until all of them passed (green).
2. The room logic is tested the same way without a headset: `RoomTest` (where a new timer appears, where it settles, which one
   the cook looks at) and `LiquidTest` (the mesh of the liquid at every level). Tests and code of this part were written
   together. 57 tests pass today.

## 4. On the emulator: bugs only a device shows

The PICO emulator is driven from the same CLI, so the agent could run, watch and click through the app itself:

| Command | Used for |
|---|---|
| `pico-cli emulator start` | boot the emulator |
| `pico-cli app install`, `app launch` | install and start the APK |
| `pico-cli app watch-crash` | catch crashes with their stack trace |
| `pico-cli interact act --text "<button>" --action click` | press buttons through accessibility, like a user |
| `pico-cli emulator input tap / drag --source controller` | point and drag with the right controller |
| `pico-cli capture screenshot --spatial` | read the result and compare it with the expected screen |
| `pico-cli capture record start / stop` | record the demo footage |

What the first device run found, and how each was fixed:

- **Crash on launch.** A recipe pattern with a bare `}` compiles on the desktop JVM but Android's ICU regex rejects
  it (`PatternSyntaxException`). The JVM tests could not see it, so the agent first added an instrumented test,
  `BundledRecipesOnDeviceTest`, which parses every bundled recipe on the device. It failed on the emulator; then the
  agent fixed the pattern, and the test passed.
- **Timers opening on top of the recipe.** In the first version each timer was its own window. The system lists open windows
  newest first, not in opening order, so the third one anchored on the wrong neighbour. The agent wrote a test with a
  newest-first list (red), then ordered them by timer id (green). Timers now stand in the room and no longer need this.
- **A new timer lay on the floor.** For its first frames the head tracking answers with a head at height zero, so the first
  timer opened under the worktop. The agent looked down, saw the tiny label, printed the pose once a second and made the app
  wait for real tracking data.
- **Additive light has no opacity**, so the glow and the bubbles were invisible over passthrough. The glow is now a soft veil
  and the bubbles are small spheres.
- **The Start button kept the old step's text**, because the session object never changes and Compose skipped the button.
- **Walking to the worktop.** The emulator's living room has a kitchen with an island. The agent moved the head there
  (`pvrtracking_inject`), dragged a timer with the eye-and-hand input (`emulator input drag --source eye_hand`) and read
  from the log that the timer settled at the height of the plane the headset had found.
- **Crash at the second "Done!".** The agent recorded the demo and saw every timer vanish the moment the pasta was ready. The SDK
  releases a sound together with the last entity that played it: the chime was gone with the first closed timer, and the next
  play threw. The app now keeps the chime (`toGlobal()`), and `ChimeOnDeviceTest` lets two timers ring one after the other.
- **Home closes the room, not the recipe window.** The app icon did not bring the room back and a ringing timer could not be
  quieted. The agent watched the activity states behind Home; now the window can quiet a timer and open the room again. It also
  suspected that Android freezes a hidden app and built an exact alarm, then measured: the PICO OS emulator freezes nothing and
  the app beeps without it. The alarm was dropped.
- **Buttons that did not react.** With several timers side by side, a press on a button was swallowed. The empty part of the
  next timer's label panel lay over it, and straight ahead the recipe window did. The panels are now as large as their text, and
  new timers open 10 cm lower.
- Other fixes found from screenshots: a 30 s timer that was amber from its first second (the warning now starts at half the timer, at most
  60 s before the end, test-first), and checklist boxes too small for a controller ray (the whole row is now one
  toggle with an accessible name).

## 5. CI and review

- GitHub Actions runs `./gradlew testDebugUnitTest assembleDebug` for every pull request and every push to `main`, and uploads the APK.
- Every change goes through a pull request.
- A separate reviewer agent reads the diff before it merges; its findings are fixed, the logic ones test-first.
