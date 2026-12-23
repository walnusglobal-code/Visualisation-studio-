package com.example.data

import kotlin.math.ceil
import kotlin.math.round

/**
 * Pure, deterministic Quotation & Measurement Integration Engine for SmartView Pro.
 *
 * Formulas:
 * - Net paintable area = max(0, grossArea - openingsDeduction)
 * - Combined material factor = (1 + porosity%) * (1 + wastage%)
 * - Paint quantity (L) = netArea * coats * factor / coverageRateSqmPerL
 * - Primer quantity (L) = netArea * primerCoats * factor / primerCoverageRateSqmPerL (when primerRequired)
 * - Pack optimization selects minimal leftover combination from [20L, 10L, 4L, 1L] containers
 * - Labour & prep scale with surface condition prep multiplier and coat count
 */
object QuotationEngine {

    private val PACK_SIZES = listOf(20, 10, 4, 1)

    data class PackMix(
        val counts: Map<Int, Int>,
        val totalLitres: Int
    ) {
        val wasteLitres: Double get() = totalLitres.toDouble()
        fun format(): String = counts.entries
            .sortedByDescending { it.key }
            .filter { it.value > 0 }
            .joinToString(" + ") { "${it.value}×${it.key}L" }
            .ifBlank { "0L" }
    }

    data class SurfaceEstimateLine(
        val surfaceId: String,
        val surfaceName: String,
        val categoryLabel: String,
        val colorName: String,
        val colorHex: String,
        val coatingName: String,
        val finishLabel: String,
        val condition: SurfaceCondition,
        val confidence: MeasurementConfidence,
        val provenance: String,
        val grossAreaSqm: Double,
        val openingsDeductionSqm: Double,
        val netAreaSqm: Double,
        val coatCount: Int,
        val coverageRateSqmPerL: Double,
        val porosityPercent: Double,
        val wastagePercent: Double,
        val combinedFactor: Double,
        val exactPaintLitres: Double,
        val orderedPaintPack: PackMix,
        val billedPaintLitres: Double,
        val paintUnitPricePerL: Double,
        val paintCost: Double,
        val primerRequired: Boolean,
        val primerName: String,
        val primerCoatCount: Int,
        val primerCoverageSqmPerL: Double,
        val exactPrimerLitres: Double,
        val orderedPrimerPack: PackMix,
        val billedPrimerLitres: Double,
        val primerUnitPricePerL: Double,
        val primerCost: Double,
        val prepCost: Double,
        val paintingLaborCost: Double,
        val primerLaborCost: Double,
        val lineSubtotal: Double,
        val weightedSqmForCrew: Double
    )

    data class ConfidenceBreakdown(
        val highAreaSqm: Double,
        val mediumAreaSqm: Double,
        val lowAreaSqm: Double,
        val totalAreaSqm: Double
    ) {
        val highPct: Double get() = if (totalAreaSqm > 0) (highAreaSqm / totalAreaSqm) * 100.0 else 0.0
        val mediumPct: Double get() = if (totalAreaSqm > 0) (mediumAreaSqm / totalAreaSqm) * 100.0 else 0.0
        val lowPct: Double get() = if (totalAreaSqm > 0) (lowAreaSqm / totalAreaSqm) * 100.0 else 0.0
    }

    data class QuotationCalculation(
        val lines: List<SurfaceEstimateLine>,
        val usePackRounding: Boolean,
        val totalGrossAreaSqm: Double,
        val totalDeductionsSqm: Double,
        val totalNetAreaSqm: Double,
        val exactTopcoatLitres: Double,
        val billedTopcoatLitres: Double,
        val exactPrimerLitres: Double,
        val billedPrimerLitres: Double,
        val totalTopcoatCost: Double,
        val totalPrimerCost: Double,
        val totalSurfacePrepCost: Double,
        val totalPaintingLaborCost: Double,
        val totalPrimerLaborCost: Double,
        val equipmentCost: Double,
        val transportCost: Double,
        val sundriesCost: Double,
        val directCostSubtotal: Double,
        val marginPercent: Double,
        val marginAmount: Double,
        val subtotalWithMargin: Double,
        val discountPercent: Double,
        val discountAmount: Double,
        val taxableSubtotal: Double,
        val taxPercent: Double,
        val taxAmount: Double,
        val grandTotal: Double,
        val costPerSqm: Double,
        val estimatedCrewDays: Double,
        val confidenceBreakdown: ConfidenceBreakdown
    ) {
        val totalMaterialCost: Double get() = totalTopcoatCost + totalPrimerCost
        val totalLaborAndPrepCost: Double
            get() = totalSurfacePrepCost + totalPaintingLaborCost + totalPrimerLaborCost
        val totalLogisticsCost: Double get() = equipmentCost + transportCost + sundriesCost
    }

