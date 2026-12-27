# Station departures

## Summary

Show the upcoming departures for a selected station and travel direction.

## Must match

1. A direction is selected by station, line, and terminus station ID. Only departures assigned to that line and direction are shown, in ascending effective departure time; predicted time is used when present, otherwise scheduled time. (`android/app/src/main/java/dev/pukan/metroprague/ui/screens/departures/StationDeparturesViewModel.kt`, `android/core/src/main/java/dev/pukan/metroprague/domain/model/Departure.kt`, `android/core/src/main/java/dev/pukan/metroprague/data/golemio/GolemioDepartureBoardParser.kt`, `android/app/src/test/java/dev/pukan/metroprague/ui/screens/departures/StationDeparturesViewModelTest.kt`)
2. A trip appears at most once: of matching departures that share a trip ID, the first in effective-time order is kept, and the list is then cut to at most five departures. (`android/app/src/main/java/dev/pukan/metroprague/ui/screens/departures/StationDeparturesViewModel.kt`, `android/app/src/test/java/dev/pukan/metroprague/ui/screens/departures/StationDeparturesViewModelTest.kt`)
3. A canceled departure displays “Cancelled”; one marked at-stop displays “At station”; otherwise an effective time at or below 0 seconds displays “Now”, 1 second up to under 60 minutes displays exact minutes and zero-padded seconds as `M:SS` (for example, `25:21` or `0:45`) refreshed every second, and 60 minutes or more displays local hour and minute. (`android/core/src/main/java/dev/pukan/metroprague/ui/model/DepartureDisplay.kt`, `android/core/src/test/java/dev/pukan/metroprague/ui/model/DepartureDisplayTest.kt`)
4. Past departures are omitted, except departures marked at-stop while their snapshot is fresh. An expired board displays the stale state; an unavailable board and an empty matching list use their respective unavailable and no-service states. (`android/core/src/main/java/dev/pukan/metroprague/data/repository/GolemioDepartureRepository.kt`, `android/app/src/main/java/dev/pukan/metroprague/ui/screens/departures/StationDeparturesViewModel.kt`, `android/core/src/test/java/dev/pukan/metroprague/data/repository/GolemioDepartureRepositoryTest.kt`)
5. The back action returns to the prior screen, departure-time text remains available as text alongside the destination, and a favorite toggle action on the screen lets the user add or remove the current station-direction pair with an accessible add/remove label. (`android/app/src/main/java/dev/pukan/metroprague/ui/screens/departures/StationDeparturesScreen.kt`, `android/app/src/main/java/dev/pukan/metroprague/ui/screens/departures/StationDeparturesViewModel.kt`, `android/app/src/androidTest/java/dev/pukan/metroprague/ui/screens/departures/StationDeparturesScreenTest.kt`)

## Platform-native

Each platform may adapt the screen structure, navigation affordance, row/card presentation, typography, and motion. Preserve the selected direction, departure ordering and cutoff rules, time labels, and distinct empty/stale/unavailable states.

iOS shows the departures in a `List` pushed onto the Search tab's `NavigationStack`, with the station name as the inline title, the line badge and "To <terminus>" as the section header, and the system back button. The stale, unavailable, and no-service states use `ContentUnavailableView` with distinct symbols; the stale state adds that snapshots expire after five minutes. Countdowns show `M:SS` and refresh every second through a `TimelineView` whose schedule is anchored to whole seconds, so every countdown on screen changes together. VoiceOver reads a countdown as a duration (for example "25 minutes, 21 seconds") so it is not mistaken for a clock time; the visible text stays `M:SS`. A star in the trailing toolbar adds or removes the station direction as a favorite; VoiceOver reads it as "Add to favorites" or "Remove from favorites" and marks it selected when the direction is a favorite. The star is hidden when the station or direction no longer exists. Rows that depart slide out with the default animation.

## Android reference

- ViewModel: `android/app/src/main/java/dev/pukan/metroprague/ui/screens/departures/StationDeparturesViewModel.kt`
- Repository: `android/core/src/main/java/dev/pukan/metroprague/data/repository/GolemioDepartureRepository.kt`
- Formatting/model: `android/core/src/main/java/dev/pukan/metroprague/ui/model/DepartureDisplay.kt`, `android/core/src/main/java/dev/pukan/metroprague/domain/model/Departure.kt`
- Tests: `android/app/src/test/java/dev/pukan/metroprague/ui/screens/departures/StationDeparturesViewModelTest.kt`, `android/core/src/test/java/dev/pukan/metroprague/data/repository/GolemioDepartureRepositoryTest.kt`, `android/core/src/test/java/dev/pukan/metroprague/ui/model/DepartureDisplayTest.kt`, `android/app/src/androidTest/java/dev/pukan/metroprague/ui/screens/departures/StationDeparturesScreenTest.kt`

## iOS reference

- Model: `ios/MetroPrague/Features/Departures/StationDeparturesModel.swift`
- UI/route: `ios/MetroPrague/Features/Departures/StationDeparturesView.swift`, `DepartureRoute.swift`, `ios/MetroPrague/Shared/FavoriteButton.swift`
- Formatting/model: `ios/MetroPrague/Domain/DepartureDisplay.swift`, `ios/MetroPrague/Shared/DepartureDisplay+Label.swift`, `ios/MetroPrague/Shared/TimelineSchedule+EverySecond.swift`, `ios/MetroPrague/Domain/DepartureBoard.swift`
- Tests: `ios/MetroPragueTests/Features/Departures/StationDeparturesModelTests.swift`, `ios/MetroPragueTests/Domain/DepartureDisplayTests.swift`, `ios/MetroPragueTests/Domain/DepartureBoardTests.swift`

## Open questions

None identified in the current implementation review.
