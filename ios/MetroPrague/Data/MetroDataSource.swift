import Foundation

/// Where a metro data reload is in its work.
nonisolated enum MetroReloadPhase: Hashable, Sendable {
    case idle
    case loadingCatalogue
    case loadingBoards(completed: Int, total: Int)
}

/// Provides saved metro data and departure boards. The app uses `GolemioMetroDataSource` when
/// it has a Golemio key and `MockMetroDataSource` otherwise, so stores and screens never branch.
nonisolated protocol MetroDataSource: Sendable {
    /// Whether this source can download data.
    var canReload: Bool { get }

    /// The saved snapshot, if any. Never makes a request.
    func loadSnapshot() async -> LoadedSnapshot?

    /// Downloads and saves a new complete snapshot, reporting progress on the main actor. On
    /// failure, the previous snapshot stays saved.
    func reload(
        progress: @escaping @MainActor @Sendable (MetroReloadPhase) -> Void
    ) async throws -> LoadedSnapshot

    /// The board of `stationID` at `now`, with the time-based rules applied.
    func board(for stationID: String, in data: LoadedSnapshot?, at now: Date) -> DepartureBoard

    /// The stations of `stationIDs` whose saved boards `refreshBoards(stationIDs:in:)` would
    /// request now, in the given order and without duplicates. Never makes a request.
    func stationIDsDueForRefresh(_ stationIDs: [String], in data: LoadedSnapshot) -> [String]

    /// Downloads the boards of the due stations among `stationIDs` and saves them into `data`'s
    /// snapshot, without reloading the catalogue or other stations. Returns the updated
    /// snapshot, or `nil` when nothing changed. Per-station failures keep the saved board.
    func refreshBoards(stationIDs: [String], in data: LoadedSnapshot) async throws
        -> LoadedSnapshot?
}

// Sources that cannot download (mock builds, test fakes) never refresh boards.
nonisolated extension MetroDataSource {
    func stationIDsDueForRefresh(_ stationIDs: [String], in data: LoadedSnapshot) -> [String] {
        []
    }

    func refreshBoards(stationIDs: [String], in data: LoadedSnapshot) async throws
        -> LoadedSnapshot?
    {
        nil
    }
}
