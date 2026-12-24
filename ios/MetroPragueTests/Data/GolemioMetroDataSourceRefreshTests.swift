import Foundation
import Synchronization
import Testing

@testable import MetroPrague

/// `GolemioMetroDataSource.refreshBoards(stationIDs:in:)`, mirroring the `refreshStations`
/// cases of Android's `GolemioMetroDataRepositoryTest`.
@Suite("GolemioMetroDataSource favorite refresh")
struct GolemioMetroDataSourceRefreshTests {
    private let fileStore = SnapshotFileStore(
        url: FileManager.default.temporaryDirectory.appending(
            path: "\(UUID().uuidString)/metro-data.json"))
    private let now = Date(timeIntervalSince1970: 1_791_288_000)
    private let reloadedAt = Date(timeIntervalSince1970: 1_791_287_000)
    private let catalogue: MetroCatalogue

    init() throws {
        catalogue = try MetroTestData.catalogue()
    }

    private func source(_ transport: FakeTransport) -> GolemioMetroDataSource {
        let client = GolemioHTTPClient(transport: transport, clock: TestClock())
        let now = self.now
        return GolemioMetroDataSource(client: client, fileStore: fileStore, now: { now })
    }

    /// A saved snapshot whose boards are empty and were fetched `age` seconds ago; a `nil` age
    /// leaves that station without a board.
    private func data(
        ages: [String: TimeInterval?], catalogue: MetroCatalogue? = nil
    ) -> LoadedSnapshot {
        var boards: [String: SavedBoard] = [:]
        for (stationID, age) in ages {
            guard let age else { continue }
            boards[stationID] = SavedBoard(
                response: MetroTestData.emptyBoard, fetchedAt: now.addingTimeInterval(-age))
        }
        return LoadedSnapshot(
            snapshot: MetroSnapshot(
                catalogue: catalogue ?? self.catalogue, boards: boards, reloadedAt: reloadedAt,
                departureCount: 99))
    }

    /// `data` with a board fetched a minute ago for each of `stationIDs`.
    private func oldData(_ stationIDs: [String]) -> LoadedSnapshot {
        data(ages: Dictionary(uniqueKeysWithValues: stationIDs.map { ($0, 60) }))
    }

    /// The stop IDs of each board request, in request order.
    private func requestedStopIDs(_ transport: FakeTransport) -> [[String]] {
        transport.requests(path: "/v1/v2/pid/departureboards").map { request in
            let items =
                URLComponents(url: request.url!, resolvingAgainstBaseURL: false)?
                .queryItems ?? []
            return items.filter { $0.name == "ids[]" }.compactMap(\.value)
        }
    }

    /// The station of each board request, in request order.
    private func requestedStations(_ transport: FakeTransport) -> [String?] {
        requestedStopIDs(transport).map { stopIDs in
            catalogue.platforms.first { $0.id == stopIDs.first }?.stationID
        }
    }

    /// Answers each board request by its station.
    private func transport(
        _ reply: @escaping @Sendable (String?) async -> FakeTransport.Reply
    ) -> FakeTransport {
        let catalogue = catalogue
        return FakeTransport { request in
            let items =
                URLComponents(url: request.url!, resolvingAgainstBaseURL: false)?
                .queryItems ?? []
            let stopID = items.first { $0.name == "ids[]" }?.value
            return await reply(catalogue.platforms.first { $0.id == stopID }?.stationID)
        }
    }

    @Test(
        "A board is due when missing or its age is not in 0..<15 seconds",
        arguments: [
            (TimeInterval?.none, true), (-1, true), (0, false), (14.9, false), (15, true),
            (60, true),
        ])
    func cooldown(age: TimeInterval?, isDue: Bool) {
        let source = source(FakeTransport())
        let due = source.stationIDsDueForRefresh(["andel"], in: data(ages: ["andel": age]))
        #expect(due == (isDue ? ["andel"] : []))
    }

