# Platform parity

Status describes each platform independently: `not started`, `in progress`, `done`, `behind spec`, or `n/a`. A platform may ship on its own schedule.

iOS project scaffold (Xcode project, tab shell, CI) landed on 2026-11-13. iOS reached feature parity with Android on 2026-11-13 (data layer, Settings, search and direction picker, station departures, and favorites on Home). iOS caught up with Android on 2026-12-16 (live countdowns, diacritic-insensitive search, the departures favorite toggle, automatic reloads, and favorite-station refresh on Home).

Android was localized in Czech, Slovak, and German on 2026-12-24. iOS is English only.

Last reviewed: 2026-12-27

| Feature | Android | iOS | Last reviewed |
| --- | --- | --- | --- |
| [Station search and direction picker](features/station-search.md) | done | done | 2026-12-16 |
| [Favorite station directions on Home](features/favorites-home.md) | done | done | 2026-12-16 |
| [Station departures](features/station-departures.md) | done | done | 2026-12-16 |
| [Settings](features/settings.md) | done | done | 2026-12-24 |
| [Metro data sync](features/metro-data-sync.md) | done | done | 2026-12-16 |
| [Czech, Slovak, and German localization](features/settings.md#platform-native) | done | not started | 2026-12-24 |
| [Wear OS app and widget](features/wear-os.md) | in progress | n/a | 2026-12-27 |
