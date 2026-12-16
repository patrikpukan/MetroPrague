# Diacritic-Insensitive Station Search — Android Plan

## Goal

Let a query typed without Czech diacritics find the station ("zlicin" finds "Zličín").

## Spec rules (Must match)

From `docs/product/features/station-search.md` (rule 1) and the 2026-12-16 entry in
`docs/product/decisions.md`:

1. Search matches station names by case- and diacritic-insensitive substring; both the name and
   the query are compared without accents.
2. An empty query does not exclude any station, and the line filter rules are unchanged.

## Implementation

- `ui/screens/search/StationNameMatching.kt`: `foldedForSearch()` decomposes to NFD, strips
  combining marks (`\p{M}`), and lowercases with `Locale.ROOT`; `stationNameMatches(name, query)`
  compares the folded strings by substring.
- `SearchViewModel` uses `stationNameMatches` instead of `contains(ignoreCase = true)`. The filter
  key still uses the raw query, so the scroll-to-top behavior is unchanged.

## Tests

- `StationNameMatchingTest`: ASCII queries find Czech names (Zličín, Nádraží Holešovice,
  Českomoravská, Střížkov), accented queries still match, and non-matches stay excluded.
- `SearchViewModelTest`: diacritic-free and accented queries filter the station list.

## Status

Done.
