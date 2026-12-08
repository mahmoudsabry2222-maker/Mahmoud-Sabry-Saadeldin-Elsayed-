package com.example

import com.example.core.calculators.ConcentrationUnit
import com.example.core.calculators.DoseCalculationOutcome
import com.example.core.calculators.DoseCalculationRequest
import com.example.core.calculators.DoseRoute
import com.example.core.calculators.DoseUnit
import com.example.core.calculators.VeterinaryCalculators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VeterinaryCalculatorsDoseTest {

    @Test
    fun areUnitsCompatible_validatesMassAndIuRules() {
        assertTrue(VeterinaryCalculators.areUnitsCompatible(DoseUnit.MG_PER_KG, ConcentrationUnit.MG_PER_ML))
        assertTrue(VeterinaryCalculators.areUnitsCompatible(DoseUnit.MCG_PER_KG, ConcentrationUnit.PERCENT_W_V))
        assertTrue(VeterinaryCalculators.areUnitsCompatible(DoseUnit.G, ConcentrationUnit.G_PER_ML))
        assertTrue(VeterinaryCalculators.areUnitsCompatible(DoseUnit.IU_PER_KG, ConcentrationUnit.IU_PER_ML))
        assertTrue(VeterinaryCalculators.areUnitsCompatible(DoseUnit.ML_PER_KG, ConcentrationUnit.MG_PER_ML))

        assertFalse(VeterinaryCalculators.areUnitsCompatible(DoseUnit.IU, ConcentrationUnit.MG_PER_ML))
        assertFalse(VeterinaryCalculators.areUnitsCompatible(DoseUnit.IU_PER_KG, ConcentrationUnit.PERCENT_W_V))
        assertFalse(VeterinaryCalculators.areUnitsCompatible(DoseUnit.MG_PER_KG, ConcentrationUnit.IU_PER_ML))
    }

    @Test
    fun calculateDoseWithUnits_supportsMgPerKgMcgPerKgGAndPercentWv() {
        // 20 kg dog, 12.5 mg/kg PO, 50 mg/mL -> 250 mg total -> 5 mL
        val mgKgOutcome = VeterinaryCalculators.calculateDoseWithUnits(
            DoseCalculationRequest(
                weightKg = 20.0,
                doseValue = 12.5,
                doseUnit = DoseUnit.MG_PER_KG,
                concentrationValue = 50.0,
                concentrationUnit = ConcentrationUnit.MG_PER_ML,
                route = DoseRoute.PO
            )
        ) as DoseCalculationOutcome.Success
        assertEquals(250.0, mgKgOutcome.totalDoseValue, 0.001)
        assertEquals(5.0, mgKgOutcome.volumeMl!!, 0.001)

        // 10 kg dog, 20 mcg/kg IV, 100 mcg/mL -> 200 mcg total -> 2 mL
        val mcgKgOutcome = VeterinaryCalculators.calculateDoseWithUnits(
            DoseCalculationRequest(
                weightKg = 10.0,
                doseValue = 20.0,
                doseUnit = DoseUnit.MCG_PER_KG,
                concentrationValue = 100.0,
                concentrationUnit = ConcentrationUnit.MCG_PER_ML,
                route = DoseRoute.IV
            )
        ) as DoseCalculationOutcome.Success
        assertEquals(200.0, mcgKgOutcome.totalDoseValue, 0.001)
        assertEquals(2.0, mcgKgOutcome.volumeMl!!, 0.001)

        // Total 1 g dose with 2% w/v (20 mg/mL) -> 1000 mg / 20 mg/mL = 50 mL
        val percentOutcome = VeterinaryCalculators.calculateDoseWithUnits(
            DoseCalculationRequest(
                weightKg = null,
                doseValue = 1.0,
                doseUnit = DoseUnit.G,
                concentrationValue = 2.0,
                concentrationUnit = ConcentrationUnit.PERCENT_W_V,
                route = DoseRoute.IV
            )
        ) as DoseCalculationOutcome.Success
        assertEquals(1.0, percentOutcome.totalDoseValue, 0.001)
        assertEquals("g", percentOutcome.totalDoseUnitSymbol)
        assertEquals(50.0, percentOutcome.volumeMl!!, 0.001)
    }

    @Test
    fun calculateDoseWithUnits_supportsDirectVolumeAndIuDosing() {
        // Direct mL/kg without concentration needed
        val mlKgOutcome = VeterinaryCalculators.calculateDoseWithUnits(
            DoseCalculationRequest(
                weightKg = 12.0,
                doseValue = 0.5,
                doseUnit = DoseUnit.ML_PER_KG,
                concentrationValue = null,
                concentrationUnit = ConcentrationUnit.MG_PER_ML,
                route = DoseRoute.SC
            )
        ) as DoseCalculationOutcome.Success
        assertEquals(6.0, mlKgOutcome.volumeMl!!, 0.001)
        assertEquals("mL", mlKgOutcome.totalDoseUnitSymbol)

        // Total mL without weight
        val mlOutcome = VeterinaryCalculators.calculateDoseWithUnits(
            DoseCalculationRequest(
                weightKg = null,
                doseValue = 2.5,
                doseUnit = DoseUnit.ML,
                concentrationValue = null,
                concentrationUnit = ConcentrationUnit.MG_PER_ML,
                route = DoseRoute.OPHTHALMIC
            )
        ) as DoseCalculationOutcome.Success
        assertEquals(2.5, mlOutcome.volumeMl!!, 0.001)

        // IU/kg with IU/mL
        val iuKgOutcome = VeterinaryCalculators.calculateDoseWithUnits(
            DoseCalculationRequest(
                weightKg = 10.0,
                doseValue = 0.2,
                doseUnit = DoseUnit.IU_PER_KG,
                concentrationValue = 20.0,
                concentrationUnit = ConcentrationUnit.IU_PER_ML,
                route = DoseRoute.IM
            )
        ) as DoseCalculationOutcome.Success
        assertEquals(2.0, iuKgOutcome.totalDoseValue, 0.001)
        assertEquals(0.1, iuKgOutcome.volumeMl!!, 0.001)
    }

    @Test
    fun calculateDoseWithUnits_returnsTotalDoseWithoutVolumeWhenConcentrationMissing() {
        val outcome = VeterinaryCalculators.calculateDoseWithUnits(
            DoseCalculationRequest(
                weightKg = 15.0,
                doseValue = 10.0,
                doseUnit = DoseUnit.MG_PER_KG,
                concentrationValue = null,
                concentrationUnit = ConcentrationUnit.MG_PER_ML,
                route = DoseRoute.PO
            )
        ) as DoseCalculationOutcome.Success

        assertEquals(150.0, outcome.totalDoseValue, 0.001)
        assertNull(outcome.volumeMl)
        assertNull(outcome.volumeDisplay)
    }

    @Test
    fun calculateDoseWithUnits_rejectsInvalidZeroNegativeMissingWeightOrIncompatibleUnits() {
        val zeroDose = VeterinaryCalculators.calculateDoseWithUnits(
            DoseCalculationRequest(
                weightKg = 10.0,
                doseValue = 0.0,
                doseUnit = DoseUnit.MG_PER_KG,
                concentrationValue = 50.0,
                concentrationUnit = ConcentrationUnit.MG_PER_ML
            )
        )
        assertTrue(zeroDose is DoseCalculationOutcome.IncompleteOrIncompatible)

        val missingWeightForPerKg = VeterinaryCalculators.calculateDoseWithUnits(
            DoseCalculationRequest(
                weightKg = null,
                doseValue = 5.0,
                doseUnit = DoseUnit.MG_PER_KG,
                concentrationValue = 50.0,
                concentrationUnit = ConcentrationUnit.MG_PER_ML
            )
        )
        assertTrue(missingWeightForPerKg is DoseCalculationOutcome.IncompleteOrIncompatible)

        val incompatible = VeterinaryCalculators.calculateDoseWithUnits(
            DoseCalculationRequest(
                weightKg = 10.0,
                doseValue = 2.0,
                doseUnit = DoseUnit.IU_PER_KG,
                concentrationValue = 10.0,
                concentrationUnit = ConcentrationUnit.MG_PER_ML
            )
        )
        assertTrue(incompatible is DoseCalculationOutcome.IncompleteOrIncompatible)
    }
}
