import Foundation
import Observation

/// Why the last reload failed. Saved data is always kept.
nonisolated enum MetroReloadError: Hashable, Sendable {
    /// HTTP 401 or 403.
    case authentication
    /// HTTP 429.
    case rateLimited
    /// Anything else.
    case networkOrData

    init(_ error: any Error) {
        switch error {
        case GolemioError.http(401), GolemioError.http(403): self = .authentication
        case GolemioError.http(429): self = .rateLimited
        default: self = .networkOrData
        }
    }
}

/// What Settings shows about saved data and the reload.
nonisolated struct MetroDataStatus: Hashable, Sendable {
    var canReload = false
    var phase = MetroReloadPhase.idle
    var stationCount = 0
    var departureCount = 0
    var reloadedAt: Date? = nil
    var error: MetroReloadError? = nil
}

/// The app's metro data: stations, saved boards, and the reload.
///
/// It reads the saved snapshot once at launch. It never decides on its own when to download:
/// Settings calls `reload()`, `MetroAutoReloader` calls `reloadAndWait()` while the app is
/// visible, and `RootTabView` calls `refreshFavorites(_:)` when Home opens. A reload and a
/// favorite refresh never run at the same time.
@Observable
final class MetroDataStore {
    /// The saved catalogue's stations, or the bundled network before the first reload.
    private(set) var stations: [Station]
    private(set) var phase = MetroReloadPhase.idle
    private(set) var error: MetroReloadError?
    /// Whether a favorite refresh is downloading boards. Only set once at least one board is
    /// due, so returning to Home within the cooldown shows no progress.
    private(set) var isRefreshingFavorites = false
    private var data: LoadedSnapshot?

    @ObservationIgnored private let source: any MetroDataSource
    @ObservationIgnored private var loadTask: Task<Void, Never>?
    @ObservationIgnored private var reloadTask: Task<Void, Never>?
    @ObservationIgnored private var refreshTask: Task<Void, Never>?
    /// Callers of `reloadAndWait()` waiting for the running reload, by caller.
    @ObservationIgnored private var reloadWaiters: [UUID: CheckedContinuation<Void, Never>] = [:]

    init(source: any MetroDataSource) {
        self.source = source
        stations = MetroNetwork.stations.map(\.domainStation)
    }

    var status: MetroDataStatus {
        MetroDataStatus(
            canReload: source.canReload,
            phase: phase,
            stationCount: data?.snapshot.catalogue.stations.count ?? 0,
            departureCount: data?.snapshot.departureCount ?? 0,
            reloadedAt: data?.snapshot.reloadedAt,
            error: error
        )
    }

    /// The board of `stationID` at `now`. Without saved data it is unavailable and stale (a
    /// reload is needed); a station without a readable saved board is unavailable.
    func board(for stationID: String, at now: Date) -> DepartureBoard {
        source.board(for: stationID, in: data, at: now)
    }

    /// Reads the saved snapshot. Only the first call reads it; every call returns once it has
    /// been read, so later callers never see `status` before the saved data.
    func loadSavedData() async {
        if loadTask == nil {
            loadTask = Task {
                let loaded = await source.loadSnapshot()
                // A reload that finished in the meantime is newer.
                if data == nil, let loaded { apply(loaded) }
            }
        }
        await loadTask?.value
    }

    /// Starts a reload and returns immediately. The store owns the work, so leaving Settings
    /// does not cancel it. Calls while a reload is running, or when the source cannot reload,
    /// are ignored. A running favorite refresh finishes first, so the reload is never dropped.
    /// A failure keeps the previous snapshot and sets `error`.
    func reload() {
        guard source.canReload, reloadTask == nil else { return }
        error = nil
        phase = .loadingCatalogue
        reloadTask = Task {
            // One paced request per due favorite; the reload then saves on top of its result.
            await refreshTask?.value
            do {
                let loaded = try await source.reload { phase in
                    self.phase = phase
                }
                apply(loaded)
            } catch is CancellationError {
                // Cancelled work keeps the saved data and reports nothing.
            } catch {
                self.error = MetroReloadError(error)
            }
            phase = .idle
            reloadTask = nil
            resumeReloadWaiters()
        }
    }

    /// Starts a reload, as `reload()` does, and returns when it has finished. If the calling
    /// task is cancelled, this returns at once but the reload keeps running, like a reload
    /// started from Settings.
    func reloadAndWait() async {
        reload()
        guard reloadTask != nil else { return }
        let id = UUID()
        // `await reloadTask.value` would ignore the caller's cancellation, so the wait is a
        // continuation that either the finished reload or the cancellation handler resumes.
        await withTaskCancellationHandler {
            await withCheckedContinuation { continuation in
                if Task.isCancelled {
                    continuation.resume()
                } else {
                    reloadWaiters[id] = continuation
                }
            }
        } onCancel: {
            Task { @MainActor in self.resumeReloadWaiter(id) }
        }
    }

    /// Downloads the boards of `stationIDs` that are due (see
    /// `MetroDataSource.stationIDsDueForRefresh(_:in:)`) and returns when done. Waits for the
    /// saved data first, so a refresh at launch is not skipped. Does nothing without saved data
    /// (the automatic reload downloads everything then), while a reload or another refresh
    /// runs, or when the calling task was cancelled meanwhile. Failures are silent: `error` and
    /// `phase` belong to the full reload. The refresh keeps running if the caller is cancelled.
    func refreshFavorites(_ stationIDs: [String]) async {
        await loadSavedData()
        guard !Task.isCancelled, reloadTask == nil, refreshTask == nil, let data else { return }
        let due = source.stationIDsDueForRefresh(stationIDs, in: data)
        guard !due.isEmpty else { return }

        isRefreshingFavorites = true
        let task = Task {
            if let refreshed = try? await source.refreshBoards(stationIDs: due, in: data) {
                apply(refreshed)
            }
            isRefreshingFavorites = false
            refreshTask = nil
        }
        refreshTask = task
        await task.value
    }

    /// Waits until the current reload, if any, has finished.
    func waitForReload() async {
        await reloadTask?.value
    }

    private func resumeReloadWaiter(_ id: UUID) {
        reloadWaiters.removeValue(forKey: id)?.resume()
    }

    private func resumeReloadWaiters() {
        let waiters = reloadWaiters
        reloadWaiters = [:]
        for waiter in waiters.values { waiter.resume() }
    }

    private func apply(_ loaded: LoadedSnapshot) {
        data = loaded
        stations = loaded.snapshot.catalogue.domainStations
    }
}
