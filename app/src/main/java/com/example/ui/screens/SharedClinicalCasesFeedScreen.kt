@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.MedicalInformation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.remote.firebase.RepositorySyncState
import com.example.models.BadgeSanitizer
import com.example.models.ClinicalCase
import com.example.models.Post
import com.example.models.ProfessionalBadge
import com.example.models.Species
import com.example.models.User
import com.example.ui.components.ClinicalCaseCard
import com.example.ui.components.PostCard
import com.example.ui.components.VetoBrandHeader
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoErrorState
import com.example.ui.components.VetoLoadingState
import com.example.ui.components.VetoSearchField
import com.example.ui.theme.VetoBackground
import com.example.ui.theme.VetoCardBackground
import com.example.ui.theme.VetoCardBorder
import com.example.ui.theme.VetoError
import com.example.ui.theme.VetoErrorContainer
import com.example.ui.theme.VetoIceTeal
import com.example.ui.theme.VetoOnErrorContainer
import com.example.ui.theme.VetoOnSuccessContainer
import com.example.ui.theme.VetoOutline
import com.example.ui.theme.VetoOutlineVariant
import com.example.ui.theme.VetoPrimary
import com.example.ui.theme.VetoSecondary
import com.example.ui.theme.VetoSuccessContainer
import com.example.ui.theme.VetoSurfaceVariant
import com.example.ui.theme.VetoTealAccent
import com.example.ui.theme.VetoTextHeading
import com.example.ui.theme.VetoTextSecondary
import com.example.ui.theme.VetoTextSubtle
import com.example.ui.theme.VetoTypography
import com.example.ui.viewmodel.SharedCasesFeedTab
import com.example.ui.viewmodel.SharedCasesSort

sealed interface SharedClinicalFeedEntry {
    val stableKey: String
    val createdAtMillis: Long
    val likesCount: Int
    val commentsCount: Int

    data class CaseRecord(
        val clinicalCase: ClinicalCase,
        override val createdAtMillis: Long = 0L
    ) : SharedClinicalFeedEntry {
        override val stableKey: String = "case_${clinicalCase.id}"
        override val likesCount: Int = clinicalCase.likesCount
        override val commentsCount: Int = clinicalCase.commentsCount
    }

    data class CommunityPost(
        val post: Post
    ) : SharedClinicalFeedEntry {
        override val stableKey: String = "post_${post.id}"
        override val createdAtMillis: Long = post.createdAtMillis
        override val likesCount: Int = post.likesCount
        override val commentsCount: Int = post.commentsCount
    }
}

