# Favorite station directions on Home

## Summary

Users can save individual directions from the station picker and see those station-direction pairs on Home.

## Must match

1. A favorite is identified by station ID, line, and terminus station ID; display names are resolved from the current station catalogue. (`android/core/src/main/java/dev/pukan/metroprague/domain/model/FavoriteKey.kt`, `android/app/src/main/java/dev/pukan/metroprague/ui/screens/home/HomeViewModel.kt`)
2. Favorites retain insertion order. Adding an existing key is a no-op; adding a new key appends it; removing or toggling removes only the matching key. (`android/core/src/main/java/dev/pukan/metroprague/data/favorites/DataStoreFavoritesRepository.kt`, `android/core/src/test/java/dev/pukan/metroprague/data/favorites/DataStoreFavoritesRepositoryTest.kt`)
3. Persisted favorites use the `favorites_v1` preference key and a version-1 JSON record. Missing, blank, or malformed data resolves to an empty list, and entries with an unknown line are skipped. (`android/core/src/main/java/dev/pukan/metroprague/data/favorites/DataStoreFavoritesRepository.kt`, `android/core/src/test/java/dev/pukan/metroprague/data/favorites/DataStoreFavoritesRepositoryTest.kt`)
4. Home shows each resolvable favorite's station, line, direction, next-departure display (with seconds under 60 minutes), and—when a second departure is available—a secondary following-departure label formatted without seconds (for example, `Next: 2 min`). A favorite that no longer resolves to a station and direction is omitted from display. (`android/app/src/main/java/dev/pukan/metroprague/ui/screens/home/HomeViewModel.kt`, `android/app/src/main/java/dev/pukan/metroprague/ui/screens/home/HomeScreen.kt`, `android/app/src/test/java/dev/pukan/metroprague/ui/screens/home/HomeViewModelTest.kt`)
5. Removing a favorite from Home removes it without a confirmation step. When there are no resolvable favorites, Home shows an empty state with an action to open Search. (`android/app/src/main/java/dev/pukan/metroprague/ui/screens/home/HomeScreen.kt`, `android/app/src/androidTest/java/dev/pukan/metroprague/ui/screens/home/HomeScreenTest.kt`)
6. The Home favorite action has an accessible remove label, and the picker action communicates whether it will add or remove the favorite. (`android/app/src/main/java/dev/pukan/metroprague/ui/screens/home/HomeScreen.kt`, `android/app/src/main/java/dev/pukan/metroprague/ui/screens/home/SwipeToRemoveCard.kt`, `android/app/src/main/java/dev/pukan/metroprague/ui/components/DirectionRow.kt`, `android/app/src/main/res/values/strings.xml`)

## Platform-native

Each platform may adapt the Home layout, card/list components, iconography, and navigation while preserving favorite identity, ordering, displayed values, empty-state action, and accessible remove/add meaning.

Android shows favorites as Material 3 Expressive cards with a large right-aligned countdown (`M:SS`) and a small `Next: X min` label below it on the right. Favorites are removed by swiping the card right past a mid-swipe tactile detent; the revealed background blends from a neutral surface to red in proportion to the swipe, reaching full red exactly at the detent, where haptic feedback, a filled delete badge, and a label appear, followed by a brief Undo snackbar that restores the item in its original position; screen-reader users get a custom `"Remove from favorites"` accessibility action.

iOS shows favorites in a `List` with the line badge, station, "To <destination>", the next-departure label as a live `M:SS` countdown refreshed every second, and, when a second departure exists on a fresh board, a smaller secondary `Next: X min` label without seconds. The row keeps the standard iOS layout (no large trailing countdown). Each row has a "Remove from favorites" button and a swipe action, neither confirmed. The empty state is a `ContentUnavailableView` whose **Search stations** button switches to the Search tab. As on Android, rows do not open departures. iOS stores favorites in `UserDefaults` under `favorites_v1` with the same version-1 JSON as Android.

## Android reference

- ViewModel: `android/app/src/main/java/dev/pukan/metroprague/ui/screens/home/HomeViewModel.kt`
- Repository: `android/core/src/main/java/dev/pukan/metroprague/data/favorites/DataStoreFavoritesRepository.kt`
- UI/model: `android/app/src/main/java/dev/pukan/metroprague/ui/screens/home/HomeScreen.kt`, `android/core/src/main/java/dev/pukan/metroprague/domain/model/FavoriteKey.kt`
- Tests: `android/app/src/test/java/dev/pukan/metroprague/ui/screens/home/HomeViewModelTest.kt`, `android/core/src/test/java/dev/pukan/metroprague/data/favorites/DataStoreFavoritesRepositoryTest.kt`, `android/app/src/androidTest/java/dev/pukan/metroprague/ui/screens/home/HomeScreenTest.kt`

## iOS reference

- Model: `ios/MetroPrague/Features/Home/HomeModel.swift`
- Store: `ios/MetroPrague/Data/FavoritesStore.swift`
- UI/model: `ios/MetroPrague/Features/Home/HomeView.swift`, `ios/MetroPrague/Shared/DirectionRow.swift`, `ios/MetroPrague/Domain/FavoriteKey.swift`, `ios/MetroPrague/Domain/FollowingDepartureDisplay.swift`
- Tests: `ios/MetroPragueTests/Features/Home/HomeModelTests.swift`, `ios/MetroPragueTests/Domain/FollowingDepartureDisplayTests.swift`, `ios/MetroPragueTests/Data/FavoritesStoreTests.swift`

## Open questions

None identified in the current implementation review.
