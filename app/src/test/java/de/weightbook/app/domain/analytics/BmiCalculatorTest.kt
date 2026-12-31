package de.weightbook.app.domain.analytics

import de.weightbook.app.domain.model.BmiCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BmiCalculatorTest {

    @Test
    fun calculatesWhoCategoriesAccurately() {
        val underweight = BmiCalculator.calculate(55.0, 180.0)!!
        assertEquals(BmiCategory.UNDERWEIGHT, underweight.category)
        assertEquals(16.975, underweight.value, 0.01)

        val normal = BmiCalculator.calculate(75.0, 180.0)!!
        assertEquals(BmiCategory.NORMAL, normal.category)
        assertEquals(23.15, normal.value, 0.01)

        val overweight = BmiCalculator.calculate(88.0, 180.0)!!
        assertEquals(BmiCategory.OVERWEIGHT, overweight.category)

        val obese = BmiCalculator.calculate(105.0, 180.0)!!
        assertEquals(BmiCategory.OBESE, obese.category)
    }

    @Test
    fun returnsNullForInvalidOrMissingHeight() {
        assertNull(BmiCalculator.calculate(75.0, null))
        assertNull(BmiCalculator.calculate(75.0, 20.0))
        assertNull(BmiCalculator.calculate(0.0, 180.0))
        assertNull(BmiCalculator.normalWeightRangeKg(null))
    }

    @Test
    fun computesNormalWeightRangeForHeight() {
        val range = BmiCalculator.normalWeightRangeKg(180.0)
        assertNotNull(range)
        assertEquals(59.94, range!!.minKg, 0.05)
        assertEquals(80.68, range.maxKg, 0.05)
    }
}