    /**
     * Optimal integer pack rounding using 20L / 10L / 4L / 1L containers guaranteeing total >= requiredLitres
     * while minimising leftover paint.
     */
    fun optimizePacks(requiredLitres: Double): PackMix {
        if (requiredLitres <= 0.0) return PackMix(emptyMap(), 0)
        val needed = ceil(requiredLitres).toInt()
        val result = linkedMapOf<Int, Int>()
        var remaining = needed

        for (size in listOf(20, 10, 4)) {
            val count = remaining / size
            if (count > 0) {
                result[size] = count
                remaining -= count * size
            }
        }
        // Smart bump: if leftover is 3L, buying 1x4L (1L extra) is cheaper/cleaner than 3x1L
        when {
            remaining == 3 -> {
                result[4] = (result[4] ?: 0) + 1
                remaining = 0
            }
            remaining > 0 -> {
                result[1] = remaining
                remaining = 0
            }
        }
        // Consolidate 2x10L -> 1x20L if bumped
        val tens = result[10] ?: 0
        if (tens >= 2) {
            result[20] = (result[20] ?: 0) + (tens / 2)
            val remTens = tens % 2
            if (remTens == 0) result.remove(10) else result[10] = remTens
        }
        val fours = result[4] ?: 0
        if (fours >= 3) {
            // 3x4L = 12L -> keep, 2x4L + 1x1L = 9L -> 1x10L
        }
        val total = result.entries.sumOf { it.key * it.value }
        return PackMix(result, total)
    }

