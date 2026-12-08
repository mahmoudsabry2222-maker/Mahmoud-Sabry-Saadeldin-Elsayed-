package com.example.models

import com.example.core.calculators.ConcentrationUnit
import com.example.core.calculators.DoseRoute
import com.example.core.calculators.DoseUnit

/**
 * Structured veterinary drug dose reference record attributed to an authoritative
 * veterinary pharmacology handbook (primary source: Plumb's Veterinary Drug Handbook).
 *
 * All clinical entries carry explicit edition/section provenance, revision date, and verification state.
 * Entries where [isVerifiedReference] is false must display the mandatory fallback notice:
 * "Reference not verified — consult the original handbook."
 */
data class VeterinaryDrugReference(
    val id: String,
    val drugNameEn: String,
    val drugNameAr: String = "",
    val activeIngredient: String,
    val drugClass: String,
    val speciesDoses: List<SpeciesDoseProtocol>,
    val contraindicationsEn: String,
    val contraindicationsAr: String = "",
    val precautionsEn: String,
    val precautionsAr: String = "",
    val sourceAttribution: String,
    val sourceEdition: String,
    val sourceSectionNote: String,
    val lastReviewedDate: String,
    val isVerifiedReference: Boolean = true
) {
    fun matchesQuery(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isBlank()) return true
        return drugNameEn.lowercase().contains(q) ||
            drugNameAr.lowercase().contains(q) ||
            activeIngredient.lowercase().contains(q) ||
            drugClass.lowercase().contains(q)
    }

    fun matchesSpecies(species: Species?): Boolean {
        if (species == null) return true
        return speciesDoses.any { it.species == species }
    }

    fun protocolForSpecies(species: Species?): SpeciesDoseProtocol? {
        if (species == null) return speciesDoses.firstOrNull()
        return speciesDoses.firstOrNull { it.species == species } ?: speciesDoses.firstOrNull()
    }

    val drugName: String get() = drugNameEn
    val protocols: List<SpeciesDoseProtocol> get() = speciesDoses
    val pharmacologySummary: String get() = drugClass
    val contraindications: List<String>
        get() = contraindicationsEn.split(";").map { it.trim() }.filter { it.isNotBlank() }
    val precautions: List<String>
        get() = precautionsEn.split(";").map { it.trim() }.filter { it.isNotBlank() }
    val sourceTitle: String get() = sourceAttribution
    val sourceSection: String get() = sourceSectionNote
}

data class SpeciesDoseProtocol(
    val species: Species,
    val recommendedDoseRangeText: String,
    val prefillDoseMin: Double? = null,
    val prefillDoseMax: Double? = null,
    val doseUnit: DoseUnit = DoseUnit.MG_PER_KG,
    val typicalConcentration: Double? = null,
    val typicalConcentrationUnit: ConcentrationUnit = ConcentrationUnit.MG_PER_ML,
    val route: DoseRoute = DoseRoute.PO,
    val frequencyEn: String,
    val frequencyAr: String = "",
    val durationEn: String,
    val durationAr: String = "",
    val clinicalNoteEn: String = "",
    val clinicalNoteAr: String = ""
) {
    val doseRangeText: String get() = recommendedDoseRangeText
    val suggestedDoseValue: Double? get() = prefillDoseMin
    val suggestedDoseUnit: DoseUnit get() = doseUnit
    val suggestedConcentrationValue: Double? get() = typicalConcentration
    val suggestedConcentrationUnit: ConcentrationUnit get() = typicalConcentrationUnit
    val frequency: String get() = frequencyEn
    val duration: String get() = durationEn
    val clinicalNotes: String get() = clinicalNoteEn
}

object VeterinaryDrugReferenceMessages {
    const val UNVERIFIED_FALLBACK_EN = "Reference not verified — consult the original handbook."
    const val UNVERIFIED_FALLBACK_AR = "المرجع غير موثق — يرجى الرجوع إلى الدليل الأصلي."
    const val UNVERIFIED_REFERENCE_FALLBACK = UNVERIFIED_FALLBACK_EN
    const val CLINICAL_DISCLAIMER_EN =
        "Clinical Reference Only: Verify patient-specific organ function, formulation concentration, withdrawal times, and current Plumb's Veterinary Drug Handbook monograph prior to administration."
    const val CLINICAL_DISCLAIMER_AR =
        "مرجع إكلينيكي فقط: يجب التحقق من حالة المريض وتركيز المستحضر وفترات السحب ومراجعة دليل Plumb's البيطري قبل إعطاء أي دواء."
    const val CLINICAL_DISCLAIMER = CLINICAL_DISCLAIMER_EN
}
