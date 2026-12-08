package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.*
import com.example.ui.components.SectionHeader
import com.example.ui.components.TrainingCard
import com.example.ui.components.VetoBrandHeader
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoPremiumCard
import com.example.ui.components.VetoSearchField
import com.example.ui.components.learning.*
import com.example.ui.screens.learning.CmeProgressOverviewTab
import com.example.ui.theme.*
import com.example.ui.viewmodel.LearningHubSubTab

@Composable
fun TrainingScreen(
    trainings: List<Training>,
    enrolledTrainingIds: Set<String> = emptySet(),
    savedTrainingIds: Set<String> = emptySet(),
    cmeProgress: CmeProgress = CmeProgress(),
    mentors: List<MentorProfile> = emptyList(),
    mentorshipRequests: List<MentorshipRequest> = emptyList(),
    learningCases: List<ClinicalLearningCase> = emptyList(),
    learningCaseProgress: Map<String, LearningCaseProgress> = emptyMap(),
    knowledgeArticles: List<KnowledgeArticle> = emptyList(),
    bookmarkedKnowledgeArticleIds: Set<String> = emptySet(),
    selectedSubTab: LearningHubSubTab = LearningHubSubTab.TRAININGS,
    onSubTabSelected: (LearningHubSubTab) -> Unit = {},
    selectedCategory: TrainingCategory = TrainingCategory.ALL,
    onCategorySelected: (TrainingCategory) -> Unit = {},
    selectedTrainingType: TrainingType? = null,
    onTrainingTypeSelected: (TrainingType?) -> Unit = {},
    selectedTrainingDifficulty: TrainingDifficulty? = null,
    onTrainingDifficultySelected: (TrainingDifficulty?) -> Unit = {},
    selectedKnowledgeCategory: KnowledgeCategory? = null,
    onKnowledgeCategorySelected: (KnowledgeCategory?) -> Unit = {},
    onTrainingClick: (Training) -> Unit = {},
    onBookTraining: (String) -> Unit = {},
    onSaveTraining: (String) -> Unit = {},
    onLearningCaseClick: (ClinicalLearningCase) -> Unit = {},
    onKnowledgeArticleClick: (KnowledgeArticle) -> Unit = {},
    onToggleBookmarkArticle: (String) -> Unit = {},
    onMentorClick: (MentorProfile) -> Unit = {},
    onRequestMentorshipClick: (MentorProfile) -> Unit = {},
    onCertificateClick: (CmeCertificate) -> Unit = {},
    onFindTrainingVenues: () -> Unit = {},
    onRegisterTrainingClick: () -> Unit = {},
    currentUser: User? = null,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFormatFilter by remember { mutableStateOf<TrainingFormat?>(null) }
    var freeOnlyFilter by remember { mutableStateOf(false) }
    var availableSeatsOnlyFilter by remember { mutableStateOf(false) }
    var selectedSpeciesFilter by remember { mutableStateOf<Species?>(null) }
    var peerReviewedOnly by remember { mutableStateOf(false) }
    var bookmarkedOnly by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VetoBackground)
    ) {
        VetoBrandHeader(
            title = "Veterinary Education Hub",
            subtitle = "CME, clinical simulations, mentorship & evidence base",
            leadingIcon = Icons.Filled.School,
            trailingActions = {
                CmeBadge(cpdPoints = cmeProgress.earnedCpdPoints)
            }
        )

        // Sub-Tabs Strip
        Surface(
            color = VetoCardBackground,
            shadowElevation = 1.dp,
            border = BorderStroke(1.dp, VetoCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LearningHubSubTab.values().forEach { tab ->
                    val isSelected = selectedSubTab == tab
                    val icon = when (tab) {
                        LearningHubSubTab.TRAININGS -> Icons.Filled.School
                        LearningHubSubTab.INTERACTIVE_CASES -> Icons.Filled.Quiz
                        LearningHubSubTab.MENTORSHIP -> Icons.Filled.SupervisorAccount
                        LearningHubSubTab.KNOWLEDGE_LIBRARY -> Icons.AutoMirrored.Filled.MenuBook
                        LearningHubSubTab.CME_PROGRESS -> Icons.Filled.WorkspacePremium
                    }

                    FilterChip(
                        selected = isSelected,
                        onClick = { onSubTabSelected(tab) },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (isSelected) Color.White else VetoPrimary
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VetoPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = VetoIceTeal,
                            labelColor = VetoTextHeading
                        ),
                        border = null
                    )
                }
            }
        }

        // Sub-Tab Content (centered on tablets)
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (selectedSubTab) {
                LearningHubSubTab.TRAININGS -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Educational Notice
                        item {
                            EducationDisclaimerBanner()
                        }

                        // Search & Filters
                        item {
                            VetoSearchField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = "Search workshops, wet-labs, trainers...",
                                containerColor = VetoCardBackground
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Action & Format Pills Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = VetoPrimary,
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .clickable { onRegisterTrainingClick() }
                                        .testTag("register_training_fab")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        Text("+ Register Workshop", style = VetoTypography.badge, color = Color.White)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = VetoIceTeal,
                                    border = BorderStroke(1.dp, VetoPrimary),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .clickable { onFindTrainingVenues() }
                                        .testTag("training_venues_map_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.Place, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(14.dp))
                                        Text("Training Venues & Map", style = VetoTypography.badge, color = VetoPrimary)
                                    }
                                }

                                FilterChip(
                                    selected = selectedFormatFilter == TrainingFormat.IN_PERSON,
                                    onClick = {
                                        selectedFormatFilter = if (selectedFormatFilter == TrainingFormat.IN_PERSON) null else TrainingFormat.IN_PERSON
                                    },
                                    label = { Text("In-Person (حضوري)", style = VetoTypography.badge) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.testTag("filter_format_in_person")
                                )

                                FilterChip(
                                    selected = selectedFormatFilter == TrainingFormat.ONLINE,
                                    onClick = {
                                        selectedFormatFilter = if (selectedFormatFilter == TrainingFormat.ONLINE) null else TrainingFormat.ONLINE
                                    },
                                    label = { Text("Online (أونلاين)", style = VetoTypography.badge) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.testTag("filter_format_online")
                                )

                                FilterChip(
                                    selected = freeOnlyFilter,
                                    onClick = { freeOnlyFilter = !freeOnlyFilter },
                                    label = { Text("Free Attendance", style = VetoTypography.badge) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.testTag("filter_free_only")
                                )

                                FilterChip(
                                    selected = availableSeatsOnlyFilter,
                                    onClick = { availableSeatsOnlyFilter = !availableSeatsOnlyFilter },
                                    label = { Text("Seats Available", style = VetoTypography.badge) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.testTag("filter_seats_only")
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Category Pills
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TrainingCategory.values().forEach { cat ->
                                    val isSelected = selectedCategory == cat
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onCategorySelected(cat) },
                                        label = { Text(cat.displayName, style = VetoTypography.badge) },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = VetoPrimary,
                                            selectedLabelColor = Color.White,
                                            containerColor = VetoCardBackground,
                                            labelColor = VetoTextHeading
                                        ),
                                        border = BorderStroke(1.dp, if (isSelected) VetoPrimary else VetoOutline)
                                    )
                                }
                            }
                        }

                        val filteredTrainings = trainings.filter { t ->
                            val matchesCat = selectedCategory == TrainingCategory.ALL || t.category == selectedCategory
                            val matchesSearch = searchQuery.isBlank() ||
                                    t.title.contains(searchQuery, ignoreCase = true) ||
                                    t.titleAr.contains(searchQuery, ignoreCase = true) ||
                                    t.trainer.name.contains(searchQuery, ignoreCase = true) ||
                                    t.location.contains(searchQuery, ignoreCase = true) ||
                                    t.specialty.contains(searchQuery, ignoreCase = true)
                            val matchesFormat = selectedFormatFilter == null || t.format == selectedFormatFilter
                            val matchesFree = !freeOnlyFilter || t.price <= 0.0
                            val matchesSeats = !availableSeatsOnlyFilter || t.seatsLeft > 0
                            val isOwner = currentUser?.id != null && (t.providerUserId == currentUser.id || t.trainer.id == currentUser.id)
                            val matchesApproval = t.approvalStatus == TrainingApprovalStatus.APPROVED || isOwner
                            matchesCat && matchesSearch && matchesFormat && matchesFree && matchesSeats && matchesApproval
                        }

                        if (filteredTrainings.isEmpty()) {
                            item {
                                VetoEmptyState(
                                    title = "No matching workshops",
                                    message = "No training workshops match your current filters or search query.",
                                    icon = Icons.Outlined.School
                                )
                            }
                        } else {
                            items(filteredTrainings, key = { it.id }) { training ->
                                TrainingCard(
                                    training = training,
                                    onBookClick = { onBookTraining(training.id) },
                                    onSaveClick = { onSaveTraining(training.id) },
                                    onCardClick = { onTrainingClick(training) }
                                )
                            }
                        }
                    }
                }

                LearningHubSubTab.INTERACTIVE_CASES -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            EducationDisclaimerBanner()
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                SectionHeader(title = "Diagnostic & Surgical Decision Simulators")
                                Text(
                                    text = "Solve multi-step clinical cases, practice evidence-based differentials, and earn CPD credits.",
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSubtle
                                )
                            }
                        }

                        items(learningCases, key = { it.id }) { c ->
                            val prog = learningCaseProgress[c.id]
                            ClinicalLearningCaseCard(
                                case = c,
                                progress = prog,
                                onCardClick = { onLearningCaseClick(c) }
                            )
                        }
                    }
                }

                LearningHubSubTab.MENTORSHIP -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            EducationDisclaimerBanner()
                        }

                        // Active Applications Tracker (if any)
                        if (mentorshipRequests.isNotEmpty()) {
                            item {
                                SectionHeader(title = "Your Mentorship Applications (${mentorshipRequests.size})")
                            }

                            items(mentorshipRequests, key = { it.id }) { req ->
                                VetoPremiumCard(shape = RoundedCornerShape(16.dp)) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Mentor: ${req.mentorName}",
                                                style = VetoTypography.cardTitle,
                                                color = VetoTextHeading,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                color = when (req.requestStatus) {
                                                    MentorshipRequestStatus.ACCEPTED -> VetoSuccessContainer
                                                    MentorshipRequestStatus.PENDING -> VetoWarningContainer
                                                    MentorshipRequestStatus.REJECTED -> VetoErrorContainer
                                                    MentorshipRequestStatus.ACTIVE -> VetoInfoContainer
                                                    MentorshipRequestStatus.COMPLETED -> VetoIceTeal
                                                    MentorshipRequestStatus.CANCELLED -> VetoSurfaceVariant
                                                },
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = req.requestStatus.displayName,
                                                    style = VetoTypography.badge,
                                                    color = when (req.requestStatus) {
                                                        MentorshipRequestStatus.ACCEPTED -> VetoOnSuccessContainer
                                                        MentorshipRequestStatus.PENDING -> VetoOnWarningContainer
                                                        MentorshipRequestStatus.REJECTED -> VetoOnErrorContainer
                                                        MentorshipRequestStatus.ACTIVE -> VetoOnInfoContainer
                                                        MentorshipRequestStatus.COMPLETED -> VetoPrimary
                                                        MentorshipRequestStatus.CANCELLED -> VetoTextSubtle
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Topic: ${req.topicArea.displayName}",
                                            style = VetoTypography.label,
                                            color = VetoPrimary
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = req.message,
                                            style = VetoTypography.secondaryDescription,
                                            color = VetoTextSubtle
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                SectionHeader(title = "Find a Board-Certified Specialist Mentor")
                                Text(
                                    text = "Receive 1-on-1 surgical guidance, case review & career mentorship.",
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSubtle
                                )
                            }
                        }

                        items(mentors, key = { it.id }) { mentor ->
                            MentorProfileCard(
                                mentor = mentor,
                                onMentorClick = { onMentorClick(mentor) },
                                onRequestClick = { onRequestMentorshipClick(mentor) }
                            )
                        }
                    }
                }

                LearningHubSubTab.KNOWLEDGE_LIBRARY -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            EducationDisclaimerBanner()
                        }

                        item {
                            VetoSearchField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = "Search peer-reviewed guidelines, protocols, surgery...",
                                containerColor = VetoCardBackground
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // Category Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val allCategories = listOf<KnowledgeCategory?>(null) + KnowledgeCategory.values()
                                allCategories.forEach { cat ->
                                    val isSelected = selectedKnowledgeCategory == cat
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onKnowledgeCategorySelected(cat) },
                                        label = { Text(cat?.displayName ?: "All Specialties", style = VetoTypography.badge) },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = VetoPrimary,
                                            selectedLabelColor = Color.White,
                                            containerColor = VetoCardBackground,
                                            labelColor = VetoTextHeading
                                        ),
                                        border = BorderStroke(1.dp, if (isSelected) VetoPrimary else VetoOutline)
                                    )
                                }
                            }
                        }

                        val filteredArticles = knowledgeArticles.filter { art ->
                            val matchesCat = selectedKnowledgeCategory == null || art.category == selectedKnowledgeCategory
                            val matchesSearch = searchQuery.isBlank() ||
                                    art.title.contains(searchQuery, ignoreCase = true) ||
                                    art.summary.contains(searchQuery, ignoreCase = true) ||
                                    art.tags.any { it.contains(searchQuery, ignoreCase = true) }
                            matchesCat && matchesSearch
                        }

                        if (filteredArticles.isEmpty()) {
                            item {
                                VetoEmptyState(
                                    title = "No articles found",
                                    message = "No knowledge articles match your selected specialty or search criteria.",
                                    icon = Icons.AutoMirrored.Filled.MenuBook
                                )
                            }
                        } else {
                            items(filteredArticles, key = { it.id }) { article ->
                                val isBookmarked = bookmarkedKnowledgeArticleIds.contains(article.id)
                                KnowledgeArticleCard(
                                    article = article,
                                    isBookmarked = isBookmarked,
                                    onArticleClick = { onKnowledgeArticleClick(article) },
                                    onToggleBookmark = { onToggleBookmarkArticle(article.id) }
                                )
                            }
                        }
                    }
                }

                LearningHubSubTab.CME_PROGRESS -> {
                    CmeProgressOverviewTab(
                        cmeProgress = cmeProgress,
                        onCertificateClick = onCertificateClick,
                        modifier = Modifier.widthIn(max = 820.dp)
                    )
                }
            }
        }
    }
}
