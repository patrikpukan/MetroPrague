# Localization — Android Plan

## Goal

Localize the Android app in Czech, Slovak, and German, with English as the default and fallback, and
make the Language row in Settings work.

## Spec rules

From `docs/product/features/settings.md` and the other feature specs:

1. No **Must match** rule changes. The Language row is described under **Platform-native**.
2. Formats fixed by **Must match** rules stay the same in every language: `M:SS` countdowns, the
   24-hour clock time, the `Next: 2 min` label without seconds, and `MAJOR.MINOR.PATCH (build)`.
3. Search folding and parsing stay on `Locale.ROOT`.

## Implementation

- Resources: `values-cs`, `values-sk`, and `values-de` next to the English `values`. Texts that must
  not be translated are marked `translatable="false"`.
- Counts use `<plurals>`. The Settings line with two counts joins two separate plurals; the loading
  progress is declined by the total.
- `generateLocaleConfig` with `res/resources.properties` lists the app in the system's App languages
  settings. `localeFilters` drops library translations into other languages, so a device that
  prefers, say, French and then Czech gets the whole app in Czech.
- `bundle.language.enableSplit = false`: Google Play otherwise installs only the device's languages,
  and an in-app switch to another one would find no strings.
- `AppLanguageRepository` wraps the framework `LocaleManager`. With `minSdk` 36, AppCompat's
  backport is not needed. The framework reports no change to the app when the resolved language stays
  the same, so `SettingsScreenRoute` reads the language again on every resume.
- For an unsupported language Android shows the English texts but keeps that language in the
  configuration. Each `strings.xml` names its own language in `resources_language`, and the Settings
  data card uses it for plurals, numbers, and the reload time.
- Bottom navigation labels and changelog notes move from Kotlin code to string resources.

## Adding a language

Add `values-<tag>/strings.xml` (with its own `resources_language`), the tag to `localeFilters`, an `AppLanguage` entry, and the
language's own name to `values/strings.xml` and `SettingsScreen`.

## Tests

- `AppLanguageTest`: region-qualified, unsupported, malformed, and multiple locales.
- `SettingsViewModelTest`: choosing a language and picking up a change made outside the app.
- `LocaleManagerAppLanguageRepositoryTest`: the real `LocaleManager` on a device.
- `SettingsLocalizationTest`: plural forms and dates per language, and the English fallback.
- `LanguageSwitchTest`: switches the real app from Settings and from outside while it is stopped.
- `HiltTestRunner` pins the app's language to English for the run, so tests that match English text
  do not depend on the device language.
