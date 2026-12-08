package com.example.core.calculators

import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

enum class DoseUnit(
    val symbol: String,
    val labelEn: String,
    val labelAr: String,
    val isWeightBased: Boolean,
    val isVolumeUnit: Boolean,
    val isIuUnit: Boolean
) {
    ML("mL", "mL (Volume)", "مل (حجم)", isWeightBased = false, isVolumeUnit = true, isIuUnit = false),
    ML_PER_KG("mL/kg", "mL/kg", "مل/كجم", isWeightBased = true, isVolumeUnit = true, isIuUnit = false),
    MG("mg", "mg (Total Mass)", "ملجم (جرعة كلية)", isWeightBased = false, isVolumeUnit = false, isIuUnit = false),
    MG_PER_KG("mg/kg", "mg/kg", "ملجم/كجم", isWeightBased = true, isVolumeUnit = false, isIuUnit = false),
    MCG_PER_KG("mcg/kg", "mcg/kg", "ميكروجرام/كجم", isWeightBased = true, isVolumeUnit = false, isIuUnit = false),
    G("g", "g (Total Mass)", "جم (جرعة كلية)", isWeightBased = false, isVolumeUnit = false, isIuUnit = false),
    IU("IU", "IU (Total Units)", "وحدة دولية (كلية)", isWeightBased = false, isVolumeUnit = false, isIuUnit = true),
    IU_PER_KG("IU/kg", "IU/kg", "وحدة دولية/كجم", isWeightBased = true, isVolumeUnit = false, isIuUnit = true);

    val label: String get() = symbol
    val perKg: Boolean get() = isWeightBased
}

enum class ConcentrationUnit(
    val symbol: String,
    val labelEn: String,
    val labelAr: String,
    val isIuUnit: Boolean
) {
    MG_PER_ML("mg/mL", "mg/mL", "ملجم/مل", isIuUnit = false),
    MCG_PER_ML("mcg/mL", "mcg/mL", "ميكروجرام/مل", isIuUnit = false),
    G_PER_ML("g/mL", "g/mL", "جم/مل", isIuUnit = false),
    PERCENT_W_V("% (10 mg/mL per 1%)", "% w/v", "% تركيز", isIuUnit = false),
    IU_PER_ML("IU/mL", "IU/mL", "وحدة دولية/مل", isIuUnit = true);

    val label: String get() = symbol
}

enum class DoseRoute(val code: String, val labelEn: String, val labelAr: String) {
    PO("PO", "Oral (PO)", "فموي (PO)"),
    IV("IV", "Intravenous (IV)", "وريدي (IV)"),
    IM("IM", "Intramuscular (IM)", "عضلي (IM)"),
    SC("SC", "Subcutaneous (SC)", "تحت الجلد (SC)"),
    TOPICAL("Topical", "Topical", "موضعي"),
    OPHTHALMIC("Ophthalmic", "Ophthalmic", "عيني"),
    OTIC("Otic", "Otic", "أذني");

    val displayLabel: String get() = code
}

data class DoseCalculationRequest(
    val weightKg: Double?,
    val doseValue: Double?,
    val doseUnit: DoseUnit,
    val concentrationValue: Double?,
    val concentrationUnit: ConcentrationUnit,
    val route: DoseRoute = DoseRoute.PO
)

sealed class DoseCalculationOutcome {
    data class Success(
        val totalDoseDisplay: String,
        val totalDoseValue: Double,
        val totalDoseUnitSymbol: String,
        val volumeMl: Double?,
        val volumeDisplay: String?,
        val route: DoseRoute,
        val notesEn: String,
        val notesAr: String
    ) : DoseCalculationOutcome()

    data class IncompleteOrIncompatible(
        val messageEn: String,
        val messageAr: String
    ) : DoseCalculationOutcome()
}

data class FluidTherapyResult(
    val maintenanceMlPerDay: Double,
    val deficitMlTotal: Double,
    val total24hMl: Double,
    val mlPerHour: Double,
    val dropsPerMin: Double
)

data class RbcTransfusionResult(
    val wholeBloodMl: Double,
    val packedRbcMl: Double
)

data class DoseResult(
    val totalDoseMg: Double,
    val volumeToAdministerMl: Double
)

data class FluidPlanResult(
    val maintenanceMlPerDay: Double,
    val dehydrationDeficitMl: Double,
    val ongoingLossesMl: Double,
    val total24HrVolumeMl: Double,
    val hourlyRateMlPerHr: Double,
    val dripRate15GttPerSec: Double,
    val dripRate60GttPerSec: Double
)

