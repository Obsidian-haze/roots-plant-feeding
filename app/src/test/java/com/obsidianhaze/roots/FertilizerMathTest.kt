package com.obsidianhaze.roots

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FertilizerMathTest {
    @Test
    fun convertsPerLiterDoseToWaterVolume() {
        assertEquals(10.0, FertilizerMath.calculate(2.0, DoseUnit.MILLILITER_PER_LITER, 5.0).amount, 1e-10)
    }

    @Test
    fun convertsMilligramsPerLiterToGrams() {
        val result = FertilizerMath.calculate(1000.0, DoseUnit.MILLIGRAM_PER_LITER, 1.0)
        assertEquals(1000.0, result.amount, 1e-10)
        assertEquals(1.0, result.amount * DoseUnit.MILLIGRAM_PER_LITER.factorToBase, 1e-10)
    }

    @Test
    fun dividesTotalDoseAcrossWaterVolume() {
        assertEquals(0.4, FertilizerMath.calculate(2.0, DoseUnit.GRAM_TOTAL, 5.0).concentrationPerLiter!!, 1e-10)
    }

    @Test
    fun rejectsNegativeDoseAndZeroVolume() {
        assertThrows(IllegalArgumentException::class.java) {
            FertilizerMath.calculate(-1.0, DoseUnit.GRAM_PER_LITER, 1.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FertilizerMath.calculate(1.0, DoseUnit.GRAM_PER_LITER, 0.0)
        }
    }

    @Test
    fun convertsOxideFormsToElementalPercentages() {
        assertEquals(43.64, FertilizerMath.elementalPhosphorusFromP2O5(100.0), 0.02)
        assertEquals(83.01, FertilizerMath.elementalPotassiumFromK2O(100.0), 0.02)
    }
}
