# iOS Catch-Up Plan (Android changes since 2026-11-13)

## Goal

Bring iOS back to `done` for every feature in `docs/product/parity.md` by implementing the spec
changes Android shipped after iOS last gained features. When this plan is complete, iOS:

- shows live per-second `M:SS` countdowns, and on Home a secondary `Next: X min` label;
- matches station names without diacritics ("zlicin" finds "Zličín");
- has a favorite toggle on the station departures screen;
- reloads metro data automatically on app open and every five minutes while visible;
- refreshes only the favorite stations' boards when Home opens or the app returns to Home;
- marks all five features `done` for iOS in `docs/product/parity.md`.

## Baseline

| | Date | Commit |
| --- | --- | --- |
| Last iOS feature PR | 2026-11-13 | `a612e66` feat(ios): show favorite station directions on Home (#20) |
| Later iOS-only change | 2026-12-16 | `8385f9a` feat(ios): set app version to 1.0.0 (#26) — Settings already `done` |

Android and shared-doc PRs merged since the baseline:

| PR | Date | What changed | Shared spec rules affected |
| --- | --- | --- | --- |
| #22 `7ab7663` | 2026-12-13 | Home M3E app bar; live `M:SS` countdowns with 1 s ticks; Home cards with large countdown + `Next: X min`; swipe-right removal with haptics and Undo; favorite-only board refresh on Home start (15 s cooldown, shared lock); favorite star on departures screen; stable `tripId` keys | departures #3, #5; favorites-home #4, #6; metro-data-sync #1 |
| #23 `bf40e72` | 2026-12-15 | Automatic full reload on open (missing or ≥ 5 min old) and every 5 min while visible; swipe background blends to red; Expressive search bar, connected line-filter buttons, segmented station list, highlight of the open station, scroll-to-top on filter change; Settings data copy | metro-data-sync #1 and Platform-native; decision 2026-12-15 |
| #24 `eb99421` | 2026-12-16 | Three-part SemVer (docs) | settings #6 — iOS already done in #26 |
| #27 `e5b5b29` | 2026-12-16 | Diacritic-insensitive search (docs) | station-search #1; decision 2026-12-16 |
| #28 `a34de57` | 2026-12-16 | Diacritic-insensitive search (Android); Home-tab-from-Search navigation fix; wavy progress | station-search #1 |

Current iOS status in `parity.md`: station search, favorites on Home, station departures, and
metro data sync are `behind spec`; Settings is `done`.

## Gap Analysis

### Must match (required for `done`)

| # | Spec rule | iOS today | Change |
| --- | --- | --- | --- |
| G1 | station-departures #3: ≤ 0 s → "Now"; 1 s to < 60 min → `M:SS` refreshed every second; ≥ 60 min → `HH:mm` | `< 60 s` → "Now", `< 60 min` → `"N min"`, 15 s `TimelineView` (`Domain/DepartureDisplay.swift`, `Shared/DepartureDisplay+Label.swift`) | New `countdown(minutes:seconds:)` case, 1 s timelines on Home, Search picker, Departures |
| G2 | favorites-home #4: secondary following-departure label without seconds (`Next: 2 min`), only when a second departure exists and the board is neither stale nor unavailable | Not present (`Features/Home/HomeModel.swift`) | New `FollowingDepartureDisplay`, `FavoriteRowContent.following` |
| G3 | station-search #1: case- **and diacritic-**insensitive substring | `.caseInsensitive` only (`Features/Search/SearchModel.swift`) | Add `.diacriticInsensitive` |
| G4 | station-departures #5: favorite toggle on the screen with accessible add/remove label | Not present (`Features/Departures/StationDeparturesView.swift`) | Toolbar `FavoriteButton` |
| G5 | metro-data-sync #1a: automatic full reload when visible and data missing / ≥ 5 min old; every 5 min; failed or skipped attempt waits a full interval; none in background | Store never reloads on its own (`Data/MetroDataStore.swift`, `App/MetroPragueApp.swift`) | New auto-reload loop driven by `scenePhase` |
| G6 | metro-data-sync #1b: opening/resuming Home with favorites refreshes only those stations' boards, short cooldown, no full reload | Not present | New `MetroDataSource.refreshBoards`, `MetroDataStore.refreshFavorites` |
| G7 | Settings copy describes automatic reloads (Android `settings_data_description`) | "Data updates only when you reload it." (`Features/Settings/SettingsView.swift:45`) | Update string |

### Platform-native (optional; Android-only in the specs)

These are not required for `done`. Each is listed so the owner can choose which to adopt in iOS
style (see PR 6).

| Android change | Suggested iOS equivalent |
| --- | --- |
| Home card: large right-aligned countdown, small `Next:` under it | Trailing `VStack` in the Home row: `.title2.monospacedDigit()` countdown, `.caption` following label |
| Swipe-right removal with detent, haptics, red blend | Keep the system `.swipeActions` (already present); add `.sensoryFeedback(.impact, trigger:)` on removal |
| Undo snackbar restoring the original index | None: the owner decided iOS keeps immediate removal without Undo |
| "MetroPrague" top app bar on Home | iOS keeps the "Favorites" large title (system idiom) |
| Expressive search bar, connected line buttons, segmented list | Keep `.searchable` + chips (already decided in station-search Platform-native) |
| Highlight the station whose picker is open | `.listRowBackground` tint for `model.selectedStation` |
| Scroll to top when the line filter changes | `ScrollViewReader` / `.scrollPosition` keyed on `selectedLine` |
| Home shortcut opens a fresh Search (Android #28 bug fix) | Clear Search's `path` when Home's "Search stations" button switches tabs |
| Wavy progress on Home / Settings refresh | `ProgressView` in Home's toolbar while favorites refresh |

## Decisions

1. **Order: smallest and lowest-risk first.** Diacritics (G3), then the display rules (G1, G2),
   then the departures toggle (G4), then the two data-layer PRs (G5–G7). Each PR leaves `main`
   green and can flip at least part of a parity row.
2. **Display as a domain value, not a formatted string.** `DepartureDisplay` keeps being a pure,
   `nonisolated` enum; the countdown becomes `.countdown(minutes: Int, seconds: Int)` and the label
   stays in `Shared/DepartureDisplay+Label.swift` as `"\(minutes):\(twoDigits(seconds))"`. The
   `.inMinutes` case moves to the new `FollowingDepartureDisplay` (Home only), mirroring Android's
   split so the 60-second "Now" rule of the following label cannot leak into the main label.
3. **Per-second updates with `TimelineView`, aligned to whole seconds.** Replace
   `.periodic(from: .now, by: 15)` with one shared schedule anchored to a constant whole-second
   epoch, e.g. `extension TimelineSchedule where Self == PeriodicTimelineSchedule { static var
   everySecond: Self { .periodic(from: Date(timeIntervalSinceReferenceDate: 0), by: 1) } }` in
   `Shared/`. A constant past anchor never resets when `body` re-runs and never starts in the
   future, and every countdown on screen changes together on the `.000` second (Android aligns
   its ticker the same way). *SwiftUI note:*
   `TimelineView` only re-evaluates its content closure, so the cost is the `rows(at:)` /
   `content(at:)` call each second. Boards are already parsed in `LoadedSnapshot`, so that is a
   cheap filter, not a JSON parse. Keep the closure free of other work.
4. **VoiceOver reads countdowns as durations.** "25:21" can be read as a clock time. Add an
   `accessibilityLabel` that speaks the same value as minutes and seconds
   (`Duration.seconds(...).formatted(.units(allowed: [.minutes, .seconds], width: .wide))`). The
   text shown stays `M:SS`, so the Must-match "time text remains available as text" rule holds.
5. **Diacritics: Android's exact fold, in `Domain/StationNameMatching.swift`.** Decompose
   (NFD), drop every Unicode mark, lowercase without a locale, then compare substrings; a query
   that folds to nothing matches everything. Not `.diacriticInsensitive` (it also folds
   characters such as the "ﬂ" ligature, which Android keeps) and not `localizedStandardContains`
   (locale-dependent). Changed after the PR #29 review.
6. **Visibility = scene not in background.** Android runs while the activity is `STARTED`
   (visible). On iOS, `.inactive` is still visible (Control Center, app switcher), so the
   auto-reload loop runs while `scenePhase != .background` and is cancelled on `.background`.
   Drive it with `.task(id: scenePhase == .background)` on the root view in `MetroPragueApp`.
   *SwiftUI note:* `.task(id:)` cancels and restarts its work whenever `id` changes, which gives
   start/stop for free without storing a `Task`.
7. **The auto-reloader owns timing; the store owns the work.** A small
   `Data/MetroAutoReloader.swift` (`@Observable` not needed; a plain main-actor class) holds
   `lastAttempt: Date?` so it survives scene changes, and loops `while !Task.isCancelled`:
   `anchor = max(status.reloadedAt, lastAttempt)`; wait `anchor + 5 min - now` if positive;
   otherwise set `lastAttempt = now` **before** calling `metroData.reloadAndWait()`. It returns
   immediately when `status.canReload` is false (mock builds) and exits quietly on
   `CancellationError`. It receives `now: () -> Date` and
   `sleep: (Duration) async throws -> Void` so tests control time. The existing `TestClock` does
   **not** fit: its `sleep` advances time without suspending, which would spin this endless loop
   forever. Add a test-only `ManualSleeper` (`Date`-based) whose `sleep` suspends on a
   continuation until the test calls `advance(by:)`, and throws `CancellationError` when the task
   is cancelled.
8. **The reload still lives in `MetroDataStore`; waiting for it is cancellable.** Its
   `reloadTask` already survives callers leaving. But `await reloadTask.value` ignores
   cancellation of the waiting task, so backgrounding would leave the reloader stuck for the
   whole ~40 s download (and the Android "attempt cancelled by leaving the app" test would hang).
   `reloadAndWait()` therefore starts the reload if needed and waits with
   `withTaskCancellationHandler`, so a cancelled caller stops waiting at once **without**
   cancelling `reloadTask`; that matches Android's `job.join()`. If iOS suspends the app
   mid-download, the attempt fails or is cancelled; the previous snapshot is kept and the next
   attempt waits a full interval (rule 1, "failed or skipped"). The fire-and-forget `reload()`
   stays as it is for `SettingsView` and existing tests.
8a. **Test-host launches never go live.** Unit tests run inside `MetroPrague.app` (`TEST_HOST`),
   so once the app auto-reloads at launch, `scripts/ios.sh test` on a machine with
   `Config/Secrets.xcconfig` would download from Golemio for real. `MetroPragueApp.makeDataSource()`
   returns `MockMetroDataSource()` when
   `ProcessInfo.processInfo.environment["XCTestConfigurationFilePath"] != nil`.
8b. **Saved data loads once and everyone waits for it.** Today `loadSavedData()` sets
   `hasLoaded = true` before its off-main read finishes, so a second caller returns early with
   `data == nil`. Replace the flag with a stored `loadTask: Task<Void, Never>?` that every caller
   awaits. The auto-reloader and `refreshFavorites` both await it first, so on a cold launch with
   a fresh snapshot the favorite refresh is not skipped by mistake.
9. **Favorite refresh is a separate, small path in the data source.** Add to `MetroDataSource`:
   `func refreshBoards(stationIDs: [String], in data: LoadedSnapshot) async throws -> LoadedSnapshot?`,
   with a default `nil` implementation in a protocol extension so `MockMetroDataSource`,
   `FixedMetroDataSource`, and test fakes need no code. Station IDs are an ordered, deduplicated
   array in favorites order (a Swift `Set` iterates in a random order per launch, which would make
   the stop-on-429 behavior unpredictable). `GolemioMetroDataSource` fetches each station whose
   saved board is missing or whose age is **not** in `0..<15` seconds (so a board "from the
   future" after a clock change is refreshed too, as on Android), using catalogue platforms and
   falling back to `MetroPlatformFallbacks`; stops the loop on HTTP 401/403/429; keeps the old
   board for any other per-station failure; merges only newer boards, except that a saved board
   dated after the refresh started (the device's date was set back) is replaced too; recomputes
   `departureCount`; keeps `reloadedAt` unchanged (so the five-minute cadence is not reset); and
   writes the whole snapshot atomically. It builds the new `LoadedSnapshot` by copying the parsed
   boards and parsing only the refreshed ones, instead of re-parsing all 58. It returns `nil` when
   nothing changed. A refresh never sets the store's `error` or `phase`: failures are silent, as on
   Android. The protocol also has a synchronous preflight,
   `stationIDsDueForRefresh(_:in:) -> [String]` (deduplicated, in order, cooldown applied), which
   the store calls before starting so it knows whether any board is due.
10. **No favorite refresh without a saved snapshot.** iOS's `MetroSnapshot.catalogue` is
    non-optional, unlike Android's. With no snapshot, the auto-reloader starts a full reload
    immediately anyway, so the refresh is skipped. Record this in the metro-data-sync iOS
    paragraph.
11. **Mutual exclusion in the store, on the main actor.** `MetroDataStore` gets a
    `refreshTask`. `refreshFavorites(_:)` does nothing while `reloadTask` or `refreshTask` runs.
    `reload()` awaits an in-flight `refreshTask` before starting, so a manual or automatic reload
    is never dropped (Android drops it on `tryLock`; waiting is friendlier, and the refresh is
    one paced request per due favorite station). Both run on the main actor, so no extra lock is
    needed. Cancellation: a caller cancelled while `refreshFavorites` waits for the saved data
    skips the refresh; once the refresh task has started, it is owned by the store and runs to
    completion (its result is applied and `isRefreshingFavorites` clears) even if the caller is
    cancelled.
12. **Home triggers live in `RootTabView`.** `selectedTab` is private to `RootTabView`, and
    `TabView` keeps visited tabs alive, so a `scenePhase` handler inside `HomeView` would also fire
    while Settings or Search is showing. `RootTabView` calls
    `metroData.refreshFavorites(favorites.stationIDs)` when `selectedTab` changes to `.home` and
    when `scenePhase` becomes `.active` while `selectedTab == .home` (plus once on first
    appearance). The 15 s per-board cooldown in the source prevents bursts, and the store sets
    `isRefreshingFavorites` only once it knows at least one board is due, so quick tab switches
    don't flash a spinner.
13. **Departures toolbar star reuses `FavoriteButton`.** It moves from `Shared/DirectionRow.swift`
    into its own `Shared/FavoriteButton.swift` (one primary view per file) and is placed with
    `.toolbar { ToolbarItem(placement: .topBarTrailing) { ... } }`. The 44×44 frame and
    `.imageScale(.large)` move out of `FavoriteButton` into `DirectionRow`'s accessory, so the
    toolbar star keeps the system's iOS 26 toolbar sizing. `SearchContent` passes `favorites` into
    `StationDeparturesView(route:metroData:favorites:)`, as it already does with `metroData`. The
    environment can't be used here because the model is created in `init`. The model exposes
    `isFavorite` and `toggleFavorite()`.

## Tasks (one PR each)

Every PR: follow `ios/AGENTS.md`; load `xcode-integration:swiftui-specialist` before SwiftUI
work; run `scripts/ios.sh build`, `scripts/ios.sh test`, `scripts/ios.sh lint`; update
`Resources/Localizable.xcstrings`, the affected spec's iOS paragraph, and the iOS column in
`docs/product/parity.md`. Screen PRs also run the three accessibility specialist skills.

### PR 1 — `feat(ios): match station names without diacritics` (G3)

- `Domain/StationNameMatching.swift` (Decision 5); `Features/Search/SearchModel.swift` uses it in
  `filteredStations`.
- Tests (`MetroPragueTests/Features/Search/SearchModelTests.swift`, mirror
  `StationNameMatchingTest.kt` and the new cases in `SearchViewModelTest.kt`): parameterized
  `"zlicin"`, `"ZLICIN"`, `"Zličín"`, `"nadrazi hol"` find their stations; `"zlx"` finds none;
  a query with diacritics finds a name typed without (`"Háje"` vs `"haje"`). Update the existing
  `noMatch` test (`SearchModelTests.swift:46`), which currently asserts that `"mustek"` finds
  nothing; it must now find Můstek.
- Parity: **station search → `done`** (its only open rule was diacritics; the countdown in the
  picker arrives with PR 2 via the shared display and is a departures/favorites rule).

### PR 2 — `feat(ios): show live M:SS countdowns and the following departure on Home` (G1, G2)

- `Domain/DepartureDisplay.swift`: replace `.inMinutes(Int)` with
  `.countdown(minutes: Int, seconds: Int)`; `seconds <= 0` → `.now`;
  `< 3600` → countdown; otherwise `.atTime`. Keep the floor-to-whole-seconds behavior.
- New `Domain/FollowingDepartureDisplay.swift`: `.cancelled`, `.atStation`, `.now` (< 60 s),
  `.inMinutes(Int)`, `.atTime(hour:minute:)`, with `make(for:now:timeZone:)` mirroring
  Android's `toFollowingDisplay`.
- `Shared/DepartureDisplay+Label.swift`: countdown label `"\(m):\(ss)"` and a spoken
  `accessibilityLabel` (Decision 4); add a `label` for `FollowingDepartureDisplay` and the string
  `"Next: \(label)"`.
- `Features/Home/HomeModel.swift`: `FavoriteRowContent.following: FollowingDepartureDisplay?`
  from the second matching departure, `nil` when stale or unavailable.
- Views: `HomeView`, `DirectionPickerSheet`, `StationDeparturesView` switch to
  `TimelineView(.everySecond)` (Decision 3). `DirectionRow` gains
  `following: FollowingDepartureDisplay? = nil`, shown in a secondary style, so Home reuses the
  row; optionally adopt the trailing large countdown from the Platform-native table here. The
  spoken countdown label applies wherever a countdown is shown (all three views); other displays
  keep their normal text. Update `StationDeparturesView`'s doc comment ("refresh every second").
- Update every `#Preview` that used `.inMinutes`.
- Tests: `DepartureDisplayTests` (mirror `DepartureDisplayTest.kt`: 0 s → Now, 1 s → `0:01`,
  45 s → `0:45`, 59:59 → `59:59`, 3600 s → `HH:mm`, cancelled and at-stop win, past → Now);
  new `FollowingDepartureDisplayTests`; `HomeModelTests` (following present, absent with one
  departure, absent when stale/unavailable — mirror `HomeViewModelTest.kt`);
  `StationDeparturesModelTests` for countdown rows. Existing `.inMinutes` assertions to update:
  `DepartureDisplayTests.swift:44-46, 65, 70`, `HomeModelTests.swift:70`,
  `StationDeparturesModelTests.swift:62`, `SearchModelTests.swift:117`.
- Parity: **favorites on Home → `done`**. Station departures stays `behind spec` until PR 3.

### PR 3 — `feat(ios): add a favorite toggle to station departures` (G4)

- Move `FavoriteButton` to `Shared/FavoriteButton.swift` (Decision 13).
- `Features/Departures/StationDeparturesModel.swift`: take `FavoritesStore`; add
  `isFavorite` and `toggleFavorite()` (no-op when `direction` is `nil`).
- `StationDeparturesView`: toolbar star, labeled "Add to favorites" / "Remove from favorites",
  `.isSelected` trait when favorited; hidden or disabled when the direction no longer exists.
  Give departure rows `.animation(.default, value: content.rows.map(\.id))` so rows that depart
  slide out.
- `StationDeparturesModel.content(at:)`: deduplicate matching departures by `tripID` (keep the
  first) before `.prefix(maximumRows)`, as Android's `.distinctBy { it.tripId }` does, so
  `ForEach` and the animation never see duplicate ids.
- `SearchContent` passes `favorites` into `StationDeparturesView` (Decision 13); previews updated.
- Tests: `StationDeparturesModelTests` toggle adds then removes the exact key, no-op for an
  unknown direction, duplicate `tripID`s shown once (mirror `StationDeparturesViewModelTest.kt`).
- Parity: **station departures → `done`**.

### PR 4 — `feat(ios): reload metro data automatically while the app is visible` (G5, G7)

- New `Data/MetroAutoReloader.swift` (Decision 7) with an injected clock and sleep; a
  `reloadInterval` of 5 minutes, documented as matching board freshness.
- `MetroDataStore`: add `reloadAndWait() async` with a cancellable wait (Decision 8); keep
  `reload()` unchanged for `SettingsView`. Replace `hasLoaded` with `loadTask` (Decision 8b). The
  reloader reads `status.reloadedAt` and `status.canReload`, which already exist.
- `App/MetroPragueApp.swift`: add an explicit `init()` that creates the store and the reloader
  (a stored property's initializer can't reference another one) and assigns `_metroData` and
  `_reloader`; read `@Environment(\.scenePhase)`; run
  `.task(id: scenePhase == .background) { guard visible; await loadSavedData(); await reloader.run() }`
  (Decision 6); use mocks under the test host (Decision 8a). Remove the "nothing is requested at
  launch" comment.
- `Features/Settings/SettingsView.swift`: copy "Stations and departures are saved on this device
  and reload automatically every 5 minutes while the app is open. Departure snapshots expire
  after 5 minutes."
- Tests: new `MetroAutoReloaderTests`, mirroring `MetroDataAutoReloaderTest.kt` — immediate
  reload without data; immediate reload with data ≥ 5 min old; waits until fresh data reaches
  5 min; five-minute cadence; full-interval wait after a failure; full-interval wait after an
  attempt whose loop was cancelled; returns at once when the source cannot reload.
  Use a fake `MetroDataSource` (see `FixedMetroDataSource`) and the suspending `ManualSleeper`
  (Decision 7), with no real sleeps. Add `MetroDataStoreTests` for `loadTask` (a second
  `loadSavedData()` caller waits for the first) and for `reloadAndWait()` returning on caller
  cancellation while the reload keeps running.
- Docs: `docs/api/golemio.md` — add a separate iOS setup bullet (or broaden the
  "Local development setup (Android)" heading) instead of appending to the Android step 3;
  metro-data-sync iOS paragraph — describe scene-phase visibility.
- Parity: metro data sync stays `behind spec` until PR 5.

### PR 5 — `feat(ios): refresh favorite stations when Home opens` (G6)

- `Data/MetroDataSource.swift`: add `refreshBoards(stationIDs:in:)` with a default `nil`
  implementation (Decision 9); implement it in `GolemioMetroDataSource` (`@concurrent`, paced by
  the existing `GolemioHTTPClient`).
- `Data/Network/MetroPlatformFallbacks.swift`: add `stopIDs(for stationID:) -> [String]` if not
  already exposed.
- `Data/MetroDataStore.swift`: `refreshTask`, `refreshFavorites(_ stationIDs: [String])` (awaits
  `loadTask` first), `isRefreshingFavorites` for a toolbar `ProgressView`; `reload()` waits for a
  running refresh (Decision 11); skipped without a snapshot (Decision 10); never touches
  `error`/`phase`.
- `FavoritesStore`: `stationIDs: [String]` convenience (favorites order, deduplicated).
- `Navigation/RootTabView.swift`: triggers from Decision 12. `HomeView`: optional toolbar progress.
- Tests:
  - `MetroDataStoreTests`: refresh skipped while a reload runs; reload waits for a refresh; no
    refresh without data; a refresh started before saved data finished loading still runs once
    it has loaded (cold-launch case); a failed refresh leaves `error` and `phase` untouched; mock
    source never refreshes.
  - New `GolemioMetroDataSourceRefreshTests` with `FakeTransport` and `Fixtures` (mirror the
    #22 additions to `GolemioMetroDataRepositoryTest.kt`): only stale-by-cooldown stations are
    requested (including a board dated in the future); stations requested in favorites order;
    fallback stop IDs used when the catalogue lacks a platform; 429 stops the loop and
    keeps old boards; a parse failure keeps that station's old board; `reloadedAt` unchanged;
    `departureCount` recomputed; file written once.
- Parity: **metro data sync → `done`**. Update the parity summary line ("iOS caught up with
  Android on <date>").

### PR 6 (optional) — `feat(ios): Home and Search polish from Android` (Platform-native)

Pick from the Platform-native table. Recommended subset, each small and idiomatic:

1. Home rows: trailing large monospaced countdown with the `Next:` label under it.
2. Haptic on removal (`.sensoryFeedback`). No Undo: the owner decided (2026-12-16) that iOS keeps
   immediate removal without an Undo overlay.
3. Search: scroll to top when `selectedLine` changes; highlight the station whose picker is open.
4. Opening Search from Home's empty state clears the Search stack (lift `path` into
   `RootTabView` or pass a reset token).

Not a Must-match change, so parity is unaffected; document the adopted items in each spec's iOS
paragraph.

## Verification

- Per PR: `scripts/ios.sh build`, `test`, `lint` (CI treats warnings as errors).
- PR 2, 3, 5: run on a simulator through the T3 device tools and screenshot Home, the direction
  picker, and departures with a live key (Debug + `Config/Secrets.xcconfig`) and with mocks.
- PR 4: with a live key, open the app with a snapshot older than 5 minutes and confirm a reload
  starts; background for > 5 minutes and confirm no requests in `scripts/ios.sh logs`.
- Final: every row in `docs/product/parity.md` reads `done` for iOS.

## Out of Scope

- Android's Material 3 Expressive components, wavy progress, and the Home top app bar title —
  Android-native per the specs.
- Background refresh (decision 2026-12-15: background polling stays off).
- A version bump or `ios-v1.1.0` tag; do it in a release PR after PR 5, with a changelog entry.
