# Android App

The Metro Prague Android app helps people find Prague public transport departures through a
modern, accessible interface. This document covers Android development and setup.

## Technology

- Kotlin
- Jetpack Compose
- Material 3 Expressive
- Navigation Compose with type-safe, serializable routes
- Kotlin Coroutines and Flow for asynchronous state
- MVVM with unidirectional data flow
- Hilt for dependency injection (planned)
- Gradle Kotlin DSL and a centralized version catalog

The project currently compiles against Android API 37, targets API 36, and has a minimum supported
SDK of API 36. App code targets Java 17; building it requires JDK 21, which the Gradle daemon is
pinned to.

## Architecture

The application is designed around a Compose-first MVVM architecture:

- Composables render immutable UI state and send user events upward.
- Screen-specific ViewModels expose lifecycle-aware `StateFlow` state.
- Repositories encapsulate transport data, caching, and remote API access.
- Hilt provides repositories and other dependencies to ViewModels.
- Navigation destinations use Kotlin serialization instead of string routes.

User-facing text belongs in Android string resources, and dynamic lists should use lazy Compose
components with stable keys.

## Project Structure

```text
android/
├── app/                   # Phone app
├── wear/                  # Wear OS app and widget
├── core/                  # Data, domain models, and formatting used by both apps
├── gradle/
│   └── libs.versions.toml # Dependency and plugin versions
├── build.gradle.kts
└── settings.gradle.kts
```

Each module has `src/main` for code and resources and `src/test` for JVM unit tests. `app` and `wear`
also have instrumentation tests in `src/androidTest`.

Both apps use the application ID `dev.pukan.metroprague`, which Google Play and the Wear OS Data Layer
require. Their signing key must match too.

## Getting Started

### Requirements

- A recent Android Studio release
- Android SDK 36
- JDK 21 (runs Gradle; the app itself targets Java 17)
- An API 36 emulator or physical device for instrumentation tests

Open the `android/` directory in Android Studio. Allow Gradle to sync, then run the `app`
configuration on an API 36 device or emulator. Store local SDK settings in
the gitignored `android/local.properties` file. No API key is needed.

## Command-Line Tasks

Run Gradle commands from `android/`. From the repository root, prefix each command with
`cd android &&`.

```bash
./gradlew assembleDebug
```

Builds the phone and watch debug APKs.

```bash
./gradlew test
```

Runs JVM unit tests.

```bash
./gradlew :app:connectedAndroidTest
```

Runs instrumentation and Compose UI tests on a connected device or emulator.

```bash
./gradlew clean
```

Removes generated build output.

## Release Signing

Google Play accepts only signed bundles. Google keeps the key that signs the installed app (Play App
Signing); this project needs only an upload key. Create it once, from the repository root:

```bash
scripts/android.sh create-upload-key
```

It asks for a password, creates `~/.android/metroprague-upload.jks`, and writes its location and
password to the gitignored `android/keystore.properties`. Back up the key and the password. If you lose
them, the Play Console account owner can request an upload key reset.

```bash
scripts/android.sh bundle
```

Builds `app/build/outputs/bundle/release/app-release.aab` for phones and
`wear/build/outputs/bundle/release/wear-release.aab` for watches, and checks that both are signed.
Increase each `versionCode` before an upload; Google Play rejects a number it has seen before. The two
apps share one Play listing, so watch version codes start at 1000001 to stay apart from phone ones. Without
`keystore.properties`, for example in CI, release builds still work but are unsigned.

## Wear OS App

The watch app shows the favorites saved on the phone and their next departures. Its widget shows one of
them; choose which under **Widget station** at the end of the list. The widget is made for Wear OS 7. The
rules are in [the Wear OS spec](../docs/product/features/wear-os.md).

From the repository root, `scripts/android.sh install-wear` installs it on a watch or a Wear OS
emulator. Favorites arrive only from a paired phone that runs the phone app, signed with the same key.

## Languages

The app is available in English (`res/values`, the default), Czech, Slovak, and German. Users choose
the language in the app's Settings or in the system's App languages settings. Add every new
user-facing string to all four `strings.xml` files; lint reports missing translations. To add a
language, see [the localization plan](../docs/ai/plans/localization-android-plan.md).

## Testing and Quality

New features should include deterministic unit tests covering at least one happy path and one edge
case. User-facing flows should also receive Compose UI test coverage using semantics matchers and
synchronization APIs rather than fixed delays.

Before merging a code change, `./gradlew assembleDebug` should succeed and the change should avoid
introducing deprecated APIs or new lint warnings.

## Data and Privacy

Golemio is the timetable and real-time data provider. All builds, including release, load it through
the caching proxy in [`../backend/`](../backend/README.md), which holds the API key; the app contains
no key. The app downloads the full A/B/C catalogue and departure snapshots when it opens with missing
or old data and every five minutes while visible. **Settings → Metro data → Reload data** starts a
reload manually. A failed or cancelled reload preserves the previous dataset and your favorites.
Instrumentation tests use mock data. The full rules are in
[the metro data sync spec](../docs/product/features/metro-data-sync.md), and API findings are in
[the Golemio API reference](../docs/api/golemio.md).
