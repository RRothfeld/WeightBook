package de.weightbook.app.domain.analytics

import de.weightbook.app.domain.model.BmiCategory
import de.weightbook.app.domain.model.BmiResult
import de.weightbook.app.domain.model.NormalWeightRange

object BmiCalculator {

    private const val NORMAL_BMI_MIN = 18.5
    private const val NORMAL_BMI_MAX = 24.9
    private const val OVERWEIGHT_BMI_MAX = 29.9

    fun calculate(weightKg: Double, heightCm: Double?): BmiResult? {
        if (heightCm == null || heightCm < 50.0 || heightCm > 280.0 || weightKg <= 0.0) {
            return null
        }
        val heightMeters = heightCm / 100.0
        val bmi = weightKg / (heightMeters * heightMeters)
        val category = when {
            bmi < NORMAL_BMI_MIN -> BmiCategory.UNDERWEIGHT
            bmi < 25.0 -> BmiCategory.NORMAL
            bmi < 30.0 -> BmiCategory.OVERWEIGHT
            else -> BmiCategory.OBESE
        }
        return BmiResult(value = bmi, category = category)
    }

    fun normalWeightRangeKg(heightCm: Double?): NormalWeightRange? {
        if (heightCm == null || heightCm < 50.0 || heightCm > 280.0) {
            return null
        }
        val heightMeters = heightCm / 100.0
        val sq = heightMeters * heightMeters
        return NormalWeightRange(
            minKg = NORMAL_BMI_MIN * sq,
            maxKg = NORMAL_BMI_MAX * sq
        )
    }
}