enum class CriDoseUnit {
    UG_KG_MIN,
    MG_KG_HR
}

data class CriPlanResult(
    val drugToAddMg: Double,
    val drugVolumeToAddMl: Double,
    val hoursBagWillLast: Double,
    val summaryInstruction: String
)

data class DilutionResult(
    val stockVolumeMl: Double,
    val diluentVolumeMl: Double,
    val totalVolumeMl: Double
)

enum class WeightUnit { KILOGRAMS, POUNDS }
enum class GlucoseUnit { MG_DL, MMOL_L }

/**
 * Evidence-based veterinary clinical calculators with strict unit compatibility validation.
 * Calculations are strictly mathematical based on clinician-supplied parameters; clinical doses
 * must be verified against peer-reviewed handbooks such as Plumb's Veterinary Drug Handbook.
 */
object VeterinaryCalculators {

    /**
     * Backward-compatible helper calculating (totalDoseMg, volumeToAdministerMl) for mg/kg with mg/mL.
     */
    fun calculateDose(
        weightKg: Double,
        doseMgPerKg: Double,
        concentrationMgPerMl: Double
    ): DoseResult {
        require(weightKg > 0.0 && doseMgPerKg > 0.0 && concentrationMgPerMl > 0.0) {
            "Weight, dose, and concentration must all be greater than zero."
        }
        val totalMg = round(weightKg * doseMgPerKg, 3)
        val volumeMl = round(totalMg / concentrationMgPerMl, 3)
        return DoseResult(totalDoseMg = totalMg, volumeToAdministerMl = volumeMl)
    }

    fun calculateFluidPlan(
        weightKg: Double,
        dehydrationPercent: Double,
        ongoingLossesMlPerDay: Double = 0.0,
        maintenanceRateMlKgDay: Double = 50.0,
        replacementHours: Double = 24.0
    ): FluidPlanResult {
        require(weightKg > 0.0 && dehydrationPercent >= 0.0 && replacementHours > 0.0) {
            "Weight and replacement hours must be positive."
        }
        val maintenance = round(weightKg * maintenanceRateMlKgDay, 1)
        val deficit = round(weightKg * (dehydrationPercent / 100.0) * 1000.0, 1)
        val total = round(maintenance + deficit + ongoingLossesMlPerDay.coerceAtLeast(0.0), 1)
        val hourly = round(total / replacementHours, 2)
        val drip15 = round((hourly * 15.0) / 3600.0, 2)
        val drip60 = round((hourly * 60.0) / 3600.0, 2)
        return FluidPlanResult(
            maintenanceMlPerDay = maintenance,
            dehydrationDeficitMl = deficit,
            ongoingLossesMl = round(ongoingLossesMlPerDay.coerceAtLeast(0.0), 1),
            total24HrVolumeMl = total,
            hourlyRateMlPerHr = hourly,
            dripRate15GttPerSec = drip15,
            dripRate60GttPerSec = drip60
        )
    }

    fun calculateCRI(
        doseRate: Double,
        doseUnit: CriDoseUnit,
        weightKg: Double,
        fluidRateMlHr: Double,
        bagVolumeMl: Double,
        drugConcentrationMgMl: Double
    ): CriPlanResult {
        require(
            doseRate > 0.0 && weightKg > 0.0 && fluidRateMlHr > 0.0 &&
                bagVolumeMl > 0.0 && drugConcentrationMgMl > 0.0
        ) {
            "All CRI inputs must be greater than zero."
        }
        val mgPerHr = when (doseUnit) {
            CriDoseUnit.UG_KG_MIN -> (doseRate * weightKg * 60.0) / 1000.0
            CriDoseUnit.MG_KG_HR -> doseRate * weightKg
        }
        val hours = round(bagVolumeMl / fluidRateMlHr, 2)
        val drugToAddMg = round(mgPerHr * hours, 2)
        val drugVolumeToAddMl = round(drugToAddMg / drugConcentrationMgMl, 2)
        return CriPlanResult(
            drugToAddMg = drugToAddMg,
            drugVolumeToAddMl = drugVolumeToAddMl,
            hoursBagWillLast = hours,
            summaryInstruction = "Add $drugVolumeToAddMl mL ($drugToAddMg mg) to $bagVolumeMl mL bag; infuse at $fluidRateMlHr mL/hr (${hours}h duration)."
        )
    }

    fun calculateRER(weightKg: Double): Double {
        require(weightKg > 0.0) { "Weight must be positive." }
        return round(70.0 * weightKg.pow(0.75), 1)
    }

