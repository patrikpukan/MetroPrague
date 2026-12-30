# Wear OS app and widget

## Summary

A watch app shows the favorites saved on the phone with their next departures. A widget shows one of
them, chosen on the watch. The feature belongs to the Android app; iOS has no counterpart yet.

## Must match

1. The phone owns the favorites. The watch shows the same list in the same order and never edits it.
   Unreadable or incomplete data keeps the list the watch already has, and the phone publishes an empty
   list only after it has read that there are no favorites.
   (`android/app/src/main/java/dev/pukan/metroprague/data/wear/WearFavoritesPublisher.kt`,
   `android/wear/src/main/java/dev/pukan/metroprague/wear/data/FavoritesSync.kt`)
2. Each favorite shows its line, station, direction, next departure, and, when there is one, the
   following departure, under the rules of [Favorites on Home](favorites-home.md): `M:SS` under 60
   minutes, and a following departure without seconds.
3. The watch loads departures itself through the proxy, only for favorite stations. It reloads when the
   app opens, every four minutes while the app is visible, and when the user taps a favorite. Request
   pacing and rate limits follow [Metro data sync](metro-data-sync.md).
   (`android/wear/src/main/java/dev/pukan/metroprague/wear/ui/FavoritesViewModel.kt`)
4. No departure is shown as current from a board that is five minutes old or older. The app and the
   widget show **Tap to refresh** instead.
5. The widget shows one favorite for all its instances: the one the user chose, or the first favorite
   when there is no choice or the chosen one was removed. The choice is stored on the watch as
   `widget_station_v1`, a version-1 favorites record with one entry.
   (`android/wear/src/main/java/dev/pukan/metroprague/wear/data/WidgetStationRepository.kt`)
6. The widget counts down and moves on to the next train without the app. It never polls in the
   background: it reloads when the user taps it after it expired and when the system asks for it with
   data older than a minute, unless the widget was redrawn or reloaded within the last minute: the system
   also asks after every redraw, so reloading then would become polling. A tap before it expires opens
   the app.
   (`android/wear/src/main/java/dev/pukan/metroprague/wear/widget/`)
7. Without favorites, the app and the widget say to add them on the phone.

## Platform-native

The app is one scrolling list of cards that ends with a **Widget station** button. That screen lists the
favorites as radio buttons; the system's widget editor can open it too. In ambient mode countdowns show
whole minutes.

The widget has a small and a large size, and the system chooses between them. Only the large one shows
the following departure. It is a Wear Widget, made for Wear OS 7; the app runs from Wear OS 6.

## Android reference

- Phone: `android/app/src/main/java/dev/pukan/metroprague/data/wear/WearFavoritesPublisher.kt`
- Shared: `android/core/src/main/java/dev/pukan/metroprague/data/favorites/FavoritesJson.kt`,
  `android/core/src/main/java/dev/pukan/metroprague/ui/model/DepartureDisplay.kt`
- Watch app: `android/wear/src/main/java/dev/pukan/metroprague/wear/ui/`
- Widget: `android/wear/src/main/java/dev/pukan/metroprague/wear/widget/`
- Tests: `android/wear/src/test/java/dev/pukan/metroprague/wear/widget/WidgetStateTest.kt`,
  `android/wear/src/test/java/dev/pukan/metroprague/wear/data/WidgetStationRepositoryTest.kt`,
  `android/wear/src/androidTest/java/dev/pukan/metroprague/wear/FavoritesSyncTest.kt`

## Open questions

- Sync between a real phone and watch has not been tested yet, only reading a published list on the
  watch.
- The widget has been checked only on the Wear OS 7.1 emulator. Whether watches
  with Wear OS 6 list it depends on their tile renderer (1.6 or newer), and has not been tested.
