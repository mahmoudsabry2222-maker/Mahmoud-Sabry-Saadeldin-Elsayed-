package com.example.data.training

import com.example.data.backend.BackendResult
import com.example.data.backend.CmeProgressMutationOutcome
import com.example.data.backend.CmeProgressUpdateRequest
import com.example.models.*
import kotlinx.coroutines.flow.StateFlow

interface TrainingRepository {
    val trainings: StateFlow<List<Training>>
    val enrolledTrainingIds: StateFlow<Set<String>>
    val savedTrainingIds: StateFlow<Set<String>>
    val cmeProgress: StateFlow<CmeProgress>

    fun getTraining(id: String): Training?
    fun enrollInTraining(trainingId: String, user: User): Boolean
    fun cancelEnrollment(trainingId: String, userId: String): Boolean
    fun completeTraining(trainingId: String, user: User): CmeCertificate?
    fun toggleSaveTraining(trainingId: String)
    fun addCpdPoints(points: Int, reason: String)
    fun addCertificate(certificate: CmeCertificate)
    fun incrementLearningMinutes(minutes: Int)
    fun getCertificate(certificateId: String): CmeCertificate?

    // Phase 5B.5: Training Registration, Concurrency-Safe Enrollment & Discovery
    suspend fun addTraining(training: Training): BackendResult<Training>
    suspend fun searchTrainings(filter: TrainingFilter): List<Training>
    suspend fun enrollInTrainingSecure(trainingId: String, user: User): BackendResult<TrainingEnrollment>
    suspend fun approveTraining(trainingId: String, adminUser: User): BackendResult<Training>

    // Phase 1C: Authoritative server-verified CME operations
    suspend fun completeTrainingSecure(
        trainingId: String,
        user: User,
        completionConfirmed: Boolean = true
    ): BackendResult<CmeCertificate>

    suspend fun updateCmeProgressSecure(
        request: CmeProgressUpdateRequest
    ): BackendResult<CmeProgressMutationOutcome>
}
