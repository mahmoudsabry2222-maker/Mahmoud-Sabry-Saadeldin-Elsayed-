package com.example.models

enum class EmergencyPriority(
    val displayName: String,
    val level: Int, // Higher number = higher priority
    val colorHex: Long,
    val badgeLabel: String
) {
    CRITICAL("Critical", 4, 0xFFDC2626, "CRITICAL (Immediate)"),
    URGENT("Urgent", 3, 0xFFEA580C, "URGENT (< 15 min)"),
    PRIORITY("Priority", 2, 0xFFD97706, "PRIORITY (< 1 hr)"),
    STABLE("Stable", 1, 0xFF0D9488, "STABLE (Consult)")
}

enum class EmergencyCategory(
    val displayName: String,
    val description: String,
    val iconName: String
) {
    TRAUMA("Trauma & Polytrauma", "HBC, falls, fractures, bite wounds, penetrating injury", "Emergency"),
    HEMORRHAGE("Hemorrhage & Bleeding", "Arterial/venous bleeding, hemoabdomen, coagulopathies", "Blood"),
    RESPIRATORY_DISTRESS("Respiratory Distress", "Dyspnea, upper airway obstruction, cyanosis, pneumothorax", "Air"),
    CARDIAC_EMERGENCY("Cardiac Emergency", "Arrhythmias, syncope, acute heart failure, pulmonary edema", "Heart"),
    NEUROLOGICAL_EMERGENCY("Neurological Emergency", "Status epilepticus, acute paralysis, head trauma, herniation", "Psychology"),
    TOXICITY("Toxicity & Envenomation", "Rodenticides, lilies, chocolate, organophosphates, snakebites", "Warning"),
    DYSTOCIA("Dystocia & Reproductive", "Prolonged labor, uterine inertia, uterine prolapse, eclampsia", "Pregnant"),
    SHOCK("Shock & Collapse", "Hypovolemic, septic, anaphylactic, or cardiogenic shock", "Speed"),
    BURN("Thermal & Chemical Burns", "Heat exposure, caustic ingestions, electrical burns", "LocalFireDepartment"),
    HEAT_STROKE("Heat Stroke / Hyperthermia", "Severe environmental hyperthermia, heat prostration", "Thermostat"),
    BLOAT("GDV & Acute Abdomen", "Gastric dilatation-volvulus, mesenteric torsion, septic peritonitis", "Medication"),
    SEVERE_INFECTION("Severe Sepsis & Pyometra", "Open/closed pyometra, parvo shock, necrotizing fasciitis", "BugReport"),
    OTHER("Other Emergency", "Urgent undifferentiated clinical emergency", "Help")
}

enum class EmergencyStatus(
    val displayName: String,
    val colorHex: Long,
    val description: String
) {
    DRAFT("Draft", 0xFF64748B, "Draft case not yet broadcast"),
    SUBMITTED("Submitted", 0xFF0284C7, "Broadcast to emergency network"),
    ACTIVE("Active Emergency", 0xFFDC2626, "Currently seeking urgent clinical recommendations"),
    TRIAGED("Triaged", 0xFFEA580C, "Triage completed with priority score"),
    AWAITING_CONSULTATION("Awaiting Consultation", 0xFFD97706, "Awaiting emergency specialist engagement"),
    IN_CONSULTATION("In Consultation", 0xFF7C3AED, "Specialist active in emergency consultation channel"),
    STABILIZED("Stabilized", 0xFF0D9488, "Immediate vitals and crisis stabilized"),
    ESCALATED("Escalated to ICU / Surgery", 0xFFDC2626, "Escalated for immediate surgery or critical intervention"),
    REFERRED("Referred to ICU / Specialist", 0xFF2563EB, "Transferred to tertiary/ICU facility"),
    RESOLVED("Resolved / Discharged", 0xFF16A34A, "Case resolved with positive or final outcome"),
    ARCHIVED("Archived", 0xFF64748B, "Case closed and archived for clinical records"),
    CLOSED("Closed", 0xFF475569, "Emergency channel concluded")
}