    fun calculateMER(weightKg: Double, factor: Double): Double {
        return round(calculateRER(weightKg) * factor, 1)
    }

    fun calculateDilution(
        stockConcentrationPercent: Double,
        desiredConcentrationPercent: Double,
        desiredTotalVolumeMl: Double
    ): DilutionResult {
        require(
            stockConcentrationPercent > desiredConcentrationPercent &&
                desiredConcentrationPercent > 0.0 &&
                desiredTotalVolumeMl > 0.0
        ) {
            "Stock concentration must exceed desired concentration and values must be positive."
        }
        val stockVol = round((desiredConcentrationPercent * desiredTotalVolumeMl) / stockConcentrationPercent, 2)
        val diluentVol = round(desiredTotalVolumeMl - stockVol, 2)
        return DilutionResult(
            stockVolumeMl = stockVol,
            diluentVolumeMl = diluentVol,
            totalVolumeMl = round(desiredTotalVolumeMl, 2)
        )
    }

    fun convertWeight(value: Double, from: WeightUnit, to: WeightUnit): Double {
        if (from == to) return round(value, 2)
        return when (from) {
            WeightUnit.KILOGRAMS -> round(value * 2.20462, 2)
            WeightUnit.POUNDS -> round(value / 2.20462, 2)
        }
    }

    fun convertBloodGlucose(value: Double, from: GlucoseUnit, to: GlucoseUnit): Double {
        if (from == to) return round(value, 2)
        return when (from) {
            GlucoseUnit.MG_DL -> round(value * 0.0555, 2)
            GlucoseUnit.MMOL_L -> round(value / 0.0555, 1)
        }
    }

    fun areUnitsCompatible(doseUnit: DoseUnit, concentrationUnit: ConcentrationUnit): Boolean {
        if (doseUnit.isVolumeUnit) return true
        return doseUnit.isIuUnit == concentrationUnit.isIuUnit
    }

