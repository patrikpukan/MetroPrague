package dev.pukan.metroprague.ui.screens.search

import java.text.Normalizer
import java.util.Locale

private val combiningMarks = Regex("\\p{M}+")

/** Case- and diacritic-insensitive form used to match station names, so "zlicin" finds "Zličín". */
internal fun String.foldedForSearch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(combiningMarks, "")
        .lowercase(Locale.ROOT)

/** Whether [stationName] contains [query], ignoring case and diacritics. */
internal fun stationNameMatches(stationName: String, query: String): Boolean =
    stationName.foldedForSearch().contains(query.foldedForSearch())
