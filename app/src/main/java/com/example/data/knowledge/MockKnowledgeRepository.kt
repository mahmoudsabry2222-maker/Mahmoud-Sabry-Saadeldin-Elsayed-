package com.example.data.knowledge

import com.example.models.KnowledgeArticle
import com.example.models.KnowledgeCategory
import com.example.models.Reference
import com.example.models.Species
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MockKnowledgeRepository : KnowledgeRepository {

    private val _articles = MutableStateFlow(createInitialArticles())
    override val articles: StateFlow<List<KnowledgeArticle>> = _articles.asStateFlow()

    private val _bookmarkedArticleIds = MutableStateFlow<Set<String>>(setOf("art_1", "art_3"))
    override val bookmarkedArticleIds: StateFlow<Set<String>> = _bookmarkedArticleIds.asStateFlow()

    override fun getArticle(id: String): KnowledgeArticle? {
        return _articles.value.find { it.id == id }
    }

    override fun toggleBookmarkArticle(articleId: String) {
        val currentlyBookmarked = _bookmarkedArticleIds.value.contains(articleId)
        if (currentlyBookmarked) {
            _bookmarkedArticleIds.value = _bookmarkedArticleIds.value - articleId
        } else {
            _bookmarkedArticleIds.value = _bookmarkedArticleIds.value + articleId
        }

        _articles.value = _articles.value.map { item ->
            if (item.id == articleId) {
                item.copy(isBookmarked = !currentlyBookmarked)
            } else item
        }
    }

    override fun searchArticles(
        query: String,
        category: KnowledgeCategory?,
        species: Species?,
        peerReviewedOnly: Boolean,
        bookmarkedOnly: Boolean
    ): List<KnowledgeArticle> {
        val q = query.trim().lowercase()
        return _articles.value.filter { article ->
            val matchesQuery = q.isEmpty() ||
                    article.title.lowercase().contains(q) ||
                    article.summary.lowercase().contains(q) ||
                    article.content.lowercase().contains(q) ||
                    article.tags.any { it.lowercase().contains(q) } ||
                    article.authors.any { it.lowercase().contains(q) }

            val matchesCategory = category == null || article.category == category
            val matchesSpecies = species == null || article.species.contains(species)
            val matchesPeer = !peerReviewedOnly || article.isPeerReviewed
            val matchesBookmarked = !bookmarkedOnly || _bookmarkedArticleIds.value.contains(article.id)

            matchesQuery && matchesCategory && matchesSpecies && matchesPeer && matchesBookmarked
        }
    }

    companion object {
        fun createInitialArticles(): List<KnowledgeArticle> {
            return listOf(
                KnowledgeArticle(
                    id = "art_1",
                    title = "2026 Consensus Guidelines on Canine Cranial Cruciate Ligament Disease: TPLO vs TTA vs Lateral Suture",
                    summary = "A comprehensive multi-center systematic review comparing biomechanical stability, meniscal injury rates, and long-term osteoarthritis progression in canine stifle stabilization techniques.",
                    content = """
# Canine Cranial Cruciate Ligament Rupture (CCLR): Clinical Evidence & Surgical Decision Making

Cranial cruciate ligament rupture remains the most frequent orthopedic cause of pelvic limb lameness in dogs worldwide. Unlike traumatic human ACL injuries, canine CCL disease is predominantly a degenerative progressive arthropathy characterized by chronic synovitis and progressive fiber breakdown.

## 1. Biomechanical Comparison of Techniques
* **Tibial Plateau Leveling Osteotomy (TPLO)**: Neutralizes cranial tibial thrust during weight bearing by rotating the proximal tibial plateau to 5°-6.5°. Demonstrates superior ground reaction force recovery and earlier return to function in large active breeds compared to extracapsular techniques.
* **Tibial Tuberosity Advancement (TTA)**: Positions the patellar tendon angle at 90° relative to the tibial plateau slope. Highly effective for dogs with high tibial plateau angles where excessive TPLO rotation might compromise the patellar tendon alignment.
* **Lateral Fabellotibial Suture (Extracapsular)**: Indicated primarily for smaller dogs (<15 kg), older sedentary patients, or cases where financial or anatomical constraints preclude osteotomy.

## 2. Meniscal Evaluation & Prophylaxis
* Complete visualization via arthrotomy or arthroscopy is mandatory. Up to 40% of chronic CCLR cases present with concurrent medial meniscal bucket-handle tears.
* Prophylactic meniscal release remains controversial; current evidence suggests preserving intact healthy menisci without routine release to minimize articular cartilage peak contact stress.

## 3. Postoperative Rehabilitation Protocol
Early controlled leash walking (weeks 1-4), combined with cryotherapy and passive range of motion, accelerates muscle preservation. Radiographic healing confirmation at 8 weeks is prerequisite prior to off-leash activities.
                    """.trimIndent(),
                    category = KnowledgeCategory.SURGERY,
                    specialty = "Orthopedic Surgery & Sports Medicine",
                    species = listOf(Species.CANINE),
                    authors = listOf("Dr. James Vance, DVM, DACVS", "Dr. Elena Rostova, PhD, DECVS"),
                    publicationYear = 2026,
                    doi = "10.1111/vsu.2026.14920",
                    source = "Veterinary Surgery Journal (Peer Reviewed)",
                    tags = listOf("Surgery", "Orthopedics", "TPLO", "Stifle", "Cruciate"),
                    isPeerReviewed = true,
                    isBookmarked = true,
                    readTimeMinutes = 8,
                    lastUpdated = "March 2026",
                    keyTakeaways = listOf(
                        "TPLO achieves faster limb loading kinetics and lower revision rates in dogs > 20kg.",
                        "Meniscal inspection via arthroscopy significantly decreases late meniscal tear missed diagnoses.",
                        "Multimodal analgesia with perioperative femoral-sciatic nerve blocks reduces systemic opioid requirements."
                    ),
                    references = listOf(
                        Reference(
                            title = "Systematic Review of Surgical Interventions for Canine Cranial Cruciate Ligament Rupture",
                            authors = "Bergh MS, Budsberg SC",
                            source = "Veterinary Surgery",
                            year = 2025
                        )
                    )
                ),
                KnowledgeArticle(
                    id = "art_2",
                    title = "IRIS Staging and Management of Feline Chronic Kidney Disease (CKD): Proteinuria & Hypertension Control",
                    summary = "Updated International Renal Interest Society (IRIS) guidelines for early diagnosis, dietary phosphorus restriction, FGF-23 biomarkers, and blood pressure monitoring in feline geriatrics.",
                    content = """
# Feline Chronic Kidney Disease: IRIS Clinical Protocols

Chronic kidney disease (CKD) affects over 30-40% of cats over 10 years of age. Early intervention targeting secondary complications—such as systemic hypertension, renal proteinuria, and hyperphosphatemia—is proven to extend life expectancy and preserve quality of life.

## 1. Staging by Blood Creatinine and SDMA
* **Stage 1 (Non-Azotemic)**: Creatinine < 1.6 mg/dL, SDMA persistent > 14 µg/dL, impaired urine concentrating ability (USG < 1.035).
* **Stage 2 (Mild Azotemic)**: Creatinine 1.6 - 2.8 mg/dL.
* **Stage 3 (Moderate Azotemic)**: Creatinine 2.9 - 5.0 mg/dL.
* **Stage 4 (Severe Azotemic)**: Creatinine > 5.0 mg/dL.

## 2. Sub-staging Protocols
* **Proteinuria (UPC)**: Non-proteinuric (< 0.2), Borderline (0.2 - 0.4), Proteinuric (> 0.4). Telmisartan (angiotensin receptor blocker) is first-line for feline renal proteinuria.
* **Blood Pressure**: Normal (< 140 mmHg), Pre-hypertensive (140-159 mmHg), Hypertensive (160-179 mmHg), Severe Target Organ Damage risk (≥ 180 mmHg). Amlodipine besylate is the preferred antihypertensive monotherapy.

## 3. Phosphorus Control & Renal Diets
Serum phosphorus should be maintained < 4.5 mg/dL for Stage 1/2 and < 5.0 mg/dL for Stage 3. Early transition to phosphate-restricted therapeutic renal diets provides the single highest survival benefit in feline CKD.
                    """.trimIndent(),
                    category = KnowledgeCategory.INTERNAL_MEDICINE,
                    specialty = "Feline Internal Medicine & Nephrology",
                    species = listOf(Species.FELINE),
                    authors = listOf("Dr. Catherine Dupont, DVM, DECVIM-CA", "Prof. Alistair Ross"),
                    publicationYear = 2026,
                    doi = "10.1177/1098612X2612",
                    source = "Journal of Feline Medicine and Surgery",
                    tags = listOf("Nephrology", "Feline", "CKD", "IRIS", "Hypertension"),
                    isPeerReviewed = true,
                    isBookmarked = false,
                    readTimeMinutes = 6,
                    lastUpdated = "January 2026",
                    keyTakeaways = listOf(
                        "Therapeutic renal diets with phosphorus restriction double median survival time in feline CKD.",
                        "Telmisartan provides selective AT1 receptor blockade, reducing proteinuria without triggering reflex aldosterone rebound.",
                        "Amlodipine remains first-choice for systemic hypertension (systolic BP > 160 mmHg)."
                    ),
                    references = listOf(
                        Reference(
                            title = "IRIS Staging of CKD in Dogs and Cats",
                            authors = "Polzin DJ, et al.",
                            source = "International Renal Interest Society",
                            year = 2025
                        )
                    )
                ),
                KnowledgeArticle(
                    id = "art_3",
                    title = "Equine Colic Decision Matrix: Medical vs Immediate Exploratory Laparotomy",
                    summary = "Evidence-based triage criteria evaluating heart rate, peritoneal fluid lactate, transrectal ultrasound findings, and gastric reflux in equine acute abdomen.",
                    content = """
# Equine Acute Abdomen: Surgical Triage Protocol

Rapid differentiation between medical spasmodic colic and strangulating surgical lesions within the first 60 minutes is critical for equine survival. Delaying referral for strangulating small intestinal volvulus or large colon torsion significantly reduces postoperative prognosis.

## Key Surgical Indicators
1. **Intractable Pain**: Unrelenting pain unresponsive to single doses of flunixin meglumine or detomidine.
2. **Abdominal Paracentesis Lactate**: Peritoneal fluid lactate > 4.0 mmol/L or peritoneal:plasma lactate ratio > 2.0 indicates strangulating ischemia.
3. **Nasogastric Decompression**: Net reflux > 2-4 liters with foul odor indicates small intestinal ileus / obstruction.
4. **Transabdominal FLASH Ultrasound**: Distended, thick-walled (>4mm) amotile small intestinal loops or non-visualized left kidney due to nephrosplenic entrapment.
                    """.trimIndent(),
                    category = KnowledgeCategory.EQUINE,
                    specialty = "Equine Surgery & Emergency Medicine",
                    species = listOf(Species.EQUINE),
                    authors = listOf("Dr. Ahmed Hassan, DVM, Dipl. Equine Surgery"),
                    publicationYear = 2025,
                    doi = "10.2746/042516425X",
                    source = "Equine Veterinary Journal (EVJ)",
                    tags = listOf("Equine", "Colic", "Surgery", "Emergency", "Laparotomy"),
                    isPeerReviewed = true,
                    isBookmarked = true,
                    readTimeMinutes = 7,
                    lastUpdated = "February 2026",
                    keyTakeaways = listOf(
                        "Peritoneal lactate is the single most sensitive on-farm biomarker for intestinal strangulation.",
                        "Gastric reflux must be evacuated prior to general anesthesia to prevent fatal gastric rupture.",
                        "Post-operative flunixin meglumine and lidocaine CRI mitigate endotoxemia and ileus."
                    ),
                    references = listOf(
                        Reference(
                            title = "Peritoneal Lactate as a Predictor of Strangulating Colic in the Horse",
                            authors = "Latson KM, et al.",
                            source = "Equine Veterinary Journal",
                            year = 2024
                        )
                    )
                ),
                KnowledgeArticle(
                    id = "art_4",
                    title = "Bovine Left Displaced Abomasum (LDA): Percutaneous Toggle Pin vs Right Flank Omentopexy",
                    summary = "Comparative clinical trial on return to peak milk production, recurrence rate, and surgical complications between minimally invasive toggle-pin fixation and standing laparotomy.",
                    content = """
# Bovine Left Displaced Abomasum (LDA): Management Strategies

Left displaced abomasum (LDA) predominantly affects high-producing dairy cows during the immediate post-partum transition period (first 30-45 days post-calving). Metabolic triggers include subclinical ketosis, hypocalcemia, and high-concentrate diet ruminal atony.

## Clinical Diagnosis & Auscultation
* Characteristic high-pitched "ping" during concurrent auscultation and percussion over the left 9th-12th ribs along the line from the hip to the elbow.
* Lip-curl (Flehmen) and scant dark pasty manure.

## Surgical Correction Methods
* **Right Paralumbar Fossa Omentopexy (Dirksen / Utrecht method)**: Gold standard direct visualization technique. Enables thorough abdominal exploration for concurrent peritonitis, metritis, or hepatic lipidosis.
* **Percutaneous Toggle-Pin Fixation (Grymer-Sterner technique)**: Closed roll-and-toggle method. Highly cost-effective and rapid for uncomplicated field cases, with 88-92% success rate when performed by trained clinicians.
                    """.trimIndent(),
                    category = KnowledgeCategory.LARGE_ANIMAL,
                    specialty = "Bovine Herd Health & Surgery",
                    species = listOf(Species.BOVINE),
                    authors = listOf("Dr. Mark Hansen, DVM", "Dr. Klaus Becker"),
                    publicationYear = 2025,
                    doi = "10.3168/jds.2025.1189",
                    source = "Journal of Dairy Science",
                    tags = listOf("Bovine", "LDA", "Dairy", "Ruminants", "Surgery"),
                    isPeerReviewed = true,
                    isBookmarked = false,
                    readTimeMinutes = 5,
                    lastUpdated = "2025",
                    keyTakeaways = listOf(
                        "Early detection within 48 hours of onset preserves lactation yield.",
                        "Concurrent IV hypertonic saline (7.2% NaCl) plus calcium borogluconate improves abomasal smooth muscle contractility."
                    ),
                    references = listOf(
                        Reference(
                            title = "Comparison of surgical techniques for left displaced abomasum in dairy cattle",
                            authors = "Wittek T, et al.",
                            source = "Journal of the American Veterinary Medical Association",
                            year = 2024
                        )
                    )
                )
            )
        }
    }
}
