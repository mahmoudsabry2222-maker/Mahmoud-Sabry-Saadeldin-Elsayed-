package com.example.models

data class DiagnosisSubmission(
    val id: String,
    val author: User,
    val differentialDiagnosis: String,
    val diagnosticPlan: String,
    val treatmentApproach: String,
    val timestamp: String,
    val upvotes: Int = 0,
    val isHelpfulAnswer: Boolean = false
)

data class CaseOfTheWeek(
    val id: String,
    val title: String,
    val weekNumber: Int,
    val species: Species,
    val breed: String,
    val age: String,
    val historyAndPresentation: String,
    val vitalSigns: String,
    val abnormalFindings: List<String>,
    val imagingClueUrl: String? = null,
    val rewardReputation: Int = 100,
    val deadlineText: String = "Ends Sunday at 23:59 GMT",
    val submissionsCount: Int = 0,
    val submissions: List<DiagnosisSubmission> = emptyList(),
    val isSolved: Boolean = false
) {
    val rewardPoints: Int get() = rewardReputation
    val patientSummary: String get() = "${species.displayName} • $breed • $age"
    val participantCount: Int get() = submissionsCount
}
