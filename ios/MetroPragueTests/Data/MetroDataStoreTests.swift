import Foundation
import Synchronization
import Testing

@testable import MetroPrague

@Suite("MetroDataStore", .timeLimit(.minutes(1)))
struct MetroDataStoreTests {
    private let fileStore = SnapshotFileStore(
        url: FileManager.default.temporaryDirectory.appending(
            path: "\(UUID().uuidString)/metro-data.json"))
    private let now = Date(timeIntervalSince1970: 1_791_288_000)

    private func store(_ transport: FakeTransport) -> MetroDataStore {
        let client = GolemioHTTPClient(transport: transport, clock: TestClock())
        let now = self.now
        return MetroDataStore(
            source: GolemioMetroDataSource(client: client, fileStore: fileStore, now: { now }))
    }

    @Test("Reading saved data makes no request")
    func noRequestAtLaunch() async {
        let transport = MetroTestData.transport()
        let store = store(transport)
        await store.loadSavedData()

        #expect(transport.requests.isEmpty)
        #expect(store.status.canReload)
        #expect(store.status.stationCount == 0)
        #expect(store.stations.count == 58)
    }

    @Test("Before the first reload, boards are unavailable and stale")
    func boardWithoutData() {
        let board = store(MetroTestData.transport()).board(for: "andel", at: now)
        #expect(board.isUnavailable)
        #expect(board.isStale)
    }

    @Test("A reload saves every station's board in one snapshot")
    func successfulReload() async throws {
        let transport = MetroTestData.transport { request in
            let isAndel = request.url!.query()?.contains("B-9-down") == true
            return .json(isAndel ? MetroTestData.board : MetroTestData.emptyBoard)
        }
        let store = store(transport)
        store.reload()
        #expect(store.status.phase != .idle)
        await store.waitForReload()

        #expect(transport.requests(path: "/v1/v2/pid/departureboards").count == 58)
        let status = store.status
        #expect(status.phase == .idle)
        #expect(status.error == nil)
        #expect(status.stationCount == 58)
        #expect(status.departureCount == 1)
        #expect(status.reloadedAt == now)
        let saved = try #require(fileStore.read())
        #expect(saved.boards.count == 58)

        let andel = store.board(for: "andel", at: now)
        #expect(!andel.isStale)
        #expect(andel.departures.map(\.directionTerminusStationID) == ["zlicin"])
        #expect(andel.infoTexts == ["Service information"])
        #expect(store.board(for: "unknown", at: now).isUnavailable)
    }

    @Test(
        "A failed reload keeps the saved file and maps the error",
        arguments: [
            (FakeTransport.Reply.status(401), MetroReloadError.authentication),
            (.status(403), .authentication),
            (.status(429), .rateLimited),
            (.status(500), .networkOrData),
            (.json("not json"), .networkOrData),
        ])
    func failedReload(reply: FakeTransport.Reply, error: MetroReloadError) async throws {
        await store(MetroTestData.transport()).reloadAndWait()
        let savedBytes = try Data(contentsOf: fileStore.url)

        let calls = Mutex(0)
        let failing = MetroTestData.transport { _ in
            calls.withLock {
                $0 += 1
                return $0
            } == 3 ? reply : .json(MetroTestData.emptyBoard)
        }
        let store = store(failing)
        await store.loadSavedData()
        await store.reloadAndWait()

        #expect(store.status.error == error)
        #expect(store.status.phase == .idle)
        #expect(store.status.stationCount == 58)
        #expect(try Data(contentsOf: fileStore.url) == savedBytes)
    }

    @Test("A new reload clears the previous error")
    func errorCleared() async throws {
        let fail = Mutex(true)
        let store = store(
            MetroTestData.transport { _ in
                fail.withLock { $0 } ? .status(500) : .json(MetroTestData.emptyBoard)
            })
        await store.reloadAndWait()
        #expect(store.status.error == .networkOrData)

        fail.withLock { $0 = false }
        store.reload()
        #expect(store.status.error == nil)
        await store.waitForReload()
        #expect(store.status.error == nil)
    }

