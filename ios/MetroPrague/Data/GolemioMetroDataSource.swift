import Foundation

/// Downloads metro data from Golemio and keeps it in one snapshot file.
nonisolated struct GolemioMetroDataSource: MetroDataSource {
    let client: GolemioHTTPClient
    let fileStore: SnapshotFileStore
    let now: @Sendable () -> Date

    init(
        client: GolemioHTTPClient,
        fileStore: SnapshotFileStore = SnapshotFileStore(),
        now: @escaping @Sendable () -> Date = { .now }
    ) {
        self.client = client
        self.fileStore = fileStore
        self.now = now
    }

    var canReload: Bool { true }

    // Reading and parsing a 1.5 MB snapshot must not block the UI, so it runs on the concurrent
    // pool instead of the caller's (main) actor.
    @concurrent
    func loadSnapshot() async -> LoadedSnapshot? {
        fileStore.read().map(LoadedSnapshot.init(snapshot:))
    }

    @concurrent
    func reload(
        progress: @escaping @MainActor @Sendable (MetroReloadPhase) -> Void
    ) async throws -> LoadedSnapshot {
        await progress(.loadingCatalogue)
        let catalogue = try await CatalogueLoader.load(using: client)
        let total = catalogue.stations.count
        await progress(.loadingBoards(completed: 0, total: total))

        var boards: [String: SavedBoard] = [:]
        var departureCount = 0
        for (index, station) in catalogue.stations.enumerated() {
            let stopIDs = catalogue.platforms.filter { $0.stationID == station.id }.map(\.id)
            guard !stopIDs.isEmpty else { throw GolemioError.invalidData }
            let data = try await client.get(GolemioEndpoints.departureBoard(stopIDs: stopIDs))
            guard let response = String(data: data, encoding: .utf8) else {
                throw GolemioError.invalidData
            }
            // Departures without a mapped direction still match favorites by headsign.
            let board = try DepartureBoardParser.parse(
                stationID: station.id, response: response, catalogue: catalogue)
            departureCount += board.departures.count
            boards[station.id] = SavedBoard(response: response, fetchedAt: now())
            await progress(.loadingBoards(completed: index + 1, total: total))
        }

        try Task.checkCancellation()
        let snapshot = MetroSnapshot(
            catalogue: catalogue, boards: boards, reloadedAt: now(),
            departureCount: departureCount)
        // One atomic write: a failed or cancelled reload never replaces part of the saved data.
        try fileStore.write(snapshot)
        return LoadedSnapshot(snapshot: snapshot)
    }

    /// A board younger than this is not refreshed again, so quick returns to Home don't repeat
    /// requests. Matches Android's `STATION_REFRESH_COOLDOWN_MILLIS`.
    static let refreshCooldown: TimeInterval = 15

    /// A board is due when it is missing or its age is not in `0..<refreshCooldown`, so a
    /// board dated in the future (the device's date was set back) is refreshed too.
    func stationIDsDueForRefresh(_ stationIDs: [String], in data: LoadedSnapshot) -> [String] {
        let now = now()
        var seen = Set<String>()
        return stationIDs.filter { stationID in
            guard seen.insert(stationID).inserted else { return false }
            guard let saved = data.snapshot.boards[stationID] else { return true }
            return !(0..<Self.refreshCooldown).contains(now.timeIntervalSince(saved.fetchedAt))
        }
    }

    /// Requests the due stations one by one, in the given order, through the paced client.
    /// HTTP 401, 403, or 429 stops the remaining requests; any other failure keeps that
    /// station's saved board. The catalogue, the other boards, and `reloadedAt` stay as they
    /// are, so the five-minute reload cadence is not reset.
    @concurrent
    func refreshBoards(stationIDs: [String], in data: LoadedSnapshot) async throws
        -> LoadedSnapshot?
    {
        let due = stationIDsDueForRefresh(stationIDs, in: data)
        guard !due.isEmpty else { return nil }
        let startedAt = now()
        let catalogue = data.snapshot.catalogue

        var refreshed: [(stationID: String, saved: SavedBoard, board: DepartureBoard)] = []
        requests: for stationID in due {
            var stopIDs = catalogue.platforms.filter { $0.stationID == stationID }.map(\.id)
            if stopIDs.isEmpty { stopIDs = MetroPlatformFallbacks.stopIDs(for: stationID) }
            guard !stopIDs.isEmpty else { continue }
            do {
                let body = try await client.get(GolemioEndpoints.departureBoard(stopIDs: stopIDs))
                guard let response = String(data: body, encoding: .utf8) else { continue }
                var board = try DepartureBoardParser.parse(
                    stationID: stationID, response: response, catalogue: catalogue)
                let saved = SavedBoard(response: response, fetchedAt: now())
                board.fetchedAt = saved.fetchedAt
                refreshed.append((stationID, saved, board))
            } catch is CancellationError {
                throw CancellationError()
            } catch GolemioError.http(let status) where [401, 403, 429].contains(status) {
                break requests
            } catch {
                // Keep the saved board of this station.
            }
        }
        try Task.checkCancellation()

        var savedBoards = data.snapshot.boards
        // Only refreshed boards are parsed; the others are copied as they are.
        var boards = data.boards
        var changed = false
        for item in refreshed {
            // Only a newer board replaces a saved one. A saved board dated after this refresh
            // started (the device's date was set back) is replaced too.
            if let existing = savedBoards[item.stationID],
                existing.fetchedAt >= item.saved.fetchedAt, existing.fetchedAt <= startedAt
            {
                continue
            }
            savedBoards[item.stationID] = item.saved
            boards[item.stationID] = item.board
            changed = true
        }
        guard changed else { return nil }

        let snapshot = MetroSnapshot(
            catalogue: catalogue, boards: savedBoards, reloadedAt: data.snapshot.reloadedAt,
            departureCount: boards.values.reduce(0) { $0 + $1.departures.count })
        // One atomic write with every refreshed board.
        try fileStore.write(snapshot)
        return LoadedSnapshot(snapshot: snapshot, boards: boards)
    }

    func board(for stationID: String, in data: LoadedSnapshot?, at now: Date) -> DepartureBoard {
        // Nothing saved yet: ask for a reload rather than reporting an outage.
        guard let data else {
            return DepartureBoard(
                stationID: stationID, departures: [], isUnavailable: true, isStale: true)
        }
        guard let board = data.boards[stationID] else {
            return DepartureBoard(stationID: stationID, departures: [], isUnavailable: true)
        }
        return board.evaluated(at: now)
    }
}
