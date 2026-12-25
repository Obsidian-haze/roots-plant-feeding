package com.obsidianhaze.roots

import java.time.LocalDate

object FeedingPlanner {
    fun dueLabel(nextDue: LocalDate, today: LocalDate = LocalDate.now()): String = when {
        nextDue.isBefore(today) -> "Просрочено по вашему плану"
        nextDue.isEqual(today) -> "Запланировано на сегодня"
        else -> "Следующая дата: $nextDue"
    }

    fun nextDateAfterRecordedFeeding(cycleDays: Int?, today: LocalDate = LocalDate.now()): LocalDate? {
        if (cycleDays == null) return null
        require(cycleDays > 0) { "Интервал должен быть больше нуля." }
        return today.plusDays(cycleDays.toLong())
    }
}
