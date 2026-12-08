package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.MockData
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.remote.firebase.RepositorySyncState
import com.example.models.Post
import com.example.models.PostType
import com.example.models.Species
import com.example.ui.screens.SharedClinicalCasesFeedScreen
import com.example.ui.theme.VetoTheme
import com.example.ui.viewmodel.SharedCasesFeedTab
import com.example.ui.viewmodel.SharedCasesSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SharedClinicalCasesFeedUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun displaysLoadingAndErrorStatesWithRetryCallback() {
        var refreshClicks = 0
        var casesState by mutableStateOf(RepositorySyncState.loading())
        var postsState by mutableStateOf(RepositorySyncState.loading())

        composeTestRule.setContent {
            VetoTheme {
                SharedClinicalCasesFeedScreen(
                    clinicalCases = emptyList(),
                    posts = emptyList(),
                    casesSyncState = casesState,
                    postsSyncState = postsState,
                    selectedTab = SharedCasesFeedTab.ALL,
                    selectedSpecies = null,
                    selectedSort = SharedCasesSort.NEWEST,
                    searchQuery = "",
                    currentUserId = "vet_test",
                    onBack = {},
                    onTabSelected = {},
                    onSpeciesSelected = {},
                    onSortSelected = {},
                    onSearchQueryChange = {},
                    onClearFilters = {},
                    onRefreshFeed = { refreshClicks++ },
                    onPublishCaseClick = {},
                    onPublishPostClick = {},
                    onCaseClick = {},
                    onLikeCase = {},
                    onSaveCase = {},
                    onCaseChatClick = {},
                    onPostClick = {},
                    onLikePost = {},
                    onSavePost = {},
                    onVotePoll = { _, _ -> },
                    onCommentPost = { _, _ -> },
                    onReportPost = {},
                    onPromptBlockUser = {},
                    onMuteUser = {},
                    onPromptDeletePost = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("shared_cases_loading_state").assertIsDisplayed()

        casesState = RepositorySyncState(
            status = RepositoryLoadStatus.ERROR,
            errorMessage = "Firestore permissions denied.",
            isPermissionDenied = true
        )
        postsState = RepositorySyncState.loaded()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("shared_cases_error_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("Try Again", useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, refreshClicks)
    }

    @Test
    fun rendersFirestoreClinicalCasesAndCommunityPostsAndSupportsFiltering() {
        val sampleCase = MockData.initialClinicalCases.first()
        val clinicalPost = Post(
            id = "post_ui_1",
            author = MockData.currentUser,
            timestamp = "10m ago",
            title = "Bovine Displaced Abomasum Surgery",
            content = "Right paramedian abomasopexy performed smoothly.",
            postType = PostType.CLINICAL_DISCUSSION,
            species = Species.BOVINE,
            patientBreed = "Holstein",
            patientAge = "4 years",
            urgencyLevel = "URGENT",
            createdAtMillis = 5000L
        )
        val generalPost = Post(
            id = "post_ui_2",
            author = MockData.currentUser,
            timestamp = "1h ago",
            title = "Clinic Scheduling Update",
            content = "Weekend rotation schedule posted.",
            postType = PostType.TEXT,
            createdAtMillis = 4000L
        )

        var selectedTab by mutableStateOf(SharedCasesFeedTab.ALL)
        var query by mutableStateOf("")
        var clickedCaseId: String? = null
        var clickedPostId: String? = null

        composeTestRule.setContent {
            VetoTheme {
                SharedClinicalCasesFeedScreen(
                    clinicalCases = listOf(sampleCase),
                    posts = listOf(clinicalPost, generalPost),
                    casesSyncState = RepositorySyncState.loaded(),
                    postsSyncState = RepositorySyncState.loaded(),
                    selectedTab = selectedTab,
                    selectedSpecies = null,
                    selectedSort = SharedCasesSort.NEWEST,
                    searchQuery = query,
                    currentUserId = MockData.currentUser.id,
                    onBack = {},
                    onTabSelected = { selectedTab = it },
                    onSpeciesSelected = {},
                    onSortSelected = {},
                    onSearchQueryChange = { query = it },
                    onClearFilters = { query = "" },
                    onRefreshFeed = {},
                    onPublishCaseClick = {},
                    onPublishPostClick = {},
                    onCaseClick = { clickedCaseId = it.id },
                    onLikeCase = {},
                    onSaveCase = {},
                    onCaseChatClick = {},
                    onPostClick = { clickedPostId = it.id },
                    onLikePost = {},
                    onSavePost = {},
                    onVotePoll = { _, _ -> },
                    onCommentPost = { _, _ -> },
                    onReportPost = {},
                    onPromptBlockUser = {},
                    onMuteUser = {},
                    onPromptDeletePost = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("shared_cases_feed_list")
            .performScrollToNode(hasTestTag("shared_feed_case_${sampleCase.id}"))
        composeTestRule.onNodeWithTag("shared_feed_case_${sampleCase.id}").assertIsDisplayed()
        composeTestRule.onNodeWithText(sampleCase.title, useUnmergedTree = true).assertIsDisplayed()

        // Tap case opens detail
        composeTestRule.onNodeWithTag("shared_feed_case_${sampleCase.id}").performClick()
        assertEquals(sampleCase.id, clickedCaseId)

        composeTestRule.onNodeWithTag("shared_cases_feed_list")
            .performScrollToNode(hasTestTag("shared_feed_post_post_ui_1"))
        composeTestRule.onNodeWithTag("shared_feed_post_post_ui_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bovine Displaced Abomasum Surgery", useUnmergedTree = true)
            .assertIsDisplayed()

        // Switch to All Posts tab and verify general post appears
        composeTestRule.onNodeWithTag("shared_cases_tab_all_posts").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("shared_cases_feed_list")
            .performScrollToNode(hasTestTag("shared_feed_post_post_ui_2"))
        composeTestRule.onNodeWithTag("shared_feed_post_post_ui_2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Clinic Scheduling Update", useUnmergedTree = true)
            .assertIsDisplayed()

        // Search narrows to Bovine clinical post
        composeTestRule.onNodeWithTag("shared_cases_search_input").performTextInput("Abomasum")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("shared_cases_feed_list")
            .performScrollToNode(hasTestTag("shared_feed_post_post_ui_1"))
        composeTestRule.onNodeWithTag("shared_feed_post_post_ui_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shared_feed_post_post_ui_2").assertDoesNotExist()

        composeTestRule.onNodeWithTag("shared_feed_post_post_ui_1").performClick()
        assertTrue(clickedPostId == "post_ui_1")
    }
}