enum class EmergencyRedFlag(
    val displayName: String,
    val description: String,
    val isImmediateLifeThreat: Boolean = true
) {
    RESPIRATORY_DISTRESS("Respiratory Distress / Cyanosis", "Dyspnea, open-mouth breathing, cyanotic mucous membranes, upper airway obstruction", true),
    COLLAPSE_SHOCK("Severe Shock / Collapse", "Severe hypovolemic, septic, or cardiogenic shock, moribund, CRT > 2.5s, weak pulses", true),
    SEVERE_HEMORRHAGE("Active Severe Hemorrhage", "Active arterial/venous bleeding, hemoabdomen, or coagulopathy hemorrhage", true),
    STATUS_EPILEPTICUS("Status Epilepticus / Cluster Seizures", "Continuous seizure activity > 5 min or multiple seizures without regaining consciousness", true),
    ALTERED_CONSCIOUSNESS("Altered Consciousness / Coma", "Comatose, stuporous, or acute brain herniation signs", true),
    SEVERE_TRAUMA("Severe Polytrauma / Flail Chest", "Hit-by-car polytrauma, flail chest segment, open fractures, abdominal evisceration", true),
    SUSPECTED_GDV("Suspected GDV / Gastric Volvulus", "Tense tympanic abdomen, non-productive retching, severe tachycardia & hypotension", true),
    URINARY_OBSTRUCTION("Urethral Obstruction / Anuria", "Blocked cat/dog, tense painful bladder, hyperkalemia risk", true),
    ACUTE_TOXICITY("Acute Toxic Ingestion / Envenomation", "Ingestion of lethal toxin, rodenticide, snakebite, or severe neurotoxin", true),
    DYSTOCIA("Dystocia / Reproductive Crisis", "Active unproductive labor > 30 min, fetal distress, uterine inertia/prolapse", true),
    HEAT_STROKE_HYPERTHERMIA("Severe Hyperthermia / Heat Stroke", "Core body temperature >= 41.0°C (105.8°F), collapse, petechiation", true),
    ANAPHYLAXIS("Anaphylaxis / Acute Angioedema", "Acute cardiovascular collapse, laryngeal edema, acute facial angioedema", true)
}

enum class EmergencyTimelineEventType(
    val displayName: String,
    val iconName: String
) {
    CASE_CREATED("Case Created", "AddCircle"),
    TRIAGED("Triaged", "Assessment"),
    DOCTOR_JOINED("Doctor Joined", "PersonAdd"),
    CONSULTATION_STARTED("Consultation Channel Active", "Forum"),
    CLINICAL_UPDATE("Clinical Update", "EditNote"),
    ESCALATED("Escalated to Emergency Specialist", "PriorityHigh"),
    REFERRED("Referred to Tertiary / ICU", "LocalHospital"),
    RESOLVED("Case Resolved / Stabilized", "CheckCircle"),
    CLOSED("Channel Concluded", "Lock")
}

data class EmergencyTimelineEvent(
    val id: String,
    val caseId: String,
    val type: EmergencyTimelineEventType,
    val title: String,
    val description: String,
    val timestamp: String = "Just now",
    val performedBy: String = "Attending Clinician"
)

data class EmergencyTriageResult(
    val priority: EmergencyPriority,
    val score: Int,
    val redFlags: List<EmergencyRedFlag> = emptyList(),
    val immediateActions: List<String> = emptyList(),
    val escalationRequired: Boolean = false,
    val triageSummary: String = "",
    val disclaimer: String = "Clinical decision support tool only. Consider and confirm according to professional veterinary judgment."
)

enum class EmergencyResponseType(
    val displayName: String,
    val badgeColorHex: Long,
    val priorityRank: Int
) {
    IMMEDIATE_ACTION("Immediate Action", 0xFFDC2626, 5),
    STABILIZATION("Stabilization Protocol", 0xFFEA580C, 4),
    POSSIBLE_DIFFERENTIAL("Possible Differential", 0xFF7C3AED, 3),
    DIAGNOSTIC_SUGGESTION("Diagnostic Suggestion", 0xFF0284C7, 2),
    REFERRAL_ADVICE("Referral Advice", 0xFF0D9488, 2),
    OTHER("Clinical Observation", 0xFF64748B, 1)
}

enum class EmergencyReportReason(val displayName: String, val description: String) {
    MEDICAL_MISINFORMATION("Medical Misinformation", "Unsafe dosage advice, dangerous procedures, or contraindicated emergency steps"),
    PRIVACY_VIOLATION("Privacy Violation", "Contains animal owner name, phone number, address, or identification documents"),
    INAPPROPRIATE_CONTENT("Inappropriate Content", "Graphic non-clinical content or unprofessional harassment"),
    SPAM("Spam or Solicitations", "Commercial solicitation, repetitive messages, or automated marketing"),
    OTHER("Other Concern", "Any other syndicate violation or ethical concern")
}

enum class EmergencySortOption(val displayName: String) {
    PRIORITY_FIRST("Priority (Critical First)"),
    MOST_RECENT("Most Recent"),
    MOST_ACTIVE("Most Responses")
}

