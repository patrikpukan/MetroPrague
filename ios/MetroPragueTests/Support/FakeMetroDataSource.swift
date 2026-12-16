import Foundation
import Synchronization

@testable import MetroPrague

/// A data source with scripted reloads and favorite refreshes, for tests of the store's waiting
/// and of the automatic reload. Saved data and reloaded snapshots are empty apart from their
/// reload time; every requested station is due for a refresh, and a successful refresh adds
/// one departure per station to `departureCount`.
nonisolated final class FakeMetroDataSource: MetroDataSource {
    enum Outcome: Sendable {
        /// Returns a snapshot reloaded now.
        case succeed
        /// Fails with HTTP 500.
        case fail
        /// Waits until `finishHangingReloads()`, then fails with HTTP 500.
        case hang
    }

    enum RefreshOutcome: Sendable {
        case succeed
        /// Fails with HTTP 500.
        case fail
        /// Waits until `finishHangingRefreshes()`, then succeeds.
        case hang
    }

    private struct State {
        var outcome: Outcome
        var refreshOutcome: RefreshOutcome
        var reloadTimes: [Date] = []
        var refreshCalls: [[String]] = []
        /// "reload", "refresh", and "refreshed" (a refresh returning), in order.
        var events: [String] = []
        var hangingRefreshes: [CheckedContinuation<Void, Never>] = []
        var hangingRefreshWatchers = CountWaiters()
        var loadCalls = 0
        var isLoadGated: Bool
        var loadWaiters: [CheckedContinuation<Void, Never>] = []
        var hangingReloads: [CheckedContinuation<Void, Never>] = []
        /// Tests waiting until enough loads are held at the gate.
        var gatedLoadWatchers = CountWaiters()
        /// Tests waiting until enough reloads hang.
        var hangingReloadWatchers = CountWaiters()
    }

    let canReload: Bool
    private let savedReloadedAt: Date?
    private let now: @Sendable () -> Date
    private let state: Mutex<State>

    /// `savedReloadedAt` is the reload time of the saved snapshot, `nil` for none. With
    /// `gatesLoad`, `loadSnapshot()` waits until `finishLoading()`.
    init(
        canReload: Bool = true,
        savedReloadedAt: Date? = nil,
        outcome: Outcome = .succeed,
        refreshOutcome: RefreshOutcome = .succeed,
        gatesLoad: Bool = false,
        now: @escaping @Sendable () -> Date
    ) {
        self.canReload = canReload
        self.savedReloadedAt = savedReloadedAt
        self.now = now
        state = Mutex(
            State(outcome: outcome, refreshOutcome: refreshOutcome, isLoadGated: gatesLoad))
    }

    /// When each reload started.
    var reloadTimes: [Date] { state.withLock { $0.reloadTimes } }
    var loadCalls: Int { state.withLock { $0.loadCalls } }
    /// The station IDs of each `refreshBoards` call.
    var refreshCalls: [[String]] { state.withLock { $0.refreshCalls } }
    var events: [String] { state.withLock { $0.events } }

    func loadSnapshot() async -> LoadedSnapshot? {
        await withCheckedContinuation { continuation in
            // Counting, checking the gate, and holding the caller happen under one lock, so
            // `finishLoading()` either sees this caller or ran before it and left it open.
            let ready: [CheckedContinuation<Void, Never>] = state.withLock { state in
                state.loadCalls += 1
                guard state.isLoadGated else { return [continuation] }
                state.loadWaiters.append(continuation)
                return state.gatedLoadWatchers.takeReached(current: state.loadWaiters.count)
            }
            for waiter in ready { waiter.resume() }
        }
        return savedReloadedAt.map(Self.snapshot(reloadedAt:))
    }

    /// Returns once `count` callers of `loadSnapshot()` are held at the gate.
    func waitForGatedLoads(count: Int = 1) async {
        await withCheckedContinuation { continuation in
            let reached = state.withLock {
                $0.gatedLoadWatchers.add(
                    continuation, target: count, current: $0.loadWaiters.count)
            }
            if reached { continuation.resume() }
        }
    }

    func finishLoading() {
        let waiters = state.withLock {
            $0.isLoadGated = false
            defer { $0.loadWaiters = [] }
            return $0.loadWaiters
        }
        for waiter in waiters { waiter.resume() }
    }

    func reload(
        progress: @escaping @MainActor @Sendable (MetroReloadPhase) -> Void
    ) async throws -> LoadedSnapshot {
        let started = now()
        var outcome = Outcome.succeed
        await withCheckedContinuation { continuation in
            // Recording, checking the outcome, and holding a hanging reload happen under one
            // lock, so `finishHangingReloads()` either sees this reload or ran before it.
            let ready: [CheckedContinuation<Void, Never>] = state.withLock { state in
                state.reloadTimes.append(started)
                state.events.append("reload")
                outcome = state.outcome
                guard outcome == .hang else { return [continuation] }
                state.hangingReloads.append(continuation)
                return state.hangingReloadWatchers.takeReached(current: state.hangingReloads.count)
            }
            for waiter in ready { waiter.resume() }
        }
        switch outcome {
        case .succeed: return Self.snapshot(reloadedAt: started)
        case .fail, .hang: throw GolemioError.http(500)
        }
    }

    /// Returns once `count` reloads are hanging.
    func waitForHangingReloads(count: Int = 1) async {
        await withCheckedContinuation { continuation in
            let reached = state.withLock {
                $0.hangingReloadWatchers.add(
                    continuation, target: count, current: $0.hangingReloads.count)
            }
            if reached { continuation.resume() }
        }
    }

    /// Lets every hanging reload fail.
    func finishHangingReloads() {
        let reloads = state.withLock {
            defer { $0.hangingReloads = [] }
            return $0.hangingReloads
        }
        for reload in reloads { reload.resume() }
    }

    func stationIDsDueForRefresh(_ stationIDs: [String], in data: LoadedSnapshot) -> [String] {
        stationIDs
    }

    func refreshBoards(stationIDs: [String], in data: LoadedSnapshot) async throws
        -> LoadedSnapshot?
    {
        var outcome = RefreshOutcome.succeed
        await withCheckedContinuation { continuation in
            // As in `reload`: recording and holding a hanging refresh happen under one lock.
            let ready: [CheckedContinuation<Void, Never>] = state.withLock { state in
                state.refreshCalls.append(stationIDs)
                state.events.append("refresh")
                outcome = state.refreshOutcome
                guard outcome == .hang else { return [continuation] }
                state.hangingRefreshes.append(continuation)
                return state.hangingRefreshWatchers.takeReached(
                    current: state.hangingRefreshes.count)
            }
            for waiter in ready { waiter.resume() }
        }
        state.withLock { $0.events.append("refreshed") }
        if outcome == .fail { throw GolemioError.http(500) }
        let snapshot = data.snapshot
        return LoadedSnapshot(
            snapshot: MetroSnapshot(
                catalogue: snapshot.catalogue, boards: snapshot.boards,
                reloadedAt: snapshot.reloadedAt,
                departureCount: snapshot.departureCount + stationIDs.count))
    }

    /// Returns once `count` refreshes are hanging.
    func waitForHangingRefreshes(count: Int = 1) async {
        await withCheckedContinuation { continuation in
            let reached = state.withLock {
                $0.hangingRefreshWatchers.add(
                    continuation, target: count, current: $0.hangingRefreshes.count)
            }
            if reached { continuation.resume() }
        }
    }

    /// Lets every hanging refresh succeed.
    func finishHangingRefreshes() {
        let refreshes = state.withLock {
            defer { $0.hangingRefreshes = [] }
            return $0.hangingRefreshes
        }
        for refresh in refreshes { refresh.resume() }
    }

    func board(for stationID: String, in data: LoadedSnapshot?, at now: Date) -> DepartureBoard {
        DepartureBoard(stationID: stationID, departures: [], isUnavailable: true)
    }

    private static func snapshot(reloadedAt: Date) -> LoadedSnapshot {
        LoadedSnapshot(
            snapshot: MetroSnapshot(
                catalogue: MetroCatalogue(stations: [], platforms: []), boards: [:],
                reloadedAt: reloadedAt, departureCount: 0))
    }
}
