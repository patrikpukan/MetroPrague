import SwiftUI

/// A star that adds or removes a favorite, labeled for VoiceOver by what it will do.
///
/// It takes its size from where it is placed: a toolbar sizes it like other toolbar items, and
/// `DirectionRow` gives its accessory a large image and a 44×44 point tap target.
struct FavoriteButton: View {
    let isFavorite: Bool
    let toggle: () -> Void

    var body: some View {
        Button(action: toggle) {
            Label(
                isFavorite ? "Remove from favorites" : "Add to favorites",
                systemImage: isFavorite ? "star.fill" : "star"
            )
            .labelStyle(.iconOnly)
            .foregroundStyle(isFavorite ? Color.accentColor : Color.secondary)
        }
        .accessibilityAddTraits(isFavorite ? .isSelected : [])
    }
}

#Preview {
    NavigationStack {
        Color.clear
            .navigationTitle("Anděl")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    FavoriteButton(isFavorite: true) {}
                }
                ToolbarItem(placement: .topBarLeading) {
                    FavoriteButton(isFavorite: false) {}
                }
            }
    }
}
