package dev.pukan.metroprague.di

import org.junit.Assert.assertTrue
import org.junit.Test

class LiveDeparturesModuleTest {
    @Test
    fun `app builds use live departures`() {
        assertTrue(LiveDeparturesModule.provideLiveDeparturesConfig().useLiveDepartures)
    }
}
