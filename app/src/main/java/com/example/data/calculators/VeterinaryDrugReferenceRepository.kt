package com.example.data.calculators

import com.example.core.calculators.ConcentrationUnit
import com.example.core.calculators.DoseRoute
import com.example.core.calculators.DoseUnit
import com.example.core.logging.VetoLogger
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.models.Species
import com.example.models.SpeciesDoseProtocol
import com.example.models.VeterinaryDrugReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Provides Plumb's-attributed veterinary drug dose references from curated baseline records
 * merged with admin-maintained updates in Firestore `/veterinaryDrugReferences`.
 *
 * Unverified or incomplete remote records explicitly preserve `isVerifiedReference = false`
 * so the UI displays the mandatory handbook fallback warning.
 */
interface VeterinaryDrugReferenceRepository {
    val references: StateFlow<List<VeterinaryDrugReference>>
    fun refresh() {}
}

class FirestoreDrugReferenceRepository(
    initialReferences: List<VeterinaryDrugReference> = PlumbsCuratedReferences.baselineReferences,
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    }
) : VeterinaryDrugReferenceRepository {

    private val tag = "FirestoreDrugRefRepo"
    private val _references = MutableStateFlow(initialReferences)
    override val references: StateFlow<List<VeterinaryDrugReference>> = _references.asStateFlow()

    private var activeUserId: String = ""
    private var listenerRegistration: ListenerRegistration? = null

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && listenerRegistration != null) return
        activeUserId = userId
        cleanup()
        if (userId.isNotBlank() && FirestoreAuthGuard.hasActiveSessionFor(userId)) {
            attachListener()
        } else {
            _references.value = PlumbsCuratedReferences.baselineReferences
        }
    }

    override fun refresh() {
        cleanup()
        if (activeUserId.isNotBlank() && FirestoreAuthGuard.hasActiveSessionFor(activeUserId)) {
            attachListener()
        }
    }

    private fun attachListener() {
        val firestore = firestoreProvider() ?: return
        try {
            listenerRegistration = firestore.collection(FirestoreCollections.VETERINARY_DRUG_REFERENCES)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        FirestoreAuthGuard.handleListenerError(tag, "VeterinaryDrugReferences", error) {
                            cleanup()
                        }
                        return@addSnapshotListener
                    }
                    if (snapshot != null && !snapshot.isEmpty) {
                        val remoteRefs = snapshot.documents.mapNotNull { doc ->
                            parseDrugReference(doc.id, doc.data)
                        }
                        if (remoteRefs.isNotEmpty()) {
                            val merged = mergeReferences(
                                baseline = PlumbsCuratedReferences.baselineReferences,
                                remote = remoteRefs
                            )
                            _references.value = merged
                        }
                    }
                }
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Could not attach Firestore drug reference listener: ${e.message}")
        }
    }

    fun cleanup() {
        listenerRegistration?.remove()
        listenerRegistration = null
    }

    companion object {
        fun mergeReferences(
            baseline: List<VeterinaryDrugReference>,
            remote: List<VeterinaryDrugReference>
        ): List<VeterinaryDrugReference> {
            val map = LinkedHashMap<String, VeterinaryDrugReference>()
            baseline.forEach { map[it.id] = it }
            remote.forEach { map[it.id] = it }
            return map.values.sortedBy { it.drugNameEn.lowercase() }
        }

        @Suppress("UNCHECKED_CAST")
        fun parseDrugReference(docId: String, data: Map<String, Any>?): VeterinaryDrugReference? {
            if (data == null) return null
            val drugNameEn = (data["drugNameEn"] as? String)?.trim().orEmpty()
            val activeIngredient = (data["activeIngredient"] as? String)?.trim().orEmpty()
            if (drugNameEn.isBlank() || activeIngredient.isBlank()) return null

            val rawProtocols = data["speciesDoses"] as? List<Map<String, Any>> ?: emptyList()
            val protocols = rawProtocols.mapNotNull { map ->
                val speciesStr = (map["species"] as? String)?.trim().orEmpty()
                val species = Species.values().firstOrNull { it.name.equals(speciesStr, ignoreCase = true) }
                    ?: return@mapNotNull null
                val doseUnit = DoseUnit.values().firstOrNull {
                    it.name.equals(map["doseUnit"] as? String, ignoreCase = true)
                } ?: DoseUnit.MG_PER_KG
                val concUnit = ConcentrationUnit.values().firstOrNull {
                    it.name.equals(map["typicalConcentrationUnit"] as? String, ignoreCase = true)
                } ?: ConcentrationUnit.MG_PER_ML
                val route = DoseRoute.values().firstOrNull {
                    it.name.equals(map["route"] as? String, ignoreCase = true)
                } ?: DoseRoute.PO

                SpeciesDoseProtocol(
                    species = species,
                    recommendedDoseRangeText = (map["recommendedDoseRangeText"] as? String).orEmpty(),
                    prefillDoseMin = (map["prefillDoseMin"] as? Number)?.toDouble(),
                    prefillDoseMax = (map["prefillDoseMax"] as? Number)?.toDouble(),
                    doseUnit = doseUnit,
                    typicalConcentration = (map["typicalConcentration"] as? Number)?.toDouble(),
                    typicalConcentrationUnit = concUnit,
                    route = route,
                    frequencyEn = (map["frequencyEn"] as? String).orEmpty(),
                    frequencyAr = (map["frequencyAr"] as? String).orEmpty(),
                    durationEn = (map["durationEn"] as? String).orEmpty(),
                    durationAr = (map["durationAr"] as? String).orEmpty(),
                    clinicalNoteEn = (map["clinicalNoteEn"] as? String).orEmpty(),
                    clinicalNoteAr = (map["clinicalNoteAr"] as? String).orEmpty()
                )
            }

            val sourceAttribution = (data["sourceAttribution"] as? String)?.trim().orEmpty()
            val sourceEdition = (data["sourceEdition"] as? String)?.trim().orEmpty()
            val explicitVerified = (data["isVerifiedReference"] as? Boolean) ?: false
            val isVerified = explicitVerified &&
                sourceAttribution.isNotBlank() &&
                sourceEdition.isNotBlank() &&
                protocols.isNotEmpty()

            return VeterinaryDrugReference(
                id = (data["id"] as? String)?.takeIf { it.isNotBlank() } ?: docId,
                drugNameEn = drugNameEn,
                drugNameAr = (data["drugNameAr"] as? String).orEmpty(),
                activeIngredient = activeIngredient,
                drugClass = (data["drugClass"] as? String).orEmpty(),
                speciesDoses = protocols,
                contraindicationsEn = (data["contraindicationsEn"] as? String).orEmpty(),
                contraindicationsAr = (data["contraindicationsAr"] as? String).orEmpty(),
                precautionsEn = (data["precautionsEn"] as? String).orEmpty(),
                precautionsAr = (data["precautionsAr"] as? String).orEmpty(),
                sourceAttribution = sourceAttribution,
                sourceEdition = sourceEdition,
                sourceSectionNote = (data["sourceSectionNote"] as? String).orEmpty(),
                lastReviewedDate = (data["lastReviewedDate"] as? String).orEmpty(),
                isVerifiedReference = isVerified
            )
        }
    }
}
