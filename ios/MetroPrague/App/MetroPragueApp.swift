import SwiftUI

@main
struct MetroPragueApp: App {
    @State private var metroData: MetroDataStore
    @State private var reloader: MetroAutoReloader
    @State private var favorites = FavoritesStore()
    @State private var settings = AppSettings()
    @Environment(\.scenePhase) private var scenePhase

    // The reloader needs the store, and a stored property's initial value can't use another
    // one, so both are created here.
    init() {
        let metroData = MetroDataStore(
            source: Self.makeDataSource(environment: ProcessInfo.processInfo.environment))
        _metroData = State(initialValue: metroData)
        _reloader = State(initialValue: MetroAutoReloader(metroData: metroData))
    }

    var body: some Scene {
        WindowGroup {
            RootTabView()
                .environment(metroData)
                .environment(favorites)
                .environment(settings)
                .preferredColorScheme(settings.theme.colorScheme)
                // `.task(id:)` restarts when the scene enters or leaves the background, which
                // cancels the reload loop in the background. An inactive scene (Control Center,
                // the app switcher) is still visible, so the loop keeps running then.
                .task(id: scenePhase == .background) {
                    await metroData.loadSavedData()
                    guard scenePhase != .background else { return }
                    await reloader.run()
                }
        }
    }

    /// Every build uses live data. Unit tests run inside the app, so the test host uses generated
    /// departures instead: launching it would otherwise download data. XCTest sets
    /// `XCTestConfigurationFilePath` in the host's environment, also for Swift Testing.
    static func makeDataSource(environment: [String: String]) -> any MetroDataSource {
        let isTestHost = environment["XCTestConfigurationFilePath"] != nil
        guard !isTestHost else { return MockMetroDataSource() }
        return GolemioMetroDataSource(client: GolemioHTTPClient())
    }
}