    fun calculateDoseWithUnits(request: DoseCalculationRequest): DoseCalculationOutcome {
        val dose = request.doseValue
        if (dose == null || !dose.isFinite() || dose <= 0.0) {
            return DoseCalculationOutcome.IncompleteOrIncompatible(
                messageEn = "Enter a positive target dose greater than zero.",
                messageAr = "أدخل قيمة جرعة موجبة أكبر من الصفر."
            )
        }

        val weight = request.weightKg
        if (request.doseUnit.isWeightBased && (weight == null || !weight.isFinite() || weight <= 0.0)) {
            return DoseCalculationOutcome.IncompleteOrIncompatible(
                messageEn = "Patient weight (kg) greater than zero is required for ${request.doseUnit.symbol} dosing.",
                messageAr = "مطلوب إدخال وزن الحيوان بالكيلوجرام أكبر من الصفر لجرعة ${request.doseUnit.labelAr}."
            )
        }

        if (!areUnitsCompatible(request.doseUnit, request.concentrationUnit)) {
            return DoseCalculationOutcome.IncompleteOrIncompatible(
                messageEn = "Incompatible units: ${request.doseUnit.symbol} cannot be divided by ${request.concentrationUnit.symbol}.",
                messageAr = "وحدات غير متوافقة: لا يمكن قسمة ${request.doseUnit.symbol} على ${request.concentrationUnit.symbol}."
            )
        }

        // Direct volume dosing (mL or mL/kg)
        if (request.doseUnit.isVolumeUnit) {
            val totalMl = if (request.doseUnit == DoseUnit.ML_PER_KG) {
                dose * (weight ?: 0.0)
            } else {
                dose
            }
            val roundedMl = round(totalMl, 3)
            return DoseCalculationOutcome.Success(
                totalDoseDisplay = "${formatCleanNumber(roundedMl, 3)} mL",
                totalDoseValue = roundedMl,
                totalDoseUnitSymbol = "mL",
                volumeMl = roundedMl,
                volumeDisplay = "${formatCleanNumber(roundedMl, 3)} mL",
                route = request.route,
                notesEn = "Direct volume calculation via ${request.route.code}. Verify target concentration & product label.",
                notesAr = "حساب حجم مباشر عبر مسار ${request.route.labelAr}. يرجى التأكد من تركيز المستحضر الفعلي."
            )
        }

        // Mass or IU dosing
        val rawTotalActive = if (request.doseUnit.isWeightBased) {
            dose * (weight ?: 0.0)
        } else {
            dose
        }

        val baseDoseSymbol = when (request.doseUnit) {
            DoseUnit.MG, DoseUnit.MG_PER_KG -> "mg"
            DoseUnit.MCG_PER_KG -> "mcg"
            DoseUnit.G -> "g"
            DoseUnit.IU, DoseUnit.IU_PER_KG -> "IU"
            DoseUnit.ML, DoseUnit.ML_PER_KG -> "mL"
        }

        // Convert active total dose into mg (or IU if IU-based)
        val totalInMgOrIu = when (request.doseUnit) {
            DoseUnit.MG, DoseUnit.MG_PER_KG -> rawTotalActive
            DoseUnit.MCG_PER_KG -> rawTotalActive / 1000.0
            DoseUnit.G -> rawTotalActive * 1000.0
            DoseUnit.IU, DoseUnit.IU_PER_KG -> rawTotalActive
            DoseUnit.ML, DoseUnit.ML_PER_KG -> rawTotalActive
        }

        val concValue = request.concentrationValue
        val volumeMl: Double? = if (concValue != null && concValue.isFinite() && concValue > 0.0) {
            val concInMgOrIuPerMl = when (request.concentrationUnit) {
                ConcentrationUnit.MG_PER_ML -> concValue
                ConcentrationUnit.MCG_PER_ML -> concValue / 1000.0
                ConcentrationUnit.G_PER_ML -> concValue * 1000.0
                ConcentrationUnit.PERCENT_W_V -> concValue * 10.0 // 1% w/v = 10 mg/mL
                ConcentrationUnit.IU_PER_ML -> concValue
            }
            if (concInMgOrIuPerMl > 0.0) round(totalInMgOrIu / concInMgOrIuPerMl, 3) else null
        } else {
            null
        }

        val roundedTotal = round(rawTotalActive, 3)
        val totalDisplay = "${formatCleanNumber(roundedTotal, 3)} $baseDoseSymbol"
        val volumeDisplay = volumeMl?.let { "${formatCleanNumber(it, 3)} mL" }

        val notesEn = if (volumeMl == null) {
            "Total active dose computed for ${request.route.code}. Enter a positive concentration (${request.concentrationUnit.symbol}) to calculate administration volume (mL)."
        } else {
            "Administer ${volumeDisplay} (${request.route.code}) using ${formatCleanNumber(concValue!!, 3)} ${request.concentrationUnit.symbol} formulation."
        }
        val notesAr = if (volumeMl == null) {
            "تم حساب الجرعة الفعالة الكلية لمسار ${request.route.labelAr}. أدخل تركيزاً موجباً (${request.concentrationUnit.labelAr}) لحساب الحجم بالملليلتر."
        } else {
            "الجرعة الحجمية المحسوبة ${volumeDisplay} عبر مسار ${request.route.labelAr} بتركيز ${formatCleanNumber(concValue!!, 3)} ${request.concentrationUnit.labelAr}."
        }

        return DoseCalculationOutcome.Success(
            totalDoseDisplay = totalDisplay,
            totalDoseValue = roundedTotal,
            totalDoseUnitSymbol = baseDoseSymbol,
            volumeMl = volumeMl,
            volumeDisplay = volumeDisplay,
            route = request.route,
            notesEn = notesEn,
            notesAr = notesAr
        )
    }

