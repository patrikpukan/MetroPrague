import Foundation
import Synchronization

@testable import MetroPrague

/// A data source with scripted reloads, for tests of the store's waiting and of the automatic
/// reload. Saved data and reloaded snapshots are empty apart from their reload time.
nonisolated final class FakeMetroDataSource: MetroDataSource {
    enum Outcome: Sendable {
        /// Returns a snapshot reloaded now.
        case succeed
        /// Fails with HTTP 500.
        case fail
        /// Waits until `finishHangingReloads()`, then fails with HTTP 500.
        case hang
    }

    private struct State {
        var outcome: Outcome
        var reloadTimes: [Date] = []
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
        gatesLoad: Bool = false,
        now: @escaping @Sendable () -> Date
    ) {
        self.canReload = canReload
        self.savedReloadedAt = savedReloadedAt
        self.now = now
        state = Mutex(State(outcome: outcome, isLoadGated: gatesLoad))
    }

    /// When each reload started.
    var reloadTimes: [Date] { state.withLock { $0.reloadTimes } }
    var loadCalls: Int { state.withLock { $0.loadCalls } }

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
