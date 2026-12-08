package com.example.models

enum class KnowledgeCategory(val displayName: String) {
    INTERNAL_MEDICINE("Internal Medicine"),
    SURGERY("Surgery & Orthopedics"),
    EMERGENCY("Emergency & Critical Care"),
    DERMATOLOGY("Dermatology & Cytology"),
    CARDIOLOGY("Cardiology & Ultrasound"),
    NEUROLOGY("Neurology & Neurosurgery"),
    DENTISTRY("Veterinary Dentistry"),
    REPRODUCTION("Theriogenology & Reproduction"),
    PHARMACOLOGY("Pharmacology & Therapeutics"),
    DIAGNOSTIC_IMAGING("Diagnostic Imaging & Radiology"),
    CLINICAL_PATHOLOGY("Clinical Pathology & Lab"),
    LARGE_ANIMAL("Large Animal & Ruminants"),
    EQUINE("Equine Sports Medicine"),
    POULTRY("Poultry & Avian Production"),
    EXOTIC("Exotic Animals & Wildlife"),
    GENERAL("General Veterinary Practice")
}

data class KnowledgeArticle(
    val id: String,
    val title: String,
    val summary: String,
    val content: String,
    val category: KnowledgeCategory,
    val specialty: String,
    val species: List<Species> = emptyList(),
    val authors: List<String>,
    val publicationYear: Int,
    val doi: String? = null,
    val source: String,
    val tags: List<String> = emptyList(),
    val isPeerReviewed: Boolean = true,
    val isBookmarked: Boolean = false,
    val readTimeMinutes: Int = 5,
    val lastUpdated: String = "2026",
    val keyTakeaways: List<String> = emptyList(),
    val references: List<Reference> = emptyList()
)