    fun formatCleanNumber(value: Double, decimals: Int = 2): String {
        val rounded = round(value, decimals)
        return if (kotlin.math.abs(rounded - rounded.toLong()) < 0.0005) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.${decimals}f", rounded).trimEnd('0').trimEnd('.')
        }
    }

    /**
     * Calculates intravenous fluid resuscitation and 24-hour maintenance requirements.
     */
    fun calculateFluidTherapy(
        weightKg: Double,
        dehydrationPercent: Double,
        ongoingLossMl: Double = 0.0,
        isCat: Boolean = false,
        dripSetFactor: Int = 20 // 20 drops/mL or 60 microdrip
    ): FluidTherapyResult {
        val maintenance = if (isCat) 50.0 * weightKg else 60.0 * weightKg
        val deficit = weightKg * dehydrationPercent * 10.0 // weight(kg) * %dehydration * 10
        val total24h = maintenance + deficit + ongoingLossMl
        val mlPerHour = total24h / 24.0
        val dropsPerMin = (mlPerHour * dripSetFactor) / 60.0

        return FluidTherapyResult(
            maintenanceMlPerDay = round(maintenance, 1),
            deficitMlTotal = round(deficit, 1),
            total24hMl = round(total24h, 1),
            mlPerHour = round(mlPerHour, 1),
            dropsPerMin = round(dropsPerMin, 1)
        )
    }

    /**
     * Resting Energy Requirement (RER) = 70 * (weightKg ^ 0.75)
     * Maintenance Energy Requirement (MER) = RER * illnessFactor
     */
    fun calculateRerAndMer(weightKg: Double, factor: Double = 1.0): Pair<Double, Double> {
        val rer = 70.0 * weightKg.pow(0.75)
        val mer = rer * factor
        return round(rer, 1) to round(mer, 1)
    }

    /**
     * Blood transfusion requirement calculator:
     * Volume = weightKg * factor * desiredPcvRise * (donorPcvAdjustment)
     */
    fun calculateBloodTransfusion(
        recipientWeightKg: Double,
        desiredPcvRise: Double,
        donorPcvPercent: Double = 40.0
    ): RbcTransfusionResult {
        val safeDonorPcv = donorPcvPercent.coerceAtLeast(25.0)
        val wholeBloodMl = (recipientWeightKg * 90.0 * desiredPcvRise) / safeDonorPcv
        val packedRbcMl = (recipientWeightKg * 45.0 * desiredPcvRise) / safeDonorPcv
        return RbcTransfusionResult(
            wholeBloodMl = round(wholeBloodMl, 1),
            packedRbcMl = round(packedRbcMl, 1)
        )
    }

    /**
     * Creatinine (mg/dL <-> umol/L)
     */
    fun convertCreatinineMgDlToUmolL(mgDl: Double): Double = round(mgDl * 88.4, 1)
    fun convertCreatinineUmolLToMgDl(umolL: Double): Double = round(umolL / 88.4, 2)

    /**
     * Glucose (mg/dL <-> mmol/L)
     */
    fun convertGlucoseMgDlToMmolL(mgDl: Double): Double = round(mgDl * 0.0555, 2)
    fun convertGlucoseMmolLToMgDl(mmolL: Double): Double = round(mmolL / 0.0555, 1)

    /**
     * Body Surface Area (m2) for Chemotherapy / Oncology calculations
     * Dogs: K * (weightKg^(2/3)) * 10^-2, where K = 10.1
     * Cats: K = 10.0
     */
    fun calculateBodySurfaceAreaM2(weightKg: Double, isCat: Boolean = false): Double {
        val k = if (isCat) 10.0 else 10.1
        val bsa = k * (weightKg.pow(2.0 / 3.0)) / 100.0
        return round(bsa, 3)
    }

    /**
     * Constant Rate Infusion (CRI): mg to add to bag
     */
    fun calculateCriDrugMgToAdd(
        weightKg: Double,
        doseMcgPerKgPerMin: Double,
        fluidRateMlPerHour: Double,
        bagVolumeMl: Double
    ): Double {
        if (fluidRateMlPerHour <= 0) return 0.0
        val totalMcgPerHour = weightKg * doseMcgPerKgPerMin * 60.0
        val mgPerHour = totalMcgPerHour / 1000.0
        val hoursDuration = bagVolumeMl / fluidRateMlPerHour
        return round(mgPerHour * hoursDuration, 2)
    }

    /**
     * Shock Bolus / Crystalloid Bolus calculator:
     * Dog shock dose = 90 mL/kg (quarter aliquots recommended: 22.5 mL/kg)
     * Cat shock dose = 55 mL/kg (quarter aliquots recommended: 13.75 mL/kg)
     */
    fun calculateShockBolus(weightKg: Double, isCat: Boolean = false): Pair<Double, Double> {
        val totalShock = if (isCat) weightKg * 55.0 else weightKg * 90.0
        val quarterBolus = totalShock / 4.0
        return round(totalShock, 1) to round(quarterBolus, 1)
    }

    /**
     * BUN (mg/dL <-> mmol/L)
     */
    fun convertBunMgDlToMmolL(mgDl: Double): Double = round(mgDl * 0.357, 2)
    fun convertBunMmolLToMgDl(mmolL: Double): Double = round(mmolL / 0.357, 1)

    /**
     * Temperature (C <-> F)
     */
    fun celsiusToFahrenheit(c: Double): Double = round((c * 9.0 / 5.0) + 32.0, 1)
    fun fahrenheitToCelsius(f: Double): Double = round((f - 32.0) * 5.0 / 9.0, 1)

    private fun round(value: Double, decimals: Int): Double {
        val factor = 10.0.pow(decimals.toDouble())
        return (value * factor).roundToInt() / factor
    }
}
