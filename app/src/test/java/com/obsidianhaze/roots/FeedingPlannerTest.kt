package com.obsidianhaze.roots

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class FeedingPlannerTest {
    private val today = LocalDate.of(2026, 6, 10)

    @Test
    fun describesDatesWithoutCallingThemPlantDiagnoses() {
        assertEquals("Запланировано на сегодня", FeedingPlanner.dueLabel(today, today))
        assertEquals("Просрочено по вашему плану", FeedingPlanner.dueLabel(today.minusDays(1), today))
        assertEquals("Следующая дата: 2026-06-12", FeedingPlanner.dueLabel(today.plusDays(2), today))
    }

    @Test
    fun repeatsOnlyFromAnExplicitUserSuppliedCycle() {
        assertEquals(today.plusDays(14), FeedingPlanner.nextDateAfterRecordedFeeding(14, today))
        assertNull(FeedingPlanner.nextDateAfterRecordedFeeding(null, today))
        assertThrows(IllegalArgumentException::class.java) {
            FeedingPlanner.nextDateAfterRecordedFeeding(0, today)
        }
    }
}
