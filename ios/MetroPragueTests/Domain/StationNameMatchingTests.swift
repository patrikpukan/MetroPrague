import Testing

@testable import MetroPrague

@Suite("Station name matching")
struct StationNameMatchingTests {
    @Test(
        "Case and diacritics are ignored on both sides",
        arguments: [
            ("Zličín", "zlicin"), ("Zličín", "ZLIČÍN"), ("Háje", "hájé"),
            ("Nádraží Holešovice", "nadrazi hol"),
            // A decomposed query (Z, l, i, c + combining caron, …) folds the same way.
            ("Zličín", "Zli\u{0063}\u{030C}i\u{0301}n"),
        ])
    func matches(name: String, query: String) {
        #expect(StationNameMatching.matches(name, query: query))
    }

    @Test("Characters that only compatibility mapping would fold still differ, as on Android")
    func ligatureIsKept() {
        #expect(!StationNameMatching.matches("Florenc", query: "\u{FB02}orenc"))
    }

    @Test("A query that folds to nothing matches every name", arguments: ["", "\u{0301}"])
    func emptyAfterFolding(query: String) {
        #expect(StationNameMatching.matches("Muzeum", query: query))
    }

    @Test("A query that is not contained does not match")
    func noMatch() {
        #expect(!StationNameMatching.matches("Zličín", query: "zlicinx"))
    }
}
