package com.example

import com.example.core.calculators.*
import org.junit.Assert.*
import org.junit.Test

class VeterinaryCalculatorsTest {

    @Test
    fun testDoseCalculation_accurate() {
        // Patient: 10 kg dog, Dose: 5 mg/kg Enrofloxacin, Conc: 50 mg/mL
        val result = VeterinaryCalculators.calculateDose(
            weightKg = 10.0,
            doseMgPerKg = 5.0,
            concentrationMgPerMl = 50.0
        )
        assertEquals(50.0, result.totalDoseMg, 0.01)
        assertEquals(1.0, result.volumeToAdministerMl, 0.01)
    }

    @Test
    fun testDoseCalculation_smallFeline() {
        // Patient: 3.5 kg cat, Dose: 0.2 mg/kg Meloxicam, Conc: 5 mg/mL
        val result = VeterinaryCalculators.calculateDose(
            weightKg = 3.5,
            doseMgPerKg = 0.2,
            concentrationMgPerMl = 5.0
        )
        assertEquals(0.7, result.totalDoseMg, 0.01)
        assertEquals(0.14, result.volumeToAdministerMl, 0.01)
    }

    @Test(expected = IllegalArgumentException::class)
    fun testDoseCalculation_negativeWeightThrows() {
        VeterinaryCalculators.calculateDose(-5.0, 10.0, 50.0)
    }

    @Test
    fun testFluidPlan_maintenanceAndDehydration() {
        // 20 kg dog, 5% dehydrated, 0 ongoing losses, 50 ml/kg/day maintenance
        val plan = VeterinaryCalculators.calculateFluidPlan(
            weightKg = 20.0,
            dehydrationPercent = 5.0,
            ongoingLossesMlPerDay = 0.0,
            maintenanceRateMlKgDay = 50.0,
            replacementHours = 24.0
        )
        // Maintenance = 20 * 50 = 1000 mL
        assertEquals(1000.0, plan.maintenanceMlPerDay, 0.1)
        // Deficit = 20 * 0.05 * 1000 = 1000 mL
        assertEquals(1000.0, plan.dehydrationDeficitMl, 0.1)
        // Total 24 hr = 2000 mL
        assertEquals(2000.0, plan.total24HrVolumeMl, 0.1)
        // Hourly rate = 2000 / 24 = 83.3 mL/hr
        assertEquals(83.3, plan.hourlyRateMlPerHr, 0.2)
    }

    @Test
    fun testCRI_fentanylInfusion() {
        // 10 kg dog, 5 mcg/kg/min, fluid rate 20 mL/hr, 500 mL bag, concentration 0.05 mg/mL (50 mcg/mL)
        val cri = VeterinaryCalculators.calculateCRI(
            doseRate = 5.0,
            doseUnit = CriDoseUnit.UG_KG_MIN,
            weightKg = 10.0,
            fluidRateMlHr = 20.0,
            bagVolumeMl = 500.0,
            drugConcentrationMgMl = 0.05
        )
        // mg/hr = (5 * 10 * 60) / 1000 = 3.0 mg/hr
        // Bag duration = 500 / 20 = 25 hrs
        // Total mg needed = 3.0 * 25 = 75.0 mg
        // Volume = 75.0 / 0.05 = 1500 mL
        assertEquals(75.0, cri.drugToAddMg, 0.1)
        assertEquals(1500.0, cri.drugVolumeToAddMl, 0.1)
        assertEquals(25.0, cri.hoursBagWillLast, 0.1)
    }

    @Test
    fun testRER_and_MER_calculation() {
        // 10 kg dog: RER = 70 * (10)^0.75 = 70 * 5.6234 = ~393.6 kcal/day
        val rer = VeterinaryCalculators.calculateRER(10.0)
        assertEquals(393.6, rer, 0.5)

        // MER for neutered adult dog (1.6 * RER)
        val mer = VeterinaryCalculators.calculateMER(10.0, 1.6)
        assertEquals(629.8, mer, 1.0)
    }

    @Test
    fun testDilutionCalculation() {
        // Dilute 50% Dextrose to 5% in a 500 mL bag
        val dilution = VeterinaryCalculators.calculateDilution(
            stockConcentrationPercent = 50.0,
            desiredConcentrationPercent = 5.0,
            desiredTotalVolumeMl = 500.0
        )
        // Stock volume = (5 * 500) / 50 = 50 mL
        assertEquals(50.0, dilution.stockVolumeMl, 0.01)
        assertEquals(450.0, dilution.diluentVolumeMl, 0.01)
        assertEquals(500.0, dilution.totalVolumeMl, 0.01)
    }

    @Test
    fun testWeightConversion() {
        // 10 kg to lb = 22.05 lb
        val lb = VeterinaryCalculators.convertWeight(10.0, WeightUnit.KILOGRAMS, WeightUnit.POUNDS)
        assertEquals(22.05, lb, 0.05)

        // 22.05 lb back to kg
        val kg = VeterinaryCalculators.convertWeight(22.05, WeightUnit.POUNDS, WeightUnit.KILOGRAMS)
        assertEquals(10.0, kg, 0.05)
    }

    @Test
    fun testGlucoseConversion() {
        // 100 mg/dL to mmol/L = 5.55 mmol/L
        val mmol = VeterinaryCalculators.convertBloodGlucose(100.0, GlucoseUnit.MG_DL, GlucoseUnit.MMOL_L)
        assertEquals(5.55, mmol, 0.05)

        val mgDl = VeterinaryCalculators.convertBloodGlucose(5.55, GlucoseUnit.MMOL_L, GlucoseUnit.MG_DL)
        assertEquals(100.0, mgDl, 0.1)
    }
}
