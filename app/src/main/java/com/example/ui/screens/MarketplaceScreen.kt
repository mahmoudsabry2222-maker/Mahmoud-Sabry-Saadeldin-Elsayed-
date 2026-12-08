@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.*
import com.example.ui.components.MarketplaceCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.VetoBrandHeader
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoSearchField
import com.example.ui.theme.*
import com.example.ui.viewmodel.MarketplaceTab

@Composable
fun MarketplaceScreen(
    listings: List<MarketplaceListing>,
    currentUserId: String,
    selectedTab: MarketplaceTab,
    onTabSelected: (MarketplaceTab) -> Unit,
    selectedCategory: MarketplaceCategory,
    onCategorySelected: (MarketplaceCategory) -> Unit,
    selectedCondition: EquipmentCondition?,
    onConditionSelected: (EquipmentCondition?) -> Unit,
    selectedSort: MarketplaceSortOption,
    selectedSellerType: SellerType?,
    minPrice: Double?,
    maxPrice: Double?,
    onOpenFilterSheet: () -> Unit,
    onCreateListingClick: () -> Unit,
    onListingClick: (MarketplaceListing) -> Unit,
    onSaveListing: (String) -> Unit,
    onContactSeller: (MarketplaceListing) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VetoBackground,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateListingClick,
                containerColor = VetoPrimary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                modifier = Modifier.padding(bottom = 85.dp, end = 4.dp)
            ) {
                Icon(imageVector = Icons.Filled.AddShoppingCart, contentDescription = "List Equipment", modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sell Equipment",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            VetoBrandHeader(
                title = "Medical Equipment Hub",
                subtitle = "Certified veterinary devices, surgical gear & clinic equipment",
                leadingIcon = Icons.Filled.Storefront
            )

            // 4 Main Tabs: Explore, Categories, Saved, My Listings
            Surface(
                color = VetoCardBackground,
                shadowElevation = 1.dp,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                ScrollableTabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    edgePadding = 16.dp,
                    containerColor = Color.Transparent,
                    contentColor = VetoPrimary,
                    divider = {}
                ) {
                    MarketplaceTab.values().forEach { tab ->
                        val isSelected = selectedTab == tab
                        Tab(
                            selected = isSelected,
                            onClick = { onTabSelected(tab) },
                            text = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) VetoPrimary else VetoTextSecondary
                                )
                            }
                        )
                    }
                }
            }

            // Tab Content Rendering (centered on tablets)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                when (selectedTab) {
                    MarketplaceTab.EXPLORE -> {
                        ExploreContent(
                            listings = listings,
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            selectedCategory = selectedCategory,
                            onCategorySelected = onCategorySelected,
                            selectedCondition = selectedCondition,
                            onConditionSelected = onConditionSelected,
                            selectedSort = selectedSort,
                            selectedSellerType = selectedSellerType,
                            minPrice = minPrice,
                            maxPrice = maxPrice,
                            onOpenFilterSheet = onOpenFilterSheet,
                            onListingClick = onListingClick,
                            onSaveListing = onSaveListing,
                            onContactSeller = onContactSeller
                        )
                    }

                    MarketplaceTab.CATEGORIES -> {
                        CategoriesContent(
                            listings = listings,
                            onSelectCategory = { cat ->
                                onCategorySelected(cat)
                                onTabSelected(MarketplaceTab.EXPLORE)
                            }
                        )
                    }

                    MarketplaceTab.SAVED -> {
                        SavedContent(
                            listings = listings.filter { it.isSaved },
                            onListingClick = onListingClick,
                            onSaveListing = onSaveListing,
                            onContactSeller = onContactSeller
                        )
                    }

                    MarketplaceTab.MY_LISTINGS -> {
                        MyListingsContent(
                            listings = listings.filter { it.sellerId == currentUserId },
                            onListingClick = onListingClick,
                            onSaveListing = onSaveListing,
                            onContactSeller = onContactSeller,
                            onCreateListingClick = onCreateListingClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreContent(
    listings: List<MarketplaceListing>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedCategory: MarketplaceCategory,
    onCategorySelected: (MarketplaceCategory) -> Unit,
    selectedCondition: EquipmentCondition?,
    onConditionSelected: (EquipmentCondition?) -> Unit,
    selectedSort: MarketplaceSortOption,
    selectedSellerType: SellerType?,
    minPrice: Double?,
    maxPrice: Double?,
    onOpenFilterSheet: () -> Unit,
    onListingClick: (MarketplaceListing) -> Unit,
    onSaveListing: (String) -> Unit,
    onContactSeller: (MarketplaceListing) -> Unit
) {
    // Filter & Sort listings
    var activeListings = listings.filter { it.status == ListingStatus.ACTIVE }

    if (selectedCategory != MarketplaceCategory.ALL) {
        activeListings = activeListings.filter { it.category == selectedCategory }
    }
    if (selectedCondition != null) {
        activeListings = activeListings.filter { it.condition == selectedCondition }
    }
    if (selectedSellerType != null) {
        activeListings = activeListings.filter { it.sellerType == selectedSellerType }
    }
    if (minPrice != null && minPrice > 0) {
        activeListings = activeListings.filter { it.price >= minPrice }
    }
    if (maxPrice != null && maxPrice > 0) {
        activeListings = activeListings.filter { it.price <= maxPrice }
    }
    if (searchQuery.isNotBlank()) {
        val q = searchQuery.trim()
        activeListings = activeListings.filter { item ->
            item.title.contains(q, ignoreCase = true) ||
                    item.description.contains(q, ignoreCase = true) ||
                    (item.brand?.contains(q, ignoreCase = true) == true) ||
                    (item.model?.contains(q, ignoreCase = true) == true) ||
                    item.sellerName.contains(q, ignoreCase = true) ||
                    item.location.contains(q, ignoreCase = true)
        }
    }

    val sortedListings = when (selectedSort) {
        MarketplaceSortOption.NEWEST -> activeListings
        MarketplaceSortOption.PRICE_LOW_HIGH -> activeListings.sortedBy { it.price }
        MarketplaceSortOption.PRICE_HIGH_LOW -> activeListings.sortedByDescending { it.price }
        MarketplaceSortOption.MOST_VIEWED -> activeListings.sortedByDescending { it.viewsCount }
        MarketplaceSortOption.MOST_SAVED -> activeListings.sortedByDescending { it.savesCount }
    }

    val hasActiveCustomFilters = selectedCategory != MarketplaceCategory.ALL || selectedCondition != null || selectedSellerType != null || minPrice != null || maxPrice != null

    LazyColumn(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 840.dp)
            .fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        // Search & Filter Trigger Header
        item {
            Surface(
                color = VetoCardBackground,
                shadowElevation = 1.dp,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VetoSearchField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = "Search ultrasound, X-ray, surgical tools...",
                            modifier = Modifier.weight(1f)
                        )

                        FilledIconButton(
                            onClick = onOpenFilterSheet,
                            shape = RoundedCornerShape(14.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (hasActiveCustomFilters) VetoPrimary else VetoSurfaceVariant,
                                contentColor = if (hasActiveCustomFilters) Color.White else VetoTextHeading
                            ),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(imageVector = Icons.Outlined.Tune, contentDescription = "Filter and Sort")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Categories Horizontal Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MarketplaceCategory.values().forEach { cat ->
                            val isSelected = selectedCategory == cat
                            FilterChip(
                                selected = isSelected,
                                onClick = { onCategorySelected(cat) },
                                label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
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

                    Spacer(modifier = Modifier.height(6.dp))

                    // Conditions Horizontal Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCondition == null,
                            onClick = { onConditionSelected(null) },
                            label = { Text("All Conditions", style = MaterialTheme.typography.labelSmall, fontWeight = if (selectedCondition == null) FontWeight.Bold else FontWeight.Normal) },
                            shape = RoundedCornerShape(20.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VetoSecondary,
                                selectedLabelColor = Color.White,
                                containerColor = VetoSurfaceVariant,
                                labelColor = VetoTextHeading
                            ),
                            border = null
                        )
                        EquipmentCondition.values().forEach { cond ->
                            val isSelected = selectedCondition == cond
                            FilterChip(
                                selected = isSelected,
                                onClick = { onConditionSelected(if (isSelected) null else cond) },
                                label = { Text(cond.displayName, style = MaterialTheme.typography.labelSmall, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                shape = RoundedCornerShape(20.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VetoSecondary,
                                    selectedLabelColor = Color.White,
                                    containerColor = VetoSurfaceVariant,
                                    labelColor = VetoTextHeading
                                ),
                                border = null
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }

        // Safety Notice Banner
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = VetoWarningContainer,
                    border = BorderStroke(1.dp, VetoWarning.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = "Safety Notice",
                            tint = VetoOnWarningContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "VETO Medical Safety: Verify equipment serial numbers & request biomedical testing reports prior to transactions.",
                            style = MaterialTheme.typography.labelSmall,
                            color = VetoOnWarningContainer
                        )
                    }
                }
            }
        }

        // Results count header
        item {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${sortedListings.size} Listings Available",
                    style = VetoTypography.label,
                    color = VetoTextSecondary
                )
                Text(
                    text = "Sorted by: ${selectedSort.displayName}",
                    style = VetoTypography.metadata,
                    color = VetoTextSubtle
                )
            }
        }

        if (sortedListings.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    VetoEmptyState(
                        title = "No equipment matches your filters",
                        message = "Try adjusting your search query, condition, or category.",
                        icon = Icons.Outlined.SearchOff
                    )
                }
            }
        } else {
            items(sortedListings, key = { it.id }) { item ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    MarketplaceCard(
                        listing = item,
                        onSaveClick = { onSaveListing(item.id) },
                        onContactSeller = { onContactSeller(item) },
                        onCardClick = { onListingClick(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoriesContent(
    listings: List<MarketplaceListing>,
    onSelectCategory: (MarketplaceCategory) -> Unit
) {
    val categories = MarketplaceCategory.values().filter { it != MarketplaceCategory.ALL }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 155.dp),
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 840.dp)
            .fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(categories) { cat ->
            val count = listings.count { it.category == cat && it.status == ListingStatus.ACTIVE }
            Surface(
                onClick = { onSelectCategory(cat) },
                shape = RoundedCornerShape(18.dp),
                color = VetoCardBackground,
                border = BorderStroke(1.dp, VetoCardBorder),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VetoIceTeal),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (cat) {
                                MarketplaceCategory.ULTRASOUND -> Icons.Outlined.GraphicEq
                                MarketplaceCategory.X_RAY -> Icons.Outlined.Sensors
                                MarketplaceCategory.SURGICAL_INSTRUMENTS -> Icons.Outlined.ContentCut
                                MarketplaceCategory.DENTAL_EQUIPMENT -> Icons.Outlined.CleaningServices
                                MarketplaceCategory.ANESTHESIA_EQUIPMENT -> Icons.Outlined.Air
                                MarketplaceCategory.LABORATORY_ANALYZERS -> Icons.Outlined.Biotech
                                MarketplaceCategory.MICROSCOPES -> Icons.Outlined.Search
                                MarketplaceCategory.AUTOCLAVES -> Icons.Outlined.LocalLaundryService
                                MarketplaceCategory.PATIENT_MONITORING -> Icons.Outlined.MonitorHeart
                                else -> Icons.Outlined.MedicalServices
                            },
                            contentDescription = null,
                            tint = VetoPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = cat.displayName,
                            style = VetoTypography.cardTitle,
                            color = VetoTextHeading,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$count available",
                            style = VetoTypography.metadata,
                            color = VetoTextSubtle
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedContent(
    listings: List<MarketplaceListing>,
    onListingClick: (MarketplaceListing) -> Unit,
    onSaveListing: (String) -> Unit,
    onContactSeller: (MarketplaceListing) -> Unit
) {
    if (listings.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            VetoEmptyState(
                title = "No saved equipment yet",
                message = "Bookmark medical devices you want to track or negotiate later.",
                icon = Icons.Outlined.BookmarkBorder
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 840.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp)
        ) {
            item {
                SectionHeader(
                    title = "Saved Medical Equipment (${listings.size})",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            items(listings, key = { it.id }) { item ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    MarketplaceCard(
                        listing = item,
                        onSaveClick = { onSaveListing(item.id) },
                        onContactSeller = { onContactSeller(item) },
                        onCardClick = { onListingClick(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MyListingsContent(
    listings: List<MarketplaceListing>,
    onListingClick: (MarketplaceListing) -> Unit,
    onSaveListing: (String) -> Unit,
    onContactSeller: (MarketplaceListing) -> Unit,
    onCreateListingClick: () -> Unit
) {
    if (listings.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            VetoEmptyState(
                title = "You haven't listed any equipment yet",
                message = "Sell surplus veterinary devices, sterilizers, diagnostic probes, and tools to verified colleagues.",
                icon = Icons.Outlined.Storefront,
                actionLabel = "Sell Equipment",
                onActionClick = onCreateListingClick
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 840.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp)
        ) {
            item {
                SectionHeader(
                    title = "My Equipment Inventory (${listings.size})",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            items(listings, key = { it.id }) { item ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    MarketplaceCard(
                        listing = item,
                        onSaveClick = { onSaveListing(item.id) },
                        onContactSeller = { onContactSeller(item) },
                        onCardClick = { onListingClick(item) }
                    )
                }
            }
        }
    }
}
