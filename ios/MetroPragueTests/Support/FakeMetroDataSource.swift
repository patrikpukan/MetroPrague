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
        let gated = state.withLock {
            $0.loadCalls += 1
            return $0.isLoadGated
        }
        if gated {
            await withCheckedContinuation { continuation in
                state.withLock { $0.loadWaiters.append(continuation) }
            }
        }
        return savedReloadedAt.map(Self.snapshot(reloadedAt:))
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
        let outcome = state.withLock {
            $0.reloadTimes.append(started)
            return $0.outcome
        }
        switch outcome {
        case .succeed:
            return Self.snapshot(reloadedAt: started)
        case .fail:
            throw GolemioError.http(500)
        case .hang:
            await withCheckedContinuation { continuation in
                state.withLock { $0.hangingReloads.append(continuation) }
            }
            throw GolemioError.http(500)
        }
    }

    var hangingReloadCount: Int { state.withLock { $0.hangingReloads.count } }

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
