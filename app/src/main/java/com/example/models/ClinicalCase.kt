package com.example.models

import java.util.Locale

enum class Species(val displayName: String, val iconName: String) {
    CANINE("Canine (Dog)", "Dog"),
    FELINE("Feline (Cat)", "Cat"),
    EQUINE("Equine (Horse)", "Horse"),
    BOVINE("Bovine (Cattle)", "Cattle"),
    OVINE("Ovine/Caprine", "Sheep/Goat"),
    AVIAN("Avian (Birds)", "Bird"),
    EXOTIC("Exotic Animals", "Exotic")
}

enum class AnimalSex(
    val storageValue: String,
    val labelEn: String,
    val labelAr: String
) {
    MALE("Male", "Male", "ذكر"),
    FEMALE("Female", "Female", "أنثى");

    fun displayLabel(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun normalize(raw: String?): AnimalSex? {
            val cleaned = raw?.trim()?.lowercase(Locale.US).orEmpty()
            if (cleaned.isBlank()) return null
            return when {
                cleaned == "male" || cleaned.startsWith("male ") || cleaned == "m" || cleaned == "ذكر" -> MALE
                cleaned == "female" || cleaned.startsWith("female ") || cleaned == "f" || cleaned == "أنثى" || cleaned == "انثى" -> FEMALE
                else -> null
            }
        }

        fun formatDisplay(raw: String?, isArabic: Boolean): String {
            val normalized = normalize(raw)
            if (normalized != null) {
                return normalized.displayLabel(isArabic)
            }
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isNotBlank()) return trimmed
            return if (isArabic) "غير محدد" else "Unspecified"
        }
    }
}

enum class DiscussionAccessMode(
    val labelEn: String,
    val labelAr: String
) {
    OPEN("Open to All Vets", "مفتوح لجميع الأطباء"),
    RESTRICTED("Restricted (Approved Only)", "مقيّد (للمُصرّح لهم فقط)");

    companion object {
        fun fromStorage(raw: String?): DiscussionAccessMode {
            return values().firstOrNull {
                it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: OPEN
        }
    }
}

data class CaseTimelineStep(
    val stage: String, // e.g. "Day 1 - Presentation", "Day 2 - Ultrasound & Lab", "Day 4 - Surgery", "Day 14 - Follow-up"
    val description: String,
    val dateOrTime: String,
    val findings: String? = null
)

data class CaseDiagnosticAttachment(
    val id: String,
    val title: String,
    val type: String, // "LAB_PANEL", "RADIOGRAPH", "ULTRASOUND", "HISTOPATHOLOGY", "CT_SCAN"
    val summary: String,
    val attachmentUrl: String? = null
)

data class ClinicalCase(
    val id: String, // e.g. "CASE #1024"
    val title: String,
    val author: User,
    val timestamp: String,
    val species: Species,
    val breed: String,
    val age: String,
    val sex: String,
    val weight: String? = null,
    val chiefComplaint: String,
    val medicalHistory: String,
    val clinicalSigns: List<String> = emptyList(),
    val physicalExamination: String,
    val laboratoryResults: String,
    val imagingFindings: String? = null,
    val differentialDiagnosis: List<String> = emptyList(),
    val finalDiagnosis: String? = null,
    val treatmentApproach: String,
    val followUpNotes: String? = null,
    val outcome: String? = null,
    val additionalNotes: String? = null,
    val discussionQuestion: String,
    val timeline: List<CaseTimelineStep> = emptyList(),
    val diagnosticAttachments: List<CaseDiagnosticAttachment> = emptyList(),
    val references: List<Reference> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val dedicatedChatId: String? = null,
    val discussionAccessMode: DiscussionAccessMode = DiscussionAccessMode.OPEN,
    val discussionAllowedUserIds: List<String> = emptyList(),
    val likesCount: Int = 0,
    val commentsCount: Int = 0,
    val savesCount: Int = 0,
    val sharesCount: Int = 0,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val isClosed: Boolean = false,
    val isReported: Boolean = false,
    val comments: List<Comment> = emptyList()
) {
    fun canUserAccessDiscussion(userId: String): Boolean {
        if (userId.isBlank()) return false
        if (author.id == userId) return true
        return when (discussionAccessMode) {
            DiscussionAccessMode.OPEN -> true
            DiscussionAccessMode.RESTRICTED -> discussionAllowedUserIds.contains(userId)
        }
    }
}
