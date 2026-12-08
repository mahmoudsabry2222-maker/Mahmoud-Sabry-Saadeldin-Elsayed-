package com.example

import com.example.data.calculators.FirestoreDrugReferenceRepository
import com.example.data.calculators.PlumbsCuratedReferences
import com.example.models.Species
import com.example.models.VeterinaryDrugReferenceMessages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlumbsDrugReferenceTest {

    @Test
    fun baselineReferences_havePlumbsProvenanceEditionSectionAndReviewDate() {
        val refs = PlumbsCuratedReferences.baselineReferences
        assertTrue(refs.isNotEmpty())
        refs.forEach { ref ->
            assertTrue("Missing Plumb's attribution on ${ref.id}", ref.sourceAttribution.contains("Plumb", ignoreCase = true))
            assertTrue("Missing edition on ${ref.id}", ref.sourceEdition.isNotBlank())
            assertTrue("Missing section note on ${ref.id}", ref.sourceSectionNote.isNotBlank())
            assertTrue("Missing revision date on ${ref.id}", ref.lastReviewedDate.isNotBlank())
            assertTrue("Baseline entries must be verified: ${ref.id}", ref.isVerifiedReference)
            assertTrue("Baseline entry ${ref.id} needs species protocols", ref.speciesDoses.isNotEmpty())
        }
    }

    @Test
    fun searchAndSpeciesFilter_matchEnglishArabicIngredientAndClass() {
        val refs = PlumbsCuratedReferences.baselineReferences
        val meloxicam = refs.first { it.id == "plumbs_meloxicam" }

        assertTrue(meloxicam.matchesQuery("Meloxicam"))
        assertTrue(meloxicam.matchesQuery("ميلوكسيكام"))
        assertTrue(meloxicam.matchesQuery("COX-2"))
        assertFalse(meloxicam.matchesQuery("NonexistentMolecule"))

        assertTrue(meloxicam.matchesSpecies(Species.CANINE))
        assertTrue(meloxicam.matchesSpecies(Species.BOVINE))
        assertTrue(meloxicam.matchesSpecies(null))
        assertNotNull(meloxicam.protocolForSpecies(Species.FELINE))
    }

    @Test
    fun parseDrugReference_marksMissingAttributionOrUnverifiedRecordsFalseForFallbackWarning() {
        assertEquals(
            "Reference not verified — consult the original handbook.",
            VeterinaryDrugReferenceMessages.UNVERIFIED_FALLBACK_EN
        )

        val unverifiedDoc = mapOf(
            "id" to "remote_draft_drug",
            "drugNameEn" to "Experimental Agent X",
            "activeIngredient" to "Agent X",
            "sourceAttribution" to "",
            "sourceEdition" to "",
            "isVerifiedReference" to true,
            "speciesDoses" to listOf(
                mapOf(
                    "species" to "CANINE",
                    "recommendedDoseRangeText" to "1 mg/kg",
                    "doseUnit" to "MG_PER_KG"
                )
            )
        )
        val parsed = FirestoreDrugReferenceRepository.parseDrugReference("remote_draft_drug", unverifiedDoc)
        assertNotNull(parsed)
        assertFalse("Missing provenance must not remain marked verified", parsed!!.isVerifiedReference)
    }

    @Test
    fun parseDrugReference_preservesVerifiedStateWhenCompleteMetadataProvided() {
        val verifiedDoc = mapOf(
            "id" to "plumbs_cefazolin",
            "drugNameEn" to "Cefazolin Sodium",
            "activeIngredient" to "Cefazolin",
            "sourceAttribution" to "Plumb's Veterinary Drug Handbook",
            "sourceEdition" to "9th Ed.",
            "sourceSectionNote" to "Monograph: Cefazolin",
            "lastReviewedDate" to "2026-02-01",
            "isVerifiedReference" to true,
            "speciesDoses" to listOf(
                mapOf(
                    "species" to "CANINE",
                    "recommendedDoseRangeText" to "22 mg/kg",
                    "prefillDoseMin" to 22.0,
                    "doseUnit" to "MG_PER_KG",
                    "route" to "IV"
                )
            )
        )
        val parsed = FirestoreDrugReferenceRepository.parseDrugReference("plumbs_cefazolin", verifiedDoc)
        assertNotNull(parsed)
        assertTrue(parsed!!.isVerifiedReference)
        assertEquals(1, parsed.speciesDoses.size)
        assertEquals(Species.CANINE, parsed.speciesDoses.first().species)
    }
}
