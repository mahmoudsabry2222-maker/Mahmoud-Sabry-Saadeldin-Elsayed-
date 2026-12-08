package com.example.ui.screens.location

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.location.EgyptLocationDataset
import com.example.core.location.GeoUtils
import com.example.models.Location
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

/**
 * Interactive In-App Map Location Picker.
 * Allows users to choose, fine-tune, or confirm exact geographical coordinates for clinic registration.
 *
 * Capabilities:
 * - Visual interactive canvas and crosshair marker
 * - Pan and zoom adjustments without requiring external Google Maps SDK or API keys
 * - Preset Egyptian city hubs for rapid coordinate snapping
 * - Validation of latitude (-90 to 90) and longitude (-180 to 180)
 * - Address preview and editable street address
 * - Returns updated Location without disrupting other registration inputs
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicLocationPickerSheet(
    initialLocation: Location,
    governorateId: String? = null,
    cityId: String? = null,
    onLocationConfirmed: (Location) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Derive initial coordinates, defaulting to city/governorate center or Cairo center (30.0444, 31.2357)
    val defaultLat = remember(cityId, governorateId) {
        val city = cityId?.let { EgyptLocationDataset.getCity(it) }
        val gov = governorateId?.let { EgyptLocationDataset.getGovernorate(it) }
        when {
            initialLocation.hasValidCoordinates -> initialLocation.latitude
            city != null && city.latitude != 0.0 -> city.latitude
            gov != null && gov.latitude != 0.0 -> gov.latitude
            else -> 30.0444
        }
    }

    val defaultLon = remember(cityId, governorateId) {
        val city = cityId?.let { EgyptLocationDataset.getCity(it) }
        val gov = governorateId?.let { EgyptLocationDataset.getGovernorate(it) }
        when {
            initialLocation.hasValidCoordinates -> initialLocation.longitude
            city != null && city.longitude != 0.0 -> city.longitude
            gov != null && gov.longitude != 0.0 -> gov.longitude
            else -> 31.2357
        }
    }

    var latitude by remember { mutableStateOf(defaultLat) }
    var longitude by remember { mutableStateOf(defaultLon) }
    var addressText by remember { mutableStateOf(initialLocation.address.ifBlank { initialLocation.formattedAddress }) }
    var zoomLevel by remember { mutableStateOf(14) }
    var manualLatInput by remember { mutableStateOf(String.format("%.4f", defaultLat)) }
    var manualLonInput by remember { mutableStateOf(String.format("%.4f", defaultLon)) }
    var coordError by remember { mutableStateOf<String?>(null) }

    val presetHubs = remember {
        listOf(
            "Cairo Center" to Pair(30.0444, 31.2357),
            "Nasr City" to Pair(30.0561, 31.3439),
            "New Cairo" to Pair(30.0270, 31.4913),
            "Maadi" to Pair(29.9602, 31.2569),
            "Dokki / Giza" to Pair(30.0385, 31.2124),
            "6th of October" to Pair(29.9723, 30.9416),
            "Alexandria" to Pair(31.2001, 29.9187),
            "Mansoura" to Pair(31.0379, 31.3815),
            "Tanta" to Pair(30.7963, 30.9998),
            "Assiut" to Pair(27.1783, 31.1859)
        )
    }

    fun validateAndApplyCoords(latStr: String, lonStr: String) {
        val latParsed = latStr.toDoubleOrNull()
        val lonParsed = lonStr.toDoubleOrNull()
        if (latParsed == null || lonParsed == null) {
            coordError = "Coordinates must be valid decimal numbers"
            return
        }
        if (latParsed !in -90.0..90.0 || lonParsed !in -180.0..180.0) {
            coordError = "Latitude must be -90..90 and Longitude -180..180"
            return
        }
        coordError = null
        latitude = latParsed
        longitude = lonParsed
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VetoBackground,
        dragHandle = { BottomSheetDefaults.DragHandle(color = VetoOutline) },
        modifier = modifier.testTag("clinic_location_picker_sheet")
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding()
        ) {
            VetoSheetHeader(
                title = "Pin Facility Location",
                subtitle = "Position the pin or select a geographical hub to define your clinic's map location.",
                leadingIcon = Icons.Filled.AddLocationAlt,
                onDismiss = onDismiss,
                dismissTestTag = "picker_close_btn"
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Preset location chips
            Text(
                text = "Quick Snap Hubs:",
                style = VetoTypography.label,
                fontWeight = FontWeight.Bold,
                color = VetoTextSubtle
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presetHubs.forEach { (name, coords) ->
                    val isSelected = Math.abs(latitude - coords.first) < 0.005 && Math.abs(longitude - coords.second) < 0.005
                    Surface(
                        modifier = Modifier
                            .clickable {
                                latitude = coords.first
                                longitude = coords.second
                                manualLatInput = String.format("%.4f", coords.first)
                                manualLonInput = String.format("%.4f", coords.second)
                                coordError = null
                            }
                            .testTag("preset_hub_$name"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) VetoPrimary else VetoSurfaceVariant,
                        border = BorderStroke(1.dp, if (isSelected) VetoPrimaryDark else VetoOutline.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = name,
                            style = VetoTypography.badge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else VetoTextHeading,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Interactive Map Visualizer Box
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(RoundedCornerShape(18.dp)),
                color = VetoSuccessContainer,
                border = BorderStroke(1.5.dp, VetoPrimary.copy(alpha = 0.5f))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Map Grid lines
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        repeat(6) {
                            HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        repeat(6) {
                            Box(modifier = Modifier.fillMaxHeight().width(1.dp).background(VetoOutlineVariant))
                        }
                    }

                    // Geographic Coordinate Crosshair Marker (Center)
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = VetoError,
                                shadowElevation = 8.dp,
                                border = BorderStroke(2.dp, Color.White),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Place,
                                        contentDescription = "Pin",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = VetoCardBackground.copy(alpha = 0.95f),
                                shadowElevation = 3.dp,
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(
                                    text = "Target Clinic Location",
                                    style = VetoTypography.badge,
                                    color = VetoTextHeading,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Zoom and Pan Controls Overlay
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = VetoCardBackground,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(34.dp)
                                .clickable {
                                    if (zoomLevel < 18) zoomLevel++
                                }
                                .testTag("picker_zoom_in_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Add, contentDescription = "Zoom In", tint = VetoPrimary, modifier = Modifier.size(18.dp))
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = VetoCardBackground,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(34.dp)
                                .clickable {
                                    if (zoomLevel > 6) zoomLevel--
                                }
                                .testTag("picker_zoom_out_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Remove, contentDescription = "Zoom Out", tint = VetoPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    // Directional Fine Pan Buttons (North, South, East, West)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val panDelta = 0.005 / (zoomLevel - 5).coerceAtLeast(1)

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = VetoCardBackground,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clickable {
                                        longitude -= panDelta
                                        manualLonInput = String.format("%.4f", longitude)
                                    }
                                    .testTag("picker_pan_west_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "West", tint = VetoTextHeading, modifier = Modifier.size(14.dp))
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    shape = CircleShape,
                                    color = VetoCardBackground,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clickable {
                                            latitude += panDelta
                                            manualLatInput = String.format("%.4f", latitude)
                                        }
                                        .testTag("picker_pan_north_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.ArrowUpward, contentDescription = "North", tint = VetoTextHeading, modifier = Modifier.size(14.dp))
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = VetoCardBackground,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clickable {
                                            latitude -= panDelta
                                            manualLatInput = String.format("%.4f", latitude)
                                        }
                                        .testTag("picker_pan_south_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.ArrowDownward, contentDescription = "South", tint = VetoTextHeading, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = VetoCardBackground,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clickable {
                                        longitude += panDelta
                                        manualLonInput = String.format("%.4f", longitude)
                                    }
                                    .testTag("picker_pan_east_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "East", tint = VetoTextHeading, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }

                    // Status and Zoom pill
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = VetoCardBackground.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Zoom: ${zoomLevel}x • OSM Provider",
                            style = VetoTypography.caption,
                            color = VetoTextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Coordinate Fine Tuning inputs
            Text(
                text = "Numerical Coordinate Input (Decimal Degrees):",
                style = VetoTypography.label,
                fontWeight = FontWeight.Bold,
                color = VetoTextHeading
            )
            Spacer(modifier = Modifier.height(6.dp))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackCoords = maxWidth < 340.dp
                if (stackCoords) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = manualLatInput,
                            onValueChange = {
                                manualLatInput = it
                                validateAndApplyCoords(manualLatInput, manualLonInput)
                            },
                            label = { Text("Latitude") },
                            placeholder = { Text("30.0444") },
                            textStyle = VetoTypography.inputText,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("picker_latitude_input")
                        )

                        OutlinedTextField(
                            value = manualLonInput,
                            onValueChange = {
                                manualLonInput = it
                                validateAndApplyCoords(manualLatInput, manualLonInput)
                            },
                            label = { Text("Longitude") },
                            placeholder = { Text("31.2357") },
                            textStyle = VetoTypography.inputText,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("picker_longitude_input")
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = manualLatInput,
                            onValueChange = {
                                manualLatInput = it
                                validateAndApplyCoords(manualLatInput, manualLonInput)
                            },
                            label = { Text("Latitude") },
                            placeholder = { Text("30.0444") },
                            textStyle = VetoTypography.inputText,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("picker_latitude_input")
                        )

                        OutlinedTextField(
                            value = manualLonInput,
                            onValueChange = {
                                manualLonInput = it
                                validateAndApplyCoords(manualLatInput, manualLonInput)
                            },
                            label = { Text("Longitude") },
                            placeholder = { Text("31.2357") },
                            textStyle = VetoTypography.inputText,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("picker_longitude_input")
                        )
                    }
                }
            }

            coordError?.let { err ->
                Text(
                    text = err,
                    color = VetoError,
                    style = VetoTypography.secondaryDescription,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Street Address input / fine-tuning
            OutlinedTextField(
                value = addressText,
                onValueChange = { addressText = it },
                label = { Text("Street Address / Clinic Landmarks") },
                placeholder = { Text("e.g. 14 Makram Ebeid St, opposite Child Park") },
                textStyle = VetoTypography.inputText,
                leadingIcon = { Icon(Icons.Outlined.EditLocation, contentDescription = null, tint = VetoPrimary) },
                singleLine = false,
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("picker_address_input")
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Confirm Button
            Button(
                onClick = {
                    val finalLocation = initialLocation.copy(
                        latitude = latitude,
                        longitude = longitude,
                        address = addressText.trim(),
                        formattedAddress = addressText.trim()
                    )
                    onLocationConfirmed(finalLocation)
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("picker_confirm_location_btn")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Confirm Location (%.4f, %.4f)".format(latitude, longitude),
                    style = VetoTypography.button,
                    textAlign = TextAlign.Center
                )
            }
        }
        }
    }
}