enum class EmergencyTab(val displayName: String) {
    ACTIVE("Active"),
    CRITICAL("Critical 🚨"),
    URGENT("Urgent ⚡"),
    MY_CASES("My Cases"),
    RESOLVED("Resolved"),
    SAVED("Saved")
}

data class EmergencyResponse(
    val id: String,
    val caseId: String,
    val authorId: String,
    val authorName: String,
    val authorProfessionalTitle: String,
    val authorVerificationStatus: VerificationStatus = VerificationStatus.VERIFIED,
    val authorSpecialties: List<String> = emptyList(),
    val authorAvatarInitials: String = "",
    val createdAt: String = "Just now",
    val responseType: EmergencyResponseType = EmergencyResponseType.IMMEDIATE_ACTION,
    val content: String,
    val helpfulVotes: Int = 0,
    val isMarkedHelpful: Boolean = false,
    val isVotedHelpfulByMe: Boolean = false,
    val authorBadges: List<ProfessionalBadge> = emptyList()
)

data class EmergencyCase(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorProfessionalTitle: String,
    val authorVerificationStatus: VerificationStatus = VerificationStatus.VERIFIED,
    val authorAvatarInitials: String = "",
    val authorLocation: String = "",
    val createdAt: String = "Just now",
    val updatedAt: String = "Just now",
    val status: EmergencyStatus = EmergencyStatus.ACTIVE,
    val priority: EmergencyPriority = EmergencyPriority.CRITICAL,
    val species: Species = Species.CANINE,
    val breed: String? = null,
    val age: String? = null,
    val weight: String? = null,
    val sex: String? = null,
    val chiefEmergency: String,
    val emergencyCategory: EmergencyCategory = EmergencyCategory.TRAUMA,
    val briefHistory: String,
    val clinicalSigns: String,
    val currentMedications: String? = null,
    val allergies: String? = null,
    val temperature: String? = null,
    val heartRate: String? = null,
    val respiratoryRate: String? = null,
    val mucousMembranes: String? = null,
    val hydrationStatus: String? = null,
    val currentActions: String? = null,
    val diagnosticSummary: String? = null,
    val media: List<String> = emptyList(),
    val helpRequested: String,
    val redFlags: List<EmergencyRedFlag> = emptyList(),
    val triageResult: EmergencyTriageResult? = null,
    val timeline: List<EmergencyTimelineEvent> = emptyList(),
    val chatConversationId: String? = null,
    val responsesCount: Int = 0,
    val viewsCount: Int = 0,
    val savesCount: Int = 0,
    val isSaved: Boolean = false,
    val isReported: Boolean = false,
    val responses: List<EmergencyResponse> = emptyList(),
    val authorBadges: List<ProfessionalBadge> = emptyList()
) {
    // Shared User entity compatibility for existing systems (Profile, Block, Chat)
    val author: User get() = User(
        id = authorId,
        name = authorName,
        title = authorProfessionalTitle,
        specialty = "Emergency & Critical Care",
        userType = UserType.VETERINARIAN,
        location = authorLocation,
        avatarInitials = if (authorAvatarInitials.isNotBlank()) authorAvatarInitials else authorName.take(2).uppercase(),
        verificationStatus = authorVerificationStatus,
        professionalBadges = authorBadges
    )
}

data class DraftEmergencyCase(
    val id: String = "draft_emergency_current",
    val species: Species = Species.CANINE,
    val priority: EmergencyPriority = EmergencyPriority.CRITICAL,
    val category: EmergencyCategory = EmergencyCategory.TRAUMA,
    val chiefEmergency: String = "",
    val briefHistory: String = "",
    val clinicalSigns: String = "",
    val breed: String = "",
    val age: String = "",
    val weight: String = "",
    val sex: String = "",
    val currentMedications: String = "",
    val allergies: String = "",
    val temperature: String = "",
    val heartRate: String = "",
    val respiratoryRate: String = "",
    val mucousMembranes: String = "",
    val hydrationStatus: String = "",
    val currentActions: String = "",
    val diagnosticSummary: String = "",
    val helpRequested: String = "",
    val selectedRedFlags: List<EmergencyRedFlag> = emptyList(),
    val savedAt: String = "Just now"
)

data class EmergencyCaseReport(
    val id: String,
    val caseId: String,
    val reportedByUserId: String,
    val reason: EmergencyReportReason,
    val details: String? = null,
    val timestamp: String = "Just now"
)
