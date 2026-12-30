# Android App Guidelines

This file covers the Android app in this directory. Repository-wide rules are in `../AGENTS.md`.

## Project Structure & Module Organization

- The Android app uses Gradle Kotlin DSL (`build.gradle.kts`, `settings.gradle.kts`, and
  `gradle/libs.versions.toml` for the version catalog).
- Modules: `app` is the phone app, `wear` is the Wear OS app with its widget, and `core` holds what
  both use (domain models, repositories, Golemio access, favorites storage, departure formatting, and
  the launcher icon). `app` and `wear` never depend on each other. Keep `core` free of Compose UI.
- Each module has `src/main`, JVM unit tests in `src/test`, and, for `app` and `wear`,
  instrumentation tests in `src/androidTest`. Kotlin sources live in `java/dev/pukan/metroprague`;
  watch code uses the `dev.pukan.metroprague.wear` package.
- Generated outputs land in each module's `build/`; keep these directories untracked. Keep local
  SDK paths and secrets in `local.properties` (already gitignored).

## Build, Test, and Development Commands

- From the repository root, use `scripts/android.sh` (resolves `ANDROID_HOME` from the environment
  or `android/local.properties` automatically):
    - `scripts/android.sh build` — compile the phone and watch debug APKs (`assembleDebug`).
    - `scripts/android.sh test` — run JVM unit tests.
    - `scripts/android.sh android-test` — run the phone app's instrumentation tests on an
      attached/emulated phone (API 37.2); `android-test-wear` does the same on a watch.
    - `scripts/android.sh install` — build and install the phone debug APK; `install-wear` installs
      the watch one. Both use the ID `dev.pukan.metroprague`. Set `ANDROID_SERIAL` when both a phone
      and a watch are connected.
    - `scripts/android.sh bundle` — build the signed phone and watch release bundles for Google Play.
      It needs the owner's upload key; never create, print, or commit the key or
      `keystore.properties`.
    - `scripts/android.sh logs` — stream `adb logcat` filtered to `dev.pukan.metroprague`.
    - `scripts/android.sh adb ...` — run `adb` with SDK `platform-tools` on `PATH`.
    - `scripts/android.sh clean` — remove build outputs if you hit cache issues.
- Or sync/build in Android Studio, or run `./gradlew assembleDebug`, `./gradlew test`,
  `./gradlew :app:connectedAndroidTest`, `./gradlew :app:installDebug`, and `./gradlew clean`
  from `android/`.
- The project compiles against and targets API 37 (`compileSdk`/`targetSdk`), requires API 36
  (`minSdk`), and pins the Gradle daemon to JDK 21.
- If `./gradlew` fails with `Operation not permitted` under `~/.gradle/`, the agent command sandbox
  is the cause. Run the command outside it.

## Kotlin Language Server

