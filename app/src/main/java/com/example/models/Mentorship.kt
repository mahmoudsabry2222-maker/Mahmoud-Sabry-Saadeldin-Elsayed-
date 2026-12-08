package com.example.models

enum class MentorshipArea(val displayName: String) {
    SMALL_ANIMAL_SURGERY("Small Animal Soft Tissue & Orthopedic Surgery"),
    EMERGENCY_CRITICAL_CARE("Emergency & Critical Care (ECC)"),
    CLINICAL_PATHOLOGY("Diagnostic Ultrasound & Clinical Pathology"),
    EQUINE_MEDICINE("Equine Sports Medicine & Lameness"),
    EQUINE_LAMENESS("Equine Sports Medicine & Lameness"),
    EXOTICS_AVIAN("Exotics & Avian Clinical Practice"),
    VET_DENTISTRY("Veterinary Dentistry & Maxillofacial"),
    CLINIC_MANAGEMENT("Veterinary Practice Management & Leadership"),
    INTERNAL_MEDICINE("Internal Medicine & Endocrinology"),
    CARDIOLOGY("Veterinary Cardiology & Ultrasound"),
    DERMATOLOGY("Clinical Dermatology & Cytology"),
    LARGE_ANIMAL_HERD("Bovine & Herd Health Management")
}

enum class MentorshipRequestStatus(val displayName: String) {
    PENDING("Pending Review"),
    ACCEPTED("Accepted"),
    REJECTED("Declined"),
    ACTIVE("Active Mentorship"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

data class MentorProfile(
    val id: String,
    val user: User,
    val specialty: String = user.specialty,
    val experienceYears: Int = user.experienceYears,
    val isAvailable: Boolean = true,
    val isOnline: Boolean = true,
    val mentorshipAreas: List<MentorshipArea> = emptyList(),
    val aboutMentorship: String = "",
    val activeMenteesCount: Int = 0,
    val rating: Double = 4.9,
    val qualifications: List<String> = user.certifications,
    val speciesExpertise: List<Species> = listOf(Species.CANINE, Species.FELINE),
    val languages: List<String> = user.languages,
    val isVerified: Boolean = user.verificationStatus == VerificationStatus.VERIFIED,
    val completedSessionsCount: Int = 12
) {
    val name: String get() = user.name
    val professionalTitle: String get() = user.title
    val biography: String get() = aboutMentorship.ifBlank { user.bio }
    val institution: String get() = user.clinicName ?: "Veterinary Specialist Medical Center"
    val yearsExperience: Int get() = experienceYears
    val isVerifiedSpecialist: Boolean get() = isVerified
    val bio: String get() = biography
    val speciesFocus: List<Species> get() = speciesExpertise
    val areas: List<MentorshipArea> get() = mentorshipAreas
    val menteesCount: Int get() = activeMenteesCount
    val availableSlots: Int get() = if (isAvailable) 2 else 0
    val isAcceptingMentees: Boolean get() = isAvailable
}

data class MentorshipRequest(
    val id: String,
    val mentorId: String,
    val menteeId: String,
    val topicArea: MentorshipArea,
    val message: String,
    val status: MentorshipRequestStatus = MentorshipRequestStatus.PENDING,
    val timestamp: String = "Just now",
    val menteeName: String = "Dr. Mentee",
    val mentorName: String = "Dr. Mentor",
    val linkedConversationId: String? = null
) {
    val requestStatus: MentorshipRequestStatus get() = status
    val statusString: String get() = status.name
}
