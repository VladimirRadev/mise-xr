# How Mise was built: PICO CLI + Claude Code

Mise was written by a coding agent (Claude Code) driving the PICO CLI. A person set the goal and reviewed the
result; the agent did the setup, the API discovery, the tests and the code. This file records the steps.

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
  `ModelEntity`, `MeshResource.createSphere`, `UnlitMaterial`).
- **Exact parameter names and order?** `javap` on the SDK's AAR classes, for signatures the Markdown omits
  (for example `SpatialView(modifier, update, attachments, make)`).

The UI compiled on the first build.

## 3. Test-first core

The kitchen logic is plain Kotlin with an injected clock, so the tests run on the JVM in seconds, with no headset
or emulator:

1. The agent wrote the tests: `RecipeParserTest`, `TimerBoardTest`, `CookSessionTest`, `ClockTextTest`, and
   `BundledRecipesTest`, which parses every shipped recipe.
2. It ran them and saw them fail to compile (red).
3. It then wrote the code until all of them passed (green; 30 tests today).

## 4. CI and review

- GitHub Actions runs `./gradlew testDebugUnitTest assembleDebug` on every push and uploads the APK.
- Every change goes through a pull request.
- A separate reviewer agent reads the diff before it merges. On PR #1 it found, among others, a recipe view that did not redraw (Compose strong skipping) and a timer shelf that opened a new window on every click; each was fixed, the logic ones test-first.

## 5. On-device check

The PICO emulator is driven from the same CLI:

- `pico-cli emulator start` starts the emulator;
- `pico-cli app install` installs the APK, and `pico-cli app launch` starts the app;
- `pico-cli app watch-crash` watches for crashes;
- `pico-cli capture screenshot` takes the screenshots used in the demo video.
