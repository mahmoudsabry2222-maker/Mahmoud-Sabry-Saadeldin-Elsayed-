@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.CollapsibleHeaderScrollCalculator
import com.example.core.ui.HomeFeedCoordinator
import com.example.core.ui.HomeFeedEntry
import com.example.core.ui.HomeFeedFilter
import com.example.core.ui.HomeSearchResults
import com.example.core.ui.HomeStoryItem
import com.example.core.ui.HomeStoryTarget
import com.example.data.remote.firebase.RepositorySyncState
import com.example.models.BadgeSanitizer
import com.example.models.CaseOfTheWeek
import com.example.models.ClinicalCase
import com.example.models.MarketplaceListing
import com.example.models.Post
import com.example.models.ProfessionalBadge
import com.example.models.ProfessionalBadgeType
import com.example.models.PublicBadgeProfile
import com.example.models.Training
import com.example.models.User
import com.example.models.UserType
import com.example.models.VerificationStatus
import com.example.ui.components.ClinicalCasePostCard
import com.example.ui.components.EducationalPostCard
import com.example.ui.components.FeedFilters
import com.example.ui.components.HomeAppBar
import com.example.ui.components.HomeSearchBar
import com.example.ui.components.ProfessionalBadgeRow
import com.example.ui.components.QuickActionsSection
import com.example.ui.components.SectionHeader
import com.example.ui.components.StandardPostCard
import com.example.ui.components.StoriesSection
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoErrorState
import com.example.ui.components.VetoLoadingState
import com.example.ui.theme.VetoBackground
import com.example.ui.theme.VetoCardBackground
import com.example.ui.theme.VetoCardBorder
import com.example.ui.theme.VetoIceTeal
import com.example.ui.theme.VetoOutlineVariant
import com.example.ui.theme.VetoPrimary
import com.example.ui.theme.VetoTextHeading
import com.example.ui.theme.VetoTextMuted
import com.example.ui.theme.VetoTextSecondary
import com.example.ui.theme.VetoTypography
import com.example.ui.viewmodel.VetoTab
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    currentUser: User,
    posts: List<Post>,
    clinicalCases: List<ClinicalCase>,
    caseOfTheWeek: CaseOfTheWeek?,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onTabSelected: (VetoTab) -> Unit,
    onCreatePostClick: () -> Unit,
    onCreateCaseClick: () -> Unit,
    onCalculatorsClick: () -> Unit,
    onMentorshipClick: () -> Unit,
    onCaseOfTheWeekClick: () -> Unit,
    onVerificationClick: () -> Unit,
    onCaseClick: (ClinicalCase) -> Unit,
    onLikePost: (String) -> Unit,
    onSavePost: (String) -> Unit,
    onVotePoll: (String, String) -> Unit,
    onCommentPost: (String, String) -> Unit,
    onLikeCase: (String) -> Unit,
    onSaveCase: (String) -> Unit,
    onEmergencyClick: () -> Unit = {},
    onClinicsDirectoryClick: () -> Unit = {},
    onSharedCasesFeedClick: () -> Unit = {},
    publicBadgeDirectory: List<PublicBadgeProfile> = emptyList(),
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    onNominateColleagueClick: ((User) -> Unit)? = null,
    trainings: List<Training> = emptyList(),
    marketplaceListings: List<MarketplaceListing> = emptyList(),
    stories: List<HomeStoryItem>? = null,
    selectedFilter: HomeFeedFilter = HomeFeedFilter.FOR_YOU,
    onFilterSelected: (HomeFeedFilter) -> Unit = {},
    supportedFilters: List<HomeFeedFilter> = HomeFeedFilter.entries,
    followingUserIds: Set<String> = emptySet(),
    blockedUserIds: Set<String> = emptySet(),
    mutedUserIds: Set<String> = emptySet(),
    reportedPostIds: Set<String> = emptySet(),
    postsSyncState: RepositorySyncState = RepositorySyncState.loaded(),
    clinicalCasesSyncState: RepositorySyncState = RepositorySyncState.loaded(),
    unreadNotifs: Int = 0,
    unreadChats: Int = 0,
    applyStatusBarPadding: Boolean = true,
    onNotificationsClick: () -> Unit = {},
    onMessagesClick: () -> Unit = {},
    onAiAssistantClick: () -> Unit = {},
    onProfileClick: () -> Unit = { onTabSelected(VetoTab.PROFILE) },
    onPostClick: ((Post) -> Unit)? = null,
    onTrainingClick: ((Training) -> Unit)? = null,
    onListingClick: ((MarketplaceListing) -> Unit)? = null,
    onRefreshFeed: () -> Unit = {},
    onReportPost: ((Post) -> Unit)? = null,
    onBlockUser: ((User) -> Unit)? = null,
    onMuteUser: ((String) -> Unit)? = null,
    onDeletePost: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val addStoryLabel = stringResource(id = R.string.home_story_add_label)
    var showAddStoryDialog by remember { mutableStateOf(false) }

    val resolvedStories = remember(
        stories,
        currentUser,
        posts,
        clinicalCases,
        trainings,
        caseOfTheWeek,
        addStoryLabel,
        blockedUserIds,
        mutedUserIds,
        reportedPostIds
    ) {
        stories ?: HomeFeedCoordinator.buildStories(
            currentUser = currentUser,
            posts = posts,
            clinicalCases = clinicalCases,
            trainings = trainings,
            caseOfTheWeek = caseOfTheWeek,
            addStoryTitle = addStoryLabel,
            blockedUserIds = blockedUserIds,
            mutedUserIds = mutedUserIds,
            reportedPostIds = reportedPostIds,
            badgeResolver = badgeResolver
        )
    }

    val feedEntries = remember(
        currentUser,
        posts,
        clinicalCases,
        selectedFilter,
        searchQuery,
        followingUserIds,
        blockedUserIds,
        mutedUserIds,
        reportedPostIds
    ) {
        HomeFeedCoordinator.buildFeedEntries(
            currentUser = currentUser,
            posts = posts,
            clinicalCases = clinicalCases,
            selectedFilter = selectedFilter,
            searchQuery = searchQuery,
            followingUserIds = followingUserIds,
            blockedUserIds = blockedUserIds,
            mutedUserIds = mutedUserIds,
            reportedPostIds = reportedPostIds,
            badgeResolver = badgeResolver
        )
    }

    val searchResults = remember(
        searchQuery,
        currentUser,
        publicBadgeDirectory,
        posts,
        clinicalCases,
        trainings,
        marketplaceListings,
        blockedUserIds,
        mutedUserIds,
        reportedPostIds
    ) {
        HomeFeedCoordinator.buildUnifiedSearchResults(
            query = searchQuery,
            currentUser = currentUser,
            publicBadgeDirectory = publicBadgeDirectory,
            posts = posts,
            clinicalCases = clinicalCases,
            trainings = trainings,
            listings = marketplaceListings,
            blockedUserIds = blockedUserIds,
            mutedUserIds = mutedUserIds,
            reportedPostIds = reportedPostIds,
            badgeResolver = badgeResolver
        )
    }

    val listState = rememberLazyListState()
    val headerCalculator = remember { CollapsibleHeaderScrollCalculator() }
    var headerOffsetPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(selectedFilter) {
        headerCalculator.resetExpanded()
        headerOffsetPx = 0f
    }

    LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
        if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset <= 4) {
            headerCalculator.ensureExpandedAtTop(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset
            )
            headerOffsetPx = headerCalculator.offsetPx
        }
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy == 0f || headerCalculator.maxCollapsePx <= 0f) return Offset.Zero
                val shouldMoveHeader = if (dy < 0f) {
                    headerCalculator.offsetPx > -headerCalculator.maxCollapsePx
                } else {
                    headerCalculator.offsetPx < 0f
                }
                if (!shouldMoveHeader) return Offset.Zero
                val consumedY = headerCalculator.onVerticalScrollDelta(dy)
                headerOffsetPx = headerCalculator.offsetPx
                return Offset(0f, consumedY)
            }
        }
    }

    val isInitialLoading = (postsSyncState.isLoading || clinicalCasesSyncState.isLoading) &&
        posts.isEmpty() && clinicalCases.isEmpty()
    val hasSyncError = (postsSyncState.isError || clinicalCasesSyncState.isError) &&
        posts.isEmpty() && clinicalCases.isEmpty()
    val errorDetail = postsSyncState.errorMessage ?: clinicalCasesSyncState.errorMessage

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VetoBackground)
            .nestedScroll(nestedScrollConnection)
            .testTag("home_screen_root")
    ) {
        // 1. Collapsible Home App Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .testTag("home_collapsible_appbar")
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val fullHeight = placeable.height
                    if (fullHeight > 0 && headerCalculator.maxCollapsePx != fullHeight.toFloat()) {
                        headerCalculator.updateMaxCollapsePx(fullHeight.toFloat())
                        headerOffsetPx = headerCalculator.offsetPx
                    }
                    val offsetInt = headerOffsetPx.roundToInt()
                    val visibleHeight = (fullHeight + offsetInt).coerceIn(0, fullHeight)
                    layout(placeable.width, visibleHeight) {
                        placeable.placeRelative(0, offsetInt)
                    }
                }
        ) {
            HomeAppBar(
                userInitials = currentUser.avatarInitials,
                userName = currentUser.name,
                userAvatarUrl = currentUser.avatarUrl,
                unreadNotifs = unreadNotifs,
                unreadChats = unreadChats,
                collapseFraction = headerCalculator.collapseFraction,
                applyStatusBarPadding = applyStatusBarPadding,
                onAiAssistantClick = onAiAssistantClick,
                onNotificationsClick = onNotificationsClick,
                onProfileClick = onProfileClick,
                onMessagesClick = onMessagesClick,
                onEmergencyClick = onEmergencyClick,
                onClinicsDirectoryClick = onClinicsDirectoryClick,
                onCalculatorsClick = onCalculatorsClick,
                onSharedCasesFeedClick = onSharedCasesFeedClick
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("home_feed_list"),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // 2. Unified Search Bar
            item(key = "home_search_bar") {
                HomeSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchChange
                )
            }

            if (searchQuery.isNotBlank()) {
                item(key = "home_search_results") {
                    HomeSearchResultsSection(
                        currentUser = currentUser,
                        results = searchResults,
                        onNominateColleagueClick = onNominateColleagueClick,
                        onBadgeClick = onBadgeClick,
                        onTrainingClick = { training ->
                            onTrainingClick?.invoke(training) ?: onTabSelected(VetoTab.TRAINING)
                        },
                        onListingClick = { listing ->
                            onListingClick?.invoke(listing) ?: onTabSelected(VetoTab.MARKETPLACE)
                        }
                    )
                }
            } else {
                // 3. Mixed Stories Row
                item(key = "home_stories_section") {
                    StoriesSection(
                        stories = resolvedStories,
                        onStoryClick = { item ->
                            when (val target = item.target) {
                                HomeStoryTarget.AddStory -> showAddStoryDialog = true
                                is HomeStoryTarget.PostTarget -> {
                                    onPostClick?.invoke(target.post) ?: onTabSelected(VetoTab.COMMUNITY)
                                }
                                is HomeStoryTarget.ClinicalCaseTarget -> onCaseClick(target.clinicalCase)
                                is HomeStoryTarget.TrainingTarget -> {
                                    onTrainingClick?.invoke(target.training) ?: onTabSelected(VetoTab.TRAINING)
                                }
                                is HomeStoryTarget.CaseOfTheWeekTarget -> onCaseOfTheWeekClick()
                            }
                        }
                    )
                }

                // 4. Quick Actions Section
                item(key = "home_quick_actions") {
                    QuickActionsSection(
                        onCreateCaseClick = onCreateCaseClick,
                        onCreatePostClick = onCreatePostClick,
                        onExploreTrainingClick = { onTabSelected(VetoTab.TRAINING) },
                        onOpenAiClick = onAiAssistantClick
                    )
                }
            }

            // 5. Community Feed Header + Filter Chips
            item(key = "home_feed_header") {
                Spacer(modifier = Modifier.height(8.dp))
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionHeader(
                        title = stringResource(id = R.string.home_feed_title),
                        actionText = stringResource(id = R.string.home_feed_view_all),
                        onActionClick = { onTabSelected(VetoTab.COMMUNITY) }
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FeedFilters(
                    selectedFilter = selectedFilter,
                    onFilterSelected = onFilterSelected,
                    supportedFilters = supportedFilters
                )
            }

            // 6. Loading / Error / Empty / Feed Cards
            when {
                isInitialLoading -> {
                    item(key = "home_loading") {
                        VetoLoadingState(
                            message = stringResource(id = R.string.home_feed_loading),
                            modifier = Modifier.testTag("home_loading_state")
                        )
                    }
                }

                hasSyncError -> {
                    item(key = "home_error") {
                        VetoErrorState(
                            title = stringResource(id = R.string.home_feed_error_title),
                            message = errorDetail ?: stringResource(id = R.string.home_feed_error_title),
                            onRetryClick = onRefreshFeed,
                            modifier = Modifier.testTag("home_error_state")
                        )
                    }
                }

                feedEntries.isEmpty() && (searchQuery.isBlank() || searchResults.isEmpty) -> {
                    item(key = "home_empty") {
                        val message = when {
                            searchQuery.isNotBlank() -> stringResource(id = R.string.home_feed_search_empty, searchQuery)
                            selectedFilter == HomeFeedFilter.FOLLOWING -> stringResource(id = R.string.home_feed_following_empty)
                            else -> stringResource(id = R.string.home_feed_empty_message)
                        }
                        val actionLabel = if (searchQuery.isNotBlank()) {
                            stringResource(id = R.string.home_search_clear_cd)
                        } else {
                            stringResource(id = R.string.home_action_create_post)
                        }
                        VetoEmptyState(
                            title = stringResource(id = R.string.home_feed_empty_title),
                            message = message,
                            actionLabel = actionLabel,
                            onActionClick = {
                                if (searchQuery.isNotBlank()) onSearchChange("") else onCreatePostClick()
                            },
                            modifier = Modifier.testTag("home_empty_state")
                        )
                    }
                }

                else -> {
                    items(feedEntries, key = { it.stableKey }) { entry ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            when (entry) {
                                is HomeFeedEntry.StandardPost -> {
                                    val post = entry.post
                                    StandardPostCard(
                                        post = post,
                                        onLikeClick = { onLikePost(post.id) },
                                        onBookmarkClick = { onSavePost(post.id) },
                                        onCommentSubmit = { text -> onCommentPost(post.id, text) },
                                        onPostClick = onPostClick?.let { cb -> { cb(post) } },
                                        onVotePoll = { optId -> onVotePoll(post.id, optId) },
                                        onReportClick = onReportPost?.let { cb -> { cb(post) } },
                                        onBlockUser = onBlockUser?.let { cb -> { cb(post.author) } },
                                        onMuteUser = onMuteUser?.let { cb -> { cb(post.author.id) } },
                                        onDeletePost = if (post.author.id == currentUser.id && onDeletePost != null) {
                                            { onDeletePost(post.id) }
                                        } else null,
                                        badgeResolver = badgeResolver,
                                        onBadgeClick = onBadgeClick
                                    )
                                }

                                is HomeFeedEntry.EducationalPost -> {
                                    val post = entry.post
                                    EducationalPostCard(
                                        post = post,
                                        onLikeClick = { onLikePost(post.id) },
                                        onBookmarkClick = { onSavePost(post.id) },
                                        onCommentSubmit = { text -> onCommentPost(post.id, text) },
                                        onPostClick = onPostClick?.let { cb -> { cb(post) } },
                                        onReportClick = onReportPost?.let { cb -> { cb(post) } },
                                        onBlockUser = onBlockUser?.let { cb -> { cb(post.author) } },
                                        onMuteUser = onMuteUser?.let { cb -> { cb(post.author.id) } },
                                        onDeletePost = if (post.author.id == currentUser.id && onDeletePost != null) {
                                            { onDeletePost(post.id) }
                                        } else null,
                                        badgeResolver = badgeResolver,
                                        onBadgeClick = onBadgeClick
                                    )
                                }

                                is HomeFeedEntry.ClinicalCaseRecord -> {
                                    val c = entry.clinicalCase
                                    ClinicalCasePostCard(
                                        clinicalCase = c,
                                        onCaseClick = { onCaseClick(c) },
                                        onLikeClick = { onLikeCase(c.id) },
                                        onBookmarkClick = { onSaveCase(c.id) },
                                        badgeResolver = badgeResolver,
                                        onBadgeClick = onBadgeClick
                                    )
                                }

                                is HomeFeedEntry.ClinicalDiscussionPost -> {
                                    val post = entry.post
                                    ClinicalCasePostCard(
                                        post = post,
                                        onLikeClick = { onLikePost(post.id) },
                                        onBookmarkClick = { onSavePost(post.id) },
                                        onCommentSubmit = { text -> onCommentPost(post.id, text) },
                                        onPostClick = onPostClick?.let { cb -> { cb(post) } },
                                        onVotePoll = { optId -> onVotePoll(post.id, optId) },
                                        onReportClick = onReportPost?.let { cb -> { cb(post) } },
                                        onBlockUser = onBlockUser?.let { cb -> { cb(post.author) } },
                                        onMuteUser = onMuteUser?.let { cb -> { cb(post.author.id) } },
                                        onDeletePost = if (post.author.id == currentUser.id && onDeletePost != null) {
                                            { onDeletePost(post.id) }
                                        } else null,
                                        badgeResolver = badgeResolver,
                                        onBadgeClick = onBadgeClick
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Subtle Home Footer Branding
            item(key = "home_footer_branding") {
                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 36.dp),
                    color = VetoOutlineVariant,
                    thickness = 1.dp
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.veto_mascot_icon_1794778361848),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = stringResource(id = R.string.app_brand_tagline),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = VetoTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                    Text(
                        text = stringResource(id = R.string.app_credit_author),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = VetoTextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("home_branding_credit")
                    )
                }
            }
        }
    }

    if (showAddStoryDialog) {
        AlertDialog(
            onDismissRequest = { showAddStoryDialog = false },
            title = {
                Text(
                    text = stringResource(id = R.string.home_add_story_dialog_title),
                    style = VetoTypography.sectionHeading,
                    color = VetoTextHeading
                )
            },
            text = {
                Text(
                    text = stringResource(id = R.string.home_add_story_dialog_msg),
                    style = VetoTypography.body,
                    color = VetoTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAddStoryDialog = false
                        onCreateCaseClick()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.home_action_create_case),
                        style = VetoTypography.compactButton,
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddStoryDialog = false
                        onCreatePostClick()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.home_action_create_post),
                        style = VetoTypography.compactButton
                    )
                }
            }
        )
    }
}

