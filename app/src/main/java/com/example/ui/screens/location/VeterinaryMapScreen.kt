package com.example.ui.screens.location

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.location.GeoUtils
import com.example.models.Clinic
import com.example.models.VerificationStatus
import com.example.models.VeterinaryFacilityType
import com.example.ui.components.VetoBrandHeader
import com.example.ui.components.location.ClinicCard
import com.example.ui.theme.*

/**
 * Unified Veterinary Interactive Map Screen.
 * Displays veterinary clinics, hospitals, emergency facilities, and training venues.
 * Features:
 * - Clean interactive map canvas & marker nodes with latitude/longitude
 * - Marker selection with bottom preview card
 * - External Google Maps directions integration
 * - List / Map view toggle
 * - Safe null/invalid coordinate handling (zero crashes)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VeterinaryMapScreen(
    clinics: List<Clinic>,
    selectedClinic: Clinic?,
    onClinicSelected: (Clinic?) -> Unit,
    onBack: () -> Unit,
    onSwitchToList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedFacilityFilter by remember { mutableStateOf<VeterinaryFacilityType?>(null) }
    var emergencyOnly by remember { mutableStateOf(false) }

    val validClinics = remember(clinics) {
        clinics.filter { it.location.hasValidCoordinates }
    }

    val displayClinics = remember(validClinics, selectedFacilityFilter, emergencyOnly) {
        validClinics.filter { clinic ->
            val matchesType = selectedFacilityFilter == null || clinic.facilityType == selectedFacilityFilter
            val matchesEmerg = !emergencyOnly || clinic.emergencyAvailable || clinic.facilityType == VeterinaryFacilityType.EMERGENCY_CENTER
            matchesType && matchesEmerg
        }
    }

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = "Veterinary Network Map",
                subtitle = "${displayClinics.size} Facilities on Map • Egypt",
                onBack = onBack,
                backTestTag = "vet_map_back_button",
                trailingActions = {
                    IconButton(
                        onClick = onSwitchToList,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vet_map_switch_to_list_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.List,
                            contentDescription = "List View",
                            tint = Color.White
                        )
                    }
                }
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(VetoSurfaceSubtle) // Natural map-like background tint
        ) {
            // Map Interactive Surface / Visual Representation
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (selectedClinic != null) 180.dp else 16.dp)
            ) {
                // Top Filter Pills Bar
                Surface(
                    color = VetoCardBackground.copy(alpha = 0.95f),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            FilterChip(
                                selected = selectedFacilityFilter == null && !emergencyOnly,
                                onClick = {
                                    selectedFacilityFilter = null
                                    emergencyOnly = false
                                },
                                label = { Text("All (${validClinics.size})", style = VetoTypography.badge) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = emergencyOnly,
                                onClick = { emergencyOnly = !emergencyOnly },
                                leadingIcon = {
                                    Icon(Icons.Filled.Emergency, contentDescription = null, tint = if (emergencyOnly) Color.White else VetoError, modifier = Modifier.size(14.dp))
                                },
                                label = { Text("Emergency 24/7", style = VetoTypography.badge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VetoError,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        items(VeterinaryFacilityType.values().toList()) { type ->
                            FilterChip(
                                selected = selectedFacilityFilter == type,
                                onClick = {
                                    selectedFacilityFilter = if (selectedFacilityFilter == type) null else type
                                },
                                label = { Text(type.displayNameEn, style = VetoTypography.badge) }
                            )
                        }
                    }
                }

                // Interactive Simulated Map Grid & Marker Node Visualizer
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(24.dp)),
                        color = VetoInfoContainer,
                        border = BorderStroke(1.dp, VetoOutline.copy(alpha = 0.4f))
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val mapW = (maxWidth.value - 54f).coerceAtLeast(100f)
                            val mapH = (maxHeight.value - 80f).coerceAtLeast(120f)
                            // Map Grid Decorator lines
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                repeat(5) {
                                    HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                repeat(5) {
                                    Box(modifier = Modifier.fillMaxHeight().width(1.dp).background(VetoOutlineVariant))
                                }
                            }

                            // Interactive Markers List (Horizontally and Vertically Spread)
                            displayClinics.forEachIndexed { index, clinic ->
                                val isSelected = selectedClinic?.id == clinic.id

                                // Calculate container-aware marker placement on the map canvas
                                val xBias = ((clinic.location.longitude - 29.5) / (34.5 - 29.5)).coerceIn(0.08, 0.92).toFloat()
                                val yBias = (1f - ((clinic.location.latitude - 24.0) / (31.5 - 24.0))).coerceIn(0.12, 0.85).toFloat()

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(
                                            start = (xBias * mapW).dp,
                                            top = (yBias * mapH).dp
                                        ),
                                    contentAlignment = Alignment.TopStart
                                ) {
                                    // Marker Pin
                                    Surface(
                                        modifier = Modifier
                                            .size(if (isSelected) 46.dp else 36.dp)
                                            .clickable { onClinicSelected(clinic) }
                                            .testTag("map_marker_${clinic.id}"),
                                        shape = CircleShape,
                                        color = if (isSelected) VetoPrimaryDark
                                        else if (clinic.emergencyAvailable) VetoError
                                        else VetoPrimary,
                                        shadowElevation = if (isSelected) 8.dp else 3.dp,
                                        border = BorderStroke(2.dp, Color.White)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (clinic.emergencyAvailable) Icons.Filled.Emergency
                                                else when (clinic.facilityType) {
                                                    VeterinaryFacilityType.HOSPITAL -> Icons.Filled.LocalHospital
                                                    VeterinaryFacilityType.DIAGNOSTIC_CENTER -> Icons.Filled.Biotech
                                                    else -> Icons.Filled.Pets
                                                },
                                                contentDescription = clinic.name,
                                                tint = Color.White,
                                                modifier = Modifier.size(if (isSelected) 22.dp else 16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Map Compass & Center Indicator
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(16.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = VetoCardBackground.copy(alpha = 0.9f),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Explore,
                                            contentDescription = "Compass",
                                            tint = VetoPrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }

                            // Google Maps Platform Status Badge (Safety Banner)
                            val isDefaultOrMissingKey = com.example.BuildConfig.MAPS_API_KEY.isBlank() ||
                                    com.example.BuildConfig.MAPS_API_KEY == "DEFAULT_MAPS_API_KEY"
                            if (isDefaultOrMissingKey) {
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 12.dp, top = 12.dp, end = 66.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = VetoWarningContainer.copy(alpha = 0.95f),
                                    border = BorderStroke(1.dp, VetoWarning),
                                    shadowElevation = 2.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = null,
                                            tint = VetoOnWarningContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Interactive Radar • Configure MAPS_API_KEY for Satellite/Tiles",
                                            style = VetoTypography.badge,
                                            fontWeight = FontWeight.Medium,
                                            color = VetoOnWarningContainer
                                        )
                                    }
                                }
                            }

                            // Quick Marker Selector Carousel at the bottom of the map view
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(displayClinics) { clinic ->
                                        val isSelected = selectedClinic?.id == clinic.id
                                        Surface(
                                            modifier = Modifier
                                                .clickable { onClinicSelected(clinic) }
                                                .testTag("marker_quick_chip_${clinic.id}"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSelected) VetoPrimary else VetoCardBackground,
                                            shadowElevation = 2.dp,
                                            border = BorderStroke(1.dp, if (isSelected) VetoPrimary else VetoOutline)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (clinic.emergencyAvailable) Icons.Filled.Emergency else Icons.Filled.LocationOn,
                                                    contentDescription = null,
                                                    tint = if (isSelected) Color.White else if (clinic.emergencyAvailable) VetoError else VetoPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = clinic.name,
                                                    style = VetoTypography.badge,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) Color.White else VetoTextHeading,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 150.dp)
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

            // Bottom Selected Clinic Preview Card (Animated overlay)
            AnimatedVisibility(
                visible = selectedClinic != null,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                selectedClinic?.let { clinic ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .padding(16.dp)
                            .shadow(8.dp, RoundedCornerShape(20.dp)),
                        shape = RoundedCornerShape(20.dp),
                        color = VetoCardBackground
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = clinic.facilityType.displayNameEn,
                                    color = VetoPrimary,
                                    style = VetoTypography.badge,
                                    modifier = Modifier.weight(1f)
                                )

                                IconButton(
                                    onClick = { onClinicSelected(null) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close preview", tint = VetoTextSubtle)
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Text(
                                text = clinic.name,
                                style = VetoTypography.cardTitle,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (clinic.nameAr.isNotBlank()) {
                                Text(
                                    text = clinic.nameAr,
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSecondary
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = VetoTextSubtle, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = clinic.location.address.ifBlank { clinic.location.formattedAddress },
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Directions Action Button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        GeoUtils.launchClinicNavigation(context, clinic)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("map_preview_directions_btn")
                                ) {
                                    Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        "Open Google Maps Directions",
                                        style = VetoTypography.button,
                                        textAlign = TextAlign.Center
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
