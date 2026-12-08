package com.example

import com.example.core.algorithm.TrendingPostCalculator
import com.example.core.validation.HashtagNormalizer
import com.example.core.validation.PostValidator
import com.example.data.VetoRepository
import com.example.data.auth.MockAuthRepository
import com.example.data.post.MockPostRepository
import com.example.data.user.MockUserRepository
import com.example.data.verification.MockVerificationRepository
import com.example.models.*
import com.example.ui.viewmodel.CommunitySubTab
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase2BCommunityPostCommentsFeedTest {

    private lateinit var postRepository: MockPostRepository
    private lateinit var authRepository: MockAuthRepository
    private lateinit var userRepository: MockUserRepository
    private lateinit var verificationRepository: MockVerificationRepository
    private lateinit var vetoRepository: VetoRepository
    private lateinit var viewModel: VetoViewModel

    private val testAuthor = User(
        id = "doc_test_1",
        name = "Dr. Sarah Jenkins",
        title = "Senior Veterinary Surgeon",
        specialty = "Small Animal Surgery",
        userType = UserType.SPECIALIST,
        location = "Cairo, Egypt",
        avatarInitials = "SJ",
        verificationStatus = VerificationStatus.VERIFIED
    )

    @Before
    fun setup() {
        authRepository = MockAuthRepository()
        userRepository = MockUserRepository()
        verificationRepository = MockVerificationRepository()
        postRepository = MockPostRepository()

        vetoRepository = VetoRepository(
            authRepository = authRepository,
            userRepository = userRepository,
            verificationRepository = verificationRepository,
            postRepository = postRepository
        )
        viewModel = VetoViewModel(repository = vetoRepository)
    }

    @Test
    fun testHashtagNormalizer() {
        val normalized = HashtagNormalizer.normalize("#Surgery ##Orthopedics, #FelineMedicine")
        assertEquals(listOf("Surgery", "Orthopedics", "FelineMedicine"), normalized)

        val formatted = HashtagNormalizer.formatDisplay(listOf("Surgery", "InternalMedicine"))
        assertEquals("#Surgery #InternalMedicine", formatted)
    }

    @Test
    fun testPostValidator() {
        assertTrue(PostValidator.validate(content = "Clinical discussion details here...", title = "Managing Feline Pancreatitis").isValid)
        assertFalse(PostValidator.validate(content = "Content here", title = "").isValid)
        assertFalse(PostValidator.validate(content = "", title = "Valid Title").isValid)

        val longContent = "A".repeat(5001)
        assertFalse(PostValidator.validate(content = longContent, title = "Title").isValid)

        val validContent = "A".repeat(5000)
        assertTrue(PostValidator.validate(content = validContent, title = "Title").isValid)
    }

    @Test
    fun testTrendingPostCalculatorScore() {
        val postLow = Post(
            id = "p_low",
            author = testAuthor,
            timestamp = "1d",
            title = "Low engagement",
            content = "Content",
            likesCount = 2,
            commentsCount = 1,
            sharesCount = 0,
            savesCount = 0
        )

        val postHigh = Post(
            id = "p_high",
            author = testAuthor,
            timestamp = "1h",
            title = "High engagement",
            content = "Content",
            likesCount = 50,
            commentsCount = 20,
            sharesCount = 10,
            savesCount = 15,
            references = listOf(Reference("r1", "ACVIM Consensus", "ACVIM Board", "JVIM", 2024, "10.1111/jvim.12345"))
        )

        val scoreLow = TrendingPostCalculator.calculateScore(postLow)
        val scoreHigh = TrendingPostCalculator.calculateScore(postHigh)

        assertTrue(scoreHigh > scoreLow)
        val ranked = TrendingPostCalculator.rankPosts(listOf(postLow, postHigh))
        assertEquals("p_high", ranked.first().id)
    }

    @Test
    fun testPostRepositoryCreateAndLikePost() = runTest {
        val postToCreate = Post(
            id = "post_test_created",
            author = testAuthor,
            timestamp = "Just now",
            title = "Ultrasound Findings in Canine GDV",
            content = "Compartmentalization observed with splenic displacement...",
            hashtags = listOf("Ultrasound", "Emergency"),
            category = "Emergency",
            postType = PostType.CLINICAL_DISCUSSION
        )

        postRepository.createPost(postToCreate)
        assertTrue(postRepository.posts.value.any { it.id == postToCreate.id })

        val initialLikes = postToCreate.likesCount
        postRepository.toggleLikePost(postToCreate.id)
        val likedPost = postRepository.posts.value.find { it.id == postToCreate.id }
        assertTrue(likedPost?.isLiked == true)
        assertEquals(initialLikes + 1, likedPost?.likesCount)

        postRepository.toggleLikePost(postToCreate.id)
        val unlikedPost = postRepository.posts.value.find { it.id == postToCreate.id }
        assertTrue(unlikedPost?.isLiked == false)
        assertEquals(initialLikes, unlikedPost?.likesCount)
    }

    @Test
    fun testPostRepositorySaveAndPollVote() = runTest {
        val pollPost = Post(
            id = "post_poll_test",
            author = testAuthor,
            timestamp = "Just now",
            title = "First-choice Anticonvulsant in Status Epilepticus",
            content = "Which IV protocol do you prioritize initially?",
            hashtags = listOf("Neurology"),
            category = "Neurology",
            postType = PostType.POLL,
            pollOptions = listOf(
                PollOption("opt_1", "Diazepam 0.5 mg/kg IV"),
                PollOption("opt_2", "Midazolam 0.2 mg/kg IV"),
                PollOption("opt_3", "Levetiracetam 60 mg/kg IV")
            )
        )

        postRepository.createPost(pollPost)
        postRepository.toggleSavePost(pollPost.id)
        val saved = postRepository.posts.value.find { it.id == pollPost.id }
        assertTrue(saved?.isSaved == true)

        val firstOptionId = pollPost.pollOptions.first().id
        postRepository.votePoll(pollPost.id, firstOptionId)
        val votedPost = postRepository.posts.value.find { it.id == pollPost.id }
        val opt = votedPost?.pollOptions?.find { it.id == firstOptionId }
        assertTrue(opt?.isVotedByMe == true)
        assertEquals(1, opt?.votesCount)
    }

    @Test
    fun testPostRepositoryCommentsAndNestedReplies() = runTest {
        val post = postRepository.posts.value.first()
        postRepository.addComment(
            postId = post.id,
            author = testAuthor,
            content = "Great clinical pearl. Have you tried combining with buprenorphine?",
            parentCommentId = null
        )

        val updatedPost = postRepository.posts.value.find { it.id == post.id }
        val addedComment = updatedPost?.comments?.find { it.content.contains("buprenorphine") }
        assertNotNull(addedComment)

        // Add 1-level reply to this comment
        postRepository.addComment(
            postId = post.id,
            author = testAuthor,
            content = "Yes, we routinely combine buprenorphine in multimodal anesthesia.",
            parentCommentId = addedComment?.id
        )

        val postWithReply = postRepository.posts.value.find { it.id == post.id }
        val parent = postWithReply?.comments?.find { it.id == addedComment?.id }
        val reply = parent?.replies?.find { it.content.contains("multimodal") }
        assertNotNull(reply)

        // Like reply
        postRepository.toggleLikeComment(post.id, reply!!.id)
        val postAfterLike = postRepository.posts.value.find { it.id == post.id }
        val targetReply = postAfterLike?.comments?.find { it.id == addedComment?.id }?.replies?.find { it.id == reply.id }
        assertTrue(targetReply?.isLiked == true)

        // Delete reply
        postRepository.deleteComment(post.id, reply.id)
        val postAfterDelete = postRepository.posts.value.find { it.id == post.id }
        val targetParent = postAfterDelete?.comments?.find { it.id == addedComment?.id }
        assertFalse(targetParent?.replies?.any { it.id == reply.id } == true)
    }

    @Test
    fun testPostRepositoryReportAndBlockUser() = runTest {
        val post = postRepository.posts.value.first()
        val authorId = post.author.id

        postRepository.reportPost(
            postId = post.id,
            reason = ReportReason.MEDICAL_MISINFORMATION,
            details = "Dosage is tenfold off",
            reportedByUserId = testAuthor.id
        )
        val reports = postRepository.reports.value
        assertTrue(reports.any { it.postId == post.id && it.reason == ReportReason.MEDICAL_MISINFORMATION })

        postRepository.blockUser(authorId)
        assertTrue(postRepository.blockedUserIds.value.contains(authorId))
        // Post by blocked user should be filtered from visible posts
        assertFalse(postRepository.posts.value.any { it.author.id == authorId })
    }

    @Test
    fun testPostRepositoryFollowAndMute() = runTest {
        val targetUserId = "usr_new_specialist_99"

        assertFalse(postRepository.followingUserIds.value.contains(targetUserId))
        postRepository.toggleFollowUser(targetUserId)
        assertTrue(postRepository.followingUserIds.value.contains(targetUserId))
        postRepository.toggleFollowUser(targetUserId)
        assertFalse(postRepository.followingUserIds.value.contains(targetUserId))

        assertFalse(postRepository.mutedUserIds.value.contains(targetUserId))
        postRepository.muteUser(targetUserId)
        assertTrue(postRepository.mutedUserIds.value.contains(targetUserId))
        postRepository.unmuteUser(targetUserId)
        assertFalse(postRepository.mutedUserIds.value.contains(targetUserId))
    }

    @Test
    fun testDraftPreservation() = runTest {
        val draft = DraftPost(
            title = "Draft surgical protocol",
            content = "Lateral suture technique...",
            category = "Surgery",
            postType = PostType.CLINICAL_DISCUSSION,
            hashtags = listOf("Surgery", "Orthopedics"),
            pollOptions = emptyList()
        )

        viewModel.saveDraftPost(
            title = draft.title,
            content = draft.content,
            category = draft.category,
            postType = draft.postType,
            hashtags = draft.hashtags,
            pollOptions = draft.pollOptions
        )

        assertEquals("Draft surgical protocol", viewModel.draftPost.value?.title)
        viewModel.clearDraftPost()
        assertNull(viewModel.draftPost.value)
    }

    @Test
    fun testCommunitySubTabsAndFilters() = runTest {
        viewModel.selectCommunitySubTab(CommunitySubTab.TRENDING)
        assertEquals(CommunitySubTab.TRENDING, viewModel.uiState.value.communitySubTab)

        viewModel.setHashtagFilter("#Surgery")
        assertEquals("Surgery", viewModel.uiState.value.selectedHashtagFilter)

        viewModel.setCategoryFilter("Clinical Case")
        assertEquals("Clinical Case", viewModel.uiState.value.selectedCategoryFilter)

        viewModel.clearAllCommunityFilters()
        assertNull(viewModel.uiState.value.selectedHashtagFilter)
        assertNull(viewModel.uiState.value.selectedCategoryFilter)
        assertEquals("", viewModel.uiState.value.searchQuery)
    }
}
