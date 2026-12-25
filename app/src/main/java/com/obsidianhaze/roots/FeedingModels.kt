package com.obsidianhaze.roots

data class PlantProfile(
    val id: String,
    val species: String,
    val nickname: String,
    val substrate: String,
    val stage: String,
    val favorite: Boolean = false,
    val archived: Boolean = false,
    val photoPath: String = "",
    val location: String = "",
    val notes: String = "",
    val wateringIntervalDays: Int? = null,
    val lastWatered: String = ""
)

data class UserFertilizer(
    val id: String,
    val name: String,
    val producer: String,
    val form: String,
    val npk: String,
    val extraElements: String,
    val doseValue: String,
    val doseUnit: DoseUnit,
    val instructions: String
)

data class FeedingPlan(
    val id: String,
    val plantId: String,
    val fertilizerId: String,
    val doseValue: Double,
    val doseUnit: DoseUnit,
    val cycleDays: Int?,
    val nextDue: String,
    val active: Boolean = true
)

data class FeedEvent(
    val id: String,
    val plantId: String,
    val fertilizerId: String,
    val date: String,
    val action: String,
    val dose: String,
    val note: String,
    val photoPath: String = ""
)

enum class ThemeChoice(val key: String, val title: String) {
    SYSTEM("system", "Как в системе"),
    LIGHT("light", "Светлая"),
    DARK("dark", "Тёмная");

    companion object {
        fun fromKey(key: String): ThemeChoice = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}
