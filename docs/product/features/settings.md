# Settings

## Summary

Settings exposes the persisted appearance choice and informational About rows.

## Must match

1. Theme choices are System, Light, and Dark. System follows the current system appearance; Light and Dark force their respective appearance. (`android/app/src/main/java/dev/pukan/metroprague/domain/model/ThemePreference.kt`, `android/app/src/main/java/dev/pukan/metroprague/ui/theme/Theme.kt`, `android/app/src/test/java/dev/pukan/metroprague/ui/theme/ThemeResolutionTest.kt`)
2. The theme choice persists under `theme_preference`; a missing or unrecognized stored value resolves to System. (`android/app/src/main/java/dev/pukan/metroprague/data/preferences/DataStoreUserPreferencesRepository.kt`, `android/app/src/main/java/dev/pukan/metroprague/domain/model/ThemePreference.kt`, `android/app/src/test/java/dev/pukan/metroprague/data/preferences/DataStoreUserPreferencesRepositoryTest.kt`)
3. Choosing a theme closes the selection dialog and updates the value observed by the app. (`android/app/src/main/java/dev/pukan/metroprague/ui/screens/settings/SettingsViewModel.kt`, `android/app/src/main/java/dev/pukan/metroprague/ui/theme/AppThemeViewModel.kt`, `android/app/src/test/java/dev/pukan/metroprague/ui/screens/settings/SettingsViewModelTest.kt`)
4. About contains a Changelog row that opens the embedded release notes and an informational App version row that is not clickable. (`android/app/src/main/java/dev/pukan/metroprague/ui/screens/settings/SettingsScreen.kt`, `android/app/src/main/java/dev/pukan/metroprague/ui/screens/settings/SettingsUiState.kt`, `android/app/src/androidTest/java/dev/pukan/metroprague/ui/screens/settings/SettingsScreenTest.kt`)
5. Interactive About controls expose their click actions, while the version row exposes no click action. (`android/app/src/main/java/dev/pukan/metroprague/ui/screens/settings/SettingsComponents.kt`, `android/app/src/androidTest/java/dev/pukan/metroprague/ui/screens/settings/SettingsScreenTest.kt`)
6. The App version row shows `MAJOR.MINOR.PATCH (build)`, such as `1.0.0 (1)`. The version uses all three Semantic Versioning parts and matches the platform's release tag (`android-vX.Y.Z`, `ios-vX.Y.Z`); the build number is the platform's own (Android `versionCode`, iOS `CFBundleVersion`). Changelog headings use the same three-part version. (`android/app/build.gradle.kts`, `android/app/src/main/java/dev/pukan/metroprague/ui/screens/settings/SettingsUiState.kt`, `ios/MetroPrague.xcodeproj/project.xcproj`, `ios/MetroPrague/Features/Settings/AppVersion.swift`, `ios/MetroPrague/Features/Settings/ChangelogView.swift`)

## Platform-native

Each platform may adapt the settings navigation, selection control, dialog or sheet, About row presentation, typography, and motion. The theme choices, persistence behavior, release-note access, and noninteractive version semantics stay aligned.

iOS uses a `Form`: the theme is a navigation-link `Picker` that returns to Settings on a choice, Changelog is a pushed list, and App version is a non-interactive `LabeledContent`. iOS has no Language row and is not localized yet: its texts are English only. Once it is, iOS offers per-app language in the system Settings app. The iOS 1.0.0 changelog therefore lists "Theme preferences." instead of "Theme and language preferences."

Android is localized in English (the default and fallback), Czech, Slovak, and German. English texts quoted in the feature specs are the source strings; a localized platform shows their translation. Station names, line letters, the app name, and "Golemio" are never translated, and fixed formats such as `M:SS` stay the same in every language.

Android's Language row offers System default, English, Čeština, Slovenčina, and Deutsch, each language named in its own language. The choice is Android's per-app language, also found in the system's App languages settings. The platform stores it and the app keeps no copy, so a change made in either place shows in both, and the row is read again whenever Settings resumes. Region variants count as their language (`de-AT` shows as Deutsch); without a supported app language the row shows System default. The last reload time follows the app language and the device's 12/24-hour setting.

## Android reference

- ViewModel: `android/app/src/main/java/dev/pukan/metroprague/ui/screens/settings/SettingsViewModel.kt`, `android/app/src/main/java/dev/pukan/metroprague/ui/theme/AppThemeViewModel.kt`
- Repository: `android/app/src/main/java/dev/pukan/metroprague/data/preferences/DataStoreUserPreferencesRepository.kt`
- Language: `android/app/src/main/java/dev/pukan/metroprague/domain/model/AppLanguage.kt`, `android/app/src/main/java/dev/pukan/metroprague/data/preferences/AppLanguageRepository.kt`, `LocaleManagerAppLanguageRepository.kt`, `android/app/src/main/res/values*/strings.xml`
- UI/model: `android/app/src/main/java/dev/pukan/metroprague/ui/screens/settings/SettingsScreen.kt`, `SettingsComponents.kt`, `SettingsUiState.kt`, `android/app/src/main/java/dev/pukan/metroprague/domain/model/ThemePreference.kt`
- Tests: `android/app/src/test/java/dev/pukan/metroprague/domain/model/AppLanguageTest.kt`, `android/app/src/androidTest/java/dev/pukan/metroprague/data/preferences/LocaleManagerAppLanguageRepositoryTest.kt`, `android/app/src/androidTest/java/dev/pukan/metroprague/ui/screens/settings/SettingsLocalizationTest.kt`, `LanguageSwitchTest.kt`, `android/app/src/test/java/dev/pukan/metroprague/ui/screens/settings/SettingsViewModelTest.kt`, `android/app/src/test/java/dev/pukan/metroprague/data/preferences/DataStoreUserPreferencesRepositoryTest.kt`, `android/app/src/test/java/dev/pukan/metroprague/ui/theme/ThemeResolutionTest.kt`, `android/app/src/androidTest/java/dev/pukan/metroprague/ui/screens/settings/SettingsScreenTest.kt`

## iOS reference

- Screen: `ios/MetroPrague/Features/Settings/SettingsView.swift`, `ChangelogView.swift`, `AppVersion.swift`, `MetroDataStatus+Text.swift`
- Store: `ios/MetroPrague/Data/AppSettings.swift`, applied with `.preferredColorScheme` in `ios/MetroPrague/App/MetroPragueApp.swift`
- Model: `ios/MetroPrague/Domain/ThemePreference.swift`
- Tests: `ios/MetroPragueTests/Data/AppSettingsTests.swift`, `ios/MetroPragueTests/Domain/ThemePreferenceTests.swift`, `ios/MetroPragueTests/Features/Settings/`

## Open questions

None identified in the current implementation review.
