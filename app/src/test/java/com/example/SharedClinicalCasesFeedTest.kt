package com.example

import com.example.data.MockData
import com.example.data.VetoRepository
import com.example.data.cases.FirestoreClinicalCaseRepository
import com.example.data.post.FirestorePostRepository
import com.example.data.remote.dto.PostDto
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.remote.mappers.EntityMappers
import com.example.models.ClinicalCase
import com.example.models.Post
import com.example.models.PostCategory
import com.example.models.PostType
import com.example.models.Species
import com.example.models.User
import com.example.models.UserType
import com.example.models.VerificationStatus
import com.example.ui.screens.SharedClinicalFeedEntry
import com.example.ui.screens.buildSharedClinicalFeedEntries
import com.example.ui.viewmodel.SharedCasesFeedTab
import com.example.ui.viewmodel.SharedCasesSort
import com.example.ui.viewmodel.VetoViewModel
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class SharedClinicalCasesFeedTest {

    private val testDispatcher = StandardTestDispatcher()

    private val drLayla = User(
        id = "vet_layla",
        name = "Dr. Layla Mansour",
        title = "Small Animal Surgeon",
        specialty = "Soft Tissue Surgery",
        userType = UserType.SPECIALIST,
        verificationStatus = VerificationStatus.VERIFIED
    )

    private val drTariq = User(
        id = "vet_tariq",
        name = "Dr. Tariq Hassan",
        title = "Equine Practitioner",
        specialty = "Equine Medicine",
        userType = UserType.VETERINARIAN,
        verificationStatus = VerificationStatus.VERIFIED
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // 1. EntityMappers PostDto <-> Post clinical metadata preservation
    @Test
    fun entityMappers_preservesClinicalMetadataAndImagesInPostRoundTrip() {
        val dto = PostDto(
            id = "post_clin_101",
            authorId = "vet_layla",
            authorName = "Dr. Layla Mansour",
            authorTitle = "Small Animal Surgeon",
            authorVerified = true,
            timestamp = "15m ago",
            title = "Gastric Dilatation-Volvulus Stabilization",
            content = "Performed trocar decompression and derotation under balanced anesthesia.",
            type = "CLINICAL_DISCUSSION",
            species = "CANINE",
            patientAge = "6 years",
            patientBreed = "Great Dane",
            tags = listOf("gdv", "emergency", "surgery"),
            imageUrls = listOf("https://example.com/gdv_rad.jpg"),
            likesCount = 28,
            commentsCount = 9,
            urgencyLevel = "CRITICAL",
            createdAtMillis = 1_732_000_000_000L
        )

        val domain = EntityMappers.toDomain(dto, currentUserId = "vet_tariq")
        assertEquals("post_clin_101", domain.id)
        assertEquals(Species.CANINE, domain.species)
        assertEquals("6 years", domain.patientAge)
        assertEquals("Great Dane", domain.patientBreed)
        assertEquals("CRITICAL", domain.urgencyLevel)
        assertEquals(PostCategory.CLINICAL.displayName, domain.category)
        assertEquals("https://example.com/gdv_rad.jpg", domain.imageUrl)
        assertEquals(listOf("https://example.com/gdv_rad.jpg"), domain.images)
        assertEquals(1_732_000_000_000L, domain.createdAtMillis)
        assertTrue(domain.isSharedClinicalCasePost())

        val roundTrip = EntityMappers.toDto(domain)
        assertEquals("CANINE", roundTrip.species)
        assertEquals("6 years", roundTrip.patientAge)
        assertEquals("Great Dane", roundTrip.patientBreed)
        assertEquals("CRITICAL", roundTrip.urgencyLevel)
        assertEquals(1_732_000_000_000L, roundTrip.createdAtMillis)
        assertEquals(listOf("https://example.com/gdv_rad.jpg"), roundTrip.imageUrls)
    }

    @Test
    fun post_isSharedClinicalCasePost_distinguishesClinicalAndCasualPosts() {
        val clinicalPost = Post(
            id = "p_clinical",
            author = drLayla,
            timestamp = "1h ago",
            title = "Feline Hypertrophic Cardiomyopathy Echo",
            content = "LA:Ao ratio 2.1 with spontaneous echo contrast.",
            postType = PostType.CLINICAL_DISCUSSION,
            species = Species.FELINE
        )
        val hashtagClinicalPost = Post(
            id = "p_tag",
            author = drTariq,
            timestamp = "2h ago",
            title = "Colic workup tips",
            content = "Rectal exam + nasogastric intubation findings.",
            postType = PostType.TEXT,
            hashtags = listOf("ClinicalCase", "Equine")
        )
        val casualPost = Post(
            id = "p_casual",
            author = drTariq,
            timestamp = "3h ago",
            title = "Clinic Coffee Break",
            content = "Happy Friday everyone at the clinic!",
            postType = PostType.TEXT,
            category = PostCategory.GENERAL.displayName,
            hashtags = listOf("vetlife")
        )

        assertTrue(clinicalPost.isSharedClinicalCasePost())
        assertTrue(hashtagClinicalPost.isSharedClinicalCasePost())
        assertFalse(casualPost.isSharedClinicalCasePost())
    }

    // 2. FirestorePostRepository real-time sync, PERMISSION_DENIED, and refresh/retry recovery
    @Test
    fun firestorePostRepository_handlesSnapshotsPermissionDeniedAndRecoveryWithoutDuplicateListeners() {
        val attachCount = AtomicInteger(0)
        val detachCount = AtomicInteger(0)
        var activeCallback: ((List<Post>?, Throwable?) -> Unit)? = null

        val repo = FirestorePostRepository(
            initialPosts = emptyList(),
            firestoreProvider = { null },
            postsListenerBinder = { _, onEvent ->
                attachCount.incrementAndGet()
                activeCallback = onEvent
                ListenerRegistration { detachCount.incrementAndGet() }
            },
            hasSessionCheck = { it == "vet_layla" }
        )

        // Missing/blank session remains IDLE and never attaches
        repo.setActiveUserId("")
        assertEquals(RepositoryLoadStatus.IDLE, repo.syncState.value.status)
        assertEquals(0, attachCount.get())

        // Valid session attaches once and transitions to LOADING
        repo.setActiveUserId("vet_layla")
        assertEquals(1, attachCount.get())
        assertEquals(RepositoryLoadStatus.LOADING, repo.syncState.value.status)

        // Calling setActiveUserId with the same active user does not duplicate the listener
        repo.setActiveUserId("vet_layla")
        assertEquals(1, attachCount.get())

        // Snapshot delivery updates posts & sets LOADED
        val fetchedPost = Post(
            id = "fs_post_1",
            author = drLayla,
            timestamp = "Just now",
            title = "Canine Parvo Electrolyte Protocol",
            content = "Potassium supplementation calculation from baseline chem.",
            postType = PostType.CLINICAL_DISCUSSION,
            species = Species.CANINE,
            createdAtMillis = 100L
        )
        activeCallback?.invoke(listOf(fetchedPost), null)
        assertEquals(RepositoryLoadStatus.LOADED, repo.syncState.value.status)
        assertNull(repo.repositoryError.value)
        assertEquals(listOf("fs_post_1"), repo.posts.value.map { it.id })

        // PERMISSION_DENIED detaches listener and surfaces ERROR state cleanly
        val permDenied = FirebaseFirestoreException(
            "Missing or insufficient permissions.",
            FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
        activeCallback?.invoke(null, permDenied)
        assertEquals(RepositoryLoadStatus.ERROR, repo.syncState.value.status)
        assertTrue(repo.syncState.value.isPermissionDenied)
        assertNotNull(repo.repositoryError.value)
        assertTrue(detachCount.get() >= 1)

        // retry() re-attaches listener once and recovers to LOADED upon next snapshot
        repo.retry()
        assertEquals(2, attachCount.get())
        assertEquals(RepositoryLoadStatus.LOADING, repo.syncState.value.status)

        activeCallback?.invoke(listOf(fetchedPost), null)
        assertEquals(RepositoryLoadStatus.LOADED, repo.syncState.value.status)
        assertNull(repo.repositoryError.value)

        // refresh() tears down previous listener cleanly and re-attaches once
        repo.refresh()
        assertEquals(3, attachCount.get())
    }

    // 3. FirestoreClinicalCaseRepository syncState & recovery
    @Test
    fun firestoreClinicalCaseRepository_tracksSyncStateAndRecoversOnRefresh() {
        val attachCount = AtomicInteger(0)
        var activeCallback: ((List<ClinicalCase>?, Throwable?) -> Unit)? = null

        val repo = FirestoreClinicalCaseRepository(
            initialCases = emptyList(),
            firestoreProvider = { null },
            casesListenerBinder = { _, onEvent ->
                attachCount.incrementAndGet()
                activeCallback = onEvent
                ListenerRegistration {}
            },
            hasSessionCheck = { it == "vet_tariq" }
        )

        repo.setActiveUserId("vet_tariq")
        assertEquals(1, attachCount.get())
        assertEquals(RepositoryLoadStatus.LOADING, repo.syncState.value.status)

        val permDenied = FirebaseFirestoreException(
            "Permission denied",
            FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
        activeCallback?.invoke(null, permDenied)
        assertEquals(RepositoryLoadStatus.ERROR, repo.syncState.value.status)
        assertTrue(repo.syncState.value.isPermissionDenied)

        repo.refresh()
        assertEquals(2, attachCount.get())
        assertEquals(RepositoryLoadStatus.LOADING, repo.syncState.value.status)

        val remoteCase = MockData.initialClinicalCases.first()
        activeCallback?.invoke(listOf(remoteCase), null)
        assertEquals(RepositoryLoadStatus.LOADED, repo.syncState.value.status)
        assertNull(repo.repositoryError.value)
        assertEquals(1, repo.clinicalCases.value.size)
    }

    // 4. buildSharedClinicalFeedEntries filtering & sorting
    @Test
    fun buildSharedClinicalFeedEntries_filtersByTabSpeciesQueryAndSort() {
        val canineCase = MockData.initialClinicalCases.first().copy(
            id = "case_canine_1",
            title = "Canine Pyometra Emergency OHE",
            species = Species.CANINE,
            breed = "Golden Retriever",
            likesCount = 45,
            commentsCount = 12,
            isSaved = true
        )
        val equineCase = MockData.initialClinicalCases.first().copy(
            id = "case_equine_2",
            title = "Equine Tendon Laceration Repair",
            species = Species.EQUINE,
            breed = "Arabian",
            likesCount = 18,
            commentsCount = 30,
            isSaved = false
        )
        val felineClinicalPost = Post(
            id = "post_feline_1",
            author = drLayla,
            timestamp = "20m ago",
            title = "Feline Urethral Obstruction Catheterization",
            content = "Decompressed bladder prior to flushing with warm saline.",
            postType = PostType.CLINICAL_DISCUSSION,
            species = Species.FELINE,
            patientBreed = "Domestic Shorthair",
            likesCount = 60,
            commentsCount = 5,
            isSaved = true,
            createdAtMillis = 2_000L
        )
        val generalSocialPost = Post(
            id = "post_general_1",
            author = drTariq,
            timestamp = "1h ago",
            title = "Conference Travel Recommendations",
            content = "Who is attending Cairo Vet Expo next month?",
            postType = PostType.TEXT,
            category = PostCategory.GENERAL.displayName,
            likesCount = 10,
            commentsCount = 2,
            createdAtMillis = 3_000L
        )

        val cases = listOf(canineCase, equineCase)
        val posts = listOf(felineClinicalPost, generalSocialPost)

        // ALL includes CaseRecords + ClinicalPosts, excludes generalSocialPost
        val allEntries = buildSharedClinicalFeedEntries(
            clinicalCases = cases,
            posts = posts,
            selectedTab = SharedCasesFeedTab.ALL,
            selectedSpecies = null,
            selectedSort = SharedCasesSort.NEWEST,
            searchQuery = ""
        )
        assertEquals(3, allEntries.size)
        assertFalse(allEntries.any { it is SharedClinicalFeedEntry.CommunityPost && it.post.id == "post_general_1" })

        // ALL_POSTS exposes every community post including generalSocialPost
        val allPosts = buildSharedClinicalFeedEntries(
            clinicalCases = cases,
            posts = posts,
            selectedTab = SharedCasesFeedTab.ALL_POSTS,
            selectedSpecies = null,
            selectedSort = SharedCasesSort.NEWEST,
            searchQuery = ""
        )
        assertEquals(listOf("post_general_1", "post_feline_1"), allPosts.map { (it as SharedClinicalFeedEntry.CommunityPost).post.id })

        // CLINICAL_POSTS excludes case records and non-clinical posts
        val clinicalPostsOnly = buildSharedClinicalFeedEntries(
            clinicalCases = cases,
            posts = posts,
            selectedTab = SharedCasesFeedTab.CLINICAL_POSTS,
            selectedSpecies = null,
            selectedSort = SharedCasesSort.NEWEST,
            searchQuery = ""
        )
        assertEquals(listOf("post_feline_1"), clinicalPostsOnly.map { (it as SharedClinicalFeedEntry.CommunityPost).post.id })

        // CASE_RECORDS + Species filter
        val equineCases = buildSharedClinicalFeedEntries(
            clinicalCases = cases,
            posts = posts,
            selectedTab = SharedCasesFeedTab.CASE_RECORDS,
            selectedSpecies = Species.EQUINE,
            selectedSort = SharedCasesSort.NEWEST,
            searchQuery = ""
        )
        assertEquals(listOf("case_equine_2"), equineCases.map { (it as SharedClinicalFeedEntry.CaseRecord).clinicalCase.id })

        // BOOKMARKED includes only saved case & saved post
        val bookmarked = buildSharedClinicalFeedEntries(
            clinicalCases = cases,
            posts = posts,
            selectedTab = SharedCasesFeedTab.BOOKMARKED,
            selectedSpecies = null,
            selectedSort = SharedCasesSort.MOST_LIKED,
            searchQuery = ""
        )
        assertEquals(listOf("post_feline_1", "case_canine_1"), bookmarked.map {
            when (it) {
                is SharedClinicalFeedEntry.CaseRecord -> it.clinicalCase.id
                is SharedClinicalFeedEntry.CommunityPost -> it.post.id
            }
        })

        // MOST_DISCUSSED sort orders by commentsCount descending
        val mostDiscussed = buildSharedClinicalFeedEntries(
            clinicalCases = cases,
            posts = posts,
            selectedTab = SharedCasesFeedTab.ALL,
            selectedSpecies = null,
            selectedSort = SharedCasesSort.MOST_DISCUSSED,
            searchQuery = ""
        )
        assertEquals(listOf(30, 12, 5), mostDiscussed.map { it.commentsCount })

        // Search query matches breed across case and post
        val searchResults = buildSharedClinicalFeedEntries(
            clinicalCases = cases,
            posts = posts,
            selectedTab = SharedCasesFeedTab.ALL,
            selectedSpecies = null,
            selectedSort = SharedCasesSort.NEWEST,
            searchQuery = "Golden Retriever"
        )
        assertEquals(1, searchResults.size)
        assertEquals("case_canine_1", (searchResults.first() as SharedClinicalFeedEntry.CaseRecord).clinicalCase.id)
    }

    // 5. VetoViewModel shared clinical cases feed state management
    @Test
    fun vetoViewModel_updatesSharedClinicalCasesFeedStateAndFilters() = runTest {
        val vetoRepo = VetoRepository()
        vetoRepo.syncCurrentUserFromAuth(drLayla)
        val viewModel = VetoViewModel(repository = vetoRepo)

        assertFalse(viewModel.uiState.value.isSharedClinicalCasesOpen)

        viewModel.openSharedClinicalCasesFeed()
        assertTrue(viewModel.uiState.value.isSharedClinicalCasesOpen)

        viewModel.setSharedCasesFeedTab(SharedCasesFeedTab.CLINICAL_POSTS)
        viewModel.setSharedCasesSpeciesFilter(Species.CANINE)
        viewModel.setSharedCasesSort(SharedCasesSort.MOST_LIKED)
        viewModel.setSharedCasesSearchQuery("pyometra")

        val filteredState = viewModel.uiState.value
        assertEquals(SharedCasesFeedTab.CLINICAL_POSTS, filteredState.sharedCasesFeedTab)
        assertEquals(Species.CANINE, filteredState.sharedCasesSpeciesFilter)
        assertEquals(SharedCasesSort.MOST_LIKED, filteredState.sharedCasesSort)
        assertEquals("pyometra", filteredState.sharedCasesSearchQuery)

        // Toggling same species clears it
        viewModel.setSharedCasesSpeciesFilter(Species.CANINE)
        assertNull(viewModel.uiState.value.sharedCasesSpeciesFilter)

        viewModel.clearSharedCasesFilters()
        val resetState = viewModel.uiState.value
        assertEquals(SharedCasesFeedTab.ALL, resetState.sharedCasesFeedTab)
        assertNull(resetState.sharedCasesSpeciesFilter)
        assertEquals(SharedCasesSort.NEWEST, resetState.sharedCasesSort)
        assertEquals("", resetState.sharedCasesSearchQuery)

        viewModel.refreshSharedClinicalCasesFeed()
        viewModel.closeSharedClinicalCasesFeed()
        assertFalse(viewModel.uiState.value.isSharedClinicalCasesOpen)
    }
}
