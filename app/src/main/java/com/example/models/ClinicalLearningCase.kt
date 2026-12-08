package com.example.models

typealias LearningCaseDifficulty = TrainingDifficulty

enum class LearningCaseStepType(val displayName: String, val iconName: String) {
    HISTORY("History & Presentation", "History"),
    EXAMINATION("Physical Examination", "Stethoscope"),
    LABORATORY("Diagnostic Laboratory", "Lab"),
    IMAGING("Diagnostic Imaging", "Radiology"),
    DIFFERENTIAL("Differential Diagnosis", "Psychology"),
    TREATMENT("Therapeutic Strategy", "Medication"),
    OUTCOME("Clinical Outcome & Discussion", "CheckCircle")
}

data class CaseStepOption(
    val id: String,
    val text: String,
    val rationale: String? = null,
    val isCorrect: Boolean = false
) {
    val explanation: String get() = rationale ?: ""
}

data class LearningCaseStep(
    val stepId: String,
    val stepType: LearningCaseStepType,
    val title: String,
    val clinicalData: String,
    val findings: List<String> = emptyList(),
    val imagingUrl: String? = null,
    val question: String,
    val options: List<CaseStepOption>,
    val correctOptionId: String,
    val explanation: String,
    val referenceNote: String? = null
) {
    val id: String get() = stepId
    val prompt: String get() = question
    val stage: LearningCaseStepType get() = stepType
}

data class Signalment(
    val species: Species,
    val breed: String,
    val age: String,
    val sex: String,
    val weightKg: Double = 12.0,
    val chiefComplaint: String = ""
)

data class PatientVitals(
    val heartRateBpm: Int = 120,
    val respiratoryRateBrpm: Int = 28,
    val temperatureCelsius: Double = 38.6,
    val capillaryRefillTimeSec: Double = 1.5,
    val mucousMembranes: String = "Pink, moist",
    val bloodPressureSystolic: Int = 125,
    val mentation: String = "BAR (Bright, Alert, Responsive)"
)

data class ClinicalLearningCase(
    val id: String,
    val title: String,
    val species: Species,
    val breed: String,
    val age: String,
    val sex: String,
    val specialty: String,
    val difficulty: TrainingDifficulty = TrainingDifficulty.INTERMEDIATE,
    val summary: String,
    val learningObjectives: List<String> = emptyList(),
    val steps: List<LearningCaseStep> = emptyList(),
    val references: List<Reference> = emptyList(),
    val cpdPoints: Int = 3,
    val tags: List<String> = emptyList(),
    val signalment: Signalment = Signalment(species, breed, age, sex, 14.5, summary),
    val patientVitals: PatientVitals? = PatientVitals(),
    val estimatedMinutes: Int = 15,
    val clinicalDebrief: String = summary
)

data class LearningCaseProgress(
    val caseId: String,
    val userId: String,
    val currentStepIndex: Int = 0,
    val selectedAnswers: Map<String, String> = emptyMap(), // stepId -> selectedOptionId
    val stepResults: Map<String, Boolean> = emptyMap(), // stepId -> isCorrect
    val score: Int = 0, // 0 to 100
    val isCompleted: Boolean = false,
    val startedAt: String = "Just now",
    val completedAt: String? = null
) {
    val answers: Map<String, String> get() = selectedAnswers
    val finalScore: Int get() = score
    val earnedXp: Int get() = score * 2
}
