package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.*
import com.example.ui.components.EmergencyCaseCard
import com.example.ui.components.VetoBrandHeader
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoSearchField
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencyScreen(
    emergencyCases: List<EmergencyCase>,
    selectedTab: EmergencyTab,
    selectedCategory: EmergencyCategory?,
    selectedSpecies: Species?,
    selectedSort: EmergencySortOption,
    searchQuery: String,
    currentUserId: String,
    onTabSelected: (EmergencyTab) -> Unit,
    onCategorySelected: (EmergencyCategory?) -> Unit,
    onSpeciesSelected: (Species?) -> Unit,
    onSortSelected: (EmergencySortOption) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCaseClick: (EmergencyCase) -> Unit,
    onSaveToggle: (String) -> Unit,
    onCreateEmergencyCase: () -> Unit,
    onBack: () -> Unit,
    onFindNearbyClinics: () -> Unit = {},
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    var isSearchExpanded by remember { mutableStateOf(searchQuery.isNotBlank()) }

    // Efficient memoized filtering and sorting
    val filteredCases: List<EmergencyCase> = remember(
        emergencyCases,
        selectedTab,
        selectedCategory,
        selectedSpecies,
        selectedSort,
        searchQuery,
        currentUserId
    ) {
        val filtered = emergencyCases.filter { c ->
            // Tab filter
            val matchesTab = when (selectedTab) {
                EmergencyTab.ACTIVE -> c.status == EmergencyStatus.ACTIVE
                EmergencyTab.CRITICAL -> c.priority == EmergencyPriority.CRITICAL && c.status != EmergencyStatus.RESOLVED && c.status != EmergencyStatus.ARCHIVED
                EmergencyTab.URGENT -> (c.priority == EmergencyPriority.URGENT || c.priority == EmergencyPriority.CRITICAL) && c.status != EmergencyStatus.RESOLVED
                EmergencyTab.MY_CASES -> c.authorId == currentUserId || currentUserId == "usr_current" || currentUserId == "usr_ahmed"
                EmergencyTab.RESOLVED -> c.status == EmergencyStatus.RESOLVED || c.status == EmergencyStatus.ARCHIVED
                EmergencyTab.SAVED -> c.isSaved
            }

            // Category filter
            val matchesCategory = selectedCategory == null || c.emergencyCategory == selectedCategory

            // Species filter
            val matchesSpecies = selectedSpecies == null || c.species == selectedSpecies

            // Search query
            val matchesQuery = searchQuery.isBlank() ||
                c.chiefEmergency.contains(searchQuery, ignoreCase = true) ||
                c.briefHistory.contains(searchQuery, ignoreCase = true) ||
                c.clinicalSigns.contains(searchQuery, ignoreCase = true) ||
                c.species.displayName.contains(searchQuery, ignoreCase = true) ||
                c.authorName.contains(searchQuery, ignoreCase = true) ||
                badgeResolver(c.author).any { b -> b.searchableText().contains(searchQuery, ignoreCase = true) } ||
                (c.breed?.contains(searchQuery, ignoreCase = true) == true)

            matchesTab && matchesCategory && matchesSpecies && matchesQuery
        }

        // Memoized sorting
        when (selectedSort) {
            EmergencySortOption.PRIORITY_FIRST -> filtered.sortedWith(
                compareByDescending<EmergencyCase> { it.priority.level }
                    .thenByDescending { it.createdAt == "Just now" }
            )
            EmergencySortOption.MOST_RECENT -> filtered.sortedByDescending { it.createdAt == "Just now" }
            EmergencySortOption.MOST_ACTIVE -> filtered.sortedByDescending { it.responsesCount }
        }
    }

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = "Emergency Veterinary Hub",
                subtitle = "Urgent Consultations & Triage",
                onBack = onBack,
                backTestTag = "emergency_back_button",
                applyStatusBarPadding = true,
                trailingActions = {
                    IconButton(
                        onClick = onFindNearbyClinics,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("emergency_find_nearby_clinics_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalHospital,
                            contentDescription = "Find Nearby Emergency Clinics",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { isSearchExpanded = !isSearchExpanded },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_emergency_search")
                    ) {
                        Icon(
                            imageVector = if (isSearchExpanded) Icons.Filled.SearchOff else Icons.Filled.Search,
                            contentDescription = "Search",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { showFilterSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("emergency_filter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Filter & Sort",
                            tint = Color.White
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateEmergencyCase,
                containerColor = VetoError,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(imageVector = Icons.Filled.AddAlert, contentDescription = null) },
                text = { Text("Post Emergency Case", fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("post_emergency_case_fab")
            )
        },
        containerColor = VetoBackground,
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(VetoBackground)
        ) {
            // Search Input Row (Collapsible)
            AnimatedVisibility(visible = isSearchExpanded) {
                Surface(
                    color = VetoCardBackground,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        VetoSearchField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = "Search chief complaint, signs, species...",
                            inputTestTag = "emergency_search_input",
                            modifier = Modifier.widthIn(max = 860.dp)
                        )
                    }
                }
            }

            // Tabs Row: Active, Critical, Urgent, My Cases, Resolved, Saved
            Surface(
                color = VetoCardBackground,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                ScrollableTabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    edgePadding = 16.dp,
                    divider = {},
                    indicator = {},
                    containerColor = VetoCardBackground,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EmergencyTab.values().forEach { tab ->
                        val isSelected = (selectedTab == tab)
                        val tabColor = when (tab) {
                            EmergencyTab.CRITICAL -> Color(0xFFEF4444)
                            EmergencyTab.URGENT -> Color(0xFFF97316)
                            else -> VetoPrimary
                        }
                        Surface(
                            modifier = Modifier
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .clickable { onTabSelected(tab) }
                                .testTag("emergency_tab_${tab.name}"),
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) tabColor else VetoSurfaceVariant
                        ) {
                            Text(
                                text = tab.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else VetoTextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Quick Category / Species Filter Row
            Surface(
                color = VetoCardBackground,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Reset chip if filters active
                    if (selectedCategory != null || selectedSpecies != null) {
                        Surface(
                            modifier = Modifier.clickable {
                                onCategorySelected(null)
                                onSpeciesSelected(null)
                            },
                            color = VetoErrorContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, tint = VetoOnErrorContainer, modifier = Modifier.size(12.dp))
                                Text("Clear Filters", style = MaterialTheme.typography.labelSmall, color = VetoOnErrorContainer, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Species Quick Filters
                    Species.values().take(4).forEach { sp ->
                        val isSelected = (selectedSpecies == sp)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSpeciesSelected(if (isSelected) null else sp) },
                            label = { Text(sp.displayName.substringBefore(" "), style = VetoTypography.badge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VetoPrimaryDark,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 34.dp)
                        )
                    }

                    // Category Quick Filters
                    EmergencyCategory.values().take(4).forEach { cat ->
                        val isSelected = (selectedCategory == cat)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onCategorySelected(if (isSelected) null else cat) },
                            label = { Text(cat.displayName.substringBefore("&").trim(), style = VetoTypography.badge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VetoPrimary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 34.dp)
                        )
                    }
                }
            }

            // Emergency Feed
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxSize()
                    .testTag("emergency_cases_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Safety Disclaimer Banner in Feed
                item(key = "safety_disclaimer_header") {
                    Surface(
                        color = VetoWarningContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VetoWarning.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.HealthAndSafety,
                                contentDescription = null,
                                tint = VetoOnWarningContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "VETO Emergency Consultations support rapid peer discussion. They do not replace hands-on triage or local regulations.",
                                style = VetoTypography.secondaryDescription,
                                color = VetoOnWarningContainer
                            )
                        }
                    }
                }

                if (filteredCases.isEmpty()) {
                    item(key = "empty_emergency_state") {
                        VetoEmptyState(
                            title = "No emergency cases found",
                            message = "Try clearing active filters or post a new emergency consultation.",
                            icon = Icons.Outlined.HealthAndSafety,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                } else {
                    items(
                        items = filteredCases,
                        key = { it.id }
                    ) { emCase ->
                        EmergencyCaseCard(
                            emergencyCase = emCase,
                            onClick = { onCaseClick(emCase) },
                            onSaveToggle = { onSaveToggle(emCase.id) },
                            badgeResolver = badgeResolver,
                            onBadgeClick = onBadgeClick
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(72.dp))
                }
            }
            }
        }
    }

    // Filter & Sort Bottom Sheet
    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            containerColor = VetoBackground,
            dragHandle = { BottomSheetDefaults.DragHandle(color = VetoOutline) },
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.testTag("emergency_filter_bottom_sheet")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
            ) {
                VetoSheetHeader(
                    title = "Filter & Sort Emergency",
                    subtitle = "Prioritize urgent consultations by species & category",
                    onDismiss = { showFilterSheet = false },
                    trailingActions = {
                        TextButton(
                            onClick = {
                                onCategorySelected(null)
                                onSpeciesSelected(null)
                                onSortSelected(EmergencySortOption.PRIORITY_FIRST)
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Reset", style = VetoTypography.compactButton, color = VetoPrimary)
                        }
                    }
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {

                // Sorting options
                Text(text = "Sort Order", style = VetoTypography.label, color = VetoPrimary)
                EmergencySortOption.values().forEach { sortOpt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSortSelected(sortOpt) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (selectedSort == sortOpt),
                            onClick = { onSortSelected(sortOpt) },
                            colors = RadioButtonDefaults.colors(selectedColor = VetoPrimary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = sortOpt.displayName, style = VetoTypography.body, color = VetoTextHeading)
                    }
                }

                // Category options
                Text(text = "Emergency Category", style = VetoTypography.label, color = VetoPrimary)
                EmergencyCategory.values().forEach { cat ->
                    val isSelected = (selectedCategory == cat)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCategorySelected(if (isSelected) null else cat) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onCategorySelected(if (isSelected) null else cat) },
                            colors = CheckboxDefaults.colors(checkedColor = VetoPrimary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = cat.displayName, style = VetoTypography.body, color = VetoTextHeading)
                    }
                }

                Button(
                    onClick = { showFilterSheet = false },
                    colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Apply Filters", style = VetoTypography.button, textAlign = TextAlign.Center)
                }

                Spacer(modifier = Modifier.height(16.dp))
                }
            }
            }
        }
    }
}
