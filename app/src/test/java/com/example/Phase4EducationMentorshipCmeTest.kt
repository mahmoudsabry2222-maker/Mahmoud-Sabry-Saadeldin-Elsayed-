package com.example

import com.example.core.validation.EducationValidators
import com.example.data.VetoRepository
import com.example.data.auth.MockAuthRepository
import com.example.data.emergency.MockEmergencyRepository
import com.example.data.knowledge.MockKnowledgeRepository
import com.example.data.learning.MockLearningCaseRepository
import com.example.data.marketplace.MockMarketplaceRepository
import com.example.data.mentorship.MockMentorshipRepository
import com.example.data.post.MockPostRepository
import com.example.data.training.MockTrainingRepository
import com.example.data.user.MockUserRepository
import com.example.data.verification.MockVerificationRepository
import com.example.models.*
import com.example.ui.viewmodel.LearningHubSubTab
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase4EducationMentorshipCmeTest {

    private lateinit var trainingRepository: MockTrainingRepository
    private lateinit var mentorshipRepository: MockMentorshipRepository
    private lateinit var learningCaseRepository: MockLearningCaseRepository
    private lateinit var knowledgeRepository: MockKnowledgeRepository
    private lateinit var authRepository: MockAuthRepository
    private lateinit var userRepository: MockUserRepository
    private lateinit var verificationRepository: MockVerificationRepository
    private lateinit var postRepository: MockPostRepository
    private lateinit var marketplaceRepository: MockMarketplaceRepository
    private lateinit var emergencyRepository: MockEmergencyRepository
    private lateinit var vetoRepository: VetoRepository
    private lateinit var viewModel: VetoViewModel

    @Before
    fun setup() {
        authRepository = MockAuthRepository()
        userRepository = MockUserRepository()
        verificationRepository = MockVerificationRepository()
        postRepository = MockPostRepository()
        marketplaceRepository = MockMarketplaceRepository()
        emergencyRepository = MockEmergencyRepository()
        trainingRepository = MockTrainingRepository()
        mentorshipRepository = MockMentorshipRepository()
        learningCaseRepository = MockLearningCaseRepository()
        knowledgeRepository = MockKnowledgeRepository()

        vetoRepository = VetoRepository(
            authRepository = authRepository,
            userRepository = userRepository,
            verificationRepository = verificationRepository,
            postRepository = postRepository,
            marketplaceRepository = marketplaceRepository,
            emergencyRepository = emergencyRepository,
            trainingRepository = trainingRepository,
            mentorshipRepository = mentorshipRepository,
            learningCaseRepository = learningCaseRepository,
            knowledgeRepository = knowledgeRepository
        )
        viewModel = VetoViewModel(repository = vetoRepository)
    }

    @Test
    fun testMentorshipRequestValidation() {
        // Empty message fails
        val invalidResult = EducationValidators.validateMentorshipRequest(
            message = "   ",
            area = MentorshipArea.SMALL_ANIMAL_SURGERY
        )
        assertFalse(invalidResult.isValid)
        assertNotNull(invalidResult.errorMessage)

        // Too short message fails
        val shortResult = EducationValidators.validateMentorshipRequest(
            message = "Need help",
            area = MentorshipArea.SMALL_ANIMAL_SURGERY
        )
        assertFalse(shortResult.isValid)

        // Valid message passes
        val validResult = EducationValidators.validateMentorshipRequest(
            message = "Seeking specialist mentorship on canine total hip replacement and complex pelvic fracture repair.",
            area = MentorshipArea.SMALL_ANIMAL_SURGERY
        )
        assertTrue(validResult.isValid)
        assertNull(validResult.errorMessage)
    }

    @Test
    fun testTrainingEnrollmentAndCompletionCme() = runTest {
        val initialTrainings = vetoRepository.trainings.first()
        assertTrue(initialTrainings.isNotEmpty())

        val targetTraining = initialTrainings.first()
        val initialCme = vetoRepository.cmeProgress.first()
        val initialCpdPoints = initialCme.earnedCpdPoints

        // Enroll
        val enrollResult = vetoRepository.enrollInTraining(targetTraining.id)
        assertTrue(enrollResult)
        val enrolledIds = vetoRepository.enrolledTrainingIds.first()
        assertTrue(enrolledIds.contains(targetTraining.id))

        // Complete training and claim CPD certificate
        val completeResult = vetoRepository.completeTraining(targetTraining.id)
        assertNotNull(completeResult)

        val updatedCme = vetoRepository.cmeProgress.first()
        assertEquals(initialCpdPoints + targetTraining.cpdPoints, updatedCme.earnedCpdPoints)
        assertTrue(updatedCme.earnedCertificates.any { it.trainingId == targetTraining.id })
    }

    @Test
    fun testInteractiveLearningCaseProgressionAndScoring() = runTest {
        val cases = vetoRepository.learningCases.first()
        assertTrue(cases.isNotEmpty())

        val testCase = cases.first()
        vetoRepository.resetClinicalLearningCase(testCase.id)
        vetoRepository.startClinicalLearningCase(testCase.id)

        val step1 = testCase.steps.first()
        val correctOption = step1.options.first { it.id == step1.correctOptionId }

        // Submit correct answer to step 1
        val answerResult = vetoRepository.submitLearningCaseAnswer(testCase.id, step1.id, correctOption.id)
        assertTrue(answerResult.first)

        var progressMap = vetoRepository.learningCaseProgress.first()
        var progress = progressMap[testCase.id]
        assertNotNull(progress)
        assertEquals(correctOption.id, progress?.answers?.get(step1.id))
        assertTrue((progress?.earnedXp ?: 0) > 0)

        // Progress to next step
        vetoRepository.moveToNextLearningCaseStep(testCase.id)
        progressMap = vetoRepository.learningCaseProgress.first()
        progress = progressMap[testCase.id]
        assertEquals(1, progress?.currentStepIndex)

        // Progress through and answer all remaining steps
        testCase.steps.drop(1).forEach { step ->
            val correctOpt = step.options.first { it.id == step.correctOptionId }
            vetoRepository.submitLearningCaseAnswer(testCase.id, step.id, correctOpt.id)
            vetoRepository.moveToNextLearningCaseStep(testCase.id)
        }

        // Complete case
        val initialCme = vetoRepository.cmeProgress.first()
        val initialCpd = initialCme.earnedCpdPoints

        val completeResult = vetoRepository.completeClinicalLearningCase(testCase.id)
        assertNotNull(completeResult.second)

        val finalCme = vetoRepository.cmeProgress.first()
        assertEquals(initialCpd + testCase.cpdPoints, finalCme.earnedCpdPoints)
        assertTrue(finalCme.earnedCertificates.any { it.caseId == testCase.id })
    }

    @Test
    fun testMentorshipApplicationWorkflow() = runTest {
        val mentors = vetoRepository.mentors.first()
        assertTrue(mentors.isNotEmpty())

        val mentor = mentors.first()
        val initialRequests = vetoRepository.mentorshipRequests.first()

        // Submit request
        val sendResult = vetoRepository.sendMentorshipRequest(
            mentorId = mentor.id,
            topicArea = MentorshipArea.EQUINE_LAMENESS,
            message = "Requesting guidance on distal limb ultrasonography and regenerative therapies in performance horses."
        )
        assertNotNull(sendResult)

        val updatedRequests = vetoRepository.mentorshipRequests.first()
        assertEquals(initialRequests.size + 1, updatedRequests.size)
        val createdReq = updatedRequests.first()
        assertEquals(mentor.id, createdReq.mentorId)
        assertEquals(MentorshipRequestStatus.PENDING, createdReq.status)
    }

    @Test
    fun testKnowledgeLibrarySearchAndBookmark() = runTest {
        val articles = vetoRepository.knowledgeArticles.first()
        assertTrue(articles.isNotEmpty())

        val initialBookmarked = vetoRepository.bookmarkedKnowledgeArticleIds.first()
        val targetArticle = articles.first { !initialBookmarked.contains(it.id) }

        // Bookmark
        vetoRepository.toggleBookmarkKnowledgeArticle(targetArticle.id)
        var bookmarkedIds = vetoRepository.bookmarkedKnowledgeArticleIds.first()
        assertTrue(bookmarkedIds.contains(targetArticle.id))

        // Unbookmark
        vetoRepository.toggleBookmarkKnowledgeArticle(targetArticle.id)
        bookmarkedIds = vetoRepository.bookmarkedKnowledgeArticleIds.first()
        assertFalse(bookmarkedIds.contains(targetArticle.id))
    }

    @Test
    fun testViewModelSubTabNavigationAndModals() = runTest {
        // Switch subtabs
        viewModel.setLearningHubSubTab(LearningHubSubTab.INTERACTIVE_CASES)
        assertEquals(LearningHubSubTab.INTERACTIVE_CASES, viewModel.uiState.value.learningHubSubTab)

        viewModel.setLearningHubSubTab(LearningHubSubTab.MENTORSHIP)
        assertEquals(LearningHubSubTab.MENTORSHIP, viewModel.uiState.value.learningHubSubTab)

        viewModel.setLearningHubSubTab(LearningHubSubTab.KNOWLEDGE_LIBRARY)
        assertEquals(LearningHubSubTab.KNOWLEDGE_LIBRARY, viewModel.uiState.value.learningHubSubTab)

        viewModel.setLearningHubSubTab(LearningHubSubTab.CME_PROGRESS)
        assertEquals(LearningHubSubTab.CME_PROGRESS, viewModel.uiState.value.learningHubSubTab)

        // Open and close interactive case modal
        val testCase = vetoRepository.learningCases.first().first()
        viewModel.openLearningCase(testCase)
        assertEquals(testCase.id, viewModel.uiState.value.selectedInteractiveCase?.id)

        viewModel.closeInteractiveCase()
        assertNull(viewModel.uiState.value.selectedInteractiveCase)
    }
}