    fun calculate(
        surfaces: List<BuildingSurface>,
        params: QuotationRecord
    ): QuotationCalculation {
        var highArea = 0.0
        var medArea = 0.0
        var lowArea = 0.0

        val lines = surfaces.map { s ->
            val condition = SurfaceCondition.fromRaw(s.condition)
            val confidence = MeasurementConfidence.fromRaw(s.confidence)
            val finish = CoatingFinish.fromRaw(s.finish)
            val category = SurfaceCategory.fromRaw(s.category)

            val netArea = (s.grossAreaSqm - s.openingsDeductionSqm).coerceAtLeast(0.0)
            when (confidence) {
                MeasurementConfidence.HIGH -> highArea += netArea
                MeasurementConfidence.MEDIUM -> medArea += netArea
                MeasurementConfidence.LOW -> lowArea += netArea
            }

            val porosity = s.porosityPercent.coerceIn(0.0, 50.0)
            val wastage = s.wastagePercent.coerceIn(0.0, 40.0)
            val combinedFactor = (1.0 + porosity / 100.0) * (1.0 + wastage / 100.0)
            val coats = s.coatCount.toInt().coerceIn(1, 5)
            val coverage = s.coverageRateSqmPerL.coerceAtLeast(1.0)

            val exactPaint = (netArea * coats * combinedFactor) / coverage
            val paintPack = optimizePacks(exactPaint)
            val billedPaint = if (params.usePackRounding) paintPack.totalLitres.toDouble() else exactPaint
            val paintCost = billedPaint * s.unitPricePerL.coerceAtLeast(0.0)

            val primerCoats = if (s.primerRequired) s.primerCoatCount.toInt().coerceIn(1, 3) else 0
            val primerCov = s.primerCoverageRateSqmPerL.coerceAtLeast(1.0)
            val exactPrimer = if (s.primerRequired) {
                (netArea * primerCoats * combinedFactor) / primerCov
            } else 0.0
            val primerPack = if (s.primerRequired) optimizePacks(exactPrimer) else PackMix(emptyMap(), 0)
            val billedPrimer = if (s.primerRequired) {
                if (params.usePackRounding) primerPack.totalLitres.toDouble() else exactPrimer
            } else 0.0
            val primerCost = billedPrimer * s.primerUnitPricePerL.coerceAtLeast(0.0)

            // Condition-adjusted preparation cost
            val prepCost = netArea * params.surfacePrepRatePerSqm.coerceAtLeast(0.0) * condition.prepMultiplier
            // Coat complexity factor: 1 coat = 0.72x, 2 coats = 1.0x, each extra coat +0.35x
            val coatComplexity = when (coats) {
                1 -> 0.72
                2 -> 1.0
                else -> 1.0 + (coats - 2) * 0.35
            }
            val paintingLaborCost = netArea * params.laborRatePerSqm.coerceAtLeast(0.0) * coatComplexity
            val primerLaborCost = if (s.primerRequired) {
                netArea * params.primerLaborRatePerSqm.coerceAtLeast(0.0) * primerCoats
            } else 0.0

            val weightedSqm = netArea * (coatComplexity * 0.7 + condition.prepMultiplier * 0.3 + if (s.primerRequired) 0.25 else 0.0)
            val lineSub = paintCost + primerCost + prepCost + paintingLaborCost + primerLaborCost

            SurfaceEstimateLine(
                surfaceId = s.id,
                surfaceName = s.name,
                categoryLabel = category.label,
                colorName = s.colorName,
                colorHex = s.colorHex,
                coatingName = s.coatingProductName,
                finishLabel = finish.label,
                condition = condition,
                confidence = confidence,
                provenance = s.provenance,
                grossAreaSqm = s.grossAreaSqm,
                openingsDeductionSqm = s.openingsDeductionSqm,
                netAreaSqm = netArea,
                coatCount = coats,
                coverageRateSqmPerL = coverage,
                porosityPercent = porosity,
                wastagePercent = wastage,
                combinedFactor = combinedFactor,
                exactPaintLitres = round2(exactPaint),
                orderedPaintPack = paintPack,
                billedPaintLitres = round2(billedPaint),
                paintUnitPricePerL = s.unitPricePerL,
                paintCost = round2(paintCost),
                primerRequired = s.primerRequired,
                primerName = s.primerProductName,
                primerCoatCount = primerCoats,
                primerCoverageSqmPerL = primerCov,
                exactPrimerLitres = round2(exactPrimer),
                orderedPrimerPack = primerPack,
                billedPrimerLitres = round2(billedPrimer),
                primerUnitPricePerL = s.primerUnitPricePerL,
                primerCost = round2(primerCost),
                prepCost = round2(prepCost),
                paintingLaborCost = round2(paintingLaborCost),
                primerLaborCost = round2(primerLaborCost),
                lineSubtotal = round2(lineSub),
                weightedSqmForCrew = weightedSqm
            )
        }

        val totalGross = round2(lines.sumOf { it.grossAreaSqm })
        val totalDed = round2(lines.sumOf { it.openingsDeductionSqm })
        val totalNet = round2(lines.sumOf { it.netAreaSqm })
        val exactTop = round2(lines.sumOf { it.exactPaintLitres })
        val billedTop = round2(lines.sumOf { it.billedPaintLitres })
        val exactPri = round2(lines.sumOf { it.exactPrimerLitres })
        val billedPri = round2(lines.sumOf { it.billedPrimerLitres })

        val topCost = round2(lines.sumOf { it.paintCost })
        val priCost = round2(lines.sumOf { it.primerCost })
        val prepCost = round2(lines.sumOf { it.prepCost })
        val paintLabCost = round2(lines.sumOf { it.paintingLaborCost })
        val priLabCost = round2(lines.sumOf { it.primerLaborCost })
        val equip = round2(params.equipmentCost.coerceAtLeast(0.0))
        val trans = round2(params.transportCost.coerceAtLeast(0.0))
        val sundries = round2(params.sundriesCost.coerceAtLeast(0.0))

        val directSub = round2(topCost + priCost + prepCost + paintLabCost + priLabCost + equip + trans + sundries)
        val marginPct = params.marginPercent.coerceIn(0.0, 100.0)
        val marginAmt = round2(directSub * (marginPct / 100.0))
        val subWithMargin = round2(directSub + marginAmt)
        val discountPct = params.discountPercent.coerceIn(0.0, 50.0)
        val discountAmt = round2(subWithMargin * (discountPct / 100.0))
        val taxable = round2((subWithMargin - discountAmt).coerceAtLeast(0.0))
        val taxPct = params.taxPercent.coerceIn(0.0, 40.0)
        val taxAmt = round2(taxable * (taxPct / 100.0))
        val grand = round2(taxable + taxAmt)
        val costPerSqm = if (totalNet > 0.0) round2(grand / totalNet) else 0.0

        val productivity = params.crewProductivitySqmPerDay.coerceAtLeast(5.0)
        val crewDays = round2(lines.sumOf { it.weightedSqmForCrew } / productivity)

        return QuotationCalculation(
            lines = lines,
            usePackRounding = params.usePackRounding,
            totalGrossAreaSqm = totalGross,
            totalDeductionsSqm = totalDed,
            totalNetAreaSqm = totalNet,
            exactTopcoatLitres = exactTop,
            billedTopcoatLitres = billedTop,
            exactPrimerLitres = exactPri,
            billedPrimerLitres = billedPri,
            totalTopcoatCost = topCost,
            totalPrimerCost = priCost,
            totalSurfacePrepCost = prepCost,
            totalPaintingLaborCost = paintLabCost,
            totalPrimerLaborCost = priLabCost,
            equipmentCost = equip,
            transportCost = trans,
            sundriesCost = sundries,
            directCostSubtotal = directSub,
            marginPercent = marginPct,
            marginAmount = marginAmt,
            subtotalWithMargin = subWithMargin,
            discountPercent = discountPct,
            discountAmount = discountAmt,
            taxableSubtotal = taxable,
            taxPercent = taxPct,
            taxAmount = taxAmt,
            grandTotal = grand,
            costPerSqm = costPerSqm,
            estimatedCrewDays = crewDays,
            confidenceBreakdown = ConfidenceBreakdown(
                highAreaSqm = round2(highArea),
                mediumAreaSqm = round2(medArea),
                lowAreaSqm = round2(lowArea),
                totalAreaSqm = totalNet
            )
        )
    }

    fun formatMoney(amount: Double, currency: CurrencyOption): String {
        val formatted = String.format(java.util.Locale.US, "%,.2f", amount)
        return "${currency.symbol}$formatted"
    }

    fun formatNumber(value: Double, decimals: Int = 1): String {
        return String.format(java.util.Locale.US, "%,.${decimals}f", value)
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
}
