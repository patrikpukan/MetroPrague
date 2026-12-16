import SwiftUI

/// The next departures from one station toward one terminus. Countdowns refresh every second
/// from saved data; nothing is requested.
struct StationDeparturesView: View {
    @State private var model: StationDeparturesModel

    init(route: DepartureRoute, metroData: MetroDataStore, favorites: FavoritesStore) {
        _model = State(
            initialValue: StationDeparturesModel(
                route: route, metroData: metroData, favorites: favorites))
    }

    var body: some View {
        TimelineView(.everySecond) { context in
            let content = model.content(at: context.renderDate)
            List {
                Section {
                    ForEach(content.rows) { row in
                        DepartureRowView(destination: row.destination, display: row.display)
                    }
                } header: {
                    if !content.terminusName.isEmpty {
                        HStack(spacing: 8) {
                            LineBadge(line: model.route.line)
                            Text("To \(content.terminusName)")
                                .font(.headline)
                                .foregroundStyle(.primary)
                        }
                        .accessibilityElement(children: .combine)
                        .accessibilityAddTraits(.isHeader)
                    }
                }
            }
            // Rows that depart slide out instead of jumping.
            .animation(.default, value: content.rows.map(\.id))
            .overlay {
                if let emptyState = content.emptyState {
                    DeparturesUnavailableView(state: emptyState)
                }
            }
        }
        .navigationTitle(model.stationName)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            // Hidden when the station or direction no longer exists.
            if model.direction != nil {
                ToolbarItem(placement: .topBarTrailing) {
                    FavoriteButton(isFavorite: model.isFavorite, toggle: model.toggleFavorite)
                }
            }
        }
    }
}

/// One departure: its destination and time label, read together by VoiceOver.
private struct DepartureRowView: View {
    let destination: String
    let display: DepartureDisplay

    var body: some View {
        HStack {
            Text(destination)
            Spacer()
            Text(display.label)
                .fontWeight(.medium)
                .monospacedDigit()
                .accessibilityLabel(display.accessibilityLabel)
        }
        .accessibilityElement(children: .combine)
    }
}

/// The stale, unavailable, and no-service states, each with its own copy and symbol.
private struct DeparturesUnavailableView: View {
    let state: DepartureDisplay

    var body: some View {
        ContentUnavailableView {
            Label {
                Text(state.label)
            } icon: {
                Image(systemName: systemImage)
            }
        } description: {
            if state == .stale {
                Text("Departure snapshots expire after 5 minutes.")
            }
        }
    }

    private var systemImage: String {
        switch state {
        case .stale: "clock.arrow.circlepath"
        case .unavailable: "exclamationmark.icloud"
        default: "tram"
        }
    }
}

#if DEBUG
    private func previewView(
        _ name: String,
        isFavorite: Bool = false,
        _ board: @escaping @Sendable (String, Date) -> DepartureBoard
    ) -> some View {
        let route = DepartureRoute(stationID: "andel", line: .b, terminusStationID: "zlicin")
        // One suite per preview, so previews never reset each other's favorites.
        let suiteName = "StationDeparturesViewPreview.\(name)"
        let defaults = UserDefaults(suiteName: suiteName)!
        defaults.removePersistentDomain(forName: suiteName)
        let favorites = FavoritesStore(defaults: defaults)
        if isFavorite {
            favorites.add(
                FavoriteKey(
                    stationID: route.stationID, line: route.line,
                    terminusStationID: route.terminusStationID))
        }
        return NavigationStack {
            StationDeparturesView(
                route: route,
                metroData: MetroDataStore(source: FixedMetroDataSource(boards: board)),
                favorites: favorites)
        }
    }

    #Preview("Departures") {
        // Times are fixed when the preview starts, so countdowns tick and the 15-second train
        // departs and slides out.
        let start = Date.now
        return previewView("Departures", isFavorite: true) { stationID, _ in
            DepartureBoard(
                stationID: stationID,
                departures: [10, 15, 200, 600, 4000, 5000].enumerated().map { index, seconds in
                    Departure(
                        tripID: "\(index)", line: .b,
                        headsign: index == 1 ? "Nové Butovice" : "Zličín",
                        scheduled: start.addingTimeInterval(seconds), predicted: nil,
                        delaySeconds: nil, isAtStop: index == 0, isCanceled: index == 3)
                },
                fetchedAt: start)
        }
    }

    #Preview("Not a favorite") {
        previewView("Not a favorite") { stationID, now in
            DepartureBoard(
                stationID: stationID,
                departures: [
                    Departure(
                        tripID: "0", line: .b, headsign: "Zličín",
                        scheduled: now.addingTimeInterval(95), predicted: nil,
                        delaySeconds: nil, isAtStop: false, isCanceled: false)
                ],
                fetchedAt: now)
        }
    }

    #Preview("Stale") {
        previewView("Stale") { stationID, now in
            DepartureBoard(
                stationID: stationID, departures: [], fetchedAt: now.addingTimeInterval(-600))
        }
    }

    #Preview("Unavailable") {
        previewView("Unavailable") { stationID, _ in
            DepartureBoard(stationID: stationID, departures: [], isUnavailable: true)
        }
    }

    #Preview("No service") {
        previewView("No service") { stationID, now in
            DepartureBoard(stationID: stationID, departures: [], fetchedAt: now)
        }
    }
#endif
