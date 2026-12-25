package com.obsidianhaze.roots

import java.time.LocalDate

data class PlantCollectionFilter(
    val query: String = "",
    val favoritesOnly: Boolean = false,
    val showArchived: Boolean = false
)

object PlantCollection {
    fun filter(plants: List<PlantProfile>, options: PlantCollectionFilter): List<PlantProfile> =
        plants.filter { plant ->
            (plant.archived == options.showArchived) &&
                (!options.favoritesOnly || plant.favorite) &&
                (options.query.isBlank() ||
                    plant.nickname.contains(options.query, ignoreCase = true) ||
                    plant.species.contains(options.query, ignoreCase = true) ||
                    plant.location.contains(options.query, ignoreCase = true))
        }

    fun nextWaterDate(plant: PlantProfile): LocalDate? {
        val interval = plant.wateringIntervalDays ?: return null
        require(interval > 0)
        val lastWatered = runCatching { LocalDate.parse(plant.lastWatered) }.getOrNull() ?: return null
        return lastWatered.plusDays(interval.toLong())
    }
}
