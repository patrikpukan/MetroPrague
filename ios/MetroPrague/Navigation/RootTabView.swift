import SwiftUI

/// The app's tab bar. Each tab's root view owns its own `NavigationStack`.
///
/// It also refreshes the favorite stations' boards whenever Home becomes the visible screen:
/// on first appearance, when the user switches to Home, and when the app becomes active again
/// on Home. `TabView` keeps visited tabs alive, so this lives here, where the selected tab is
/// known, rather than in `HomeView`.
struct RootTabView: View {
    @State private var selectedTab: AppTab = .home
    @Environment(MetroDataStore.self) private var metroData
    @Environment(FavoritesStore.self) private var favorites
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        TabView(selection: $selectedTab) {
            Tab("Home", systemImage: "house", value: .home) {
                HomeView { selectedTab = .search }
            }
            Tab("Settings", systemImage: "gear", value: .settings) {
                SettingsView()
            }
            // The search role lets the system place and style this as the search tab (trailing).
            Tab("Search", systemImage: "magnifyingglass", value: .search, role: .search) {
                SearchView()
            }
        }
        // `.task(id:)` runs on appearance and again each time `id` changes, so it fires when
        // Home becomes the active screen and is cancelled when Home is left. The store keeps a
        // started refresh running, and its cooldown stops repeated requests.
        .task(id: selectedTab == .home && scenePhase == .active) {
            guard selectedTab == .home, scenePhase == .active else { return }
            await metroData.refreshFavorites(favorites.stationIDs)
        }
    }
}

#Preview {
    RootTabView()
        .environment(MetroDataStore(source: MockMetroDataSource()))
        .environment(FavoritesStore())
        .environment(AppSettings())
}