internal fun buildSharedClinicalFeedEntries(
    clinicalCases: List<ClinicalCase>,
    posts: List<Post>,
    selectedTab: SharedCasesFeedTab,
    selectedSpecies: Species?,
    selectedSort: SharedCasesSort,
    searchQuery: String,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) }
): List<SharedClinicalFeedEntry> {
    val normalizedQuery = searchQuery.trim()

    val matchingCases = clinicalCases.filter { c ->
        val matchesTab = when (selectedTab) {
            SharedCasesFeedTab.ALL,
            SharedCasesFeedTab.CASE_RECORDS -> true
            SharedCasesFeedTab.CLINICAL_POSTS,
            SharedCasesFeedTab.ALL_POSTS -> false
            SharedCasesFeedTab.BOOKMARKED -> c.isSaved
        }
        val matchesSpecies = selectedSpecies == null || c.species == selectedSpecies
        val matchesQuery = normalizedQuery.isBlank() ||
            c.title.contains(normalizedQuery, ignoreCase = true) ||
            c.chiefComplaint.contains(normalizedQuery, ignoreCase = true) ||
            c.breed.contains(normalizedQuery, ignoreCase = true) ||
            c.discussionQuestion.contains(normalizedQuery, ignoreCase = true) ||
            c.author.name.contains(normalizedQuery, ignoreCase = true) ||
            c.author.verifiedSpecialties.any { it.contains(normalizedQuery, ignoreCase = true) } ||
            badgeResolver(c.author).any { it.searchableText().contains(normalizedQuery, ignoreCase = true) } ||
            c.hashtags.any { it.contains(normalizedQuery, ignoreCase = true) }

        matchesTab && matchesSpecies && matchesQuery
    }.mapIndexed { idx, c ->
        // Preserve repository order (newest first from Firestore) when timestamps are absent
        SharedClinicalFeedEntry.CaseRecord(
            clinicalCase = c,
            createdAtMillis = Long.MAX_VALUE - idx.toLong()
        )
    }

    val matchingPosts = posts.filter { post ->
        val matchesTab = when (selectedTab) {
            SharedCasesFeedTab.ALL -> post.isSharedClinicalCasePost()
            SharedCasesFeedTab.CASE_RECORDS -> false
            SharedCasesFeedTab.CLINICAL_POSTS -> post.isSharedClinicalCasePost()
            SharedCasesFeedTab.ALL_POSTS -> true
            SharedCasesFeedTab.BOOKMARKED -> post.isSaved
        }
        val matchesSpecies = selectedSpecies == null || post.species == selectedSpecies
        val matchesQuery = normalizedQuery.isBlank() ||
            post.title.contains(normalizedQuery, ignoreCase = true) ||
            post.content.contains(normalizedQuery, ignoreCase = true) ||
            (post.patientBreed?.contains(normalizedQuery, ignoreCase = true) == true) ||
            post.author.name.contains(normalizedQuery, ignoreCase = true) ||
            post.author.verifiedSpecialties.any { it.contains(normalizedQuery, ignoreCase = true) } ||
            badgeResolver(post.author).any { it.searchableText().contains(normalizedQuery, ignoreCase = true) } ||
            post.hashtags.any { it.contains(normalizedQuery, ignoreCase = true) }

        matchesTab && matchesSpecies && matchesQuery
    }.map { post ->
        SharedClinicalFeedEntry.CommunityPost(post = post)
    }

    val combined = matchingCases + matchingPosts
    return when (selectedSort) {
        SharedCasesSort.NEWEST -> combined.sortedWith(
            compareByDescending<SharedClinicalFeedEntry> {
                when (it) {
                    is SharedClinicalFeedEntry.CommunityPost -> it.post.createdAtMillis
                    is SharedClinicalFeedEntry.CaseRecord -> 0L
                }
            }.thenBy { entry ->
                when (entry) {
                    is SharedClinicalFeedEntry.CaseRecord -> 0
                    is SharedClinicalFeedEntry.CommunityPost -> 1
                }
            }
        )
        SharedCasesSort.MOST_DISCUSSED -> combined.sortedWith(
            compareByDescending<SharedClinicalFeedEntry> { it.commentsCount }
                .thenByDescending { it.likesCount }
        )
        SharedCasesSort.MOST_LIKED -> combined.sortedWith(
            compareByDescending<SharedClinicalFeedEntry> { it.likesCount }
                .thenByDescending { it.commentsCount }
        )
    }
}

