package com.example

import com.example.data.BuildingSurface
import com.example.data.MeasurementConfidence
import com.example.data.QuotationEngine
import com.example.data.QuotationRecord
import com.example.data.SurfaceCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuotationEngineTest {

    @Test
    fun optimizePacks_guaranteesCoverageAndMinimisesWaste() {
        assertEquals(0, QuotationEngine.optimizePacks(0.0).totalLitres)
        val mix1 = QuotationEngine.optimizePacks(37.2) // ceil = 38L -> 1x20 + 1x10 + 2x4 = 38L
        assertEquals(38, mix1.totalLitres)
        assertTrue(mix1.totalLitres >= 37.2)

        val mix2 = QuotationEngine.optimizePacks(22.4) // ceil = 23L -> 1x20 + 1x4 = 24L
        assertEquals(24, mix2.totalLitres)
        assertEquals("1×20L + 1×4L", mix2.format())
    }

    @Test
    fun calculate_computesNetAreaPaintPrimerLaborMarginAndTaxAccurately() {
        val surface = BuildingSurface(
            id = "s1",
            name = "Front Facade",
            grossAreaSqm = 200.0,
            openingsDeductionSqm = 40.0, // Net = 160 m²
            condition = SurfaceCondition.CHALKING.name, // prepMultiplier = 1.45
            coatCount = 2L,
            coverageRateSqmPerL = 10.0,
            unitPricePerL = 20.0,
            primerRequired = true,
            primerCoatCount = 1L,
            primerCoverageRateSqmPerL = 10.0,
            primerUnitPricePerL = 10.0,
            porosityPercent = 10.0,
            wastagePercent = 10.0, // factor = 1.1 * 1.1 = 1.21
            confidence = MeasurementConfidence.HIGH.name
        )

        val quote = QuotationRecord(
            usePackRounding = false,
            laborRatePerSqm = 5.0,
            primerLaborRatePerSqm = 2.0,
            surfacePrepRatePerSqm = 4.0,
            crewProductivitySqmPerDay = 80.0,
            equipmentCost = 100.0,
            transportCost = 50.0,
            sundriesCost = 50.0,
            marginPercent = 20.0,
            discountPercent = 10.0,
            taxPercent = 10.0
        )

        val result = QuotationEngine.calculate(listOf(surface), quote)

        // Net area = 160 m²
        assertEquals(160.0, result.totalNetAreaSqm, 0.01)
        // Exact topcoat = 160 * 2 * 1.21 / 10 = 38.72 L
        assertEquals(38.72, result.exactTopcoatLitres, 0.01)
        assertEquals(774.40, result.totalTopcoatCost, 0.01)
        // Exact primer = 160 * 1 * 1.21 / 10 = 19.36 L
        assertEquals(19.36, result.exactPrimerLitres, 0.01)
        assertEquals(193.60, result.totalPrimerCost, 0.01)
        // Prep = 160 * 4.0 * 1.45 = 928.0
        assertEquals(928.0, result.totalSurfacePrepCost, 0.01)
        // Painting labour (2 coats = 1.0x) = 160 * 5.0 = 800.0
        assertEquals(800.0, result.totalPaintingLaborCost, 0.01)
        // Primer labour = 160 * 2.0 = 320.0
        assertEquals(320.0, result.totalPrimerLaborCost, 0.01)
        // Direct cost = 774.4 + 193.6 + 928 + 800 + 320 + 200 = 3216.0
        assertEquals(3216.0, result.directCostSubtotal, 0.01)
        // Margin 20% = 643.2 -> subtotal = 3859.2
        assertEquals(3859.20, result.subtotalWithMargin, 0.01)
        // Discount 10% = 385.92 -> taxable = 3473.28
        assertEquals(3473.28, result.taxableSubtotal, 0.01)
        // Tax 10% = 347.33 -> grand = 3820.61
        assertEquals(3820.61, result.grandTotal, 0.02)
        // Confidence 100% HIGH
        assertEquals(100.0, result.confidenceBreakdown.highPct, 0.01)
    }

    @Test
    fun calculate_clampsDeductionsExceedingGrossAreaToZero() {
        val surface = BuildingSurface(
            id = "s2",
            name = "Small Frame",
            grossAreaSqm = 10.0,
            openingsDeductionSqm = 25.0,
            coatCount = 2L,
            coverageRateSqmPerL = 10.0,
            primerRequired = false
        )
        val result = QuotationEngine.calculate(listOf(surface), QuotationRecord())
        assertEquals(0.0, result.totalNetAreaSqm, 0.001)
        assertEquals(0.0, result.exactTopcoatLitres, 0.001)
    }
}
