package com.example

import com.example.core.backend.BackendConfig
import com.example.core.backend.BackendEnvironment
import com.example.core.backend.FeatureFlagState
import com.example.core.backend.FeatureFlags
import com.example.data.VetoRepository
import com.example.data.VetoRepositoryFactory
import com.example.data.clinic.FirestoreClinicRepository
import com.example.data.remote.dto.ChatMessageDto
import com.example.data.remote.dto.PostDto
import com.example.data.remote.mappers.EntityMappers
import com.example.data.user.FirestoreUserRepository
import com.example.models.AuthState
import com.example.models.User
import com.example.models.VerificationStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies Phase 6 Production Firebase Migration guarantees:
 * 1. Production repository creation contains zero mock/demo content (empty states).
 * 2. Production clinic & user repositories never silently fall back to Mock data.
 * 3. Message `isFromMe` & Post like/save/poll vote resolution accurately track `currentUserId`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class Phase6ProductionMigrationTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun createProductionRepository_startsWithZeroFakeData() {
        val repo = VetoRepository.createProduction()

        assertTrue(repo.isProductionMode)
        assertTrue(repo.posts.value.isEmpty())
        assertTrue(repo.clinicalCases.value.isEmpty())
        assertTrue(repo.marketplaceListings.value.isEmpty())
        assertTrue(repo.emergencyCases.value.isEmpty())
        assertTrue(repo.chats.value.isEmpty())
        assertTrue(repo.trainings.value.isEmpty())
        assertTrue(repo.mentors.value.isEmpty())
        assertTrue(repo.mentorshipRequests.value.isEmpty())
        assertTrue(repo.learningCases.value.isEmpty())
        assertTrue(repo.knowledgeArticles.value.isEmpty())
        assertTrue(repo.notifications.value.isEmpty())
        assertTrue(repo.clinics.value.isEmpty())
        assertTrue(repo.verificationSubmissions.value.isEmpty())
        assertNull(repo.caseOfTheWeek.value)
        assertEquals(0, repo.cmeProgress.value.totalCpdPoints)
        assertEquals("", repo.currentUser.value.id)
        assertEquals("", repo.currentUser.value.name)
    }

    @Test
    fun repositoryFactoryProduction_startsCleanAndUnauthenticated() {
        val repo = VetoRepositoryFactory.create(
            backendConfig = BackendConfig(environment = BackendEnvironment.PRODUCTION),
            featureFlags = FeatureFlags(initialState = FeatureFlagState(useRemoteBackend = true)),
            useFirestore = true
        )

        assertTrue(repo.isProductionMode)
        assertTrue(repo.authState.value is AuthState.Unauthenticated || repo.authState.value is AuthState.Authenticating)
        assertTrue(repo.posts.value.isEmpty())
        assertTrue(repo.clinicalCases.value.isEmpty())
        assertTrue(repo.chats.value.isEmpty())
        assertTrue(repo.trainings.value.isEmpty())
        assertTrue(repo.marketplaceListings.value.isEmpty())
        assertNull(repo.caseOfTheWeek.value)
    }

    @Test
    fun entityMappers_chatMessageIsFromMe_resolvesBySenderId() {
        val dto = ChatMessageDto(
            id = "msg_1",
            conversationId = "conv_1",
            senderId = "uid_alpha",
            senderName = "Dr. Alpha",
            content = "Radiograph uploaded",
            isFromMe = true
        )

        val asAlpha = EntityMappers.toDomain(dto, currentUserId = "uid_alpha")
        val asBeta = EntityMappers.toDomain(dto, currentUserId = "uid_beta")

        assertTrue(asAlpha.isFromMe)
        assertFalse(asBeta.isFromMe)
    }

    @Test
    fun entityMappers_postInteractionFlags_resolveByCurrentUserId() {
        val dto = PostDto(
            id = "post_1",
            authorId = "uid_alpha",
            title = "Feline Pancreatitis",
            content = "fPLI elevation discussion",
            likesCount = 3,
            savedCount = 2,
            pollOptions = listOf("Maropitant", "Ondansetron"),
            pollVotes = listOf(4, 1),
            likedByUserIds = listOf("uid_beta"),
            savedByUserIds = listOf("uid_gamma"),
            pollVoterIds = mapOf("uid_beta" to 0)
        )

        val viewAsBeta = EntityMappers.toDomain(dto, currentUserId = "uid_beta")
        val viewAsGamma = EntityMappers.toDomain(dto, currentUserId = "uid_gamma")

        assertTrue(viewAsBeta.isLiked)
        assertFalse(viewAsBeta.isSaved)
        assertTrue(viewAsBeta.pollOptions[0].isVotedByMe)
        assertFalse(viewAsBeta.pollOptions[1].isVotedByMe)

        assertFalse(viewAsGamma.isLiked)
        assertTrue(viewAsGamma.isSaved)
        assertFalse(viewAsGamma.pollOptions[0].isVotedByMe)
    }

    @Test
    fun firestoreClinicRepository_withNoFallback_startsEmpty() = runTest {
        val clinicRepo = FirestoreClinicRepository(
            firestoreProvider = { null },
            allowMockFallback = false
        )

        assertTrue(clinicRepo.clinics.value.isEmpty())
        val fetched = clinicRepo.getClinic("clinic_1")
        assertTrue(fetched is com.example.data.backend.BackendResult.Error)
    }

    @Test
    fun firestoreUserRepository_withEmptyInitialUser_requiresAuthenticatedIdOnUpdate() = runTest {
        val userRepo = FirestoreUserRepository(
            initialUser = User(id = "", verificationStatus = VerificationStatus.UNVERIFIED),
            firestoreProvider = { null },
            ioDispatcher = testDispatcher
        )

        val result = userRepo.updateProfile(User(id = "", name = "No Auth"))
        assertTrue(result.isFailure)
    }

    @Test
    fun firestoreRepositories_doNotAttachListenersBeforeAuthentication() {
        var providerCalls = 0
        val countingProvider: () -> com.google.firebase.firestore.FirebaseFirestore? = {
            providerCalls++
            null
        }

        com.example.data.knowledge.FirestoreKnowledgeRepository(initialArticles = emptyList(), initialBookmarkedIds = emptySet(), firestoreProvider = countingProvider)
        com.example.data.training.FirestoreTrainingRepository(initialTrainings = emptyList(), firestoreProvider = countingProvider)
        com.example.data.mentorship.FirestoreMentorshipRepository(initialMentors = emptyList(), initialRequests = emptyList(), firestoreProvider = countingProvider)
        com.example.data.emergency.FirestoreEmergencyRepository(initialCases = emptyList(), initialSavedIds = emptySet(), firestoreProvider = countingProvider)
        com.example.data.post.FirestorePostRepository(initialPosts = emptyList(), initialFollowingUserIds = emptySet(), firestoreProvider = countingProvider)
        com.example.data.marketplace.FirestoreMarketplaceRepository(initialData = emptyList(), initialSavedIds = emptySet(), firestoreProvider = countingProvider)
        com.example.data.learning.FirestoreLearningCaseRepository(initialCases = emptyList(), initialProgress = emptyMap(), firestoreProvider = countingProvider)
        com.example.data.cases.FirestoreClinicalCaseRepository(initialCases = emptyList(), firestoreProvider = countingProvider)
        com.example.data.notification.FirestoreNotificationRepository(initialNotifications = emptyList(), firestoreProvider = countingProvider)
        com.example.data.verification.FirestoreVerificationRepository(initialSubmissions = emptyList(), firestoreProvider = countingProvider)
        com.example.data.calculators.FirestoreDrugReferenceRepository(firestoreProvider = countingProvider)
        FirestoreClinicRepository(firestoreProvider = countingProvider, allowMockFallback = false)

        assertEquals("No Firestore listeners should attach before user authentication", 0, providerCalls)
    }
}