    @Test("A second reload while reloading is ignored")
    func duplicateReload() async {
        let transport = MetroTestData.transport()
        let store = store(transport)
        store.reload()
        store.reload()
        await store.waitForReload()

        #expect(transport.requests(path: "/v1/v2/gtfs/routes").count == 1)
        #expect(transport.requests(path: "/v1/v2/pid/departureboards").count == 58)
    }

    @Test("Saved data is read at launch without requests")
    func loadsSavedData() async throws {
        await store(MetroTestData.transport()).reloadAndWait()

        let transport = MetroTestData.transport()
        let relaunched = store(transport)
        await relaunched.loadSavedData()
        #expect(transport.requests.isEmpty)
        #expect(relaunched.status.stationCount == 58)
        #expect(relaunched.status.reloadedAt == now)
        #expect(!relaunched.board(for: "andel", at: now).isUnavailable)
    }

    @Test("A second loadSavedData() caller waits for the first read")
    func loadWaitsForFirstRead() async {
        let savedAt = now
        let source = FakeMetroDataSource(
            savedReloadedAt: savedAt, gatesLoad: true, now: { savedAt })
        let store = MetroDataStore(source: source)

        let first = Task { await store.loadSavedData() }
        await source.waitForGatedLoads()
        let secondReturned = Mutex(false)
        let second = await startOnMainActor {
            await store.loadSavedData()
            secondReturned.withLock { $0 = true }
            return store.status.reloadedAt
        }
        // The second caller has run up to its first suspension. It must still be waiting.
        #expect(!secondReturned.withLock { $0 })
        #expect(store.status.reloadedAt == nil)

        source.finishLoading()
        #expect(await second.value == savedAt)
        await first.value
        #expect(source.loadCalls == 1)
    }

    @Test("reloadAndWait() returns when the reload has finished")
    func reloadAndWaitFinishes() async {
        let reloadedAt = now
        let source = FakeMetroDataSource(now: { reloadedAt })
        let store = MetroDataStore(source: source)

        await store.reloadAndWait()
        #expect(store.status.reloadedAt == reloadedAt)
        #expect(store.status.phase == .idle)
    }

    @Test("A cancelled reloadAndWait() returns at once and the reload keeps running")
    func reloadAndWaitCancelled() async {
        let reloadedAt = now
        let source = FakeMetroDataSource(outcome: .hang, now: { reloadedAt })
        let store = MetroDataStore(source: source)

        let waiter = Task { await store.reloadAndWait() }
        await source.waitForHangingReloads()
        waiter.cancel()
        await waiter.value
        #expect(store.status.phase != .idle)

        source.finishHangingReloads()
        await store.waitForReload()
        #expect(store.status.phase == .idle)
        #expect(store.status.error == .networkOrData)
        #expect(source.reloadTimes.count == 1)
    }

    @Test("Cancelling one of two reloadAndWait() callers leaves the reload and the other waiting")
    func reloadAndWaitOneOfTwoCancelled() async {
        let reloadedAt = now
        let source = FakeMetroDataSource(outcome: .hang, now: { reloadedAt })
        let store = MetroDataStore(source: source)
        store.reload()
        await source.waitForHangingReloads()

        let cancelled = await startOnMainActor { await store.reloadAndWait() }
        let otherReturned = Mutex(false)
        let other = await startOnMainActor {
            await store.reloadAndWait()
            otherReturned.withLock { $0 = true }
        }

        cancelled.cancel()
        await cancelled.value
        #expect(store.status.phase != .idle)
        #expect(!otherReturned.withLock { $0 })

        source.finishHangingReloads()
        await other.value
        #expect(store.status.phase == .idle)
        #expect(store.status.error == .networkOrData)
        #expect(source.reloadTimes.count == 1)
    }

    // MARK: Favorite refresh

