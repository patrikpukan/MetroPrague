import Foundation

/// Station-name matching for search, ignoring case and diacritics ("zlicin" finds "Zličín").
///
/// It folds both strings the same way as Android: canonical decomposition (NFD), then every
/// Unicode mark removed, then lowercased without a locale. Foundation's `.diacriticInsensitive`
/// is not used because it also folds characters such as the "ﬂ" ligature, which Android keeps.
nonisolated enum StationNameMatching {
    /// Whether `stationName` contains `query`. A query that folds to nothing matches every name.
    static func matches(_ stationName: String, query: String) -> Bool {
        let foldedQuery = fold(query)
        return foldedQuery.isEmpty || fold(stationName).contains(foldedQuery)
    }

    /// `value` decomposed, without marks, and lowercased.
    static func fold(_ value: String) -> String {
        var scalars = String.UnicodeScalarView()
        for scalar in value.decomposedStringWithCanonicalMapping.unicodeScalars {
            switch scalar.properties.generalCategory {
            case .nonspacingMark, .spacingMark, .enclosingMark: continue
            default: scalars.append(scalar)
            }
        }
        return String(scalars).lowercased()
    }
}
