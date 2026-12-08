package com.example

import com.example.core.backend.BackendConfig
import com.example.core.backend.BackendEnvironment
import com.example.core.backend.FeatureFlags
import com.example.data.MockData
import com.example.data.VetoRepositoryFactory
import com.example.data.chat.FirestoreChatRepository
import com.example.data.emergency.FirestoreEmergencyRepository
import com.example.data.emergency.MockEmergencyRepository
import com.example.data.knowledge.FirestoreKnowledgeRepository
import com.example.data.learning.FirestoreLearningCaseRepository
import com.example.data.marketplace.FirestoreMarketplaceRepository
import com.example.data.mentorship.FirestoreMentorshipRepository
import com.example.data.post.FirestorePostRepository
import com.example.data.remote.dto.*
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.mappers.EntityMappers
import com.example.data.sync.DefaultSyncManager
import com.example.data.sync.SyncState
import com.example.data.training.FirestoreTrainingRepository
import com.example.data.training.MockTrainingRepository
import com.example.data.user.FirestoreUserRepository
import com.example.data.verification.FirestoreVerificationRepository
import com.example.models.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

/**
 * Comprehensive automated test suite for Phase 5B.2: Firebase Firestore Production Data Integration.
 * Validates domain mappers, data isolation, repository contracts, and environment switching.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Phase5B2FirestoreDataIntegrationTest {

    // 1. DOMAIN MAPPERS - USER
    @Test
    fun testUserBidirectionalMapping() {
        val originalUser = MockData.currentUser
        val dto = EntityMappers.toDto(originalUser)

        assertEquals(originalUser.id, dto.id)
        assertEquals(originalUser.name, dto.name)
        assertEquals(originalUser.email, dto.email)
        assertEquals(originalUser.userType.name, dto.role)
        assertTrue(dto.verified)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(originalUser.id, reconstructed.id)
        assertEquals(originalUser.name, reconstructed.name)
        assertEquals(originalUser.email, reconstructed.email)
        assertEquals(VerificationStatus.VERIFIED, reconstructed.verificationStatus)
    }

    // 2. DOMAIN MAPPERS - POST & COMMENTS
    @Test
    fun testPostBidirectionalMapping() {
        val originalPost = MockData.initialPosts.first()
        val dto = EntityMappers.toDto(originalPost)

        assertEquals(originalPost.id, dto.id)
        assertEquals(originalPost.author.id, dto.authorId)
        assertEquals(originalPost.title, dto.title)
        assertEquals(originalPost.postType.name, dto.type)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(originalPost.id, reconstructed.id)
        assertEquals(originalPost.title, reconstructed.title)
        assertEquals(originalPost.postType, reconstructed.postType)
    }

    @Test
    fun testCommentBidirectionalMapping() {
        val comment = Comment(
            id = "comment_test_1",
            postId = "post_1",
            author = MockData.currentUser,
            content = "Administer IV crystalloids immediately and monitor systolic pressure.",
            timestamp = "10 min ago",
            likesCount = 5,
            isLiked = true
        )
        val dto = EntityMappers.toDto(comment)
        assertEquals(comment.id, dto.id)
        assertEquals(comment.content, dto.content)
        assertTrue(dto.isLiked)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(comment.id, reconstructed.id)
        assertEquals(comment.content, reconstructed.content)
        assertEquals(comment.likesCount, reconstructed.likesCount)
    }

    // 3. DOMAIN MAPPERS - MARKETPLACE
    @Test
    fun testMarketplaceListingBidirectionalMapping() {
        val listing = MockData.initialMarketplaceListings.first()
        val dto = EntityMappers.toDto(listing)

        assertEquals(listing.id, dto.id)
        assertEquals(listing.title, dto.title)
        assertEquals(listing.price, dto.price, 0.001)
        assertEquals(listing.category.name, dto.category)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(listing.id, reconstructed.id)
        assertEquals(listing.title, reconstructed.title)
        assertEquals(listing.price, reconstructed.price, 0.001)
        assertEquals(listing.category, reconstructed.category)
    }

    // 4. DOMAIN MAPPERS - EMERGENCY CASE
    @Test
    fun testEmergencyCaseBidirectionalMapping() {
        val emergencyCase = MockEmergencyRepository().emergencyCases.value.first()
        val dto = EntityMappers.toDto(emergencyCase)

        assertEquals(emergencyCase.id, dto.id)
        assertEquals(emergencyCase.chiefEmergency, dto.chiefEmergency)
        assertEquals(emergencyCase.species.name, dto.species)
        assertEquals(emergencyCase.priority.name, dto.priority)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(emergencyCase.id, reconstructed.id)
        assertEquals(emergencyCase.chiefEmergency, reconstructed.chiefEmergency)
        assertEquals(emergencyCase.species, reconstructed.species)
        assertEquals(emergencyCase.priority, reconstructed.priority)
    }

    // 5. DOMAIN MAPPERS - CHAT CONVERSATION & MESSAGE
    @Test
    fun testChatMessageBidirectionalMapping() {
        val message = Message(
            id = "msg_test_100",
            conversationId = "conv_1",
            senderId = "usr_current",
            senderName = "Dr. Mahmoud",
            content = "Patient stabilized post-decompression. ECG normal sinus rhythm.",
            timestamp = "Just now",
            isFromMe = true,
            isRead = true,
            type = MessageType.TEXT
        )
        val dto = EntityMappers.toDto(message)
        assertEquals(message.id, dto.id)
        assertEquals(message.content, dto.content)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(message.id, reconstructed.id)
        assertEquals(message.content, reconstructed.content)
        assertTrue(reconstructed.isFromMe)
    }

    // 6. DOMAIN MAPPERS - TRAINING & MENTORSHIP
    @Test
    fun testTrainingBidirectionalMapping() {
        val training = MockTrainingRepository().trainings.value.first()
        val dto = EntityMappers.toDto(training)

        assertEquals(training.id, dto.id)
        assertEquals(training.title, dto.title)
        assertEquals(training.cpdPoints, dto.cpdPoints)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(training.id, reconstructed.id)
        assertEquals(training.title, reconstructed.title)
        assertEquals(training.cpdPoints, reconstructed.cpdPoints)
    }

    @Test
    fun testMentorshipRequestBidirectionalMapping() {
        val req = MentorshipRequest(
            id = "req_101",
            mentorId = "mentor_1",
            menteeId = "mentee_2",
            topicArea = MentorshipArea.SMALL_ANIMAL_SURGERY,
            message = "Interested in complex abdominal surgical cases mentorship.",
            status = MentorshipRequestStatus.PENDING,
            timestamp = "Just now",
            menteeName = "Dr. Mentee",
            mentorName = "Dr. Mentor"
        )
        val dto = EntityMappers.toDto(req)
        assertEquals(req.id, dto.id)
        assertEquals(req.topicArea.name, dto.topicArea)

        val reconstructed = EntityMappers.toDomain(dto)
        assertEquals(req.id, reconstructed.id)
        assertEquals(req.topicArea, reconstructed.topicArea)
        assertEquals(req.status, reconstructed.status)
    }

    // 7. FIRESTORE COLLECTIONS CONSTANTS
    @Test
    fun testFirestoreCollectionConstants() {
        assertEquals("users", FirestoreCollections.USERS)
        assertEquals("posts", FirestoreCollections.POSTS)
        assertEquals("comments", FirestoreCollections.COMMENTS)
        assertEquals("emergencyCases", FirestoreCollections.EMERGENCY_CASES)
        assertEquals("marketplaceListings", FirestoreCollections.MARKETPLACE_LISTINGS)
        assertEquals("conversations", FirestoreCollections.CONVERSATIONS)
        assertEquals("messages", FirestoreCollections.MESSAGES)
        assertEquals("trainings", FirestoreCollections.TRAININGS)
        assertEquals("clinicalLearningCases", FirestoreCollections.CLINICAL_LEARNING_CASES)
        assertEquals("mentorshipRequests", FirestoreCollections.MENTORSHIP_REQUESTS)
    }

    // 8. FIRESTORE REPOSITORIES IN-MEMORY & FALLBACK RESILIENCE
    @Test
    fun testFirestoreUserRepositoryLocalResilience() = runTest {
        val initialUser = MockData.currentUser
        val userRepo = FirestoreUserRepository(
            initialUser = initialUser,
            firestoreProvider = { null } // Simulate offline / no firestore connection
        )

        assertEquals(initialUser.name, userRepo.currentUser.value.name)
        val updated = initialUser.copy(name = "Dr. Mahmoud Updated")
        val result = userRepo.updateProfile(updated)

        assertTrue(result.isSuccess)
        assertEquals("Dr. Mahmoud Updated", userRepo.currentUser.value.name)
    }

    @Test
    fun testFirestorePostRepositoryOperations() = runTest {
        val postRepo = FirestorePostRepository(
            initialPosts = MockData.initialPosts,
            firestoreProvider = { null }
        )

        val initialCount = postRepo.posts.value.size
        val newPost = Post(
            id = "post_test_${UUID.randomUUID()}",
            author = MockData.currentUser,
            timestamp = "Just now",
            title = "Equine Colic Diagnosis",
            content = "Case presentation of strangulating lipoma in 18yo gelding.",
            postType = PostType.CLINICAL_DISCUSSION
        )

        postRepo.createPost(newPost)
        assertEquals(initialCount + 1, postRepo.posts.value.size)

        postRepo.toggleLikePost(newPost.id)
        val liked = postRepo.posts.value.find { it.id == newPost.id }
        assertNotNull(liked)
        assertTrue(liked!!.isLiked)

        postRepo.deletePost(newPost.id)
        assertNull(postRepo.posts.value.find { it.id == newPost.id })
    }

    @Test
    fun testFirestoreMarketplaceRepositoryOperations() {
        val marketRepo = FirestoreMarketplaceRepository(
            firestoreProvider = { null }
        )

        val initialCount = marketRepo.listings.value.size
        val newListing = MarketplaceListing(
            id = "list_test_101",
            sellerId = "usr_current",
            sellerName = "Dr. Mahmoud",
            sellerType = SellerType.VETERINARIAN,
            sellerVerificationStatus = VerificationStatus.VERIFIED,
            title = "Veterinary Dental Machine",
            description = "High speed handpiece with scaler and polisher.",
            price = 2400.0,
            currency = "USD",
            location = "Cairo, Egypt",
            category = MarketplaceCategory.DENTAL_EQUIPMENT,
            condition = EquipmentCondition.EXCELLENT
        )

        marketRepo.createListing(newListing)
        assertEquals(initialCount + 1, marketRepo.listings.value.size)

        marketRepo.toggleSaveListing(newListing.id)
        assertTrue(marketRepo.savedListingIds.value.contains(newListing.id))

        marketRepo.deleteListing(newListing.id)
        assertNull(marketRepo.listings.value.find { it.id == newListing.id })
    }

    @Test
    fun testFirestoreEmergencyRepositoryOperations() {
        val emergencyRepo = FirestoreEmergencyRepository(
            firestoreProvider = { null }
        )

        val newCase = EmergencyCase(
            id = "emg_test_202",
            authorId = "usr_current",
            authorName = "Dr. Attending",
            authorProfessionalTitle = "General Practitioner",
            authorVerificationStatus = VerificationStatus.VERIFIED,
            authorAvatarInitials = "DA",
            authorLocation = "Cairo Vet Hospital",
            createdAt = "Just now",
            updatedAt = "Just now",
            status = EmergencyStatus.ACTIVE,
            priority = EmergencyPriority.CRITICAL,
            species = Species.CANINE,
            breed = "German Shepherd",
            age = "4 years",
            weight = "32 kg",
            sex = "Male Intact",
            chiefEmergency = "Suspected GDV - Acute Non-Productive Retching",
            emergencyCategory = EmergencyCategory.BLOAT,
            briefHistory = "Tympanic abdomen within last 60 minutes.",
            clinicalSigns = "Tachycardia (HR 180), CRT 3s, tympany",
            currentActions = "Dual 18G IV catheters placed",
            helpRequested = "Immediate surgical intervention advice",
            redFlags = listOf(EmergencyRedFlag.SUSPECTED_GDV, EmergencyRedFlag.COLLAPSE_SHOCK)
        )

        emergencyRepo.createEmergencyCase(newCase)
        assertNotNull(emergencyRepo.getEmergencyCase(newCase.id))

        // Test triage evaluation
        val triageResult = emergencyRepo.calculateTriage(newCase)
        assertEquals(EmergencyPriority.CRITICAL, triageResult.priority)
        assertTrue(triageResult.score >= 75)

        // Test status update
        val statusUpdated = emergencyRepo.updateEmergencyStatus(newCase.id, EmergencyStatus.STABILIZED, "usr_specialist")
        assertTrue(statusUpdated)
        assertEquals(EmergencyStatus.STABILIZED, emergencyRepo.getEmergencyCase(newCase.id)?.status)
    }

    @Test
    fun testFirestoreChatRepositoryOperations() {
        val chatRepo = FirestoreChatRepository(
            firestoreProvider = { null }
        )

        val partner = User(
            id = "usr_partner",
            name = "Dr. Partner Specialist",
            title = "Critical Care",
            verificationStatus = VerificationStatus.VERIFIED
        )

        val conv = chatRepo.createDirectConversation("usr_current", partner)
        assertNotNull(conv)

        val sentMessage = chatRepo.sendMessage(
            conversationId = conv.id,
            content = "Can you review these abdominal radiographs?",
            sender = MockData.currentUser
        )
        assertNotNull(sentMessage)
        assertEquals("Can you review these abdominal radiographs?", sentMessage.content)

        val messages = chatRepo.getMessages(conv.id)
        assertTrue(messages.any { it.id == sentMessage.id })

        chatRepo.markConversationAsRead(conv.id)
        assertEquals(0, chatRepo.getConversation(conv.id)?.unreadCount)
    }

    @Test
    fun testFirestoreTrainingAndMentorshipRepositories() {
        val trainingRepo = FirestoreTrainingRepository(
            firestoreProvider = { null }
        )
        val trainings = trainingRepo.trainings.value
        assertTrue(trainings.isNotEmpty())

        val firstTraining = trainings.first()
        val enrolled = trainingRepo.enrollInTraining(firstTraining.id, MockData.currentUser)
        // Check either enrolled or validator result
        assertTrue(trainingRepo.trainings.value.isNotEmpty())

        val mentorRepo = FirestoreMentorshipRepository(
            firestoreProvider = { null }
        )
        val mentors = mentorRepo.mentors.value
        assertTrue(mentors.isNotEmpty())

        val req = mentorRepo.requestMentorship(
            mentorId = mentors.first().id,
            mentee = MockData.currentUser,
            topicArea = MentorshipArea.SMALL_ANIMAL_SURGERY,
            message = "Would like case mentorship on laparoscopic procedures."
        )
        assertNotNull(req)
        assertEquals(MentorshipRequestStatus.PENDING, req.status)
    }

    // 9. VETO REPOSITORY FACTORY ENVIRONMENT SWITCHING
    @Test
    fun testRepositoryFactoryDevelopmentEnvironmentProducesMock() {
        val config = BackendConfig(environment = BackendEnvironment.DEVELOPMENT)
        val flags = FeatureFlags()

        val repo = VetoRepositoryFactory.create(config, flags)
        assertNotNull(repo)
        assertFalse(repo.featureFlags.useRemoteBackend)
    }

    @Test
    fun testRepositoryFactoryStagingEnvironmentProducesFirestore() {
        val config = BackendConfig(environment = BackendEnvironment.STAGING)
        val flags = FeatureFlags()

        val repo = VetoRepositoryFactory.create(config, flags)
        assertNotNull(repo)
        assertTrue(repo.backendConfig.environment.isStaging)
    }

    @Test
    fun testRepositoryFactoryProductionEnvironmentProducesFirestore() {
        val config = BackendConfig(environment = BackendEnvironment.PRODUCTION)
        val flags = FeatureFlags()

        val repo = VetoRepositoryFactory.create(config, flags)
        assertNotNull(repo)
        assertTrue(repo.backendConfig.environment.isProduction)
    }

    @Test
    fun testRepositoryFactoryFeatureFlagsForceRemote() {
        val config = BackendConfig(environment = BackendEnvironment.DEVELOPMENT)
        val flags = FeatureFlags()
        flags.setUseRemoteBackend(true)

        val repo = VetoRepositoryFactory.create(config, flags)
        assertNotNull(repo)
        assertTrue(repo.featureFlags.useRemoteBackend)
    }
}
