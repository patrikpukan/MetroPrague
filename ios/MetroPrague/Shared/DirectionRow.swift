import SwiftUI

/// What a direction row shows: a line toward a destination and its next departure.
nonisolated struct DirectionRowContent: Identifiable, Equatable, Sendable {
    let direction: Direction
    /// The next departure's headsign, otherwise the terminus name.
    let destination: String
    let display: DepartureDisplay
    let isFavorite: Bool

    var id: Direction { direction }
}

/// A line badge, an optional station name, "To <destination>", the next-departure label, and an
/// optional following-departure label, with a trailing accessory such as a favorite button.
/// VoiceOver reads the text as one element and the accessory separately.
struct DirectionRow<Accessory: View>: View {
    let line: Line
    var stationName: String? = nil
    let destination: String
    let display: DepartureDisplay
    /// The departure after the next one, shown smaller under the next departure when present.
    var following: FollowingDepartureDisplay? = nil
    /// Called when the row is chosen; `nil` makes the row informational.
    var action: (() -> Void)? = nil
    @ViewBuilder var accessory: Accessory

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        HStack(spacing: 12) {
            if let action {
                Button(action: action) { label }
                    .buttonStyle(.plain)
            } else {
                label
            }
            accessory
                .buttonStyle(AccessoryButtonStyle())
        }
    }

    private var label: some View {
        // At accessibility sizes the badge moves above the text, leaving the text the full width.
        let layout =
            dynamicTypeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 8))
            : AnyLayout(HStackLayout(spacing: 12))
        return layout {
            LineBadge(line: line)
            VStack(alignment: .leading, spacing: 2) {
                if let stationName {
                    Text(stationName)
                        .font(.headline)
                }
                Text("To \(destination)")
                Text(display.label)
                    .font(.subheadline.weight(.medium))
                    .monospacedDigit()
                    .accessibilityLabel(display.accessibilityLabel)
                if let following {
                    // Smaller than the countdown but in the primary color: footnote-size text in
                    // `.secondary` falls below a 4.5:1 contrast ratio.
                    Text(following.nextLabel)
                        .font(.footnote)
                        .monospacedDigit()
                }
            }
            Spacer(minLength: 0)
        }
        .contentShape(.rect)
        .accessibilityElement(children: .combine)
    }
}

/// Gives the accessory's buttons a large image and a tap target of at least 44×44 points. The
/// frame is part of the styled button, so the whole target responds to taps, unlike a frame
/// added around the button.
private struct AccessoryButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .imageScale(.large)
            .frame(minWidth: 44, minHeight: 44)
            .contentShape(.rect)
            .opacity(configuration.isPressed ? 0.5 : 1)
    }
}

#Preview {
    List {
        DirectionRow(
            line: .a, destination: "Depo Hostivař", display: .countdown(minutes: 3, seconds: 7),
            action: {}
        ) {
            FavoriteButton(isFavorite: true) {}
        }
        DirectionRow(
            line: .b, stationName: "Anděl", destination: "Zličín",
            display: .countdown(minutes: 0, seconds: 42), following: .inMinutes(5)
        ) {
            FavoriteButton(isFavorite: true) {}
        }
        DirectionRow(line: .c, stationName: "Muzeum", destination: "Háje", display: .stale) {
            FavoriteButton(isFavorite: false) {}
        }
    }
}
