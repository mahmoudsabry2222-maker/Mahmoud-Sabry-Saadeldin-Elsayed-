package com.example.ui.screens.location

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.location.EgyptLocationDataset
import com.example.core.location.GeoUtils
import com.example.models.City
import com.example.models.Clinic
import com.example.models.Governorate
import com.example.models.VeterinaryFacilityType
import com.example.ui.components.VetoBrandHeader
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoSearchField
import com.example.ui.components.location.ClinicCard
import com.example.ui.theme.*

/**
 * Full-featured Veterinary Clinic Discovery screen.
 * Supports:
 * - Search by keyword
 * - Hierarchical filter: Governorate -> City -> District
 * - Facility type selector
 * - 24/7 Emergency and Verified filters
 * - "Near Me" user location trigger with radius options (5km, 10km, 25km, 50km)
 * - Map / List toggle view
 * - External Google Maps directions
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClinicDirectoryScreen(
    clinics: List<Clinic>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedGovernorateId: String?,
    onGovernorateSelected: (String?) -> Unit,
    selectedCityId: String?,
    onCitySelected: (String?) -> Unit,
    selectedFacilityType: VeterinaryFacilityType?,
    onFacilityTypeSelected: (VeterinaryFacilityType?) -> Unit,
    isEmergencyOnly: Boolean,
    onEmergencyOnlyToggle: (Boolean) -> Unit,
    isVerifiedOnly: Boolean,
    onVerifiedOnlyToggle: (Boolean) -> Unit,
    selectedRadiusKm: Double?,
    onRadiusSelected: (Double?) -> Unit,
    userLatitude: Double?,
    userLongitude: Double?,
    onRequestLocation: () -> Unit,
    onClinicClick: (Clinic) -> Unit,
    onOpenMapClick: () -> Unit,
    onBack: () -> Unit,
    onClearFilters: () -> Unit,
    onRegisterClinicClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isGovMenuExpanded by remember { mutableStateOf(false) }
    var isCityMenuExpanded by remember { mutableStateOf(false) }

    val governorates = remember { EgyptLocationDataset.GOVERNORATES }
    val availableCities = remember(selectedGovernorateId) {
        if (!selectedGovernorateId.isNullOrBlank()) {
            EgyptLocationDataset.getCitiesByGovernorate(selectedGovernorateId)
        } else {
            emptyList()
        }
    }

    val selectedGov = remember(selectedGovernorateId) {
        governorates.firstOrNull { it.id == selectedGovernorateId }
    }
    val selectedCity = remember(selectedCityId, availableCities) {
        availableCities.firstOrNull { it.id == selectedCityId }
    }

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = "Veterinary Network Directory",
                subtitle = "Clinics, Hospitals & Emergency Care • Egypt",
                onBack = onBack,
                backTestTag = "clinic_dir_back_button",
                trailingActions = {
                    IconButton(
                        onClick = onRegisterClinicClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clinic_dir_register_clinic_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddBusiness,
                            contentDescription = "Register Clinic",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onOpenMapClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clinic_dir_open_map_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = "Switch to Map View",
                            tint = Color.White
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onRegisterClinicClick,
                icon = { Icon(Icons.Filled.AddBusiness, contentDescription = null) },
                text = { Text("Register Facility", fontWeight = FontWeight.Bold) },
                containerColor = VetoPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("clinic_dir_register_clinic_fab")
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(VetoBackground),
            contentAlignment = Alignment.TopCenter
        ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // Search Input
            item {
                VetoSearchField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = "Search clinic name, services, surgery...",
                    containerColor = VetoCardBackground,
                    inputTestTag = "clinic_search_input",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            // Governorate & City Dropdowns Row (Hierarchical Filter)
            item {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 2
                ) {
                    // Governorate Selector
                    Box(modifier = Modifier.weight(1f).widthIn(min = 148.dp)) {
                        OutlinedButton(
                            onClick = { isGovMenuExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("governorate_select_btn"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selectedGov != null) VetoIceTeal else VetoCardBackground
                            ),
                            border = BorderStroke(1.dp, if (selectedGov != null) VetoPrimary else VetoOutline)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedGov?.let { "${it.nameEn} / ${it.nameAr}" } ?: "Governorate (محافظة)",
                                    style = VetoTypography.label,
                                    fontWeight = if (selectedGov != null) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedGov != null) VetoPrimary else VetoTextHeading,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = VetoPrimary)
                            }
                        }

                        DropdownMenu(
                            expanded = isGovMenuExpanded,
                            onDismissRequest = { isGovMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Governorates (جميع المحافظات)", style = VetoTypography.body) },
                                onClick = {
                                    onGovernorateSelected(null)
                                    isGovMenuExpanded = false
                                }
                            )
                            HorizontalDivider()
                            governorates.forEach { gov ->
                                DropdownMenuItem(
                                    text = { Text("${gov.nameEn} • ${gov.nameAr}", style = VetoTypography.body) },
                                    onClick = {
                                        onGovernorateSelected(gov.id)
                                        isGovMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // City Selector (Enabled only when governorate is chosen)
                    Box(modifier = Modifier.weight(1f).widthIn(min = 148.dp)) {
                        OutlinedButton(
                            onClick = { if (availableCities.isNotEmpty()) isCityMenuExpanded = true },
                            enabled = availableCities.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("city_select_btn"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selectedCity != null) VetoIceTeal else VetoCardBackground
                            ),
                            border = BorderStroke(1.dp, if (selectedCity != null) VetoPrimary else VetoOutline)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedCity?.let { "${it.nameEn} / ${it.nameAr}" } ?: if (availableCities.isEmpty()) "Select Gov First" else "City (المدينة)",
                                    style = VetoTypography.label,
                                    fontWeight = if (selectedCity != null) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedCity != null) VetoPrimary else VetoTextHeading,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = VetoPrimary)
                            }
                        }

                        DropdownMenu(
                            expanded = isCityMenuExpanded,
                            onDismissRequest = { isCityMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Cities (كل المدن)", style = VetoTypography.body) },
                                onClick = {
                                    onCitySelected(null)
                                    isCityMenuExpanded = false
                                }
                            )
                            HorizontalDivider()
                            availableCities.forEach { city ->
                                DropdownMenuItem(
                                    text = { Text("${city.nameEn} • ${city.nameAr}", style = VetoTypography.body) },
                                    onClick = {
                                        onCitySelected(city.id)
                                        isCityMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Quick Filter Chips Row (Near Me, Emergency 24/7, Verified, Clear)
            item {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // "Near Me" trigger button
                    Surface(
                        color = if (userLatitude != null) VetoPrimary else VetoCardBackground,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, VetoPrimary),
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .clickable { onRequestLocation() }
                            .testTag("near_me_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MyLocation,
                                contentDescription = null,
                                tint = if (userLatitude != null) Color.White else VetoPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (userLatitude != null) "Near Me ✓" else "Use My Location",
                                style = VetoTypography.badge,
                                color = if (userLatitude != null) Color.White else VetoPrimary
                            )
                        }
                    }

                    // Emergency 24/7 Only
                    FilterChip(
                        selected = isEmergencyOnly,
                        onClick = { onEmergencyOnlyToggle(!isEmergencyOnly) },
                        leadingIcon = {
                            Icon(Icons.Filled.Emergency, contentDescription = null, tint = if (isEmergencyOnly) Color.White else VetoError, modifier = Modifier.size(14.dp))
                        },
                        label = { Text("24/7 Emergency", style = VetoTypography.badge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VetoError,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("filter_emergency_clinics")
                    )

                    // Verified Only
                    FilterChip(
                        selected = isVerifiedOnly,
                        onClick = { onVerifiedOnlyToggle(!isVerifiedOnly) },
                        leadingIcon = {
                            Icon(Icons.Filled.Verified, contentDescription = null, tint = if (isVerifiedOnly) Color.White else VetoPrimary, modifier = Modifier.size(14.dp))
                        },
                        label = { Text("Verified Practices", style = VetoTypography.badge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VetoPrimary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("filter_verified_clinics")
                    )

                    // Clear Filters if active
                    if (selectedGovernorateId != null || selectedCityId != null || selectedFacilityType != null || isEmergencyOnly || isVerifiedOnly || searchQuery.isNotBlank()) {
                        Surface(
                            color = VetoErrorContainer,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .clickable { onClearFilters() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, tint = VetoOnErrorContainer, modifier = Modifier.size(12.dp))
                                Text("Reset Filters", style = VetoTypography.badge, color = VetoOnErrorContainer)
                            }
                        }
                    }
                }
            }

            // Radius Selector (when location is enabled)
            if (userLatitude != null && userLongitude != null) {
                item {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Search Radius:",
                            style = VetoTypography.label,
                            color = VetoTextSecondary,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        listOf(5.0 to "5 km", 10.0 to "10 km", 25.0 to "25 km", 50.0 to "50 km").forEach { (radius, label) ->
                            val isSelected = selectedRadiusKm == radius
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) VetoPrimary else VetoSurfaceVariant,
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .clickable {
                                        onRadiusSelected(if (isSelected) null else radius)
                                    }
                            ) {
                                Text(
                                    text = label,
                                    style = VetoTypography.badge,
                                    color = if (isSelected) Color.White else VetoTextHeading,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Facility Type Filter Pills
            item {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VeterinaryFacilityType.values().forEach { type ->
                        val isSelected = selectedFacilityType == type
                        FilterChip(
                            selected = isSelected,
                            onClick = { onFacilityTypeSelected(if (isSelected) null else type) },
                            label = { Text(type.displayNameEn, style = VetoTypography.badge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VetoPrimaryDark,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            // Result count banner
            item {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${clinics.size} Veterinary Facilities Found",
                        style = VetoTypography.sectionHeading,
                        color = VetoTextHeading,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    TextButton(
                        onClick = onOpenMapClick,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp), tint = VetoPrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("View on Map", style = VetoTypography.compactButton, color = VetoPrimary)
                    }
                }
            }

            // Empty state
            if (clinics.isEmpty()) {
                item {
                    VetoEmptyState(
                        title = "No veterinary clinics match your criteria",
                        message = "Try adjusting the governorate, expanding the radius, or clearing search filters.",
                        icon = Icons.Outlined.LocationOff,
                        actionLabel = "Reset All Filters",
                        onActionClick = onClearFilters,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp)
                    )
                }
            } else {
                items(clinics, key = { it.id }) { clinic ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        ClinicCard(
                            clinic = clinic,
                            onClinicClick = onClinicClick,
                            onDirectionsClick = {
                                GeoUtils.launchClinicNavigation(context, clinic)
                            }
                        )
                    }
                }
            }
        }
        }
    }
}
