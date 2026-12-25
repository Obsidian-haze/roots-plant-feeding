package com.obsidianhaze.roots

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantCatalogTest {
    @Test
    fun includesAtLeastThirtyOneUniquePlants() {
        assertTrue(Plants.all.size >= 31)
        assertEquals(Plants.all.size, Plants.all.map { it.name }.distinct().size)
    }

    @Test
    fun onlyOffersSupportedGrowthStages() {
        val supportedStages = setOf("Вегетация", "Цветение", "Плодоношение")
        assertTrue(Plants.all.all { it.stages.isNotEmpty() && it.stages.all(supportedStages::contains) })
        assertTrue(Plants.all.first { it.name == "Базилик" }.stages.none { it == "Плодоношение" })
    }
}
