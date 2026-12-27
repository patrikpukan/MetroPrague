package dev.pukan.metroprague.data.favorites

import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Line
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoritesJsonTest {
    @Test
    fun `round trip keeps the order`() {
        val favorites = listOf(FavoriteKey("muzeum", Line.C, "haje"), FavoriteKey("andel", Line.B, "zlicin"))

        assertEquals(favorites, FavoritesJson.decodeOrNull(FavoritesJson.encode(favorites)))
    }

    @Test
    fun `an empty list is different from unreadable data`() {
        assertEquals(emptyList<FavoriteKey>(), FavoritesJson.decodeOrNull(FavoritesJson.encode(emptyList())))
        assertNull(FavoritesJson.decodeOrNull(null))
        assertNull(FavoritesJson.decodeOrNull("not json"))
    }

    @Test
    fun `an incomplete or unknown record is not an empty list`() {
        assertEquals(
            emptyList<FavoriteKey>(),
            FavoritesJson.decodeCompleteOrNull(FavoritesJson.encode(emptyList())),
        )
        listOf(null, "not json", "{}", """{"version":1}""", """{"favorites":[]}""", """{"version":2,"favorites":[]}""")
            .forEach { assertNull(it, FavoritesJson.decodeCompleteOrNull(it)) }
    }
}
