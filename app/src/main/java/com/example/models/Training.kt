package com.example.models

enum class TrainingType(val displayName: String) {
    COURSE("Course"),
    WORKSHOP("Workshop"),
    WEBINAR("Webinar"),
    WET_LAB("Hands-on Wet Lab"),
    SEMINAR("Seminar"),
    CONFERENCE("Conference"),
    CASE_BASED("Case-Based Masterclass")
}

enum class TrainingDifficulty(val displayName: String) {
    BEGINNER("Beginner (Foundation)"),
    INTERMEDIATE("Intermediate (Clinical Practice)"),
    ADVANCED("Advanced (Specialist Prep)"),
    EXPERT("Expert (Fellowship Level)")
}

enum class TrainingStatus(val displayName: String) {
    UPCOMING("Upcoming"),
    LIVE("Live Now"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

enum class TrainingCategory(val displayName: String) {
    ALL("All Fields"),
    SURGERY("Soft Tissue & Orthopedic Surgery"),
    INTERNAL_MEDICINE("Internal Medicine"),
    EMERGENCY("Emergency & Critical Care"),
    IMAGING("Diagnostic Ultrasound & CT"),
    DENTISTRY("Veterinary Dentistry"),
    SMALL_ANIMAL("Small Animal Practice"),
    LARGE_ANIMAL("Large Animal & Cattle"),
    EQUINE("Equine Sports Medicine"),
    EXOTICS("Exotic & Avian Medicine")
}

enum class TrainingFormat(val displayNameEn: String, val displayNameAr: String) {
    IN_PERSON("In-Person", "حضوري"),
    ONLINE("Online / Virtual", "أونلاين / عن بُعد"),
    HYBRID("Hybrid", "مدمج (حضوري وعن بُعد)")
}

enum class TrainingApprovalStatus(val displayName: String) {
    APPROVED("Approved"),
    PENDING_REVIEW("Pending Review"),
    REJECTED("Rejected")
}

enum class TrainingEnrollmentStatus(val displayName: String) {
    CONFIRMED("Confirmed"),
    WAITLISTED("Waitlisted"),
    CANCELLED("Cancelled")
}

data class TrainingEnrollment(
    val id: String = "",
    val trainingId: String,
    val userId: String,
    val userName: String,
    val userEmail: String = "",
    val status: TrainingEnrollmentStatus = TrainingEnrollmentStatus.CONFIRMED,
    val timestamp: Long = System.currentTimeMillis()
)

data class TrainingFilter(
    val query: String = "",
    val category: TrainingCategory = TrainingCategory.ALL,
    val specialty: String? = null,
    val format: TrainingFormat? = null,
    val governorateId: String? = null,
    val cityId: String? = null,
    val freeOnly: Boolean = false,
    val availableSeatsOnly: Boolean = false,
    val userLatitude: Double? = null,
    val userLongitude: Double? = null,
    val maxRadiusKm: Double? = null,
    val approvedOnly: Boolean = true
)

data class TrainingModule(
    val title: String,
    val durationMinutes: Int = 90,
    val description: String = "Comprehensive clinical module covering theoretical review and hands-on case discussion."
)

data class Training(
    val id: String,
    val title: String,
    val titleAr: String = title,
    val trainer: User,
    val description: String,
    val category: TrainingCategory = TrainingCategory.ALL,
    val location: String = "Online / Hybrid",
    val isOnline: Boolean = false,
    val format: TrainingFormat = if (isOnline) TrainingFormat.ONLINE else TrainingFormat.IN_PERSON,
    val duration: String = "2 Days", // e.g. "3 Days (18 Hours)"
    val seatsTotal: Int = 20,
    val seatsLeft: Int = 20,
    val seatsReserved: Int = (seatsTotal - seatsLeft).coerceAtLeast(0),
    val price: Double = 0.0,
    val currency: String = "EGP",
    val startDate: String = "Upcoming",
    val endDate: String = "TBD",
    val registrationDeadline: String? = null,
    val targetAudience: String = "Veterinary practitioners, surgeons, and fresh graduates",
    val prerequisites: List<String> = emptyList(),
    val requirements: List<String> = emptyList(),
    val learningObjectives: List<String> = emptyList(),
    val certificateAvailable: Boolean = true,
    val cpdPoints: Int = 12,
    val rating: Double = 4.9,
    val reviewsCount: Int = 38,
    val isBooked: Boolean = false,
    val isSaved: Boolean = false,
    val isCompleted: Boolean = false,
    val instructorProfessionalTitle: String = trainer.title,
    val specialty: String = trainer.specialty,
    val species: Species? = null,
    val trainingType: TrainingType = TrainingType.WORKSHOP,
    val difficulty: TrainingDifficulty = TrainingDifficulty.INTERMEDIATE,
    val status: TrainingStatus = TrainingStatus.UPCOMING,
    val approvalStatus: TrainingApprovalStatus = TrainingApprovalStatus.APPROVED,
    val accreditationStatus: String = "Accredited (WSAVA / FECAVA Standards)",
    val organization: String = "VETO Veterinary Continuing Education",
    val providerUserId: String? = trainer.id,
    val providerClinicId: String? = null,
    val imagePlaceholder: String? = null,
    val tags: List<String> = emptyList(),
    val syllabus: List<TrainingModule> = listOf(
        TrainingModule("Module 1: Principles, Indications & Pre-Op Assessment", 120, "Detailed evidence-based protocol and anatomy review."),
        TrainingModule("Module 2: Step-by-Step Surgical Technique & Instrumentation", 180, "Live-recorded high-definition demonstration and procedural guide."),
        TrainingModule("Module 3: Post-Op Care, Analgesia & Complication Management", 90, "Practical clinical protocols and case studies.")
    ),
    val venueName: String = "",
    val locationDetail: Location? = null,
    val distanceKm: Double? = null
) {
    val instructor: User get() = trainer
    val maxSeats: Int get() = seatsTotal
    val totalSeats: Int get() = seatsTotal
    val reservedSeats: Int get() = seatsReserved
    val availableSeats: Int get() = seatsLeft
    val isEnrolled: Boolean get() = isBooked
    val date: String get() = startDate
    val type: TrainingType get() = trainingType
}
