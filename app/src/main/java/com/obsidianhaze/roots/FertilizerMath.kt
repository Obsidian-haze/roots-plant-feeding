package com.obsidianhaze.roots

enum class DoseUnit(val label: String, val amountUnit: String, val factorToBase: Double) {
    GRAM_PER_LITER("г/л", "г", 1.0),
    MILLIGRAM_PER_LITER("мг/л", "мг", 0.001),
    MILLILITER_PER_LITER("мл/л", "мл", 1.0),
    GRAM_TOTAL("г на объём", "г", 1.0),
    MILLILITER_TOTAL("мл на объём", "мл", 1.0)
}

data class DoseResult(val amount: Double, val unit: String, val concentrationPerLiter: Double?)

object FertilizerMath {
    fun calculate(dose: Double, unit: DoseUnit, waterLiters: Double): DoseResult {
        require(dose.isFinite() && dose >= 0.0) { "Дозировка должна быть неотрицательным числом." }
        require(waterLiters.isFinite() && waterLiters > 0.0) { "Объём воды должен быть больше нуля." }
        val amount = when (unit) {
            DoseUnit.GRAM_PER_LITER, DoseUnit.MILLIGRAM_PER_LITER,
            DoseUnit.MILLILITER_PER_LITER -> dose * waterLiters
            DoseUnit.GRAM_TOTAL, DoseUnit.MILLILITER_TOTAL -> dose
        }
        val perLiter = when (unit) {
            DoseUnit.GRAM_PER_LITER, DoseUnit.MILLIGRAM_PER_LITER,
            DoseUnit.MILLILITER_PER_LITER -> dose
            DoseUnit.GRAM_TOTAL, DoseUnit.MILLILITER_TOTAL -> dose / waterLiters
        }
        require(amount.isFinite() && perLiter.isFinite()) { "Результат расчёта выходит за допустимый диапазон." }
        return DoseResult(amount, unit.amountUnit, perLiter)
    }

    fun elementalPhosphorusFromP2O5(percentP2O5: Double): Double {
        require(percentP2O5.isFinite() && percentP2O5 >= 0.0)
        return percentP2O5 * (2.0 * 30.973761998) / (2.0 * 30.973761998 + 5.0 * 15.999)
    }

    fun elementalPotassiumFromK2O(percentK2O: Double): Double {
        require(percentK2O.isFinite() && percentK2O >= 0.0)
        return percentK2O * (2.0 * 39.0983) / (2.0 * 39.0983 + 15.999)
    }
}
