package dev.pukan.metroprague.ui.screens.search

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StationNameMatchingTest {

    @Test
    fun `plain ASCII query finds Czech station names`() {
        assertTrue(stationNameMatches("Zličín", "zlicin"))
        assertTrue(stationNameMatches("Nádraží Holešovice", "nadrazi hol"))
        assertTrue(stationNameMatches("Českomoravská", "CESKOMORAV"))
        assertTrue(stationNameMatches("Střížkov", "strizkov"))
        assertTrue(stationNameMatches("Kobylisy", ""))
    }

    @Test
    fun `query with diacritics still matches and non-matches stay excluded`() {
        assertTrue(stationNameMatches("Zličín", "Zličín"))
        assertTrue(stationNameMatches("Zlicin", "zličín"))
        assertFalse(stationNameMatches("Zličín", "zlicinx"))
        assertFalse(stationNameMatches("Háje", "haj e"))
    }
}
