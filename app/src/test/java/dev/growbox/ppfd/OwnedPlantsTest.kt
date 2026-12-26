package dev.growbox.ppfd

import dev.growbox.ppfd.model.MAX_OWNED
import dev.growbox.ppfd.model.formatOwned
import dev.growbox.ppfd.model.parseOwned
import dev.growbox.ppfd.model.piecesCount
import dev.growbox.ppfd.model.withCount
import org.junit.Assert.assertEquals
import org.junit.Test

class OwnedPlantsTest {
    private val monstera = findPlantById("monstera")!!
    private val cannabis by lazy { PLANTS.first { it.hasStages } }

    @Test
    fun savesChangesAndRemovesACount() {
        var owned = withCount(emptyMap(), monstera, 1)
        assertEquals(mapOf("monstera" to 1), owned)
        owned = withCount(owned, monstera, 3)
        assertEquals(mapOf("monstera" to 3), parseOwned(formatOwned(owned)))
        owned = withCount(owned, monstera, 0)
        assertEquals("", formatOwned(owned))
        assertEquals(emptyMap<String, Int>(), parseOwned(formatOwned(owned)))
    }

    @Test
    fun keepsTheCountWithinTheLimit() {
        assertEquals(MAX_OWNED, withCount(emptyMap(), monstera, 1_000)["monstera"])
        assertEquals(mapOf("monstera" to MAX_OWNED), parseOwned("monstera:1000"))
    }

    @Test
    fun damagedEntriesAreSkippedAndTheRestKept() {
        val stored = "monstera,epipremnum:x,:4,sansewieria:0,zamiokulkas:-2,nieznana:2,," +
            "filodendron:99999999999,zielistka:2"
        assertEquals(mapOf("zielistka" to 2), parseOwned(stored))
        assertEquals(emptyMap<String, Int>(), parseOwned(null))
        assertEquals(emptyMap<String, Int>(), parseOwned("::::"))
    }

    @Test
    fun cannabisIsNeverOwned() {
        assumeStagedGuide()
        assertEquals(emptyMap<String, Int>(), withCount(emptyMap(), cannabis, 2))
        assertEquals(mapOf("monstera" to 1), parseOwned("${cannabis.id}:2,monstera:1"))
    }

    @Test
    fun piecesAreCountedInPolish() {
        assertEquals(
            listOf("0 sztuk", "1 sztuka", "2 sztuki", "4 sztuki", "5 sztuk", "12 sztuk", "22 sztuki", "112 sztuk"),
            listOf(0, 1, 2, 4, 5, 12, 22, 112).map(::piecesCount),
        )
    }
}