When available in the current agent harness, use the installed JetBrains
[kotlin-lsp](https://github.com/Kotlin/kotlin-lsp) (`jetbrains.kotlin-server`) for Kotlin work,
with `android/` as its workspace root:

- Resolve definitions, references, implementations, hover types, and document or workspace
  symbols through the language server.
- Read its diagnostics and apply quick fixes after edits.
- Use it to format Kotlin and organize imports.

Wait for kotlin-lsp to finish importing the Gradle project before trusting its results. When
kotlin-lsp is unavailable, fall back to Gradle CLI diagnostics. Run `scripts/android.sh build` and
`scripts/android.sh test` (or `./gradlew assembleDebug` and `./gradlew test` from `android/`); they
remain the compile and test gates.

## Emulator and Devices

- Drive emulators through the T3 device tools when available: `device_list`, `device_open` (and the
  `agent-device` command it returns), `device_screenshot`, and `device_close`. Launch the app with
  `open dev.pukan.metroprague`.
- Use `scripts/android.sh install`, `adb`, or the `android` CLI only for builds, installs, logs,
  test runners, or AVD management; never for launching, tapping, or screenshots when T3 device
  tools are available. If T3 device tools are unavailable in the current harness, use the `android`
  CLI (see the `android-cli` skill).
- Emulators must run API 37.2. Use an existing virtual device instead of creating a new one.

## Coding Style & Naming Conventions

- Language: Kotlin with planned Jetpack Compose UI with Material 3 Expressive; prefer idiomatic
  Kotlin (expression-based code, nullable-safety, scoped functions when clear).
- Formatting: 4-space indent, trailing commas where Kotlin allows for cleaner diffs, and organized
  imports. Align with Android/Kotlin style defaults.
- Names: `PascalCase` for classes/objects, `camelCase` for functions/vars, `UPPER_SNAKE_CASE` for
  const vals. Resource files stick to `snake_case`.
- Packages stay under `dev.pukan.metroprague`; avoid creating parallel namespaces.
- Add dependencies through `gradle/libs.versions.toml` so versions remain centralized.
- UI approach: Compose-first. Do not introduce XML layouts, ViewBinding, Fragments, or
  `findViewById` unless explicitly requested.
- Composable naming: use `PascalCase` screen/component names (for example, `HomeScreen`,
  `TimetableCard`), with one top-level composable per file where practical.
- ViewModel naming: suffix with `ViewModel` and scope to a specific screen/feature.
- User-visible strings: keep in `res/values/strings.xml`; avoid hardcoded UI text in composables.

## Architecture & UI Patterns

- Use Navigation Compose with type-safe routes via `Kotlinx.serialization`. Define destinations as
  data object (for screens without arguments) or data class (for screens with arguments), entirely
  avoiding string-based routing.
- Use MVVM with unidirectional data flow: hoist state to ViewModel or higher-level composables, and
  pass events downward.
- For async/state: prefer Kotlin Coroutines + Flow, expose `StateFlow` from ViewModels, and collect
  with lifecycle-aware APIs in Compose.
- Use `Scaffold` + Material 3 Expressive components for screen structure when appropriate.
- Keep composables small and reusable; use `LazyColumn`/`LazyRow` with stable keys for dynamic
  lists.
- Use `Hilt` for Dependency Injection. Do not manually pass repository instances down the Composable
  tree; instead, inject them into ViewModels and scope them appropriately.

## Testing Guidelines

- Prefer small, deterministic tests. Place JVM tests alongside the code they cover in
  `app/src/test`, using the `*Test.kt` suffix.
- Instrumentation/UI tests go in `app/src/androidTest` using `AndroidJUnit4`; annotate slow or
  device-only cases clearly.
- When adding features, include at least one unit test and expand instrumentation coverage for
  user-facing flows.
- Compose UI tests should use `ui-test-junit4` semantics matchers and avoid sleep-based
  synchronization.
- Cover at least one happy path and one edge case when adding new logic.

## Configuration & Security Notes

- Do not commit secrets or API keys; keep them in `local.properties` or Gradle properties and
  reference via buildConfig or DI.
- Check compatibility with API 37.2 devices/emulators before merging; align new libraries with the
  version catalog to avoid drift.
- Keep AGP/Kotlin/JDK/API targets as currently configured unless explicitly requested to change
  them.
- Do not add new repositories; keep dependency resolution through existing `google()` and
  `mavenCentral()`.

## Accessibility & UX

- Provide meaningful `contentDescription` values for non-decorative icons/images.
- Respect minimum touch target sizing in composables.
- Prefer previews with representative fake data for new reusable UI components.

## Quality Gates

- From `android/`, ensure `./gradlew assembleDebug` succeeds for code changes.
- Keep lint warnings minimal and avoid introducing deprecated APIs.

## Wear OS

- Use the `wear-compose-m3` skill for watch screens and the `wear-widgets` skill for the widget.
- To add the widget on an emulator, swipe left from the watch face, long-press the widget, and press
  the plus button. The list hides widgets that are already added.
- The widget is drawn by the system, which supports only part of the Remote Compose API. Check every
  widget change on an emulator; previews and unit tests do not show what the host leaves out.

## Jetpack Compose Expert

When available in the current agent harness, use the `compose-expert` skill for Compose work.