@Composable
fun SharedClinicalCasesFeedScreen(
    clinicalCases: List<ClinicalCase>,
    posts: List<Post>,
    casesSyncState: RepositorySyncState,
    postsSyncState: RepositorySyncState,
    selectedTab: SharedCasesFeedTab,
    selectedSpecies: Species?,
    selectedSort: SharedCasesSort,
    searchQuery: String,
    currentUserId: String,
    onBack: () -> Unit,
    onTabSelected: (SharedCasesFeedTab) -> Unit,
    onSpeciesSelected: (Species?) -> Unit,
    onSortSelected: (SharedCasesSort) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onRefreshFeed: () -> Unit,
    onPublishCaseClick: () -> Unit,
    onPublishPostClick: () -> Unit,
    onCaseClick: (ClinicalCase) -> Unit,
    onLikeCase: (String) -> Unit,
    onSaveCase: (String) -> Unit,
    onCaseChatClick: (ClinicalCase) -> Unit,
    onPostClick: (Post) -> Unit,
    onLikePost: (String) -> Unit,
    onSavePost: (String) -> Unit,
    onVotePoll: (String, String) -> Unit,
    onCommentPost: (String, String) -> Unit,
    onReportPost: (Post) -> Unit,
    onPromptBlockUser: (User) -> Unit,
    onMuteUser: (String) -> Unit,
    onPromptDeletePost: (String) -> Unit,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val feedEntries = remember(
        clinicalCases,
        posts,
        selectedTab,
        selectedSpecies,
        selectedSort,
        searchQuery
    ) {
        buildSharedClinicalFeedEntries(
            clinicalCases = clinicalCases,
            posts = posts,
            selectedTab = selectedTab,
            selectedSpecies = selectedSpecies,
            selectedSort = selectedSort,
            searchQuery = searchQuery,
            badgeResolver = badgeResolver
        )
    }

    val clinicalPostCount = remember(posts) { posts.count { it.isSharedClinicalCasePost() } }
    val activeSyncError = casesSyncState.errorMessage ?: postsSyncState.errorMessage
    val isSyncLoading = casesSyncState.isLoading || postsSyncState.isLoading
    val hasSyncError = casesSyncState.isError || postsSyncState.isError
    val hasActiveFilter = selectedTab != SharedCasesFeedTab.ALL ||
        selectedSpecies != null ||
        searchQuery.isNotBlank() ||
        selectedSort != SharedCasesSort.NEWEST

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("shared_clinical_cases_screen"),
        containerColor = VetoBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End
            ) {
                ExtendedFloatingActionButton(
                    onClick = onPublishPostClick,
                    containerColor = VetoSecondary,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                    modifier = Modifier.testTag("shared_cases_publish_post_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Create,
                        contentDescription = stringResource(R.string.shared_cases_publish_post),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.shared_cases_publish_post),
                        style = VetoTypography.compactButton,
                        color = Color.White
                    )
                }

                ExtendedFloatingActionButton(
                    onClick = onPublishCaseClick,
                    containerColor = VetoPrimary,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                    modifier = Modifier.testTag("shared_cases_publish_case_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MedicalServices,
                        contentDescription = stringResource(R.string.shared_cases_publish_case),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.shared_cases_publish_case),
                        style = VetoTypography.compactButton,
                        color = Color.White
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                // Hero Clinical Header Banner
                VetoBrandHeader(
                    title = stringResource(R.string.shared_cases_title),
                    subtitle = stringResource(R.string.shared_cases_subtitle),
                    onBack = onBack,
                    backTestTag = "shared_cases_back_button",
                    trailingActions = {
                        IconButton(
                            onClick = onRefreshFeed,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .testTag("shared_cases_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.shared_cases_refresh_cd),
                                tint = Color.White
                            )
                        }
                    },
                    bottomContent = {
                        // Firestore live status & quick telemetry strip
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val syncBadgeColor = when {
                                hasSyncError -> VetoErrorContainer
                                isSyncLoading -> VetoIceTeal
                                else -> VetoSuccessContainer
                            }
                            val syncContentColor = when {
                                hasSyncError -> VetoOnErrorContainer
                                isSyncLoading -> VetoPrimary
                                else -> VetoOnSuccessContainer
                            }
                            val syncLabel = when {
                                hasSyncError -> stringResource(R.string.shared_cases_sync_error)
                                isSyncLoading -> stringResource(R.string.shared_cases_sync_loading)
                                else -> stringResource(R.string.shared_cases_sync_live)
                            }
                            val syncIcon = when {
                                hasSyncError -> Icons.Filled.CloudOff
                                isSyncLoading -> Icons.Filled.CloudSync
                                else -> Icons.Filled.CloudDone
                            }

                            Surface(
                                color = syncBadgeColor,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .clickable { onRefreshFeed() }
                                    .testTag("shared_cases_sync_badge")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = syncIcon,
                                        contentDescription = null,
                                        tint = syncContentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = syncLabel,
                                        style = VetoTypography.badge,
                                        color = syncContentColor
                                    )
                                }
                            }

                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "${clinicalCases.size} Case Records",
                                    style = VetoTypography.badge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "$clinicalPostCount Clinical Posts",
                                    style = VetoTypography.badge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                )

                // Filter & Search Surface
                Surface(
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoCardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VetoSearchField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = stringResource(R.string.shared_cases_search_hint),
                            containerColor = VetoBackground,
                            inputTestTag = "shared_cases_search_input"
                        )

                        // Feed Type Tabs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SharedCasesFeedTab.values().forEach { tab ->
                                val isSelected = tab == selectedTab
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onTabSelected(tab) },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = VetoTypography.label,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = if (tab == SharedCasesFeedTab.BOOKMARKED) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Bookmark,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    } else null,
                                    shape = RoundedCornerShape(20.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VetoPrimary,
                                        selectedLabelColor = Color.White,
                                        selectedLeadingIconColor = Color.White,
                                        containerColor = VetoSurfaceVariant,
                                        labelColor = VetoTextHeading
                                    ),
                                    border = null,
                                    modifier = Modifier.testTag("shared_cases_tab_${tab.name.lowercase()}")
                                )
                            }
                        }

                        // Species Filter + Sort Controls
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedSpecies == null,
                                onClick = { onSpeciesSelected(null) },
                                label = {
                                    Text(
                                        text = "All Species",
                                        style = VetoTypography.caption,
                                        fontWeight = if (selectedSpecies == null) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(18.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VetoSecondary,
                                    selectedLabelColor = Color.White,
                                    containerColor = VetoIceTeal,
                                    labelColor = VetoTextHeading
                                ),
                                border = null
                            )

                            Species.values().forEach { species ->
                                val isSelected = selectedSpecies == species
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSpeciesSelected(species) },
                                    label = {
                                        Text(
                                            text = species.iconName,
                                            style = VetoTypography.caption,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VetoSecondary,
                                        selectedLabelColor = Color.White,
                                        containerColor = VetoIceTeal,
                                        labelColor = VetoTextHeading
                                    ),
                                    border = null
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            SharedCasesSort.values().forEach { sortOption ->
                                val isSelected = sortOption == selectedSort
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSortSelected(sortOption) },
                                    label = {
                                        Text(
                                            text = sortOption.label,
                                            style = VetoTypography.caption,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VetoTealAccent,
                                        selectedLabelColor = Color.White,
                                        containerColor = VetoSurfaceVariant,
                                        labelColor = VetoTextSecondary
                                    ),
                                    border = null
                                )
                            }
                        }

                        if (hasActiveFilter) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${feedEntries.size} matching clinical items",
                                    style = VetoTypography.metadata,
                                    color = VetoTextSubtle
                                )
                                TextButton(
                                    onClick = onClearFilters,
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Text(
                                        text = "Reset filters",
                                        style = VetoTypography.badge,
                                        color = VetoPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)

                // Feed Content Area
                when {
                    feedEntries.isEmpty() && isSyncLoading && !hasSyncError -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            VetoLoadingState(
                                message = stringResource(R.string.shared_cases_loading),
                                modifier = Modifier.testTag("shared_cases_loading_state")
                            )
                        }
                    }

                    feedEntries.isEmpty() && hasSyncError -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            VetoErrorState(
                                title = "Unable to Sync Clinical Feed",
                                message = activeSyncError
                                    ?: "Could not fetch community clinical cases from Firestore right now.",
                                onRetryClick = onRefreshFeed,
                                modifier = Modifier.testTag("shared_cases_error_state")
                            )
                        }
                    }

                    feedEntries.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            VetoEmptyState(
                                title = stringResource(R.string.shared_cases_empty_title),
                                message = stringResource(R.string.shared_cases_empty_message),
                                icon = Icons.Outlined.MedicalInformation,
                                actionLabel = if (hasActiveFilter) "Reset Filters" else stringResource(R.string.shared_cases_publish_case),
                                onActionClick = if (hasActiveFilter) onClearFilters else onPublishCaseClick,
                                modifier = Modifier.testTag("shared_cases_empty_state")
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("shared_cases_feed_list"),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = 140.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (hasSyncError && activeSyncError != null) {
                                item(key = "sync_warning_banner") {
                                    Surface(
                                        color = VetoErrorContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, VetoError.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("shared_cases_inline_sync_error")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CloudOff,
                                                contentDescription = null,
                                                tint = VetoOnErrorContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = activeSyncError,
                                                style = VetoTypography.secondaryDescription,
                                                color = VetoOnErrorContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedButton(
                                                onClick = onRefreshFeed,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = VetoOnErrorContainer
                                                ),
                                                modifier = Modifier.heightIn(min = 40.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.shared_cases_retry),
                                                    style = VetoTypography.compactButton
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            items(
                                items = feedEntries,
                                key = { it.stableKey }
                            ) { entry ->
                                when (entry) {
                                    is SharedClinicalFeedEntry.CaseRecord -> {
                                        ClinicalCaseCard(
                                            case = entry.clinicalCase,
                                            onCaseClick = { onCaseClick(entry.clinicalCase) },
                                            onLikeClick = { onLikeCase(entry.clinicalCase.id) },
                                            onSaveClick = { onSaveCase(entry.clinicalCase.id) },
                                            onCaseChatClick = { onCaseChatClick(entry.clinicalCase) },
                                            badgeResolver = badgeResolver,
                                            onBadgeClick = onBadgeClick,
                                            modifier = Modifier.testTag("shared_feed_case_${entry.clinicalCase.id}")
                                        )
                                    }

                                    is SharedClinicalFeedEntry.CommunityPost -> {
                                        val post = entry.post
                                        PostCard(
                                            post = post,
                                            onLikeClick = { onLikePost(post.id) },
                                            onSaveClick = { onSavePost(post.id) },
                                            onVotePoll = { optId -> onVotePoll(post.id, optId) },
                                            onCommentSubmit = { text -> onCommentPost(post.id, text) },
                                            onReportClick = { onReportPost(post) },
                                            onBlockUser = { onPromptBlockUser(post.author) },
                                            onMuteUser = { onMuteUser(post.author.id) },
                                            onDeletePost = if (post.author.id == currentUserId) {
                                                { onPromptDeletePost(post.id) }
                                            } else null,
                                            onHashtagClick = { tag -> onSearchQueryChange(tag) },
                                            onPostClick = { onPostClick(post) },
                                            badgeResolver = badgeResolver,
                                            onBadgeClick = onBadgeClick,
                                            modifier = Modifier.testTag("shared_feed_post_${post.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
