package com.example.models

data class CmeCertificate(
    val certificateId: String,
    val trainingId: String? = null,
    val caseId: String? = null,
    val userId: String = "usr_01",
    val certificateTitle: String,
    val recipientName: String = "Dr. Sarah Jenkins",
    val issueDate: String = "2026-04-15",
    val cpdPoints: Int = 12,
    val verificationCode: String = "VETO-CME-2026-8849",
    val issuingOrganization: String = "VETO Veterinary Continuing Education Board",
    val specialty: String = "Veterinary Continuing Professional Development"
) {
    val id: String get() = certificateId
    val accreditationBody: String get() = issuingOrganization
}

data class CmeProgress(
    val totalCpdPoints: Int = 0,
    val completedTrainingsCount: Int = 0,
    val completedClinicalCasesCount: Int = 0,
    val certificates: List<CmeCertificate> = emptyList(),
    val learningMinutes: Int = 0,
    val currentStreakDays: Int = 1,
    val longestStreakDays: Int = 1,
    val targetAnnualPoints: Int = 30
) {
    val earnedCpdPoints: Int get() = totalCpdPoints
    val annualGoalCpdPoints: Int get() = targetAnnualPoints
    val completedLearningCasesCount: Int get() = completedClinicalCasesCount
    val completedMentorshipSessionsCount: Int = 2
    val earnedCertificates: List<CmeCertificate> get() = certificates
}