    @Test("A favorite refresh saves the due boards without a full reload")
    func refreshFavorites() async throws {
        let clock = Mutex(now)
        let andelHasDeparture = Mutex(false)
        let transport = MetroTestData.transport { request in
            let isAndel = request.url!.query()?.contains("B-9-down") == true
            let board = isAndel && andelHasDeparture.withLock { $0 }
            return .json(board ? MetroTestData.board : MetroTestData.emptyBoard)
        }
        let client = GolemioHTTPClient(transport: transport, clock: TestClock())
        let store = MetroDataStore(
            source: GolemioMetroDataSource(
                client: client, fileStore: fileStore, now: { clock.withLock { $0 } }))
        await store.reloadAndWait()
        #expect(store.status.departureCount == 0)

        andelHasDeparture.withLock { $0 = true }
        let later = now.addingTimeInterval(20)
        clock.withLock { $0 = later }
        await store.refreshFavorites(["andel", "muzeum"])

        #expect(transport.requests(path: "/v1/v2/gtfs/routes").count == 1)
        #expect(transport.requests(path: "/v1/v2/pid/departureboards").count == 58 + 2)
        #expect(!store.isRefreshingFavorites)
        #expect(store.status.reloadedAt == now)
        #expect(store.status.departureCount == 1)
        #expect(store.board(for: "andel", at: later).departures.count == 1)
        #expect(try #require(fileStore.read()).boards["andel"]?.fetchedAt == later)
    }

    @Test("A favorite refresh is skipped while a reload runs")
    func refreshSkippedDuringReload() async {
        let savedAt = now
        let source = FakeMetroDataSource(
            savedReloadedAt: savedAt, outcome: .hang, now: { savedAt })
        let store = MetroDataStore(source: source)
        store.reload()
        await source.waitForHangingReloads()

        await store.refreshFavorites(["andel"])
        #expect(source.refreshCalls.isEmpty)
        #expect(!store.isRefreshingFavorites)

        source.finishHangingReloads()
        await store.waitForReload()
    }

    @Test("A reload started during a favorite refresh waits for it, then runs")
    func reloadWaitsForRefresh() async {
        let savedAt = now
        let source = FakeMetroDataSource(
            savedReloadedAt: savedAt, refreshOutcome: .hang, now: { savedAt })
        let store = MetroDataStore(source: source)
        let refresh = Task { await store.refreshFavorites(["andel"]) }
        await source.waitForHangingRefreshes()
        #expect(store.isRefreshingFavorites)

        store.reload()
        #expect(store.status.phase == .loadingCatalogue)
        source.finishHangingRefreshes()
        await refresh.value
        await store.waitForReload()

        #expect(source.events == ["refresh", "refreshed", "reload"])
        #expect(!store.isRefreshingFavorites)
        #expect(store.status.phase == .idle)
    }

    @Test("A second favorite refresh while one runs is skipped")
    func duplicateRefresh() async {
        let savedAt = now
        let source = FakeMetroDataSource(
            savedReloadedAt: savedAt, refreshOutcome: .hang, now: { savedAt })
        let store = MetroDataStore(source: source)
        let first = Task { await store.refreshFavorites(["andel"]) }
        await source.waitForHangingRefreshes()

        await store.refreshFavorites(["muzeum"])
        #expect(source.refreshCalls == [["andel"]])

        source.finishHangingRefreshes()
        await first.value
        #expect(!store.isRefreshingFavorites)
        #expect(store.status.departureCount == 1)
    }

    @Test("Without saved data, favorites are not refreshed")
    func noRefreshWithoutData() async {
        let savedAt = now
        let source = FakeMetroDataSource(now: { savedAt })
        let store = MetroDataStore(source: source)

        await store.refreshFavorites(["andel"])
        #expect(source.refreshCalls.isEmpty)
        #expect(!store.isRefreshingFavorites)
    }

    @Test("Nothing due means no refresh and no progress")
    func nothingDue() async {
        let savedAt = now
        let source = FakeMetroDataSource(savedReloadedAt: savedAt, now: { savedAt })
        let store = MetroDataStore(source: source)

        await store.refreshFavorites([])
        #expect(source.refreshCalls.isEmpty)
        #expect(!store.isRefreshingFavorites)
    }