    @Test("Only stations past the cooldown are requested, including a board from the future")
    func onlyDueStations() async throws {
        let transport = transport { _ in .json(MetroTestData.emptyBoard) }
        let data = data(ages: ["andel": 20, "muzeum": 5, "haje": -60, "zlicin": nil])

        let refreshed = try #require(
            try await source(transport).refreshBoards(
                stationIDs: ["andel", "muzeum", "haje", "zlicin"], in: data))

        #expect(requestedStations(transport) == ["andel", "haje", "zlicin"])
        let boards = refreshed.snapshot.boards
        #expect(boards["andel"]?.fetchedAt == now)
        #expect(boards["haje"]?.fetchedAt == now)
        #expect(boards["zlicin"]?.fetchedAt == now)
        #expect(boards["muzeum"] == data.snapshot.boards["muzeum"])
    }

    @Test("Stations are requested in favorites order, each once")
    func favoritesOrder() async throws {
        let transport = transport { _ in .json(MetroTestData.emptyBoard) }
        _ = try await source(transport).refreshBoards(
            stationIDs: ["zlicin", "andel", "zlicin", "muzeum"], in: oldData([]))
        #expect(requestedStations(transport) == ["zlicin", "andel", "muzeum"])
    }

    @Test("Fallback stop IDs are used when the catalogue has no platform for the station")
    func fallbackPlatforms() async throws {
        let withoutAndel = MetroCatalogue(
            stations: catalogue.stations,
            platforms: catalogue.platforms.filter { $0.stationID != "andel" })
        let transport = transport { _ in .json(MetroTestData.emptyBoard) }

        let refreshed = try #require(
            try await source(transport).refreshBoards(
                stationIDs: ["andel"], in: data(ages: [:], catalogue: withoutAndel)))

        #expect(requestedStopIDs(transport) == [["U1040Z101P", "U1040Z102P"]])
        #expect(refreshed.snapshot.boards["andel"]?.fetchedAt == now)
        #expect(refreshed.snapshot.catalogue == withoutAndel)
    }

    @Test(
        "HTTP 401, 403, and 429 stop the refresh and keep the boards not yet refreshed",
        arguments: [401, 403, 429])
    func stoppingStatus(status: Int) async throws {
        let transport = transport { stationID in
            stationID == "muzeum" ? .status(status) : .json(MetroTestData.board)
        }
        let data = oldData(["andel", "muzeum", "haje"])

        let refreshed = try #require(
            try await source(transport).refreshBoards(
                stationIDs: ["andel", "muzeum", "haje"], in: data))

        #expect(requestedStations(transport) == ["andel", "muzeum"])
        let boards = refreshed.snapshot.boards
        #expect(boards["andel"]?.fetchedAt == now)
        #expect(boards["muzeum"] == data.snapshot.boards["muzeum"])
        #expect(boards["haje"] == data.snapshot.boards["haje"])
        #expect(fileStore.read() == refreshed.snapshot)
    }

    @Test(
        "Another failure keeps that station's board and refreshes the rest",
        arguments: [FakeTransport.Reply.json("not json"), .status(500)])
    func otherFailure(reply: FakeTransport.Reply) async throws {
        let transport = transport { stationID in
            stationID == "muzeum" ? reply : .json(MetroTestData.emptyBoard)
        }
        let data = oldData(["andel", "muzeum", "haje"])

        let refreshed = try #require(
            try await source(transport).refreshBoards(
                stationIDs: ["andel", "muzeum", "haje"], in: data))

        #expect(requestedStations(transport) == ["andel", "muzeum", "haje"])
        let boards = refreshed.snapshot.boards
        #expect(boards["andel"]?.fetchedAt == now)
        #expect(boards["muzeum"] == data.snapshot.boards["muzeum"])
        #expect(boards["haje"]?.fetchedAt == now)
    }

    @Test("A refresh keeps reloadedAt and the catalogue and recomputes departureCount")
    func mergedSnapshot() async throws {
        let fixture = try String(
            decoding: Fixtures.data("golemio/departureboards/metro-predicted-delay.json"),
            as: UTF8.self)
        let transport = transport { stationID in
            switch stationID {
            case "andel": .json(MetroTestData.board)
            default: .json(fixture)
            }
        }
        let data = oldData(["andel", "muzeum", "haje"])

        let refreshed = try #require(
            try await source(transport).refreshBoards(stationIDs: ["andel", "muzeum"], in: data))

        let snapshot = refreshed.snapshot
        #expect(snapshot.reloadedAt == reloadedAt)
        #expect(snapshot.catalogue == catalogue)
        // Anděl's and Muzeum's new boards have one metro departure each; Háje's is empty.
        #expect(snapshot.departureCount == 2)
        #expect(refreshed.boards["andel"]?.departures.map(\.tripID) == ["trip-1"])
        #expect(refreshed.boards["andel"]?.fetchedAt == now)
        #expect(refreshed.boards["muzeum"]?.infoTexts == ["Výluka"])
        #expect(refreshed.boards["haje"] == data.boards["haje"])
        #expect(Set(refreshed.boards.keys) == ["andel", "muzeum", "haje"])
    }

    @Test("Every refreshed board is saved in one snapshot file, after the last request")
    func savedOnce() async throws {
        let prior = oldData(["andel", "muzeum"])
        try fileStore.write(prior.snapshot)
        let gate = RequestGate()
        let transport = transport { stationID in
            if stationID == "muzeum" { await gate.hold() }
            return .json(MetroTestData.board)
        }

        let refresh = Task { [source = source(transport)] in
            try await source.refreshBoards(stationIDs: ["andel", "muzeum"], in: prior)
        }
        await gate.waitUntilHeld()
        // Anděl's board has been downloaded, but nothing is saved until every request is done.
        #expect(requestedStations(transport) == ["andel", "muzeum"])
        #expect(fileStore.read() == prior.snapshot)

        gate.release()
        let refreshed = try #require(try await refresh.value)
        let saved = try #require(fileStore.read())
        #expect(saved == refreshed.snapshot)
        #expect(saved.boards["andel"]?.fetchedAt == now)
        #expect(saved.boards["muzeum"]?.fetchedAt == now)
    }

    @Test("Nothing due or nothing refreshed returns nil and writes nothing")
    func unchanged() async throws {
        let quiet = transport { _ in .json(MetroTestData.emptyBoard) }
        let fresh = data(ages: ["andel": 5])
        #expect(try await source(quiet).refreshBoards(stationIDs: ["andel"], in: fresh) == nil)
        #expect(try await source(quiet).refreshBoards(stationIDs: [], in: fresh) == nil)
        #expect(quiet.requests.isEmpty)

        let failing = transport { _ in .status(500) }
        let old = oldData(["andel"])
        #expect(try await source(failing).refreshBoards(stationIDs: ["andel"], in: old) == nil)
        #expect(requestedStations(failing) == ["andel"])
        #expect(fileStore.read() == nil)
    }
}

/// Holds one transport request until `release()`, and lets the test wait until it is held.
private nonisolated final class RequestGate: Sendable {
    private struct State {
        var held: CheckedContinuation<Void, Never>?
        var isReleased = false
        var watchers = CountWaiters()
    }

    private let state = Mutex(State())

    /// Suspends the calling request until `release()`.
    func hold() async {
        await withCheckedContinuation { continuation in
            let ready: [CheckedContinuation<Void, Never>] = state.withLock { state in
                guard !state.isReleased else { return [continuation] }
                state.held = continuation
                return state.watchers.takeReached(current: 1)
            }
            for waiter in ready { waiter.resume() }
        }
    }

    /// Returns once a request is held.
    func waitUntilHeld() async {
        await withCheckedContinuation { continuation in
            let reached = state.withLock {
                $0.watchers.add(continuation, target: 1, current: $0.held == nil ? 0 : 1)
            }
            if reached { continuation.resume() }
        }
    }

    func release() {
        let held = state.withLock {
            $0.isReleased = true
            defer { $0.held = nil }
            return $0.held
        }
        held?.resume()
    }
}
