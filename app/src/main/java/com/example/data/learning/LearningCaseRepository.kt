package com.example.data.learning

import com.example.models.ClinicalLearningCase
import com.example.models.CmeCertificate
import com.example.models.LearningCaseProgress
import com.example.models.User
import kotlinx.coroutines.flow.StateFlow

interface LearningCaseRepository {
    val learningCases: StateFlow<List<ClinicalLearningCase>>
    val userProgress: StateFlow<Map<String, LearningCaseProgress>>

    fun getCase(id: String): ClinicalLearningCase?
    fun getProgress(caseId: String, userId: String): LearningCaseProgress?
    fun startCase(caseId: String, userId: String): LearningCaseProgress
    fun submitStepAnswer(
        caseId: String,
        userId: String,
        stepId: String,
        selectedOptionId: String
    ): Pair<Boolean, LearningCaseProgress>
    fun moveToNextStep(caseId: String, userId: String): LearningCaseProgress
    fun completeCase(caseId: String, user: User): Pair<Int, CmeCertificate?>
    fun resetCaseProgress(caseId: String, userId: String)
}
