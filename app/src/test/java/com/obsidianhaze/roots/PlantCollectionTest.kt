package com.obsidianhaze.roots

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PlantCollectionTest {
    private val plants = listOf(
        PlantProfile("1", "Монстера", "Зелёная", "Почва", "Вегетация", favorite = true),
        PlantProfile("2", "Фикус", "У окна", "Кокос", "Вегетация", archived = true, location = "Гостиная"),
        PlantProfile("3", "Алоэ", "", "Почва", "Вегетация")
    )

    @Test
    fun filtersSearchFavoritesAndArchivedIndependently() {
        assertEquals(listOf("1", "3"), PlantCollection.filter(plants, PlantCollectionFilter()).map { it.id })
        assertEquals(listOf("1"), PlantCollection.filter(plants, PlantCollectionFilter(favoritesOnly = true)).map { it.id })
        assertEquals(listOf("2"), PlantCollection.filter(plants, PlantCollectionFilter(showArchived = true)).map { it.id })
        assertEquals(listOf("2"), PlantCollection.filter(plants, PlantCollectionFilter(query = "Гостиная", showArchived = true)).map { it.id })
    }

    @Test
    fun calculatesWateringDateOnlyFromUserEnteredInterval() {
        val configured = plants.first().copy(wateringIntervalDays = 7, lastWatered = "2026-06-10")
        assertEquals(LocalDate.of(2026, 6, 17), PlantCollection.nextWaterDate(configured))
        assertNull(PlantCollection.nextWaterDate(plants.last()))
    }
}
