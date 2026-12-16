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
        let metroData = MetroDataStore(source: Self.makeDataSource())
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

    /// Live data needs a Golemio key, which only Debug builds can contain. Other builds use
    /// generated departures, as on Android. Unit tests run inside the app, so the test host
    /// never goes live: launching it would otherwise download from Golemio.
    private static func makeDataSource() -> any MetroDataSource {
        let isTestHost = ProcessInfo.processInfo.environment["XCTestConfigurationFilePath"] != nil
        guard !isTestHost, let apiKey = AppConfiguration.main.golemioAPIKey else {
            return MockMetroDataSource()
        }
        return GolemioMetroDataSource(client: GolemioHTTPClient(apiKey: apiKey))
    }
}