    @Test("A refresh started before saved data has loaded runs once it has")
    func refreshWaitsForSavedData() async {
        let savedAt = now
        let source = FakeMetroDataSource(
            savedReloadedAt: savedAt, gatesLoad: true, now: { savedAt })
        let store = MetroDataStore(source: source)

        let refresh = Task { await store.refreshFavorites(["andel"]) }
        await source.waitForGatedLoads()
        #expect(source.refreshCalls.isEmpty)

        source.finishLoading()
        await refresh.value
        #expect(source.refreshCalls == [["andel"]])
        #expect(store.status.departureCount == 1)
    }

    @Test("A refresh cancelled while saved data loads is skipped")
    func refreshCancelledDuringLoad() async {
        let savedAt = now
        let source = FakeMetroDataSource(
            savedReloadedAt: savedAt, gatesLoad: true, now: { savedAt })
        let store = MetroDataStore(source: source)

        let refresh = Task { await store.refreshFavorites(["andel"]) }
        await source.waitForGatedLoads()
        refresh.cancel()

        source.finishLoading()
        await refresh.value
        #expect(source.refreshCalls.isEmpty)
        #expect(!store.isRefreshingFavorites)
        #expect(store.status.departureCount == 0)
        #expect(store.status.reloadedAt == savedAt)
    }

    @Test("A refresh cancelled once started runs to completion and is applied")
    func refreshCancelledOnceStarted() async {
        let savedAt = now
        let source = FakeMetroDataSource(
            savedReloadedAt: savedAt, refreshOutcome: .hang, now: { savedAt })
        let store = MetroDataStore(source: source)

        let refresh = Task { await store.refreshFavorites(["andel", "muzeum"]) }
        await source.waitForHangingRefreshes()
        refresh.cancel()
        #expect(store.isRefreshingFavorites)

        source.finishHangingRefreshes()
        // The caller keeps waiting for the refresh it started, so this returns once applied.
        await refresh.value
        #expect(source.refreshCalls == [["andel", "muzeum"]])
        #expect(source.events == ["refresh", "refreshed"])
        #expect(store.status.departureCount == 2)
        #expect(!store.isRefreshingFavorites)
    }

    @Test(
        "A favorite refresh never changes the reload's error or phase",
        arguments: [FakeMetroDataSource.RefreshOutcome.fail, .succeed])
    func refreshLeavesErrorAndPhase(outcome: FakeMetroDataSource.RefreshOutcome) async {
        let savedAt = now
        let source = FakeMetroDataSource(
            savedReloadedAt: savedAt, outcome: .fail, refreshOutcome: outcome, now: { savedAt })
        let store = MetroDataStore(source: source)
        await store.loadSavedData()
        await store.reloadAndWait()
        #expect(store.status.error == .networkOrData)

        await store.refreshFavorites(["andel"])
        #expect(source.refreshCalls == [["andel"]])
        #expect(store.status.error == .networkOrData)
        #expect(store.status.phase == .idle)
        #expect(!store.isRefreshingFavorites)
        #expect(store.status.reloadedAt == savedAt)
    }

    @Test("The mock source never refreshes favorites")
    func mockNeverRefreshes() async throws {
        let source = MockMetroDataSource()
        let store = MetroDataStore(source: source)
        await store.refreshFavorites(["andel"])
        #expect(!store.isRefreshingFavorites)

        let data = LoadedSnapshot(
            snapshot: MetroSnapshot(
                catalogue: MetroCatalogue(stations: [], platforms: []), boards: [:],
                reloadedAt: now, departureCount: 0))
        #expect(source.stationIDsDueForRefresh(["andel"], in: data).isEmpty)
        #expect(try await source.refreshBoards(stationIDs: ["andel"], in: data) == nil)
    }

    @Test("The mock source cannot reload and generates boards")
    func mockSource() async {
        let store = MetroDataStore(source: MockMetroDataSource())
        store.reload()
        await store.waitForReload()
        #expect(!store.status.canReload)
        #expect(store.status.phase == .idle)
        #expect(store.stations.count == 58)
        #expect(store.board(for: "unknown", at: now).departures.isEmpty)
    }
}
