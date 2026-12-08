package com.example.data.learning

import com.example.core.logging.VetoLogger
import com.example.data.remote.dto.ClinicalLearningCaseDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.models.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Production Firebase Firestore-backed implementation of LearningCaseRepository.
 * Manages interactive clinical case simulations, step-by-step scoring, and CME certificates.
 */
class FirestoreLearningCaseRepository(
    initialCases: List<ClinicalLearningCase> = MockLearningCaseRepository().learningCases.value,
    initialProgress: Map<String, LearningCaseProgress> = mapOf(
        "learn_case_1" to LearningCaseProgress(
            caseId = "learn_case_1",
            userId = "usr_current",
            currentStepIndex = 1,
            selectedAnswers = mapOf("step_1" to "opt_1_2"),
            stepResults = mapOf("step_1" to true),
            score = 100,
            isCompleted = false,
            startedAt = "Today"
        )
    ),
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : LearningCaseRepository {

    private val tag = "FirestoreLearnRepo"
    private val scope = CoroutineScope(ioDispatcher)

    private val _learningCases = MutableStateFlow(initialCases)
    override val learningCases: StateFlow<List<ClinicalLearningCase>> = _learningCases.asStateFlow()

    private val _userProgress = MutableStateFlow<Map<String, LearningCaseProgress>>(initialProgress)
    override val userProgress: StateFlow<Map<String, LearningCaseProgress>> = _userProgress.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private var activeUserId: String = ""
    private var casesListener: ListenerRegistration? = null

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && casesListener != null) return
        activeUserId = userId
        _repositoryError.value = null
        cleanup()
        if (userId.isNotBlank() && FirestoreAuthGuard.hasActiveSessionFor(userId)) {
            attachCasesListener()
        } else {
            _learningCases.value = emptyList()
            _userProgress.value = emptyMap()
        }
    }

    private fun attachCasesListener() {
        val firestore = firestoreProvider() ?: return
        try {
            casesListener = firestore.collection(FirestoreCollections.CLINICAL_LEARNING_CASES)
                .limit(50)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError(tag, "ClinicalLearningCases", error) {
                            casesListener?.remove()
                            casesListener = null
                        }
                        _repositoryError.value = msg
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val list = snapshot.documents.mapNotNull { doc ->
                            try {
                                val dto = doc.toObject(ClinicalLearningCaseDto::class.java)
                                dto?.let {
                                    val sp = try { Species.valueOf(it.species) } catch (_: Exception) { Species.CANINE }
                                    val diff = try { TrainingDifficulty.valueOf(it.difficulty) } catch (_: Exception) { TrainingDifficulty.INTERMEDIATE }
                                    ClinicalLearningCase(
                                        id = it.id.ifBlank { doc.id },
                                        title = it.title,
                                        species = sp,
                                        breed = it.subtitle,
                                        age = "Adult",
                                        sex = "Patient",
                                        specialty = it.specialty,
                                        difficulty = diff,
                                        summary = it.history.ifBlank { it.patientInfo },
                                        cpdPoints = it.cpdPoints,
                                        estimatedMinutes = it.estimatedMinutes.coerceAtLeast(10)
                                    )
                                }
                            } catch (_: Exception) {
                                null
                            }
                        }
                        _learningCases.value = list
                    }
                }
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Failed to attach learning cases listener: ${e.message}")
        }
    }

    override fun getCase(id: String): ClinicalLearningCase? {
        return _learningCases.value.find { it.id == id }
    }

    override fun getProgress(caseId: String, userId: String): LearningCaseProgress? {
        return _userProgress.value[caseId]
    }

    override fun startCase(caseId: String, userId: String): LearningCaseProgress {
        val existing = _userProgress.value[caseId]
        if (existing != null && !existing.isCompleted) {
            return existing
        }

        val initial = LearningCaseProgress(
            caseId = caseId,
            userId = userId,
            currentStepIndex = 0,
            selectedAnswers = emptyMap(),
            stepResults = emptyMap(),
            score = 0,
            isCompleted = false,
            startedAt = "Just now"
        )
        _userProgress.value = _userProgress.value + (caseId to initial)

        persistProgress(initial)
        return initial
    }

    override fun submitStepAnswer(
        caseId: String,
        userId: String,
        stepId: String,
        selectedOptionId: String
    ): Pair<Boolean, LearningCaseProgress> {
        val c = getCase(caseId) ?: return Pair(false, startCase(caseId, userId))
        val currentProgress = _userProgress.value[caseId] ?: startCase(caseId, userId)
        val step = c.steps.find { it.stepId == stepId } ?: return Pair(false, currentProgress)

        val isCorrect = (step.correctOptionId == selectedOptionId)
        val updatedAnswers = currentProgress.selectedAnswers + (stepId to selectedOptionId)
        val updatedResults = currentProgress.stepResults + (stepId to isCorrect)

        val correctCount = updatedResults.values.count { it }
        val totalAnswered = updatedResults.size
        val scorePercent = if (totalAnswered > 0) (correctCount * 100) / totalAnswered else 0

        val updatedProgress = currentProgress.copy(
            selectedAnswers = updatedAnswers,
            stepResults = updatedResults,
            score = scorePercent
        )

        _userProgress.value = _userProgress.value + (caseId to updatedProgress)
        persistProgress(updatedProgress)
        return Pair(isCorrect, updatedProgress)
    }

    override fun moveToNextStep(caseId: String, userId: String): LearningCaseProgress {
        val c = getCase(caseId) ?: return startCase(caseId, userId)
        val current = _userProgress.value[caseId] ?: startCase(caseId, userId)

        val maxIdx = (c.steps.size - 1).coerceAtLeast(0)
        val nextIndex = (current.currentStepIndex + 1).coerceAtMost(maxIdx)
        val updated = current.copy(currentStepIndex = nextIndex)
        _userProgress.value = _userProgress.value + (caseId to updated)
        persistProgress(updated)
        return updated
    }

    override fun completeCase(caseId: String, user: User): Pair<Int, CmeCertificate?> {
        val c = getCase(caseId) ?: return Pair(0, null)
        val current = _userProgress.value[caseId] ?: return Pair(0, null)

        val finalScore = current.score
        val certId = "cert_case_${UUID.randomUUID().toString().take(8)}"
        val cert = if (finalScore >= 70) {
            CmeCertificate(
                certificateId = certId,
                caseId = caseId,
                userId = user.id,
                certificateTitle = "Interactive Clinical Simulation: ${c.title}",
                recipientName = user.name,
                issueDate = "Today",
                cpdPoints = c.cpdPoints,
                verificationCode = "VETO-SIM-${certId.takeLast(6).uppercase()}",
                issuingOrganization = "VETO Interactive Clinical Board",
                specialty = c.specialty
            )
        } else null

        val completedProgress = current.copy(
            isCompleted = true,
            completedAt = "Just now"
        )
        _userProgress.value = _userProgress.value + (caseId to completedProgress)
        persistProgress(completedProgress)

        return Pair(finalScore, cert)
    }

    override fun resetCaseProgress(caseId: String, userId: String) {
        _userProgress.value = _userProgress.value - caseId
        if (userId.isBlank()) return
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                firestore.collection(FirestoreCollections.CLINICAL_LEARNING_CASES)
                    .document(caseId)
                    .collection(FirestoreCollections.PROGRESS)
                    .document(userId)
                    .delete()
                    .await()
            } catch (e: Throwable) {
                VetoLogger.w(tag, "Failed to delete learning case progress on Firestore: ${e.message}")
            }
        }
    }

    private fun persistProgress(progress: LearningCaseProgress) {
        if (progress.userId.isBlank()) return
        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    firestore.collection(FirestoreCollections.CLINICAL_LEARNING_CASES)
                        .document(progress.caseId)
                        .collection(FirestoreCollections.PROGRESS)
                        .document(progress.userId)
                        .set(
                            mapOf(
                                "caseId" to progress.caseId,
                                "userId" to progress.userId,
                                "currentStepIndex" to progress.currentStepIndex,
                                "selectedAnswers" to progress.selectedAnswers,
                                "stepResults" to progress.stepResults,
                                "score" to progress.score,
                                "isCompleted" to progress.isCompleted,
                                "startedAt" to progress.startedAt
                            ),
                            SetOptions.merge()
                        )
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "LearningProgress", progress.caseId).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to persist learning case progress on Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    fun cleanup() {
        casesListener?.remove()
        casesListener = null
    }
}