@Composable
private fun HomeSearchResultsSection(
    currentUser: User,
    results: HomeSearchResults,
    onNominateColleagueClick: ((User) -> Unit)?,
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)?,
    onTrainingClick: (Training) -> Unit,
    onListingClick: (MarketplaceListing) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("home_unified_search_results"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (results.colleagues.isNotEmpty()) {
            SectionHeader(title = stringResource(id = R.string.badge_specialists_search_header))
            results.colleagues.forEach { profile ->
                val activeBadges = BadgeSanitizer.filterActivePublicBadges(profile.badges)
                val publicUser = User(
                    id = profile.uid,
                    name = profile.displayName,
                    title = profile.title,
                    specialty = profile.verifiedSpecialties.firstOrNull().orEmpty(),
                    userType = UserType.SPECIALIST,
                    verificationStatus = VerificationStatus.VERIFIED,
                    professionalBadges = activeBadges,
                    verifiedSpecialties = profile.verifiedSpecialties
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.displayName,
                                    style = VetoTypography.cardTitle,
                                    color = VetoTextHeading
                                )
                                if (profile.title.isNotBlank()) {
                                    Text(
                                        text = profile.title,
                                        style = VetoTypography.caption,
                                        color = VetoTextSecondary
                                    )
                                }
                            }
                            if (onNominateColleagueClick != null &&
                                profile.uid != currentUser.id &&
                                activeBadges.none { it.type == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL }
                            ) {
                                TextButton(
                                    onClick = { onNominateColleagueClick(publicUser) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.badge_nominate_cta),
                                        style = VetoTypography.compactButton
                                    )
                                }
                            }
                        }
                        ProfessionalBadgeRow(
                            badges = activeBadges,
                            compact = true,
                            maxVisible = 4,
                            onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(publicUser, b) } }
                        )
                    }
                }
            }
        }

        if (results.trainings.isNotEmpty()) {
            SectionHeader(title = stringResource(id = R.string.home_search_training_section))
            results.trainings.forEach { training ->
                Surface(
                    onClick = { onTrainingClick(training) },
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_training_${training.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = training.title,
                                style = VetoTypography.cardTitle,
                                color = VetoTextHeading,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${training.trainer.name} • ${training.startDate}",
                                style = VetoTypography.caption,
                                color = VetoTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = VetoIceTeal) {
                            Text(
                                text = training.category.displayName,
                                style = VetoTypography.badge,
                                color = VetoPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        if (results.listings.isNotEmpty()) {
            SectionHeader(title = stringResource(id = R.string.home_search_marketplace_section))
            results.listings.forEach { listing ->
                Surface(
                    onClick = { onListingClick(listing) },
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_listing_${listing.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = listing.title,
                                style = VetoTypography.cardTitle,
                                color = VetoTextHeading,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${listing.category.displayName} • ${listing.location}",
                                style = VetoTypography.caption,
                                color = VetoTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = VetoIceTeal) {
                            Text(
                                text = if (listing.isPriceOnRequest) {
                                    listing.condition.displayName
                                } else {
                                    "${listing.price.toInt()} ${listing.currency}"
                                },
                                style = VetoTypography.badge,
                                color = VetoPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
