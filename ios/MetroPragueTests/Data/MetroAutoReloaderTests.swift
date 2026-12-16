import Foundation
import Testing

@testable import MetroPrague

@Suite("MetroAutoReloader", .timeLimit(.minutes(1)))
struct MetroAutoReloaderTests {
    private let start = Date(timeIntervalSince1970: 1_800_000_000)
    private let interval = MetroAutoReloader.reloadInterval
    private let sleeper: ManualSleeper

    init() {
        sleeper = ManualSleeper(now: start)
    }

    private func source(
        canReload: Bool = true, savedReloadedAt: Date? = nil,
        outcome: FakeMetroDataSource.Outcome = .succeed
    ) -> FakeMetroDataSource {
        let sleeper = sleeper
        return FakeMetroDataSource(
            canReload: canReload, savedReloadedAt: savedReloadedAt, outcome: outcome,
            now: { sleeper.now })
    }

    private func reloader(for store: MetroDataStore) -> MetroAutoReloader {
        let sleeper = sleeper
        return MetroAutoReloader(
            metroData: store, now: { sleeper.now }, monotonicNow: { sleeper.monotonicNow },
            sleep: { try await sleeper.sleep($0) })
    }

    /// Starts `run()` in a task and waits until it sleeps.
    private func startRunning(_ reloader: MetroAutoReloader) async -> Task<Void, Never> {
        let task = Task { await reloader.run() }
        await sleeper.waitForSleepers()
        return task
    }

    /// Moves time forward and waits until the loop sleeps again.
    private func advance(by seconds: TimeInterval) async {
        sleeper.advance(by: seconds)
        await sleeper.waitForSleepers()
    }

    @Test("Without saved data it reloads at once and then every five minutes")
    func cadence() async {
        let source = source()
        let task = await startRunning(reloader(for: MetroDataStore(source: source)))
        #expect(source.reloadTimes == [start])

        await advance(by: interval - 1)
        #expect(source.reloadTimes == [start])

        await advance(by: 1)
        await advance(by: interval)
        #expect(
            source.reloadTimes == [
                start, start.addingTimeInterval(interval), start.addingTimeInterval(2 * interval),
            ])
        task.cancel()
        await task.value
    }

    @Test("Saved data at least five minutes old reloads at once")
    func oldDataReloads() async {
        let source = source(savedReloadedAt: start.addingTimeInterval(-interval))
        let store = MetroDataStore(source: source)
        await store.loadSavedData()

        let task = await startRunning(reloader(for: store))
        #expect(source.reloadTimes == [start])
        task.cancel()
        await task.value
    }

    @Test("Fresh saved data waits until it is five minutes old")
    func freshDataWaits() async {
        let savedTwoMinutesAgo = start.addingTimeInterval(-120)
        let source = source(savedReloadedAt: savedTwoMinutesAgo)
        let store = MetroDataStore(source: source)
        await store.loadSavedData()

        let task = await startRunning(reloader(for: store))
        #expect(source.reloadTimes.isEmpty)

        await advance(by: 180)
        #expect(source.reloadTimes == [savedTwoMinutesAgo.addingTimeInterval(interval)])
        task.cancel()
        await task.value
    }

    @Test("A failed reload waits a full interval before retrying")
    func failureWaits() async {
        let source = source(outcome: .fail)
        let task = await startRunning(reloader(for: MetroDataStore(source: source)))

        await advance(by: interval - 1)
        #expect(source.reloadTimes == [start])

        await advance(by: 1)
        #expect(source.reloadTimes == [start, start.addingTimeInterval(interval)])
        task.cancel()
        await task.value
    }

    @Test("An attempt cancelled by leaving the app still waits a full interval on return")
    func cancelledAttemptWaits() async {
        let source = source(outcome: .hang)
        let store = MetroDataStore(source: source)
        let reloader = reloader(for: store)

        // The app goes to the background while the download is still running.
        let firstVisit = Task { await reloader.run() }
        await source.waitForHangingReloads()
        firstVisit.cancel()
        // The loop stops waiting at once, but the store keeps the reload running.
        await firstVisit.value
        #expect(store.status.phase != .idle)

        // The download fails later.
        source.finishHangingReloads()
        await store.waitForReload()
        #expect(store.status.error == .networkOrData)
        sleeper.advance(by: 60)

        // Returning within the interval must not start another full download.
        let secondVisit = await startRunning(reloader)
        #expect(source.reloadTimes == [start])

        sleeper.advance(by: interval - 60)
        await source.waitForHangingReloads()
        #expect(source.reloadTimes == [start, start.addingTimeInterval(interval)])
        secondVisit.cancel()
        await secondVisit.value
        source.finishHangingReloads()
        await store.waitForReload()
    }

    @Test("Saved data dated in the future is stale and reloads at once")
    func futureDataReloads() async {
        let source = source(savedReloadedAt: start.addingTimeInterval(3600))
        let store = MetroDataStore(source: source)
        await store.loadSavedData()

        let task = await startRunning(reloader(for: store))
        #expect(source.reloadTimes == [start])
        task.cancel()
        await task.value
    }

    @Test("Setting the date back while waiting still retries one interval after the attempt")
    func clockRollbackWhileWaiting() async {
        let source = source(outcome: .fail)
        let task = await startRunning(reloader(for: MetroDataStore(source: source)))
        #expect(source.reloadTimes == [start])

        let rollback: TimeInterval = -2 * 3600
        sleeper.moveWallClock(by: rollback)
        await advance(by: interval - 1)
        #expect(source.reloadTimes == [start])

        // A wall-clock anchor would now wait two more hours.
        await advance(by: 1)
        #expect(
            source.reloadTimes == [start, start.addingTimeInterval(rollback + interval)])
        task.cancel()
        await task.value
    }

    @Test("Setting the date back between visits waits for the rest of the interval")
    func clockRollbackBetweenVisits() async {
        let source = source()
        let store = MetroDataStore(source: source)
        let reloader = reloader(for: store)
        let firstVisit = await startRunning(reloader)
        #expect(source.reloadTimes == [start])
        firstVisit.cancel()
        await firstVisit.value

        // The saved reload time is now an hour in the future, so the data counts as stale,
        // but the last attempt was only a minute ago.
        let rollback: TimeInterval = -3600
        sleeper.moveWallClock(by: rollback)
        sleeper.advance(by: 60)
        let secondVisit = await startRunning(reloader)
        #expect(source.reloadTimes == [start])

        await advance(by: interval - 61)
        #expect(source.reloadTimes == [start])

        await advance(by: 1)
        #expect(
            source.reloadTimes == [start, start.addingTimeInterval(rollback + interval)])
        secondVisit.cancel()
        await secondVisit.value
    }

    @Test("It does nothing when the source cannot reload")
    func cannotReload() async {
        let source = source(canReload: false)
        await reloader(for: MetroDataStore(source: source)).run()

        #expect(source.reloadTimes.isEmpty)
        #expect(sleeper.sleeperCount == 0)
    }
}
