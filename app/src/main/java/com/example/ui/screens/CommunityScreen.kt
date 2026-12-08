@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ui.CollapsibleHeaderScrollCalculator
import com.example.models.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.CommunitySubTab
import kotlin.math.roundToInt

@Composable
fun CommunityScreen(
    subTab: CommunitySubTab,
    onSubTabSelected: (CommunitySubTab) -> Unit,
    selectedSpecies: Species?,
    onSpeciesSelected: (Species?) -> Unit,
    selectedHashtag: String?,
    onHashtagSelected: (String?) -> Unit,
    selectedCategory: String?,
    onCategorySelected: (String?) -> Unit,
    posts: List<Post>,
    clinicalCases: List<ClinicalCase>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onCreatePostClick: () -> Unit,
    onCreateCaseClick: () -> Unit,
    onCalculatorsClick: () -> Unit,
    onMentorshipClick: () -> Unit,
    onCaseOfTheWeekClick: () -> Unit,
    onPostClick: (Post) -> Unit,
    onCaseClick: (ClinicalCase) -> Unit,
    onLikePost: (String) -> Unit,
    onSavePost: (String) -> Unit,
    onVotePoll: (String, String) -> Unit,
    onCommentPost: (String, String) -> Unit,
    onReportPost: (Post) -> Unit,
    onPromptBlockUser: (User) -> Unit,
    onMuteUser: (String) -> Unit,
    onPromptDeletePost: (String) -> Unit,
    onLikeCase: (String) -> Unit,
    onSaveCase: (String) -> Unit,
    onCaseChatClick: ((ClinicalCase) -> Unit)? = null,
    currentUserId: String = "usr_current",
    onSharedCasesFeedClick: () -> Unit = {},
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val filteredPosts = remember(posts, searchQuery, selectedCategory, selectedHashtag) {
        posts.filter { post ->
            val matchesSearch = searchQuery.isBlank() ||
                    post.title.contains(searchQuery, ignoreCase = true) ||
                    post.content.contains(searchQuery, ignoreCase = true) ||
                    post.hashtags.any { it.contains(searchQuery, ignoreCase = true) } ||
                    post.author.name.contains(searchQuery, ignoreCase = true) ||
                    post.author.verifiedSpecialties.any { it.contains(searchQuery, ignoreCase = true) } ||
                    badgeResolver(post.author).any { it.searchableText().contains(searchQuery, ignoreCase = true) }

            val matchesCategory = selectedCategory == null || post.category.equals(selectedCategory, ignoreCase = true)
            val matchesHashtag = selectedHashtag == null || post.hashtags.any { it.equals(selectedHashtag, ignoreCase = true) }

            matchesSearch && matchesCategory && matchesHashtag
        }
    }

    val filteredCases = remember(clinicalCases, searchQuery, selectedSpecies) {
        clinicalCases.filter { c ->
            (searchQuery.isBlank() ||
                    c.title.contains(searchQuery, ignoreCase = true) ||
                    c.chiefComplaint.contains(searchQuery, ignoreCase = true) ||
                    c.author.name.contains(searchQuery, ignoreCase = true) ||
                    c.author.verifiedSpecialties.any { it.contains(searchQuery, ignoreCase = true) } ||
                    badgeResolver(c.author).any { it.searchableText().contains(searchQuery, ignoreCase = true) } ||
                    c.hashtags.any { it.contains(searchQuery, ignoreCase = true) }) &&
                    (selectedSpecies == null || c.species == selectedSpecies)
        }
    }

    val trendingPosts = remember(posts) {
        posts.sortedByDescending { post ->
            post.likesCount * 1.0 + post.commentsCount * 3.0 + post.sharesCount * 4.0 + post.savesCount * 2.0 + (if (post.references.isNotEmpty()) 5.0 else 0.0)
        }
    }

    val followingPosts = remember(posts, currentUserId) {
        posts.filter { it.isFollowingAuthor }
    }

    val savedPosts = remember(posts) { posts.filter { it.isSaved } }
    val savedCases = remember(clinicalCases) { clinicalCases.filter { it.isSaved } }

    val listState = rememberLazyListState()
    val headerCalculator = remember { CollapsibleHeaderScrollCalculator() }
    var headerOffsetPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(subTab) {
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
                    // Scroll down: collapse header smoothly before/with list scroll
                    headerCalculator.offsetPx > -headerCalculator.maxCollapsePx
                } else {
                    // Scroll up: immediately reveal header smoothly
                    headerCalculator.offsetPx < 0f
                }
                if (!shouldMoveHeader) return Offset.Zero
                val consumedY = headerCalculator.onVerticalScrollDelta(dy)
                headerOffsetPx = headerCalculator.offsetPx
                return Offset(0f, consumedY)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VetoBackground,
        floatingActionButton = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.End,
                modifier = Modifier.padding(bottom = 85.dp, end = 4.dp)
            ) {
                // Secondary Case FAB
                ExtendedFloatingActionButton(
                    onClick = onCreateCaseClick,
                    containerColor = VetoSecondary,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MedicalServices,
                        contentDescription = "New Case",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Publish Case", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }

                // Primary Post FAB
                ExtendedFloatingActionButton(
                    onClick = onCreatePostClick,
                    containerColor = VetoPrimary,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Create,
                        contentDescription = "New Post",
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "New Post",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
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
                .nestedScroll(nestedScrollConnection)
        ) {
            // Smoothly Collapsible Header & Sub-Tabs Container (slides out smoothly on scroll down, immediately reveals on scroll up)
            Surface(
                color = VetoCardBackground,
                shadowElevation = 1.dp,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .testTag("community_collapsible_header")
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
                Column {
                    // Sub Tabs row
                    ScrollableTabRow(
                        selectedTabIndex = CommunitySubTab.values().indexOf(subTab),
                        edgePadding = 16.dp,
                        containerColor = VetoCardBackground,
                        contentColor = VetoPrimary,
                        divider = { HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp) }
                    ) {
                        CommunitySubTab.values().forEach { tab ->
                            val isSelected = tab == subTab
                            Tab(
                                selected = isSelected,
                                onClick = { onSubTabSelected(tab) },
                                text = {
                                    Text(
                                        text = tab.label,
                                        style = VetoTypography.label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) VetoPrimary else VetoTextSubtle
                                    )
                                }
                            )
                        }
                    }

                        // Search and Filter Bar
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            VetoSearchField(
                                value = searchQuery,
                                onValueChange = onSearchChange,
                                placeholder = "Search clinical pearls, surgery, hashtags, colleagues...",
                                containerColor = VetoBackground,
                                inputTestTag = "community_search_input"
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Category filter chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { onCategorySelected(null) },
                                    label = { Text("All Categories", style = MaterialTheme.typography.labelSmall, fontWeight = if (selectedCategory == null) FontWeight.Bold else FontWeight.Medium) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VetoPrimary,
                                        selectedLabelColor = Color.White,
                                        containerColor = VetoSurfaceVariant,
                                        labelColor = VetoTextHeading
                                    ),
                                    border = null
                                )

                                PostCategory.values().forEach { cat ->
                                    val isSelected = selectedCategory == cat.displayName
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onCategorySelected(if (isSelected) null else cat.displayName) },
                                        label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                                        shape = RoundedCornerShape(20.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = VetoPrimary,
                                            selectedLabelColor = Color.White,
                                            containerColor = VetoSurfaceVariant,
                                            labelColor = VetoTextHeading
                                        ),
                                        border = null
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Species quick filter row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedSpecies == null,
                                    onClick = { onSpeciesSelected(null) },
                                    label = { Text("All Species", style = MaterialTheme.typography.labelSmall, fontWeight = if (selectedSpecies == null) FontWeight.Bold else FontWeight.Medium) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VetoSecondary,
                                        selectedLabelColor = Color.White,
                                        containerColor = VetoIceTeal,
                                        labelColor = VetoTextHeading
                                    ),
                                    border = null
                                )

                                Species.values().forEach { sp ->
                                    val isSelected = selectedSpecies == sp
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSpeciesSelected(sp) },
                                        label = { Text(sp.iconName, style = MaterialTheme.typography.labelSmall, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                                        shape = RoundedCornerShape(20.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = VetoSecondary,
                                            selectedLabelColor = Color.White,
                                            containerColor = VetoIceTeal,
                                            labelColor = VetoTextHeading
                                        ),
                                        border = null
                                    )
                                }
                            }

                            // Active Filter Badges Bar (Hashtags, etc.)
                            if (selectedHashtag != null || selectedCategory != null || selectedSpecies != null || searchQuery.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Active filter:", style = MaterialTheme.typography.labelSmall, color = VetoTextSubtle)
                                        if (selectedHashtag != null) {
                                            Surface(
                                                color = VetoIceTeal,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("#$selectedHashtag", style = VetoTypography.badge, color = VetoPrimary)
                                                    IconButton(onClick = { onHashtagSelected(null) }, modifier = Modifier.sizeIn(minWidth = 28.dp, minHeight = 28.dp)) {
                                                        Icon(Icons.Filled.Close, contentDescription = "Clear", modifier = Modifier.size(12.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    TextButton(
                                        onClick = onClearFilters,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("Reset all", style = VetoTypography.badge, color = VetoPrimary)
                                    }
                                }
                            }
                        }
                    }
                }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 10.dp, bottom = 120.dp)
            ) {
                // Quick access clinical shortcuts banner
                item {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VetoShortcutTile(
                            label = "Calculators",
                            icon = Icons.Filled.Calculate,
                            onClick = onCalculatorsClick,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 100.dp)
                        )
                        VetoShortcutTile(
                            label = "Mentorship",
                            icon = Icons.Filled.School,
                            onClick = onMentorshipClick,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 100.dp)
                        )
                        VetoShortcutTile(
                            label = "Challenge",
                            icon = Icons.Filled.EmojiEvents,
                            iconTint = VetoBadgeGold,
                            onClick = onCaseOfTheWeekClick,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 100.dp)
                        )
                        VetoShortcutTile(
                            label = "Cases Feed",
                            icon = Icons.Filled.MedicalInformation,
                            highlighted = true,
                            onClick = onSharedCasesFeedClick,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 100.dp)
                                .testTag("community_shared_cases_button")
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

            // SubTab Content Logic
            when (subTab) {
                CommunitySubTab.LATEST -> {
                    if (filteredPosts.isEmpty()) {
                        item { EmptyStateView(message = "No clinical discussions found matching your current filters.") }
                    } else {
                        items(filteredPosts, key = { it.id }) { post ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                PostCard(
                                    post = post,
                                    onLikeClick = { onLikePost(post.id) },
                                    onSaveClick = { onSavePost(post.id) },
                                    onVotePoll = { optId -> onVotePoll(post.id, optId) },
                                    onCommentSubmit = { text -> onCommentPost(post.id, text) },
                                    onReportClick = { onReportPost(post) },
                                    onBlockUser = { onPromptBlockUser(post.author) },
                                    onMuteUser = { onMuteUser(post.author.id) },
                                    onDeletePost = if (post.author.id == currentUserId) { { onPromptDeletePost(post.id) } } else null,
                                    onHashtagClick = { tag -> onHashtagSelected(tag) },
                                    onPostClick = { onPostClick(post) },
                                    badgeResolver = badgeResolver,
                                    onBadgeClick = onBadgeClick
                                )
                            }
                        }
                    }
                }

                CommunitySubTab.CLINICAL_CASES -> {
                    if (filteredCases.isEmpty()) {
                        item { EmptyStateView(message = "No clinical cases found matching your current filters.") }
                    } else {
                        items(filteredCases, key = { "case_${it.id}" }) { caseItem ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                ClinicalCaseCard(
                                    case = caseItem,
                                    onCaseClick = { onCaseClick(caseItem) },
                                    onLikeClick = { onLikeCase(caseItem.id) },
                                    onSaveClick = { onSaveCase(caseItem.id) },
                                    onCaseChatClick = if (onCaseChatClick != null) { { onCaseChatClick(caseItem) } } else null,
                                    badgeResolver = badgeResolver,
                                    onBadgeClick = onBadgeClick
                                )
                            }
                        }
                    }
                }

                CommunitySubTab.TRENDING -> {
                    if (trendingPosts.isEmpty()) {
                        item { EmptyStateView(message = "No trending clinical discussions yet.") }
                    } else {
                        item {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SectionHeader(title = "High-Engagement Clinical Discussions")
                                Text(
                                    text = "Ranked dynamically by verified veterinary engagement and peer review activity",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VetoTextSubtle
                                )
                            }
                        }

                        items(trendingPosts, key = { "trend_${it.id}" }) { post ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                PostCard(
                                    post = post,
                                    onLikeClick = { onLikePost(post.id) },
                                    onSaveClick = { onSavePost(post.id) },
                                    onVotePoll = { optId -> onVotePoll(post.id, optId) },
                                    onCommentSubmit = { text -> onCommentPost(post.id, text) },
                                    onReportClick = { onReportPost(post) },
                                    onBlockUser = { onPromptBlockUser(post.author) },
                                    onMuteUser = { onMuteUser(post.author.id) },
                                    onDeletePost = if (post.author.id == currentUserId) { { onPromptDeletePost(post.id) } } else null,
                                    onHashtagClick = { tag -> onHashtagSelected(tag) },
                                    onPostClick = { onPostClick(post) },
                                    badgeResolver = badgeResolver,
                                    onBadgeClick = onBadgeClick
                                )
                            }
                        }
                    }
                }

                CommunitySubTab.FOLLOWING -> {
                    if (followingPosts.isEmpty()) {
                        item { EmptyStateView(message = "Follow colleagues in the community to see their latest peer updates here.") }
                    } else {
                        items(followingPosts, key = { "f_${it.id}" }) { post ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                PostCard(
                                    post = post,
                                    onLikeClick = { onLikePost(post.id) },
                                    onSaveClick = { onSavePost(post.id) },
                                    onVotePoll = { optId -> onVotePoll(post.id, optId) },
                                    onCommentSubmit = { text -> onCommentPost(post.id, text) },
                                    onReportClick = { onReportPost(post) },
                                    onBlockUser = { onPromptBlockUser(post.author) },
                                    onMuteUser = { onMuteUser(post.author.id) },
                                    onHashtagClick = { tag -> onHashtagSelected(tag) },
                                    onPostClick = { onPostClick(post) },
                                    badgeResolver = badgeResolver,
                                    onBadgeClick = onBadgeClick
                                )
                            }
                        }
                    }
                }

                CommunitySubTab.SAVED -> {
                    if (savedPosts.isEmpty() && savedCases.isEmpty()) {
                        item { EmptyStateView(message = "You haven't bookmarked any posts or cases yet.") }
                    } else {
                        if (savedCases.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    title = "Bookmarked Clinical Cases (${savedCases.size})",
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                            items(savedCases, key = { "saved_case_${it.id}" }) { caseItem ->
                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                    ClinicalCaseCard(
                                        case = caseItem,
                                        onCaseClick = { onCaseClick(caseItem) },
                                        onLikeClick = { onLikeCase(caseItem.id) },
                                        onSaveClick = { onSaveCase(caseItem.id) },
                                        onCaseChatClick = if (onCaseChatClick != null) { { onCaseChatClick(caseItem) } } else null,
                                        badgeResolver = badgeResolver,
                                        onBadgeClick = onBadgeClick
                                    )
                                }
                            }
                        }

                        if (savedPosts.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    title = "Saved Posts (${savedPosts.size})",
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                            items(savedPosts, key = { "saved_post_${it.id}" }) { post ->
                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                    PostCard(
                                        post = post,
                                        onLikeClick = { onLikePost(post.id) },
                                        onSaveClick = { onSavePost(post.id) },
                                        onVotePoll = { optId -> onVotePoll(post.id, optId) },
                                        onCommentSubmit = { text -> onCommentPost(post.id, text) },
                                        onReportClick = { onReportPost(post) },
                                        onHashtagClick = { tag -> onHashtagSelected(tag) },
                                        onPostClick = { onPostClick(post) },
                                        badgeResolver = badgeResolver,
                                        onBadgeClick = onBadgeClick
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
}

@Composable
fun EmptyStateView(message: String) {
    VetoEmptyState(
        title = "Nothing Found Here",
        message = message,
        icon = Icons.Outlined.ContentPasteOff
    )
}

